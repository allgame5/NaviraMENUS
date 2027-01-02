/**
 * Ein Gast für den Starttest, ohne Minecraft: node gast.js <Port> <Adresse> <Name> [bleiben]
 * Fragt erst die Serverliste ab und tritt dann bei. Gibt aus, wie weit er kam:
 *   status {…}  kick {…}  drin  raus
 * Geht nur bei einer Welt ohne Mojang-Prüfung (NAVIRA_WORLDLINK_TEST=1 und Relay auf localhost).
 */
import { createHash } from 'node:crypto';
import net from 'node:net';
import { deflateSync, inflateSync } from 'node:zlib';
import { packet, readVarInt, varInt } from '../src/minecraft.js';

const [port, address, name, stay] = process.argv.slice(2);
const host = address.split(':')[0];
const text = (s) => Buffer.concat([varInt(Buffer.byteLength(s)), Buffer.from(s)]);
const handshake = (protocol, next) => packet(0, varInt(protocol), text(host), Buffer.from([0x63, 0xdd]), varInt(next));
const log = (...parts) => console.log(...parts);

function connect(onPacket) {
  const socket = net.connect(Number(port), '127.0.0.1');
  const state = { threshold: -1 };
  let buffer = Buffer.alloc(0);
  socket.on('error', () => {});
  socket.on('data', (chunk) => {
    buffer = Buffer.concat([buffer, chunk]);
    for (;;) {
      const length = readVarInt(buffer, 0);
      if (!length || buffer.length < length[0] + length[1]) return;
      let body = buffer.subarray(length[1], length[0] + length[1]);
      buffer = buffer.subarray(length[0] + length[1]);
      if (state.threshold >= 0) {
        const size = readVarInt(body, 0);
        body = size[0] ? inflateSync(body.subarray(size[1])) : body.subarray(size[1]);
      }
      const id = readVarInt(body, 0);
      onPacket(id[0], body.subarray(id[1]));
    }
  });
  state.send = (id, ...parts) => {
    if (state.threshold < 0) return socket.write(packet(id, ...parts));
    const body = Buffer.concat([varInt(id), ...parts]);
    const packed = body.length >= state.threshold ? Buffer.concat([varInt(body.length), deflateSync(body)]) : Buffer.concat([varInt(0), body]);
    socket.write(Buffer.concat([varInt(packed.length), packed]));
  };
  return Object.assign(state, { socket });
}

const protocol = await new Promise((resolve) => {
  const list = connect((id, body) => {
    const json = body.subarray(readVarInt(body, 0)[1]).toString();
    log('status', json);
    resolve(JSON.parse(json).version.protocol);
    list.socket.destroy();
  });
  list.socket.write(Buffer.concat([handshake(0, 1), packet(0)]));
  list.socket.on('close', () => resolve(0));
});
if (!name) process.exit(0);

let phase = 'login';
const game = connect((id, body) => {
  if (phase === 'login') log('paket', id, body.subarray(0, 60).toString('hex'));
  if (phase === 'login') {
    if (id === 0) log('kick', body.subarray(readVarInt(body, 0)[1]).toString());
    else if (id === 1) log('verschlüsselt');
    else if (id === 3) game.threshold = readVarInt(body, 0)[0];
    else if (id === 6) game.send(5); // ab 26.4: Der Server handelt vor dem Abschluss noch Optionen aus.
    else if (id === 2) { game.send(3); phase = 'config'; }
  } else if (phase === 'config') {
    if (id === 2) log('kick', body.toString());
    else if (id === 3) {
      game.send(3);
      phase = 'play';
      log('drin');
      if (!stay) setTimeout(() => game.socket.destroy(), 500);
    } else if (id === 4) game.send(4, body);
    else if (id === 5) game.send(5, body); // Die Fabric API fragt so nach, ob der Client fertig ist.
    else if (id === (protocol >= 777 ? 15 : 14)) game.send(7, varInt(0)); // ab 26.3 ein Paket weiter hinten
  }
});
game.socket.on('close', () => { log('raus'); process.exit(0); });
const uuid = createHash('md5').update(`OfflinePlayer:${name}`).digest();
uuid[6] = (uuid[6] & 15) | 48;
uuid[8] = (uuid[8] & 63) | 128;
game.socket.write(Buffer.concat([handshake(protocol, 2), packet(0, text(name), uuid)]));
setTimeout(() => process.exit(0), 60_000);
