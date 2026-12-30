package eu.codeflash.naviramenus.map;

/** Farben für Gras, Laub und Wasser, je nach Biom. */
record Colors(int grass, int leaves, int water) {
	private static final Object[][] BIOMES = {
			{ "badlands", 0x90814D, 0x9E814D }, { "savanna", 0xBFB755, 0xAEA42A }, { "desert", 0xBFB755, 0xAEA42A }, { "dark_forest", 0x507A32, 0x59AE30 },
			{ "birch", 0x88BB67, 0x6BA941 }, { "cherry", 0xB6DB61, 0xB6DB61 }, { "forest", 0x79C05A, 0x59AE30 }, { "jungle", 0x59C93C, 0x30BB0B },
			{ "mangrove", 0x4C763C, 0x8DB127 }, { "swamp", 0x6A7039, 0x6A7039 }, { "snowy", 0x80B497, 0x60A17B }, { "frozen", 0x80B497, 0x60A17B },
			{ "taiga", 0x86B783, 0x68A464 }, { "mushroom", 0x55C93F, 0x2BBB0F }, { "meadow", 0x83BB6D, 0x63A948 }, { "windswept", 0x8AB689, 0x6DA36B },
			{ "ocean", 0x8EB971, 0x71A74D }, { "river", 0x8EB971, 0x71A74D }, { "beach", 0x91BD59, 0x77AB2F }
	};

	static Colors of(String biome) {
		for (Object[] entry : BIOMES) {
			if (biome.contains((String) entry[0])) {
				return new Colors((int) entry[1], (int) entry[2], biome.contains("swamp") ? 0x617B64 : 0x3F76E4);
			}
		}

		return new Colors(0x91BD59, 0x77AB2F, 0x3F76E4);
	}

	/** Statt einer Farbe: Sie hängt vom Biom ab. */
	static final int GRASS = -1;
	static final int LEAVES = -2;
	static final int WATER = -3;

	int resolve(int tint) {
		return switch (tint) {
			case GRASS -> this.grass;
			case LEAVES -> this.leaves;
			case WATER -> this.water;
			default -> tint;
		};
	}

	static int tint(Terrain.Block block) {
		String name = block.name();

		if (name.equals("spruce_leaves")) {
			return 0x619961;
		}

		if (name.equals("birch_leaves")) {
			return 0x80A755;
		}

		if (name.contains("leaves") || name.equals("vine")) {
			return LEAVES;
		}

		if (name.contains("water")) {
			return WATER;
		}

		return switch (name) {
			case "lily_pad" -> 0x208030;
			case "redstone_wire" -> 0xC01808;
			case "melon_stem", "pumpkin_stem", "attached_melon_stem", "attached_pumpkin_stem" -> 0xC0A030;
			default -> GRASS;
		};
	}
}
