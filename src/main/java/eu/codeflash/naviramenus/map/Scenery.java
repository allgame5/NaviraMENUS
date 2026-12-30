package eu.codeflash.naviramenus.map;

import java.util.Map;
import java.util.Random;

/** Ein Lager zwischen verschneiten Bergen, solange es keine eigene Welt zu zeigen gibt, etwa bei Servern. */
final class Scenery {
	private static final int BASE = 14;
	private static final int SNOW = BASE + 17;

	private Scenery() {
	}

	static Terrain create(int size, long seed) {
		Random random = new Random(seed);
		Terrain terrain = new Terrain(size, BASE + 64);
		terrain.biome("taiga", 0, 0, size, size);
		double shift = random.nextInt(1000);
		int middle = size / 2;
		int[] ground = new int[size * size];

		for (int z = 0; z < size; z++) {
			for (int x = 0; x < size; x++) {
				double away = Math.hypot(x - middle, z - middle);
				double rise = Math.max(0D, Math.min(1D, (away - 13D) / 55D));
				double hills = Scene.noise(x / 9D + shift, z / 9D) * 3D + Scene.noise(x / 27D + shift, z / 27D + 7D) * 10D - 6.5D;
				double peaks = Math.pow(Scene.noise(x / 34D + shift, z / 34D + 90D), 1.6D) * 62D + Scene.noise(x / 6D, z / 6D + shift) * 5D;
				double calm = Math.min(1D, away / 16D);
				int top = (int) Math.max(4D, Math.min(BASE + 48D, BASE + 1D + hills * (0.12D + 0.88D * calm) * (away < 9D ? 0.35D : 1D) + peaks * rise * rise * 1.1D));
				ground[z * size + x] = top;
				boolean steep = top > BASE + 9 && Scene.noise(x / 4D, z / 4D + shift) > 0.55D;

				for (int y = 0; y < top; y++) {
					terrain.set(x, y, z, y < top - 3 || steep ? "stone" : "dirt");
				}

				if (top >= SNOW + (int) (Scene.noise(x / 5D, z / 5D) * 5D)) {
					terrain.set(x, top, z, "snow_block");
				} else if (steep) {
					terrain.set(x, top, z, "stone");
				} else if (top < BASE - 2) {
					terrain.set(x, top, z, "sand");
				} else {
					terrain.set(x, top, z, terrain.number(new Terrain.Block("grass_block", Map.of("snowy", "false"))));
				}

				for (int y = top + 1; y <= BASE - 3; y++) {
					terrain.set(x, y, z, "water");
				}

				if (terrain.palette.get(terrain.get(x, top, z)).name().equals("grass_block")) {
					String plant = random.nextInt(5) == 0 ? "short_grass" : random.nextInt(10) == 0 ? "fern" : random.nextInt(45) == 0 ? "dandelion" : random.nextInt(60) == 0 ? "cornflower" : null;

					if (plant != null) {
						terrain.set(x, top + 1, z, plant);
					}
				}
			}
		}

		for (int i = 0; i < size * size / 55; i++) {
			int x = 3 + random.nextInt(size - 6);
			int z = 3 + random.nextInt(size - 6);
			int top = ground[z * size + x];

			if (Math.hypot(x - middle, z - middle) > 11D && top >= BASE - 2 && top < SNOW + 3 && Scene.noise(x / 14D, z / 14D + shift) > 0.42D) {
				tree(terrain, x, top + 1, z, 6 + random.nextInt(5));
			}
		}

		camp(terrain, ground, middle, middle);
		return terrain;
	}

	private static void tree(Terrain terrain, int x, int bottom, int z, int height) {
		for (int y = 0; y < height; y++) {
			terrain.set(x, bottom + y, z, log(terrain, "y"));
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

	private static void camp(Terrain terrain, int[] ground, int x, int z) {
		put(terrain, ground, x + 1, z, terrain.number(new Terrain.Block("campfire", Map.of("lit", "true", "facing", "north"))));
		put(terrain, ground, x + 3, z, log(terrain, "z"));
		put(terrain, ground, x + 3, z + 1, log(terrain, "z"));
		put(terrain, ground, x, z + 2, log(terrain, "x"));
		put(terrain, ground, x + 1, z + 2, log(terrain, "x"));
		put(terrain, ground, x - 3, z - 3, terrain.number(new Terrain.Block("crafting_table", Map.of())));
		put(terrain, ground, x - 4, z - 3, terrain.number(new Terrain.Block("lantern", Map.of("hanging", "false"))));
	}

	private static short log(Terrain terrain, String axis) {
		return terrain.number(new Terrain.Block("spruce_log", Map.of("axis", axis)));
	}

	private static void put(Terrain terrain, int[] ground, int x, int z, short block) {
		terrain.set(x, ground[z * terrain.size + x] + 1, z, block);
	}
}
