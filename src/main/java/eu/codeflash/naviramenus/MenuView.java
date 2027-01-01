package eu.codeflash.naviramenus;

/** Trägt jeder Bildschirm, den die Mod selbst anordnet. */
public interface MenuView {
	/** {@code null}, wenn der Bildschirm zu klein ist und Minecraft ihn selbst anordnet. */
	MenuLayout naviramenus$layout();

	/** Nimmt ein Element auf, das erst nach dem Öffnen dazukommt und das die Anordnung selbst zeichnet. */
	default void naviramenus$adopt(net.minecraft.client.gui.components.AbstractWidget widget) {
	}
}
