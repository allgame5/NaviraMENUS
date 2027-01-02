/** Prüft den echten Relay von außen: node server.js <host:port#fingerabdruck> [Spielerport]. Braucht kein Konto. */
import { createHash } from 'node:crypto';
import { lookup } from 'node:dns/promises';
import net from 'node:net';
import tls from 'node:tls';
import { packet, readPacket, varInt } from '../src/minecraft.js';

const [, host, port, pin] = /^(.+):(\d+)#(.+)$/.exec(process.argv[2]);
const gamePort = Number(process.argv[3] || 6469);
let bad = false;
async function check(name, work) {
  try { console.log('OK    ', name, '-', await work()); } catch (e) { bad = true; console.log('FEHLER', name, '-', e.code ?? '', e.message); }
}
const first = (socket) => new Promise((resolve, reject) => {
  socket.setTimeout(10_000, () => reject(new Error('keine Antwort')));
  socket.once('data', resolve).once('error', reject).once('close', () => reject(new Error('aufgelegt')));
});
const world = `aaaaaaaa.${host}`;
await check('DNS', async () => (await lookup(host, { family: 4 })).address);
await check('DNS der Welten (*)', async () => (await lookup(world, { family: 4 })).address);
await check(`Mod, Port ${port}`, async () => {
  const socket = tls.connect({ host, port: Number(port), servername: host, rejectUnauthorized: false });
  socket.once('secureConnect', () => socket.write(`${JSON.stringify({ t: 'host', v: 1, name: 'Probe', generation: 0 })}\n`));
  const answer = JSON.parse(await first(socket));
  const key = createHash('sha256').update(socket.getPeerX509Certificate().publicKey.export({ type: 'spki', format: 'der' })).digest('base64url');
  socket.destroy();
  if (key !== pin) throw new Error(`falscher Fingerabdruck ${key}`);
  if (answer.t !== 'nonce') throw new Error(JSON.stringify(answer));
  return 'richtiger Server, fragt nach der Anmeldung';
});
await check(`Freunde, Port ${gamePort}`, async () => {
  const socket = net.connect(gamePort, host);
  const name = Buffer.from(world);
  socket.write(Buffer.concat([packet(0, varInt(776), varInt(name.length), name, Buffer.from([0x19, 0x45]), varInt(1)), packet(0)]));
  const { body } = readPacket(await first(socket));
  socket.destroy();
  return JSON.parse(body.subarray(2).toString()).description.text.split('\n')[0];
});
process.exit(bad ? 1 : 0);
