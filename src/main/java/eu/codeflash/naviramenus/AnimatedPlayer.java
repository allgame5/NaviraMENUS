package eu.codeflash.naviramenus;

/** Trägt jede Skin-Vorschau von Minecraft. Ohne Bewegung bleibt sie stehen wie immer. */
public interface AnimatedPlayer {
	/** Licht, in dem die Figur gerade steht, als Farbe zum Multiplizieren. */
	int[] TINT = { -1 };

	void naviramenus$setMotion(PlayerMotion motion);

	static void tint(int argb) {
		TINT[0] = argb;
	}
}
