import net from 'node:net';
import { createServer as createTlsServer } from 'node:tls';
import { createHash, createHmac, randomBytes } from 'node:crypto';
import { kickPacket, packet, readHandshake, readPacket, statusPacket } from './minecraft.js';

const VERSION = 1;
const MAX_LINE = 1024;
const GREET_MS = 8000; // so lange darf jemand brauchen, um sich vorzustellen
const MAX_PIPES = 24; // Leitungen je Welt, samt Abfragen aus der Serverliste
const MAX_PIPES_PER_IP = 6; // davon für eine IP, sonst könnte einer alle Plätze einer Welt belegen
const REFUSE_MS = 3000; // spätestens dann ist eine abgewiesene Verbindung zu, egal was sie noch schickt
const CODE_LENGTH = 10; // 50 Bit
const MAX_LINES = 120; // Zeilen je Minute auf der Leitung des Hosts, üblich sind drei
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

/** Zählt gleichzeitig offene Verbindungen je IP. false: zu viele. */
function counter(max) {
  const counts = new Map();
  return (ip, socket) => {
    const n = counts.get(ip) ?? 0;
    if (n >= max) return false;
    counts.set(ip, n + 1);
    socket.once('close', () => { const left = counts.get(ip) - 1; if (left) counts.set(ip, left); else counts.delete(ip); });
    return true;
  };
}

/** Bei IPv6 gehört jemandem gleich ein ganzes /64, dort zählt nur der vordere Teil. */
export function addressOf(socket) {
  const ip = (socket.remoteAddress ?? '').replace(/^::ffff:(?=\d+\.)/, '');
  if (!ip.includes(':')) return ip;
  const [head, tail = ''] = ip.split('%')[0].split('::');
  const parts = head.split(':').filter(Boolean);
  if (ip.includes('::')) { const end = tail.split(':').filter(Boolean); while (parts.length + end.length < 8) parts.push('0'); parts.push(...end); }
  return parts.slice(0, 4).join(':');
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
  signInsPerMinute = 15, openPerIp = 40, bytesPerSecond = 6_000_000, blocked = [],
}) {
  const worlds = new Map(); // Code -> Host
  const budgets = new Map(); // Budget -> offene Leitungen
  const waiting = new Map(); // Kennung -> { guest, rest, host, timer }
  const links = limiter(perMinute);
  const guests = limiter(perMinute);
  const misses = limiter(missesPerMinute);
  const signIns = limiter(signInsPerMinute);
  const openLinks = counter(openPerIp);
  const openGuests = counter(openPerIp);
  const banned = new Set(blocked.map((id) => id.replaceAll('-', '').toLowerCase()));

  /** Dieselbe Person bekommt immer dieselbe Adresse, bis sie eine neue möchte. Erraten lässt sie sich nicht. */
  function codeOf(id, generation) {
    const hash = createHmac('sha256', secret).update(`${id}|${generation}`).digest();
    return Array.from(hash.subarray(0, CODE_LENGTH), (b) => LETTERS[b & 31]).join('');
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
      // Nur einfache Werte: Ein Objekt an der falschen Stelle brächte sonst den ganzen Dienst zum Absturz.
      if (typeof message !== 'object' || !message || Object.values(message).some((v) => typeof v === 'object')) return socket.destroy();
      const rest = buffer.subarray(end + 1);
      if (rest.length) socket.unshift(rest);
      done(message);
    };
    socket.on('data', onData);
    socket.resume();
  }

  function onLink(socket) {
    socket.on('error', () => {});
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
    if (signIns.hit(addressOf(socket))) return fail(socket, 'full'); // schont auch unser Kontingent bei Mojang
    const id = await login(name, loginHash(nonce, pin));
    if (!id || banned.has(id)) return fail(socket, 'login');
    if (socket.destroyed) return;

    const code = codeOf(id, generation);
    // Wer neu startet oder die Verbindung verloren hat, löst sich selbst ab.
    for (const old of worlds.values()) if (old.id === id) { send(old.socket, { t: 'error', code: 'replaced' }); close(old, false); }
    if (worlds.size >= maxWorlds) return fail(socket, 'full');
    settled();
    const host = { id, code, socket, seen: Date.now(), pipes: new Map(), budget: { left: bytesPerSecond, waiting: [] }, lines: 0 };
    worlds.set(code, host);
    socket.once('close', () => close(host, false));
    send(socket, { t: 'ready', address: `${code}.${domain}${publicPort === 25565 ? '' : `:${publicPort}`}` });
    console.log(`Welt online, jetzt ${worlds.size}`);
    listen(host);
  }

  function listen(host) {
    readLine(host.socket, (message) => {
      host.seen = Date.now();
      if (++host.lines > MAX_LINES) return close(host, true);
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
    if (ended) for (const pipe of host.pipes.keys()) pipe.destroy();
    host.socket.end();
    setTimeout(() => host.socket.destroy(), 1000).unref();
  }

  function onGuest(guest) {
    const ip = addressOf(guest);
    guest.on('error', () => {});
    if (guests.hit(ip) || misses.over(ip) || !openGuests(ip, guest)) return guest.destroy();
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
      let same = 0;
      for (const other of host.pipes.values()) if (other === ip) same++;
      if (host.pipes.size >= MAX_PIPES || same >= MAX_PIPES_PER_IP) return refuse(guest, hello, buffer);
      const id = randomBytes(16).toString('hex');
      const timer = setTimeout(() => { waiting.delete(id); host.pipes.delete(guest); refuse(guest, hello, buffer); }, pairMs);
      host.pipes.set(guest, ip);
      guest.once('close', () => { clearTimeout(timer); waiting.delete(id); host.pipes.delete(guest); });
      waiting.set(id, { guest, buffer, timer, host });
      send(host.socket, { t: 'open', id });
    };
    guest.on('data', onData);
  }

  /** Antwortet wie ein Minecraft-Server, damit in der Serverliste und beim Beitreten ein verständlicher Satz steht. */
  function refuse(guest, hello, buffer) {
    if (guest.destroyed) return;
    setTimeout(() => guest.destroy(), REFUSE_MS).unref();
    if (hello.next !== 1) {
      guest.resume(); // Rest abholen, sonst verwirft das System beim Schließen auch die Antwort.
      return guest.end(kickPacket(OFFLINE));
    }
    let rest = buffer.subarray(hello.end);
    let answered = false;
    const answer = () => {
      try {
        for (let next = readPacket(rest); next; next = readPacket(rest)) {
          rest = rest.subarray(next.end);
          // Genau eine Antwort, sonst ließen sich mit winzigen Anfragen große Antworten sammeln.
          if (next.id === 0 && !answered) { answered = true; guest.write(statusPacket(hello.protocol, OFFLINE)); }
          else if (next.id === 1 && next.body.length === 8) return guest.end(packet(1, next.body));
          else return guest.destroy();
        }
        if (rest.length > MAX_LINE) guest.destroy();
      } catch { guest.destroy(); }
    };
    guest.on('data', (chunk) => { rest = Buffer.concat([rest, chunk]); answer(); });
    answer();
    guest.resume();
  }

  function onDataLine(line, hello) {
    const entry = waiting.get(hello.id);
    if (!entry) return line.destroy();
    waiting.delete(hello.id);
    clearTimeout(entry.timer);
    const { guest, buffer, host } = entry;
    const { budget } = host;
    budgets.set(budget, (budgets.get(budget) ?? 0) + 1);
    line.once('close', () => { const left = budgets.get(budget) - 1; if (left) budgets.set(budget, left); else budgets.delete(budget); });
    line.write(buffer);
    for (const [from, to] of [[guest, line], [line, guest]]) {
      from.setTimeout(idleMs, () => from.destroy());
      pump(from, to, budget);
      from.once('close', () => { to.end(); setTimeout(() => to.destroy(), 2000).unref(); });
    }
  }

  /** Reicht Bytes weiter, höchstens so viele je Sekunde, wie der Welt zustehen. Schließt das Ziel, sobald alles angekommen ist. */
  function pump(from, to, budget) {
    let full = false;
    let broke = false;
    const go = () => { if (!full && !broke) from.resume(); };
    from.on('data', (chunk) => {
      budget.left -= chunk.length;
      if (!to.writable) return;
      if (!to.write(chunk)) { full = true; from.pause(); to.once('drain', () => { full = false; go(); }); }
      if (budget.left <= 0 && !broke) { broke = true; from.pause(); budget.waiting.push(() => { broke = false; go(); }); }
    });
    from.on('end', () => to.end());
    from.resume();
  }

  const linkServer = tls ? createTlsServer({ ...tls, minVersion: 'TLSv1.3', handshakeTimeout: GREET_MS }, onLink) : net.createServer(onLink);
  const gameServer = net.createServer(onGuest);
  // Zählt vor der teuren TLS-Begrüßung, nicht erst danach.
  const linkDoor = net.createServer((socket) => {
    const ip = addressOf(socket);
    socket.on('error', () => {});
    if (links.hit(ip) || !openLinks(ip, socket)) return socket.destroy();
    linkServer.emit('connection', socket);
  });
  linkServer.on('tlsClientError', (_, socket) => socket.destroy());
  for (const server of [linkDoor, gameServer]) server.maxConnections = maxConnections;

  const minute = setInterval(() => { for (const each of [links, guests, misses, signIns]) each.clear(); for (const host of worlds.values()) host.lines = 0; }, 60_000);
  const beat = setInterval(() => {
    for (const host of worlds.values()) {
      if (Date.now() - host.seen > pingMs * 3) close(host, false); else send(host.socket, { t: 'ping' });
    }
  }, pingMs);

  // Auch Welten, deren Host gerade neu verbindet, haben noch Gäste. Deshalb hängt das Budget an den Leitungen.
  const refill = setInterval(() => {
    for (const budget of budgets.keys()) {
      budget.left = Math.min(bytesPerSecond, budget.left + bytesPerSecond / 10);
      if (budget.left > 0) for (const wake of budget.waiting.splice(0)) wake();
    }
  }, 100);

  const open = (server, port) => new Promise((resolve, reject) => { server.once('error', reject); server.listen(port, () => { server.off('error', reject); resolve(server.address().port); }); });
  return {
    worlds,
    /** Gibt die Ports zurück, bei 0 sucht das System freie aus. */
    listen: async (game, link) => ({ game: await open(gameServer, game), link: await open(linkDoor, link) }),
    close: async () => {
      clearInterval(minute);
      clearInterval(beat);
      clearInterval(refill);
      for (const entry of waiting.values()) entry.guest.destroy();
      for (const host of [...worlds.values()]) close(host, true);
      await Promise.all([linkDoor, gameServer].map((server) => new Promise((resolve) => { server.close(resolve); })));
    },
  };
}
