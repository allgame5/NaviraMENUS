package eu.codeflash.naviramenus;

/** Lage des 16:9-Hintergrunds, sodass er den Bildschirm ohne Verzerrung ganz füllt. */
public record SceneView(int left, int top, int width, int height) {
	public static SceneView cover(int screenWidth, int screenHeight) {
		float scale = Math.max(screenWidth / 16F, screenHeight / 9F);
		int width = (int) Math.ceil(16F * scale);
		int height = (int) Math.ceil(9F * scale);
		return new SceneView((screenWidth - width) / 2, (screenHeight - height) / 2, width, height);
	}

	public int x(float relative) {
		return this.left + Math.round(relative * this.width);
	}

	public int y(float relative) {
		return this.top + Math.round(relative * this.height);
	}
}
