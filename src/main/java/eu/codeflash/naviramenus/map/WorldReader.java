package eu.codeflash.naviramenus.map;

import java.io.BufferedInputStream;
import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

/** Liest aus einem Speicherstand die Gegend, in der der Spieler zuletzt war. Es wird nur gelesen, nie geschrieben. */
final class WorldReader {
	private static final int LOWEST = -64;
	private static final int HEIGHT = 384;
	/** So weit reicht der Ausschnitt unter die übliche Oberfläche und darüber. */
	private static final int BELOW = 13;
	private static final int ABOVE = 18;
	private static final int ROOTS = 2;

	private WorldReader() {
	}

	/** {@code null}, wenn es dort noch keine Landschaft gibt. */
	static Terrain read(Path world, int size) throws IOException {
		Path region = Stream.of(world.resolve("region"), world.resolve("dimensions/minecraft/overworld/region"))
				.filter(Files::isDirectory).findFirst().orElse(null);

		if (region == null) {
			return null;
		}

		for (int[] place : places(world)) {
			Terrain terrain = read(region, place[0] - size / 2, place[1] - size / 2, size);

			if (terrain != null) {
				return terrain;
			}
		}

		return null;
	}

	/** Orte, die infrage kommen: zuerst der Spieler, dann der Startpunkt der Welt. */
	private static List<int[]> places(Path world) throws IOException {
		java.util.ArrayList<int[]> places = new java.util.ArrayList<>();
		Map<String, Object> data = Nbt.map(gzip(world.resolve("level.dat")).get("Data"));
		player(Nbt.map(data.get("Player"))).ifPresent(places::add);

		if (places.isEmpty()) {
			for (String folder : List.of("players/data", "playerdata")) {
				if (!Files.isDirectory(world.resolve(folder))) {
					continue;
				}

				try (Stream<Path> files = Files.list(world.resolve(folder))) {
					Optional<Path> newest = files.filter(file -> file.toString().endsWith(".dat")).max(Comparator.comparingLong(file -> file.toFile().lastModified()));

					if (newest.isPresent()) {
						player(gzip(newest.get())).ifPresent(places::add);
					}
				}
			}
		}

		if (Nbt.map(data.get("spawn")).get("pos") instanceof int[] spawn && spawn.length == 3) {
			places.add(new int[] { spawn[0], spawn[2] });
		}

		places.add(new int[] { Nbt.integer(data.get("SpawnX"), 0), Nbt.integer(data.get("SpawnZ"), 0) });
		return places;
	}

	private static Optional<int[]> player(Map<String, Object> player) {
		List<?> position = Nbt.list(player.get("Pos"));
		boolean overworld = !(player.get("Dimension") instanceof String dimension) || dimension.equals("minecraft:overworld");
		return overworld && position.size() == 3 && position.get(0) instanceof Number x && position.get(2) instanceof Number z
				? Optional.of(new int[] { (int) Math.floor(x.doubleValue()), (int) Math.floor(z.doubleValue()) }) : Optional.empty();
	}

	private static Map<String, Object> gzip(Path file) throws IOException {
		try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file))))) {
			return Nbt.read(in);
		}
	}

	private static Terrain read(Path region, int left, int back, int size) throws IOException {
		Terrain all = new Terrain(size, HEIGHT);

		for (int chunkZ = back >> 4; chunkZ <= back + size - 1 >> 4; chunkZ++) {
			for (int chunkX = left >> 4; chunkX <= left + size - 1 >> 4; chunkX++) {
				Map<String, Object> chunk = chunk(region.resolve("r." + (chunkX >> 5) + "." + (chunkZ >> 5) + ".mca"), chunkX & 31, chunkZ & 31);

				if (chunk == null || !Nbt.string(chunk.get("Status")).endsWith("full")) {
					return null;
				}

				for (Object section : Nbt.list(chunk.get("sections"))) {
					copy(Nbt.map(section), all, chunkX * 16 - left, chunkZ * 16 - back);
				}
			}
		}

		return crop(all);
	}

	private static Map<String, Object> chunk(Path file, int x, int z) throws IOException {
		if (!Files.isRegularFile(file)) {
			return null;
		}

		byte[] data;
		int compression;

		try (RandomAccessFile in = new RandomAccessFile(file.toFile(), "r")) {
			in.seek(4L * (x + z * 32));
			int sector = in.readInt() >>> 8;

			if (sector == 0) {
				return null;
			}

			in.seek(sector * 4096L);
			int length = in.readInt() - 1;
			compression = in.readByte();

			if (length <= 0 || length > in.length()) {
				return null;
			}

			data = new byte[length];
			in.readFully(data);
		}

		InputStream raw = new ByteArrayInputStream(data);
		InputStream plain = switch (compression) {
			case 1 -> new GZIPInputStream(raw);
			case 2 -> new InflaterInputStream(raw);
			case 3 -> raw;
			default -> throw new IOException("Kompression " + compression + " wird nicht unterstützt");
		};

		try (DataInputStream in = new DataInputStream(new BufferedInputStream(plain))) {
			return Nbt.read(in);
		}
	}

	private static void copy(Map<String, Object> section, Terrain target, int offsetX, int offsetZ) {
		Map<String, Object> states = Nbt.map(section.get("block_states"));
		List<?> palette = Nbt.list(states.get("palette"));
		int bottom = Nbt.integer(section.get("Y"), 0) * 16 - LOWEST;

		if (palette.isEmpty() || bottom < 0 || bottom >= HEIGHT) {
			return;
		}

		short[] numbers = new short[palette.size()];
		boolean empty = true;

		for (int i = 0; i < numbers.length; i++) {
			numbers[i] = target.number(block(Nbt.map(palette.get(i))));
			empty &= numbers[i] == 0;
		}

		if (empty) {
			return;
		}

		long[] data = states.get("data") instanceof long[] longs ? longs : null;
		int bits = Math.max(4, 32 - Integer.numberOfLeadingZeros(numbers.length - 1));
		int perLong = 64 / bits;
		long mask = (1L << bits) - 1;

		for (int i = 0; i < 4096; i++) {
			int number = data == null ? 0 : (int) (data[i / perLong] >>> i % perLong * bits & mask);

			if (number < numbers.length) {
				target.set(offsetX + (i & 15), bottom + (i >> 8), offsetZ + (i >> 4 & 15), numbers[number]);
			}
		}

		// Eine Farbe für den ganzen Ausschnitt genügt, deshalb zählt das Biom des obersten Abschnitts mit Boden.
		List<?> biomes = Nbt.list(Nbt.map(section.get("biomes")).get("palette"));

		if (!biomes.isEmpty()) {
			target.biome = plain(Nbt.string(biomes.get(0)));
		}
	}

	private static Terrain.Block block(Map<String, Object> entry) {
		String name = plain(Nbt.string(entry.get("Name")));

		if (name.isEmpty() || name.endsWith("air") && (name.equals("air") || name.equals("cave_air") || name.equals("void_air"))
				|| name.equals("light") || name.equals("barrier") || name.equals("structure_void")) {
			return Terrain.AIR;
		}

		Map<String, String> properties = new HashMap<>();
		Nbt.map(entry.get("Properties")).forEach((key, value) -> properties.put(key, String.valueOf(value)));
		return new Terrain.Block(name, properties);
	}

	private static String plain(String id) {
		return id.startsWith("minecraft:") ? id.substring(10) : id;
	}

	/** Behält nur die Schicht um die Oberfläche. Weit darüber Schwebendes und tiefe Höhlen fallen weg. */
	private static Terrain crop(Terrain all) {
		int size = all.size;
		int[] ground = new int[size * size];

		for (int i = 0; i < ground.length; i++) {
			int y = HEIGHT - 1;

			while (y > 0 && !solid(all.palette.get(all.get(i % size, y, i / size)).name())) {
				y--;
			}

			ground[i] = y;
		}

		int[] sorted = ground.clone();
		Arrays.sort(sorted);
		int middle = sorted[sorted.length / 2];

		if (middle <= 1) {
			return null;
		}

		int from = Math.max(0, Math.max(sorted[sorted.length / 50] - ROOTS, middle - BELOW));
		int to = middle + 1;

		for (int y = middle + 1; y < Math.min(HEIGHT, middle + ABOVE); y++) {
			for (int i = 0; i < ground.length; i++) {
				if (all.get(i % size, y, i / size) != 0) {
					to = y + 1;
					break;
				}
			}
		}

		return all.slice(from, to);
	}

	private static boolean solid(String name) {
		return !name.equals("air") && !name.contains("leaves") && !name.contains("log") && !name.contains("grass") || name.equals("grass_block");
	}
}
