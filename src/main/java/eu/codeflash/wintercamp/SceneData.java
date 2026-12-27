package eu.codeflash.wintercamp;

/** Positionen im Hintergrundbild, jeweils als Anteil von Breite bzw. Höhe (0 bis 1). */
final class SceneData {
	/** Standpunkt und Größe der Spielfigur. */
	static final float PLAYER_X = 0.7647F;
	static final float PLAYER_FEET_Y = 0.7222F;
	static final float PLAYER_HEIGHT = 0.3369F;

	/** Ausschnitt, den die acht Feuerbilder in fire.png (4 x 2) abdecken. */
	static final float FIRE_X = 0.343750F;
	static final float FIRE_Y = 0.370370F;
	static final float FIRE_WIDTH = 0.182292F;
	static final float FIRE_HEIGHT = 0.425926F;

	/** Mitte der Flammen, dort starten die Funken. */
	static final float FLAME_X = 0.4400F;
	static final float FLAME_Y = 0.6300F;

	/** Lichterkette: x, y, Farbe. */
	static final float[][] LIGHTS = {
			{ 0.8352F, 0.1040F, 0x59FF7E },
			{ 0.1199F, 0.2612F, 0x59FF7E },
			{ 0.3247F, 0.2488F, 0xFF533F },
			{ 0.6820F, 0.0101F, 0xFFC469 },
			{ 0.2432F, 0.0658F, 0xFFE9C0 },
			{ 0.8869F, 0.0030F, 0x59FF7E },
			{ 0.2685F, 0.3435F, 0x59FF7E },
			{ 0.6178F, 0.0640F, 0xFFC469 },
			{ 0.2199F, 0.1955F, 0xFFC469 },
			{ 0.3386F, 0.2869F, 0xFFC469 },
			{ 0.5245F, 0.1493F, 0xFF533F },
			{ 0.8514F, 0.1570F, 0xFF533F },
			{ 0.1817F, 0.3676F, 0x59FF7E },
			{ 0.7191F, 0.0372F, 0xFFC469 },
			{ 0.9609F, 0.1230F, 0x59FF7E },
			{ 0.9489F, 0.0223F, 0xFF533F },
			{ 0.0531F, 0.2269F, 0xFFE9C0 },
			{ 0.6571F, 0.1501F, 0xFFC469 },
			{ 0.4652F, 0.2635F, 0x8FB7FF },
			{ 0.1920F, 0.2262F, 0xFFE9C0 },
			{ 0.4929F, 0.2745F, 0xFFE9C0 },
			{ 0.1347F, 0.1871F, 0x59FF7E },
			{ 0.7833F, 0.0065F, 0xFFE9C0 },
			{ 0.3942F, 0.2803F, 0xFFC469 },
			{ 0.4308F, 0.3248F, 0xFFC469 },
			{ 0.1583F, 0.2595F, 0x59FF7E },
			{ 0.2742F, 0.0244F, 0x59FF7E },
			{ 0.3454F, 0.3548F, 0xFFE9C0 },
			{ 0.6294F, 0.0495F, 0x8FB7FF },
			{ 0.9355F, 0.0609F, 0xFFC469 },
			{ 0.2874F, 0.1992F, 0xFFE9C0 },
			{ 0.5835F, 0.1150F, 0xFFE9C0 },
			{ 0.2472F, 0.2720F, 0xFF533F },
			{ 0.2429F, 0.2461F, 0x59FF7E },
			{ 0.2622F, 0.1816F, 0xFFE9C0 },
			{ 0.7729F, 0.0905F, 0xFFC469 },
			{ 0.2921F, 0.2921F, 0xFFE9C0 },
			{ 0.1628F, 0.0903F, 0xFF533F },
			{ 0.0888F, 0.0655F, 0xFFE9C0 },
			{ 0.3707F, 0.3220F, 0xFF533F },
			{ 0.2205F, 0.2094F, 0x59FF7E },
			{ 0.3134F, 0.1251F, 0x59FF7E },
			{ 0.5180F, 0.3035F, 0xFF533F },
			{ 0.1875F, 0.1963F, 0xFF533F },
			{ 0.9055F, 0.1301F, 0x59FF7E },
			{ 0.4700F, 0.2921F, 0x59FF7E },
			{ 0.2110F, 0.3042F, 0x59FF7E },
			{ 0.4004F, 0.1538F, 0xFFE9C0 },
			{ 0.3025F, 0.0687F, 0xFF533F },
			{ 0.5298F, 0.0108F, 0x59FF7E },
			{ 0.3195F, 0.1626F, 0xFFE9C0 },
			{ 0.4546F, 0.1660F, 0x8FB7FF },
			{ 0.1556F, 0.3717F, 0xFF533F },
	};

	private SceneData() {
	}
}
