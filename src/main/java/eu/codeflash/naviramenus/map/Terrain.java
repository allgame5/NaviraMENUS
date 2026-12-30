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
	final List<Block> palette = new ArrayList<>();
	private final Map<Block, Short> numbers = new HashMap<>();
	String biome = "plains";

	Terrain(int size, int height) {
		this.size = size;
		this.height = height;
		this.blocks = new short[size * size * height];
		number(AIR);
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

	/** Schneidet einen Bereich in der Höhe aus. */
	Terrain slice(int from, int to) {
		Terrain part = new Terrain(this.size, to - from);
		part.biome = this.biome;

		for (int y = from; y < to; y++) {
			for (int z = 0; z < this.size; z++) {
				for (int x = 0; x < this.size; x++) {
					part.set(x, y - from, z, part.number(this.palette.get(get(x, y, z))));
				}
			}
		}

		return part;
	}
}
