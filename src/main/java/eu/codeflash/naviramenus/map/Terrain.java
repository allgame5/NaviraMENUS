package eu.codeflash.naviramenus.map;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Ein quadratischer Ausschnitt einer Welt. Jeder Block ist eine Nummer in {@link #palette}, 0 ist Luft. */
final class Terrain {
	/** Name und Eigenschaften eines Blocks, etwa „oak_stairs“ mit facing=north. */
	record Block(String name, Map<String, String> properties) {
		String property(String key) {
			return this.properties.getOrDefault(key, "");
		}
	}

	static final Block AIR = new Block("air", Map.of());

	final int size;
	final int height;
	final short[] blocks;
	final List<Block> palette;
	private final Map<Block, Short> numbers;
	/** Farben je Säule, als Nummer in {@link #biomes}. */
	final byte[] tints;
	final List<Colors> biomes = new ArrayList<>(List.of(Colors.of("plains")));

	Terrain(int size, int height) {
		this.size = size;
		this.height = height;
		this.blocks = new short[size * size * height];
		this.palette = new ArrayList<>();
		this.numbers = new HashMap<>();
		this.tints = new byte[size * size];
		number(AIR);
	}

	/** Teilstück, das sich alles außer der Höhe mit dem Ganzen teilt. */
	private Terrain(Terrain all, int from, int to) {
		this.size = all.size;
		this.height = to - from;
		this.blocks = java.util.Arrays.copyOfRange(all.blocks, from * all.size * all.size, to * all.size * all.size);
		this.palette = all.palette;
		this.numbers = all.numbers;
		this.tints = all.tints;
		this.biomes.clear();
		this.biomes.addAll(all.biomes);
	}

	/** Biom für einen Bereich festlegen. */
	void biome(String name, int fromX, int fromZ, int toX, int toZ) {
		Colors colors = Colors.of(name);
		int number = this.biomes.indexOf(colors);

		if (number < 0) {
			number = this.biomes.size();
			this.biomes.add(colors);
		}

		for (int z = Math.max(0, fromZ); z < Math.min(this.size, toZ); z++) {
			for (int x = Math.max(0, fromX); x < Math.min(this.size, toX); x++) {
				this.tints[z * this.size + x] = (byte) number;
			}
		}
	}

	Colors colors(int x, int z) {
		return this.biomes.get(this.tints[z * this.size + x]);
	}

	short number(Block block) {
		return this.numbers.computeIfAbsent(block, added -> {
			this.palette.add(added);
			return (short) (this.palette.size() - 1);
		});
	}

	boolean inside(int x, int y, int z) {
		return x >= 0 && z >= 0 && y >= 0 && x < this.size && z < this.size && y < this.height;
	}

	int get(int x, int y, int z) {
		return inside(x, y, z) ? this.blocks[(y * this.size + z) * this.size + x] : 0;
	}

	void set(int x, int y, int z, short block) {
		if (inside(x, y, z)) {
			this.blocks[(y * this.size + z) * this.size + x] = block;
		}
	}

	void set(int x, int y, int z, String name) {
		set(x, y, z, number(new Block(name, Map.of())));
	}

	Terrain slice(int from, int to) {
		return new Terrain(this, from, to);
	}
}
