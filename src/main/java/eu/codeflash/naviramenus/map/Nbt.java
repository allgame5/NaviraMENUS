package eu.codeflash.naviramenus.map;

import java.io.DataInput;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Liest das Speicherformat von Minecraft in einfache Java-Objekte: Map, List, Zahl, String und Felder.
 * Eigener Leser, weil sich der von Minecraft zwischen den Versionen ändert.
 */
final class Nbt {
	private static final int MAX_DEPTH = 512;

	private Nbt() {
	}

	static Map<String, Object> read(DataInput in) throws IOException {
		if (in.readByte() != 10) {
			throw new IOException("Kein NBT");
		}

		in.readUTF();
		return compound(in, 0);
	}

	private static Map<String, Object> compound(DataInput in, int depth) throws IOException {
		Map<String, Object> map = new HashMap<>();

		for (int type = in.readByte(); type != 0; type = in.readByte()) {
			String name = in.readUTF();
			map.put(name, value(in, type, depth + 1));
		}

		return map;
	}

	private static Object value(DataInput in, int type, int depth) throws IOException {
		if (depth > MAX_DEPTH) {
			throw new IOException("Zu tief verschachtelt");
		}

		switch (type) {
			case 1:
				return in.readByte();
			case 2:
				return in.readShort();
			case 3:
				return in.readInt();
			case 4:
				return in.readLong();
			case 5:
				return in.readFloat();
			case 6:
				return in.readDouble();
			case 7:
				byte[] bytes = new byte[in.readInt()];
				in.readFully(bytes);
				return bytes;
			case 8:
				return in.readUTF();
			case 9:
				int content = in.readByte();
				int size = in.readInt();
				List<Object> list = new ArrayList<>();

				for (int i = 0; i < size; i++) {
					list.add(value(in, content, depth + 1));
				}

				return list;
			case 10:
				return compound(in, depth);
			case 11:
				int[] ints = new int[in.readInt()];

				for (int i = 0; i < ints.length; i++) {
					ints[i] = in.readInt();
				}

				return ints;
			case 12:
				long[] longs = new long[in.readInt()];

				for (int i = 0; i < longs.length; i++) {
					longs[i] = in.readLong();
				}

				return longs;
			default:
				throw new IOException("Unbekannter Typ " + type);
		}
	}

	@SuppressWarnings("unchecked")
	static Map<String, Object> map(Object value) {
		return value instanceof Map ? (Map<String, Object>) value : Map.of();
	}

	static List<?> list(Object value) {
		return value instanceof List<?> list ? list : List.of();
	}

	static int integer(Object value, int fallback) {
		return value instanceof Number number ? number.intValue() : fallback;
	}

	static String string(Object value) {
		return value instanceof String string ? string : "";
	}
}
