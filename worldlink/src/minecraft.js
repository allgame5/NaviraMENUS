/** Das Wenige aus dem Minecraft-Protokoll, das der Relay versteht: der erste Gruß mit der Adresse und Antworten für Welten, die nicht online sind. */

const MAX_PACKET = 1024;

/** [Wert, nächste Stelle], null: es fehlen noch Bytes. */
export function readVarInt(buffer, at) {
  let value = 0;
  for (let i = 0; i < 5; i++) {
    if (at + i >= buffer.length) return null;
    const byte = buffer[at + i];
    value |= (byte & 127) << (7 * i);
    if (!(byte & 128)) return [value, at + i + 1];
  }
  throw new Error('varint');
}

export function varInt(value) {
  const out = [];
  let rest = value >>> 0;
  do {
    out.push((rest & 127) | (rest > 127 ? 128 : 0));
    rest >>>= 7;
  } while (rest);
  return Buffer.from(out);
}

export function packet(id, ...parts) {
  const body = Buffer.concat([varInt(id), ...parts]);
  return Buffer.concat([varInt(body.length), body]);
}

const text = (value) => {
  const bytes = Buffer.from(value, 'utf8');
  return Buffer.concat([varInt(bytes.length), bytes]);
};

/** Ein Paket ab at: { id, body, end }, null: noch nicht vollständig. */
export function readPacket(buffer, at = 0) {
  const length = readVarInt(buffer, at);
  if (!length) return null;
  if (length[0] < 1 || length[0] > MAX_PACKET) throw new Error('length');
  const end = length[1] + length[0];
  if (buffer.length < end) return null;
  const id = readVarInt(buffer.subarray(0, end), length[1]);
  if (!id) throw new Error('id');
  return { id: id[0], body: buffer.subarray(id[1], end), end };
}

/** Der erste Gruß jedes Clients: { protocol, host, next, end }. next: 1 Abfrage, 2 Beitritt, 3 Weiterleitung. */
export function readHandshake(buffer) {
  const size = readVarInt(buffer, 0);
  // Anderes als Minecraft, etwa Browser und Scanner, gleich am zweiten Feld erkennen.
  if (size && buffer.length > size[1] && buffer[size[1]] !== 0) throw new Error('handshake');
  const first = readPacket(buffer);
  if (!first) return null;
  if (first.id !== 0) throw new Error('handshake');
  const protocol = readVarInt(first.body, 0);
  const length = protocol && readVarInt(first.body, protocol[1]);
  if (!length || length[0] < 0 || length[1] + length[0] + 3 > first.body.length) throw new Error('handshake');
  const host = first.body.toString('utf8', length[1], length[1] + length[0]);
  const next = readVarInt(first.body, length[1] + length[0] + 2);
  if (!next || next[0] < 1 || next[0] > 3) throw new Error('next');
  // Mod-Lader hängen mit \0 eigene Angaben an, manche Clients einen Punkt.
  return { protocol: protocol[0], host: host.split('\0')[0].replace(/\.$/, '').toLowerCase(), next: next[0], end: first.end };
}

export const statusPacket = (protocol, message) => packet(0, text(JSON.stringify({
  version: { name: 'Navira WorldLink', protocol }, players: { max: 0, online: 0 }, description: { text: message },
})));
export const kickPacket = (message) => packet(0, text(JSON.stringify({ text: message })));
