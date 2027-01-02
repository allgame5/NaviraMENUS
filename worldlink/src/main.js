import { randomBytes } from 'node:crypto';
import { existsSync, mkdirSync, readFileSync, writeFileSync } from 'node:fs';
import { join } from 'node:path';
import { createRelay } from './relay.js';
import { loadTls } from './tls.js';

const env = process.env;
const dataDir = env.DATA_DIR || './data';
const offline = env.ALLOW_OFFLINE === '1';
const domain = (env.DOMAIN || 'worldlink.navira.codeflash.eu').toLowerCase();
const gamePort = Number(env.GAME_PORT || 25565);
const linkPort = Number(env.LINK_PORT || 6468);

/** Daraus entstehen die Adressen der Welten. Geht das Geheimnis verloren, bekommt jeder eine neue. */
function loadSecret() {
  const file = join(dataDir, 'secret');
  mkdirSync(dataDir, { recursive: true });
  if (!existsSync(file)) writeFileSync(file, randomBytes(32), { mode: 0o600 });
  return readFileSync(file);
}

process.umask(0o077);
const { tls, pin } = loadTls(dataDir);
const relay = createRelay({
  domain, tls, pin, offline, secret: loadSecret(),
  publicPort: Number(env.PUBLIC_GAME_PORT || gamePort), maxWorlds: Number(env.MAX_WORLDS || 200),
  bytesPerSecond: Number(env.MBIT_PER_WORLD || 48) * 125_000, blocked: (env.BLOCKED || '').split(/[\s,]+/).filter(Boolean),
});
await relay.listen(gamePort, linkPort);
console.log(`Navira WorldLink läuft: Spieler auf Port ${gamePort}, Mod auf Port ${linkPort}`);
console.log(`Adresse für die Mod: ${domain}:${env.PUBLIC_LINK_PORT || linkPort}#${pin}`);
if (offline) console.warn('ACHTUNG: ALLOW_OFFLINE=1 – jeder kann sich als jeder ausgeben. Nur zum lokalen Testen!');
for (const s of ['SIGINT', 'SIGTERM']) process.on(s, () => relay.close().then(() => process.exit(0)));
