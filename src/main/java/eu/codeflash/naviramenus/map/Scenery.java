package eu.codeflash.naviramenus.map;

import java.util.Map;
import java.util.Random;

/** Ein kleines Lager in den Bergen, solange es keine eigene Welt zu zeigen gibt, etwa bei Servern. */
final class Scenery {
	private static final int BASE = 4;

	private Scenery() {
	}

	static Terrain create(int size, long seed) {
		Random random = new Random(seed);
		Terrain terrain = new Terrain(size, BASE + 16);
		terrain.biome = "taiga";
		double phase = random.nextDouble() * 6D;
		int[][] ground = new int[size][size];

		for (int z = 0; z < size; z++) {
			for (int x = 0; x < size; x++) {
				double back = 2D - (x + z) / (double) size * 1.25D;
				double hill = back * 2.2D + Math.sin(x * 0.42D + phase) * 0.7D + Math.cos(z * 0.38D + phase * 2D) * 0.7D;
				double camp = Math.min(1D, Math.hypot(x - size * 0.56D, z - size * 0.56D) / 7D);
				int top = BASE + (int) Math.round(1D + (hill - 1D) * camp);
				ground[x][z] = top;

				for (int y = 0; y < top; y++) {
					terrain.set(x, y, z, y < top - 3 ? "stone" : "dirt");
				}

				if (top > BASE + 3) {
					terrain.set(x, top, z, "snow_block");
				} else {
					terrain.set(x, top, z, terrain.number(new Terrain.Block("grass_block", Map.of("snowy", "false"))));
				}

				if (top <= BASE + 3 && camp > 0.8D) {
					String plant = random.nextInt(4) == 0 ? "short_grass" : random.nextInt(9) == 0 ? "fern" : random.nextInt(30) == 0 ? "dandelion" : null;

					if (plant != null) {
						terrain.set(x, top + 1, z, plant);
					}
				}
			}
		}

		tree(terrain, ground, 3, size / 2, 7);
		tree(terrain, ground, size / 2 - 1, 3, 8);
		tree(terrain, ground, 4, 4, 9);
		tree(terrain, ground, size - 4, 4, 6);
		pond(terrain, 4, size - 5);
		camp(terrain, ground, (int) (size * 0.56D));
		return terrain;
	}

	private static void tree(Terrain terrain, int[][] ground, int x, int z, int height) {
		int bottom = ground[x][z] + 1;

		for (int y = 0; y < height; y++) {
			terrain.set(x, bottom + y, z, terrain.number(new Terrain.Block("spruce_log", Map.of("axis", "y"))));
		}

		for (int y = 2; y <= height; y++) {
			int radius = y == height ? 0 : y >= height - 1 ? 1 : (height - y) % 2 == 0 ? 1 : 2;

			for (int dz = -radius; dz <= radius; dz++) {
				for (int dx = -radius; dx <= radius; dx++) {
					if (Math.abs(dx) + Math.abs(dz) <= radius + (radius > 1 ? 1 : 0) && terrain.get(x + dx, bottom + y, z + dz) == 0) {
						terrain.set(x + dx, bottom + y, z + dz, "spruce_leaves");
					}
				}
			}
		}
	}

	private static void pond(Terrain terrain, int x, int z) {
		for (int dz = -2; dz <= 2; dz++) {
			for (int dx = -2; dx <= 2; dx++) {
				if (dx * dx + dz * dz <= 5) {
					for (int y = BASE + 1; y < BASE + 8; y++) {
						terrain.set(x + dx, y, z + dz, (short) 0);
					}

					terrain.set(x + dx, BASE, z + dz, "sand");
					terrain.set(x + dx, BASE + 1, z + dz, "water");
				}
			}
		}
	}

	private static void camp(Terrain terrain, int[][] ground, int middle) {
		int y = ground[middle][middle] + 1;
		terrain.set(middle, y, middle, terrain.number(new Terrain.Block("campfire", Map.of("lit", "true", "facing", "north"))));
		log(terrain, middle + 2, y, middle, "z");
		log(terrain, middle + 2, y, middle + 1, "z");
		log(terrain, middle, y, middle + 2, "x");
		log(terrain, middle - 1, y, middle + 2, "x");
		terrain.set(middle + 3, y, middle - 2, "crafting_table");
		terrain.set(middle + 4, y, middle - 2, "lantern");

		// Zelt aus Wolle, offen zur Kamera.
		for (int depth = 0; depth < 4; depth++) {
			for (int side = 0; side < 3; side++) {
				terrain.set(middle - 5 + side, y + side, middle - 5 + depth, side == 2 ? "white_wool" : "red_wool");
				terrain.set(middle - 1 - side, y + side, middle - 5 + depth, side == 2 ? "white_wool" : "red_wool");
			}
		}
	}

	private static void log(Terrain terrain, int x, int y, int z, String axis) {
		terrain.set(x, y, z, terrain.number(new Terrain.Block("spruce_log", Map.of("axis", axis))));
	}
}
