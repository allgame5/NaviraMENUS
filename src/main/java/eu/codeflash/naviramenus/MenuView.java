package eu.codeflash.naviramenus;

/** Trägt jeder Bildschirm, den die Mod selbst anordnet. */
public interface MenuView {
	/** {@code null}, wenn der Bildschirm zu klein ist und Minecraft ihn selbst anordnet. */
	MenuLayout naviramenus$layout();
}
