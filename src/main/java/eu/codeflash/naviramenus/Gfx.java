package eu.codeflash.naviramenus;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/** Die wenigen Zeichenbefehle, die die Menüs brauchen. Jede Minecraft-Version setzt sie in Compat um. */
public interface Gfx {
	/** Deckkraft für alles, was gerade gezeichnet wird, von 0 bis 1. Damit blenden sich ganze Bereiche ein und aus. */
	float[] FADE = { 1F };

	void fill(int x1, int y1, int x2, int y2, int argb);

	/**
	 * Zeichnet einen Ausschnitt einer Textur auf eine Fläche, weich skaliert.
	 *
	 * @param path Datei unter assets/naviramenus
	 */
	void part(String path, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight, int textureWidth, int textureHeight, int argb);

	/** Text ohne Schatten. {@code scale} vergrößert um die linke obere Ecke. */
	void text(Component text, float x, float y, float scale, int argb);

	/** Zeichnet ein Element von Minecraft an seiner Stelle. */
	void widget(AbstractWidget widget);

	/** Verschiebt und vergrößert alles, was {@code content} zeichnet, auch um Bruchteile eines Pixels. */
	void at(float x, float y, float scale, Runnable content);

	/** Zeichnet nur, was in dieses Rechteck fällt. */
	void clip(int x, int y, int width, int height, Runnable content);

	/** Schreibt alles auf den Bildschirm, bevor Minecraft den Hintergrund weichzeichnet. */
	default void finish() {
	}

	/** Fläche aus textures/gui/ui, die sich ohne verzerrte Ecken auf jede Größe ziehen lässt. */
	default void sprite(String name, int x, int y, int width, int height) {
		Sprites.paint(this, name, x, y, width, height);
	}

	default void image(Image image, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
		part(image.path, x, y, width, height, u, v, width, height, textureWidth, textureHeight, faded(0xFFFFFFFF));
	}

	default void image(Image image, int x, int y, int width, int height, int argb) {
		part(image.path, x, y, width, height, 0F, 0F, width, height, width, height, faded(argb));
	}

	default void image(Image image, int x, int y, int width, int height) {
		image(image, x, y, width, height, 0xFFFFFFFF);
	}

	/** Farbe mit der aktuellen Deckkraft. */
	static int faded(int argb) {
		return Math.round((argb >>> 24) * FADE[0]) << 24 | argb & 0xFFFFFF;
	}

	enum Image {
		BACKGROUND, FIRE, MARK, MARK_LEFT, MARK_BEAM, MARK_RIGHT, BLOCK, ICONS, FLAKE, GLOW;

		public final String path = "textures/gui/" + name().toLowerCase(java.util.Locale.ROOT) + ".png";
	}
}
