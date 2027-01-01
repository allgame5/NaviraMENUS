import net from 'node:net';
import { createServer as createTlsServer } from 'node:tls';
import { createHash, createHmac, randomBytes } from 'node:crypto';
import { kickPacket, packet, readHandshake, readPacket, statusPacket } from './minecraft.js';

const VERSION = 1;
const MAX_LINE = 1024;
const GREET_MS = 8000; // so lange darf jemand brauchen, um sich vorzustellen
const MAX_PIPES = 24; // Leitungen je Welt, samt Abfragen aus der Serverliste
const LETTERS = 'abcdefghijkmnpqrstuvwxyz23456789'; // ohne l, o, 0 und 1

const OFFLINE = 'Diese Welt ist gerade nicht online.\nThis world is not online right now.';

/** Muss exakt so auch in der Mod stehen (Tunnel.java). Der Fingerabdruck bindet die Anmeldung an genau diesen Server. */
export const loginHash = (nonce, pin) => createHash('sha1').update(`worldlink|${nonce}|${pin}`).digest('hex');

async function mojangLogin(name, serverId) {
  const url = `https://sessionserver.mojang.com/session/minecraft/hasJoined?username=${encodeURIComponent(name)}&serverId=${serverId}`;
  const res = await fetch(url, { signal: AbortSignal.timeout(8000) });
  return res.status === 200 ? (await res.json())?.id ?? null : null;
}
const offlineLogin = async (name) => createHash('md5').update(`OfflinePlayer:${name}`).digest('hex');

/** Zählt je IP. Über dem Limit ist bis zur nächsten Minute Schluss. */
function limiter(max) {
  const counts = new Map();
  return {
    hit(ip) {
      const n = (counts.get(ip) ?? 0) + 1;
      counts.set(ip, n);
      return n > max;
    },
    over: (ip) => (counts.get(ip) ?? 0) >= max,
    clear: () => counts.clear(),
  };
}

/**
 * Bringt Freunde in Welten, die jemand auf dem eigenen PC geöffnet hat.
 *
 * Die Mod des Hosts hält eine TLS-Leitung zum Link-Port. Jede Welt hat eine eigene Unteradresse. Ein Freund verbindet sich
 * mit dem normalen Minecraft-Port, der Relay liest nur den ersten Gruß mit dieser Adresse und bittet den Host um eine
 * zweite Leitung für genau diesen Freund. Ab da reicht er die Bytes durch, ohne sie zu lesen. Das Spiel selbst ist zwischen
 * Freund und Host verschlüsselt.
 */
export function createRelay({
  domain, secret, tls = null, pin = '', offline = false, login = offline ? offlineLogin : mojangLogin, publicPort = 25565,
  maxWorlds = 200, maxConnections = 4000, pingMs = 20_000, pairMs = 8000, idleMs = 60_000, perMinute = 120, missesPerMinute = 30,
}) {
  const worlds = new Map(); // Code -> Host
  const waiting = new Map(); // Kennung -> { guest, rest, host, timer }
  const links = limiter(perMinute);
  const guests = limiter(perMinute);
  const misses = limiter(missesPerMinute);

  /** Dieselbe Person bekommt immer dieselbe Adresse, bis sie eine neue möchte. Erraten lässt sie sich nicht. */
  function codeOf(id, generation) {
    const hash = createHmac('sha256', secret).update(`${id}|${generation}`).digest();
    return Array.from(hash.subarray(0, 8), (b) => LETTERS[b & 31]).join('');
  }

  const send = (socket, message) => { if (socket.writable) socket.write(`${JSON.stringify(message)}\n`); };

  /** Liest eine Zeile und gibt den Rest der Bytes weiter, denn bei Datenleitungen folgt schon das Spiel. */
  function readLine(socket, done) {
    let buffer = Buffer.alloc(0);
    const onData = (chunk) => {
      buffer = Buffer.concat([buffer, chunk]);
      const end = buffer.indexOf(10);
      if (end < 0) { if (buffer.length > MAX_LINE) socket.destroy(); return; }
      socket.off('data', onData);
      socket.pause();
      let message;
      try { message = JSON.parse(buffer.toString('utf8', 0, end)); } catch { return socket.destroy(); }
      if (typeof message !== 'object' || !message) return socket.destroy();
      const rest = buffer.subarray(end + 1);
      if (rest.length) socket.unshift(rest);
      done(message);
    };
    socket.on('data', onData);
    socket.resume();
  }

  function onLink(socket) {
    const ip = socket.remoteAddress ?? '';
    socket.on('error', () => {});
    if (links.hit(ip)) return socket.destroy();
    socket.setNoDelay(true);
    const late = setTimeout(() => socket.destroy(), GREET_MS * 3);
    socket.once('close', () => clearTimeout(late));
    readLine(socket, (hello) => {
      if (hello.t === 'data') { clearTimeout(late); return onDataLine(socket, hello); }
      if (hello.t !== 'host') return socket.destroy();
      signIn(socket, hello, () => clearTimeout(late)).catch((e) => { console.error('Anmeldung', e.message); fail(socket, 'login'); });
    });
  }

  function fail(socket, code) {
    send(socket, { t: 'error', code });
    socket.end();
  }

  async function signIn(socket, hello, settled) {
    if (hello.v !== VERSION) return fail(socket, 'outdated');
    const name = String(hello.name ?? '');
    const generation = Number(hello.generation ?? 0);
    if (!/^\w{1,16}$/.test(name) || !Number.isSafeInteger(generation) || generation < 0) return fail(socket, 'login');
    const nonce = randomBytes(20).toString('hex');
    send(socket, { t: 'nonce', nonce });
    const answer = await new Promise((resolve) => { readLine(socket, resolve); socket.once('close', () => resolve(null)); });
    if (answer?.t !== 'login') return socket.destroy();
    const id = await login(name, loginHash(nonce, pin));
    if (!id) return fail(socket, 'login');
    if (socket.destroyed) return;

    const code = codeOf(id, generation);
    // Wer neu startet oder die Verbindung verloren hat, löst sich selbst ab.
    for (const old of worlds.values()) if (old.id === id) { send(old.socket, { t: 'error', code: 'replaced' }); close(old, false); }
    if (worlds.size >= maxWorlds) return fail(socket, 'full');
    settled();
    const host = { id, code, socket, seen: Date.now(), pipes: new Set() };
    worlds.set(code, host);
    socket.once('close', () => close(host, false));
    send(socket, { t: 'ready', address: `${code}.${domain}${publicPort === 25565 ? '' : `:${publicPort}`}` });
    console.log(`Welt online, jetzt ${worlds.size}`);
    listen(host);
  }

  function listen(host) {
    readLine(host.socket, (message) => {
      host.seen = Date.now();
      if (message.t === 'stop') return close(host, true);
      listen(host);
    });
  }

  /** ended: Der Host hat aufgehört. Sonst ist nur die Leitung weg, und wer schon spielt, darf weiterspielen. */
  function close(host, ended) {
    if (worlds.get(host.code) === host) {
      worlds.delete(host.code);
      console.log(`Welt offline, jetzt ${worlds.size}`);
    }
    if (ended) for (const pipe of host.pipes) pipe.destroy();
    host.socket.end();
    setTimeout(() => host.socket.destroy(), 1000).unref();
  }

  function onGuest(guest) {
    const ip = guest.remoteAddress ?? '';
    guest.on('error', () => {});
    if (guests.hit(ip) || misses.over(ip)) return guest.destroy();
    guest.setNoDelay(true);
    const late = setTimeout(() => guest.destroy(), GREET_MS);
    guest.once('close', () => clearTimeout(late));
    let buffer = Buffer.alloc(0);
    const onData = (chunk) => {
      buffer = Buffer.concat([buffer, chunk]);
      let hello;
      try { hello = readHandshake(buffer); } catch { return guest.destroy(); }
      if (!hello) return;
      guest.off('data', onData);
      guest.pause();
      clearTimeout(late);
      const host = hello.host.endsWith(`.${domain}`) ? worlds.get(hello.host.slice(0, -domain.length - 1)) : null;
      if (!host) { misses.hit(ip); return refuse(guest, hello, buffer); }
      if (host.pipes.size >= MAX_PIPES) return refuse(guest, hello, buffer);
      const id = randomBytes(16).toString('hex');
      const timer = setTimeout(() => { waiting.delete(id); host.pipes.delete(guest); refuse(guest, hello, buffer); }, pairMs);
      host.pipes.add(guest);
      guest.once('close', () => { clearTimeout(timer); waiting.delete(id); host.pipes.delete(guest); });
      waiting.set(id, { guest, buffer, timer });
      send(host.socket, { t: 'open', id });
    };
    guest.on('data', onData);
  }

  /** Antwortet wie ein Minecraft-Server, damit in der Serverliste und beim Beitreten ein verständlicher Satz steht. */
  function refuse(guest, hello, buffer) {
    if (guest.destroyed) return;
    guest.setTimeout(5000, () => guest.destroy());
    if (hello.next !== 1) {
      guest.resume(); // Rest abholen, sonst verwirft das System beim Schließen auch die Antwort.
      return guest.end(kickPacket(OFFLINE));
    }
    let rest = buffer.subarray(hello.end);
    const answer = () => {
      try {
        for (let next = readPacket(rest); next; next = readPacket(rest)) {
          rest = rest.subarray(next.end);
          if (next.id === 0) guest.write(statusPacket(hello.protocol, OFFLINE));
          else return guest.end(packet(1, next.body));
        }
        if (rest.length > MAX_LINE) guest.destroy();
      } catch { guest.destroy(); }
    };
    guest.on('data', (chunk) => { rest = Buffer.concat([rest, chunk]); answer(); });
    answer();
    guest.resume();
  }

  function onDataLine(line, hello) {
    const entry = waiting.get(String(hello.id));
    if (!entry) return line.destroy();
    waiting.delete(String(hello.id));
    clearTimeout(entry.timer);
    const { guest, buffer } = entry;
    line.write(buffer);
    for (const [from, to] of [[guest, line], [line, guest]]) {
      from.setTimeout(idleMs, () => from.destroy());
      from.pipe(to); // schließt das Ziel, sobald alles angekommen ist
      from.once('close', () => { to.end(); setTimeout(() => to.destroy(), 2000).unref(); });
    }
  }

  const linkServer = tls ? createTlsServer({ ...tls, minVersion: 'TLSv1.3', handshakeTimeout: GREET_MS }, onLink) : net.createServer(onLink);
  const gameServer = net.createServer(onGuest);
  linkServer.on('tlsClientError', (_, socket) => socket.destroy());
  for (const server of [linkServer, gameServer]) server.maxConnections = maxConnections;

  const minute = setInterval(() => { links.clear(); guests.clear(); misses.clear(); }, 60_000);
  const beat = setInterval(() => {
    for (const host of worlds.values()) {
      if (Date.now() - host.seen > pingMs * 3) close(host, false); else send(host.socket, { t: 'ping' });
    }
  }, pingMs);

  const open = (server, port) => new Promise((resolve, reject) => { server.once('error', reject); server.listen(port, () => { server.off('error', reject); resolve(server.address().port); }); });
  return {
    worlds,
    /** Gibt die Ports zurück, bei 0 sucht das System freie aus. */
    listen: async (game, link) => ({ game: await open(gameServer, game), link: await open(linkServer, link) }),
    close: async () => {
      clearInterval(minute);
      clearInterval(beat);
      for (const entry of waiting.values()) entry.guest.destroy();
      for (const host of [...worlds.values()]) close(host, true);
      await Promise.all([linkServer, gameServer].map((server) => new Promise((resolve) => { server.close(resolve); })));
    },
  };
}
