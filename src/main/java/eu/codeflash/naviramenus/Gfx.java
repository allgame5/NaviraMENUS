package eu.codeflash.naviramenus;

/** Die wenigen Zeichenbefehle, die die Menüs brauchen. Jede Minecraft-Version setzt sie in Compat um. */
public interface Gfx {
	void fill(int x1, int y1, int x2, int y2, int argb);

	void image(Image image, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight);

	default void image(Image image, int x, int y, int width, int height) {
		image(image, x, y, 0F, 0F, width, height, width, height);
	}

	/** Schreibt alles auf den Bildschirm, bevor Minecraft den Hintergrund weichzeichnet. */
	default void finish() {
	}

	enum Image {
		BACKGROUND, FIRE, LOGO, CARD;

		public final String path = "textures/gui/" + name().toLowerCase(java.util.Locale.ROOT) + ".png";
	}
}
