import assert from 'node:assert/strict';
import { execFileSync, spawn } from 'node:child_process';
import { randomBytes } from 'node:crypto';
import { once } from 'node:events';
import { mkdtempSync, rmSync } from 'node:fs';
import net from 'node:net';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, test } from 'node:test';
import tls from 'node:tls';
import { packet, readHandshake, readPacket, varInt } from '../src/minecraft.js';
import { addressOf, createRelay, loginHash } from '../src/relay.js';
import { loadTls } from '../src/tls.js';

const DOMAIN = 'welten.test';
const dir = mkdtempSync(join(tmpdir(), 'worldlink-'));
const { tls: cert, pin } = loadTls(dir);
after(() => rmSync(dir, { recursive: true, force: true }));

const handshake = (host, next, protocol = 776) => {
  const name = Buffer.from(host);
  return packet(0, varInt(protocol), varInt(name.length), name, Buffer.from([0x63, 0xdd]), varInt(next));
};

async function relay(t, options = {}) {
  const app = createRelay({ domain: DOMAIN, secret: Buffer.alloc(32, 7), tls: cert, pin, offline: true, ...options });
  const ports = await app.listen(0, 0);
  t.after(() => app.close());
  return { app, ...ports };
}

/** Der Host, wie ihn die Mod spielt, aber in JavaScript. */
async function host(t, link, { name = 'Synx', generation = 0, v = 1 } = {}) {
  const socket = tls.connect({ port: link, host: '127.0.0.1', rejectUnauthorized: false });
  t.after(() => socket.destroy());
  socket.on('error', () => {});
  const inbox = [];
  const waiters = [];
  let text = '';
  socket.on('data', (chunk) => {
    text += chunk;
    for (let end = text.indexOf('\n'); end >= 0; end = text.indexOf('\n')) {
      const message = JSON.parse(text.slice(0, end));
      text = text.slice(end + 1);
      const waiter = waiters.shift();
      if (waiter) waiter(message); else inbox.push(message);
    }
  });
  const next = () => (inbox.length ? Promise.resolve(inbox.shift()) : new Promise((resolve) => waiters.push(resolve)));
  const send = (message) => socket.write(`${JSON.stringify(message)}\n`);
  send({ t: 'host', v, name, generation });
  const first = await next();
  if (first.t !== 'nonce') return { socket, next, send, first };
  send({ t: 'login' });
  return { socket, next, send, first: await next() };
}

const collect = async (socket) => { const parts = []; for await (const chunk of socket) parts.push(chunk); return Buffer.concat(parts); };

test('Gruß lesen: unvollständig, mit Anhang eines Mod-Laders, kaputt', () => {
  const full = handshake('ABC.welten.test.\0FML3\0', 2);
  for (let i = 0; i < full.length; i++) assert.equal(readHandshake(full.subarray(0, i)), null);
  assert.deepEqual(readHandshake(Buffer.concat([full, Buffer.from('mehr')])), { protocol: 776, host: 'abc.welten.test', next: 2, end: full.length });
  assert.equal(readHandshake(handshake('Abc.welten.test.', 2)).host, 'abc.welten.test');
  assert.throws(() => readHandshake(Buffer.from('GET / HTTP/1.1\r\n\r\n')));
  assert.throws(() => readHandshake(Buffer.from([0xfe, 0x01, 0xfa, 0x00]))); // Abfrage uralter Versionen
  assert.throws(() => readHandshake(handshake('abc', 9)));
});

test('Freund kommt in die Welt, Bytes gehen unverändert in beide Richtungen', async (t) => {
  const { game, link } = await relay(t);
  const mod = await host(t, link);
  assert.equal(mod.first.t, 'ready');
  const [code] = mod.first.address.split('.');
  assert.match(mod.first.address, /^[a-km-np-z2-9]{10}\.welten\.test$/);

  const guest = net.connect(game, '127.0.0.1');
  const hello = Buffer.concat([handshake(`${code}.${DOMAIN}`, 2), Buffer.from('Anmeldung')]);
  guest.write(hello);
  const { id, t: type } = await mod.next();
  assert.equal(type, 'open');
  const line = tls.connect({ port: link, host: '127.0.0.1', rejectUnauthorized: false });
  const big = randomBytes(3_000_000);
  line.write(`${JSON.stringify({ t: 'data', id })}\n`);
  line.write(big);
  const seen = [];
  line.on('data', (chunk) => seen.push(chunk));
  let got = 0;
  const parts = [];
  guest.on('data', (chunk) => { parts.push(chunk); got += chunk.length; if (got === big.length) guest.end('Ende'); });
  await once(line, 'end');
  assert.ok(Buffer.concat(parts).equals(big));
  assert.ok(Buffer.concat(seen).equals(Buffer.concat([hello, Buffer.from('Ende')])));

  // Eine Kennung gilt nur einmal.
  const again = tls.connect({ port: link, host: '127.0.0.1', rejectUnauthorized: false });
  again.on('error', () => {});
  again.write(`${JSON.stringify({ t: 'data', id })}\n`);
  await once(again, 'close');
});

test('Unbekannte Welt antwortet in der Serverliste und beim Beitreten mit einem Satz', async (t) => {
  const { game } = await relay(t);
  const list = net.connect(game, '127.0.0.1');
  list.write(Buffer.concat([handshake(`aaaaaaaa.${DOMAIN}`, 1), packet(0), packet(1, Buffer.from('12345678'))]));
  const reply = await collect(list);
  const status = readPacket(reply);
  const json = JSON.parse(status.body.subarray(2).toString());
  assert.equal(json.version.protocol, 776);
  assert.match(json.description.text, /nicht online/);
  const pong = readPacket(reply, status.end);
  assert.equal(pong.id, 1);
  assert.equal(pong.body.toString(), '12345678');

  const join = net.connect(game, '127.0.0.1');
  join.write(Buffer.concat([handshake(`aaaaaaaa.${DOMAIN}`, 2), packet(0, Buffer.from('Synx'))]));
  assert.match((await collect(join)).toString(), /nicht online/);
});

test('Adresse bleibt gleich, eine neue gibt es auf Wunsch, andere Konten bekommen andere', async (t) => {
  const { app, link } = await relay(t);
  const a = await host(t, link);
  const b = await host(t, link, { name: 'Anderer' });
  assert.notEqual(a.first.address, b.first.address);
  const again = await host(t, link);
  assert.equal(again.first.address, a.first.address);
  assert.deepEqual(await a.next(), { t: 'error', code: 'replaced' });
  const fresh = await host(t, link, { generation: 1 });
  assert.notEqual(fresh.first.address, a.first.address);
  assert.equal(app.worlds.size, 2);
});

test('Abgelehnt: falsche Anmeldung, alte Mod, volle Anzahl', async (t) => {
  const strict = await relay(t, { offline: false, login: async (name, id) => { assert.match(id, /^[0-9a-f]{40}$/); return name === 'Echt' ? 'f'.repeat(32) : null; }, maxWorlds: 1 });
  assert.equal((await host(t, strict.link, { name: 'Falsch' })).first.code, 'login');
  assert.equal((await host(t, strict.link, { name: 'a b' })).first.code, 'login');
  assert.equal((await host(t, strict.link, { v: 99 })).first.code, 'outdated');
  assert.equal((await host(t, strict.link, { name: 'Echt' })).first.t, 'ready');
  const two = await relay(t, { maxWorlds: 1 });
  await host(t, two.link, { name: 'Eins' });
  assert.equal((await host(t, two.link, { name: 'Zwei' })).first.code, 'full');
});

test('Beenden trennt die Gäste, ein Abbruch der Leitung nicht', async (t) => {
  const { app, game, link } = await relay(t);
  const joined = async (mod) => {
    const guest = net.connect(game, '127.0.0.1');
    guest.on('error', () => {});
    guest.write(handshake(mod.first.address, 2));
    const { id } = await mod.next();
    const line = tls.connect({ port: link, host: '127.0.0.1', rejectUnauthorized: false });
    line.on('error', () => {});
    line.write(`${JSON.stringify({ t: 'data', id })}\n`);
    await once(line, 'data');
    return { guest, line };
  };
  const first = await host(t, link);
  const one = await joined(first);
  first.socket.destroy();
  while (app.worlds.size) await new Promise((r) => setTimeout(r, 10));
  one.line.write('weiter');
  assert.equal(String((await once(one.guest, 'data'))[0]), 'weiter');
  one.guest.destroy();

  const second = await host(t, link);
  const two = await joined(second);
  second.send({ t: 'stop' });
  await once(two.guest, 'close');
  assert.equal(app.worlds.size, 0);
});

test('Wer Adressen durchprobiert, wird ausgesperrt', async (t) => {
  const { game } = await relay(t, { missesPerMinute: 5 });
  const tryOne = async (i) => { const s = net.connect(game, '127.0.0.1'); s.on('error', () => {}); s.write(handshake(`code${i}.${DOMAIN}`, 2)); return collect(s).catch(() => Buffer.alloc(0)); };
  for (let i = 0; i < 5; i++) assert.ok((await tryOne(i)).length);
  assert.equal((await tryOne(9)).length, 0);
});

test('Kaputte und bösartige Zeilen bringen den Relay nicht zum Absturz', async (t) => {
  const { app, link } = await relay(t);
  for (const line of ['{"t":"data","id":{"toString":1}}', '{"t":"host","v":1,"name":{"toString":1}}', '{"t":"host","v":1,"name":["a"]}', '[]', 'null', '1', '{', `{"t":"${'x'.repeat(3000)}"}`]) {
    const socket = tls.connect({ port: link, host: '127.0.0.1', rejectUnauthorized: false });
    socket.on('error', () => {});
    socket.write(`${line}\n`);
    await once(socket, 'close');
  }
  assert.equal((await host(t, link)).first.t, 'ready');
  assert.equal(app.worlds.size, 1);
});

test('Abgewiesene bekommen genau eine Antwort und fliegen bald raus', async (t) => {
  const { game } = await relay(t);
  const many = net.connect(game, '127.0.0.1');
  many.on('error', () => {});
  many.write(Buffer.concat([handshake(`aaaaaaaa.${DOMAIN}`, 1), ...Array(5000).fill(packet(0))]));
  assert.ok((await collect(many).catch(() => Buffer.alloc(0))).length < 400);

  const talker = net.connect(game, '127.0.0.1');
  talker.on('error', () => {});
  talker.write(handshake(`aaaaaaaa.${DOMAIN}`, 1));
  const timer = setInterval(() => talker.write(Buffer.from([5])), 200); // ein Paket, das nie fertig wird
  const start = Date.now();
  await once(talker, 'close');
  clearInterval(timer);
  assert.ok(Date.now() - start < 5000);
});

test('Eine IP kann nicht alle Plätze einer Welt belegen', async (t) => {
  const { game, link } = await relay(t);
  const mod = await host(t, link);
  const open = () => { const s = net.connect(game, '127.0.0.1'); s.on('error', () => {}); t.after(() => s.destroy()); s.write(handshake(mod.first.address, 2)); return s; };
  for (let i = 0; i < 6; i++) { open(); assert.equal((await mod.next()).t, 'open'); }
  assert.match((await collect(open())).toString(), /nicht online/);
});

test('Grenzen je IP: offene Leitungen und Anmeldungen, gesperrte Konten', async (t) => {
  const few = await relay(t, { openPerIp: 2 });
  const held = [net.connect(few.link, '127.0.0.1'), net.connect(few.link, '127.0.0.1')];
  await Promise.all(held.map((s) => once(s, 'connect')));
  const third = net.connect(few.link, '127.0.0.1');
  third.on('error', () => {});
  await once(third, 'close');
  held.forEach((s) => s.destroy());

  const slow = await relay(t, { signInsPerMinute: 1 });
  assert.equal((await host(t, slow.link)).first.t, 'ready');
  assert.equal((await host(t, slow.link)).first.code, 'full');

  const id = '069a79f4-44e9-4726-a5be-fca90e38aaf5';
  const ban = await relay(t, { blocked: [id], login: async () => id.replaceAll('-', '') });
  assert.equal((await host(t, ban.link)).first.code, 'login');
});

test('Tempo je Welt ist begrenzt, es geht nichts verloren', async (t) => {
  const { game, link } = await relay(t, { bytesPerSecond: 1_000_000 });
  const mod = await host(t, link);
  const guest = net.connect(game, '127.0.0.1');
  guest.write(handshake(mod.first.address, 2));
  const { id } = await mod.next();
  const line = tls.connect({ port: link, host: '127.0.0.1', rejectUnauthorized: false });
  const big = randomBytes(2_500_000);
  const start = Date.now();
  line.write(`${JSON.stringify({ t: 'data', id })}\n`);
  line.end(big);
  line.resume();
  assert.ok((await collect(guest)).equals(big));
  assert.ok(Date.now() - start > 1000);
});

test('IP zählen: IPv4 in IPv6 und ganze /64', () => {
  const of = (remoteAddress) => addressOf({ remoteAddress });
  assert.equal(of('::ffff:1.2.3.4'), '1.2.3.4');
  assert.equal(of('2001:db8:1:2:aaaa::1'), of('2001:db8:1:2:bbbb:1:2:3'));
  assert.notEqual(of('2001:db8:1:2::1'), of('2001:db8:1:3::1'));
  assert.equal(of('::1'), '0:0:0:0');
});

/** Der echte Tunnel der Mod gegen den echten Relay, dahinter eine Welt, die nur ein Echo ist. */
test('Java-Tunnel der Mod', { skip: !process.env.TUNNEL_CLASSPATH && 'TUNNEL_CLASSPATH fehlt' }, async (t) => {
  const world = net.createServer((s) => { s.on('error', () => {}); s.pipe(s); });
  world.listen(0, '127.0.0.1');
  await once(world, 'listening');
  t.after(() => world.close());
  let ids = [];
  const first = await relay(t, { offline: false, login: async (name, id) => { ids.push(id); return 'a'.repeat(32); } });
  const java = spawn('java', ['-cp', process.env.TUNNEL_CLASSPATH, 'eu.codeflash.naviramenus.TunnelProbe', `localhost:${first.link}#${pin}`, 'Synx', String(world.address().port)], { stdio: ['pipe', 'pipe', 'inherit'] });
  t.after(() => java.kill());
  const lines = [];
  java.stdout.on('data', (d) => lines.push(...String(d).trim().split(/\r?\n/)));
  const until = async (find) => { for (let i = 0; i < 1000; i++) { const line = lines.find(find); if (line) return line; await new Promise((r) => setTimeout(r, 20)); } throw new Error(`nicht gesehen: ${lines}`); };
  const address = (await until((l) => l.startsWith('online'))).split(' ')[1];
  assert.equal(await until((l) => l.startsWith('join')), `join ${ids[0]}`);

  const play = async (size) => {
    const guest = net.connect(first.game, '127.0.0.1');
    const data = Buffer.concat([handshake(address, 2), randomBytes(size)]);
    guest.write(data);
    const parts = [];
    let got = 0;
    for await (const chunk of guest) { parts.push(chunk); got += chunk.length; if (got === data.length) break; }
    assert.ok(Buffer.concat(parts).equals(data));
  };
  await Promise.all([play(10), play(2_000_000), play(500_000)]);

  const open = net.connect(first.game, '127.0.0.1');
  open.on('error', () => {});
  open.write(handshake(address, 2));
  await once(open, 'data');
  // Leitung bricht ab: Die Mod kommt von selbst zurück, mit derselben Adresse.
  lines.length = 0;
  for (const h of first.app.worlds.values()) h.socket.destroy();
  await until((l) => l === 'waiting');
  assert.equal(await until((l) => l.startsWith('online')), `online ${address}`);
  await play(1000);
  java.stdin.end();
  await once(open, 'close');
  await once(java, 'exit');
  assert.equal(first.app.worlds.size, 0);

  // Falscher Fingerabdruck: keine Anmeldung.
  const before = ids.length;
  const wrong = spawn('java', ['-cp', process.env.TUNNEL_CLASSPATH, 'eu.codeflash.naviramenus.TunnelProbe', `localhost:${first.link}#${'A'.repeat(43)}`, 'Synx', '1'], { stdio: ['pipe', 'pipe', 'ignore'] });
  assert.match(String((await once(wrong.stdout, 'data'))[0]), /waiting/);
  wrong.kill();
  assert.equal(ids.length, before);
});

test('loginHash passt zur Mod', () => assert.equal(loginHash('a', 'b'), execFileSync('sh', ['-c', 'printf "worldlink|a|b" | sha1sum']).toString().slice(0, 40)));
