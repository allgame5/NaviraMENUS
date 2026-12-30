package eu.codeflash.naviramenus;

import net.minecraft.network.chat.Component;

/** Die wenigen Zeichenbefehle, die die Menüs brauchen. Jede Minecraft-Version setzt sie in Compat um. */
public interface Gfx {
	void fill(int x1, int y1, int x2, int y2, int argb);

	void image(Image image, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight);

	/** Fläche aus textures/gui/sprites, die sich ohne verzerrte Ecken auf jede Größe ziehen lässt. */
	void sprite(String name, int x, int y, int width, int height);

	/** Text ohne Schatten. {@code scale} vergrößert um die linke obere Ecke. */
	void text(Component text, float x, float y, float scale, int argb);

	default void image(Image image, int x, int y, int width, int height) {
		image(image, x, y, 0F, 0F, width, height, width, height);
	}

	/** Schreibt alles auf den Bildschirm, bevor Minecraft den Hintergrund weichzeichnet. */
	default void finish() {
	}

	enum Image {
		BACKGROUND, MARK, SHADOW, ICONS,
		/** Entstehen erst im Spiel, siehe WorldMap. */
		MAP, CARD_1, CARD_2, CARD_3,
		FRONT_0, FRONT_1, FRONT_2, FRONT_3, FRONT_4, FRONT_5, FRONT_6, FRONT_7, FRONT_8, FRONT_9;

		public final String path = "textures/gui/" + name().toLowerCase(java.util.Locale.ROOT) + ".png";
	}
}
