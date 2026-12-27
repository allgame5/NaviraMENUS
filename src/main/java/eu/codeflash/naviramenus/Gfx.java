package eu.codeflash.naviramenus;

import net.minecraft.network.chat.Component;

/** Die wenigen Zeichenbefehle, die die Menüs brauchen. Jede Minecraft-Version setzt sie in Compat um. */
public interface Gfx {
	void fill(int x1, int y1, int x2, int y2, int argb);

	void image(Image image, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight);

	/** Text ohne Schatten. {@code scale} vergrößert um die linke obere Ecke. */
	void text(Component text, float x, float y, float scale, int argb);

	default void image(Image image, int x, int y, int width, int height) {
		image(image, x, y, 0F, 0F, width, height, width, height);
	}

	/** Eines von mehreren gleich großen Bildern, die in der Textur untereinander liegen. */
	default void state(Image image, int state, int states, int x, int y, int width, int height) {
		image(image, x, y, 0F, height * state, width, height, width, height * states);
	}

	/**
	 * Eine abgerundete Leiste in beliebiger Breite: linke Hälfte vom Anfang, rechte vom Ende
	 * der Textur. {@code visible} schneidet rechts ab, etwa beim Füllstand eines Reglers. {@code state} wählt eines von mehreren Bildern untereinander.
	 */
	default void bar(Image image, int x, int y, int width, int height, int visible, int textureWidth, int state, int states) {
		int half = width / 2;
		int left = Math.min(half, visible);
		int right = visible - left;

		if (left > 0) {
			image(image, x, y, 0F, height * state, left, height, textureWidth, height * states);
		}

		if (right > 0) {
			image(image, x + half, y, textureWidth - (width - half), height * state, right, height, textureWidth, height * states);
		}
	}

	/** Schreibt alles auf den Bildschirm, bevor Minecraft den Hintergrund weichzeichnet. */
	default void finish() {
	}

	enum Image {
		BACKGROUND, FIRE, LOGO, HERO, TILE, SHADOW, SLIDER_BASE, SLIDER_FILL, SLIDER_KNOB, ICONS, SMALL, ROW, SWITCH, PANEL;

		public final String path = "textures/gui/" + name().toLowerCase(java.util.Locale.ROOT) + ".png";
	}
}
