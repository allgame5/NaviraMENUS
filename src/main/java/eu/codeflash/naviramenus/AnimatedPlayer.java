package eu.codeflash.naviramenus;

/** Trägt jede Skin-Vorschau von Minecraft. Ohne Bewegung bleibt sie stehen wie immer. */
public interface AnimatedPlayer {
	/** So viel feiner wird die Figur gezeichnet, bevor sie geglättet auf den Bildschirm kommt. */
	int DETAIL = 2;

	void naviramenus$setMotion(PlayerMotion motion);
}
