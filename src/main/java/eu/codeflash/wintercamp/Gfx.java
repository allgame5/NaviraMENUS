package eu.codeflash.wintercamp;

/** Die wenigen Zeichenbefehle, die die Szene braucht. Jede Minecraft-Version setzt sie in Compat um. */
public interface Gfx {
	void fill(int x1, int y1, int x2, int y2, int argb);

	void image(Image image, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight);

	/** Schreibt alles auf den Bildschirm, bevor Minecraft den Hintergrund weichzeichnet. */
	default void finish() {
	}

	enum Image {
		BACKGROUND("textures/scene/background.png"),
		FIRE("textures/scene/fire.png");

		public final String path;

		Image(String path) {
			this.path = path;
		}
	}
}
