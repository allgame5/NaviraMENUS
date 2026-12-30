package eu.codeflash.naviramenus;

import java.util.HashMap;
import java.util.Map;

/**
 * Zeichnet die Flächen der Oberfläche direkt aus ihren Bildern statt aus dem Sammelbild von Minecraft.
 * Nur so werden sie weich skaliert und sind bei jeder GUI-Größe glatt.
 */
final class Sprites {
	/** Größe in GUI-Einheiten und die Breite der Ränder, die beim Vergrößern gleich bleiben. */
	private record Size(int width, int height, int left, int top, int right, int bottom) {
	}

	private static final Map<String, Size> SIZES = new HashMap<>();

	static {
		// Erzeugt zusammen mit den Bildern.
		add("bar", 128, 22, 6, 6, 6, 6);
		add("bar_fill", 64, 6, 3, 3, 3, 3);
		add("bar_track", 64, 6, 3, 3, 3, 3);
		add("card", 88, 50, 6, 6, 6, 6);
		add("chip", 64, 13, 4, 4, 4, 4);
		add("danger", 96, 20, 5, 5, 5, 5);
		add("danger_hover", 96, 20, 5, 5, 5, 5);
		add("field", 96, 20, 5, 5, 5, 5);
		add("field_hover", 96, 20, 5, 5, 5, 5);
		add("inset", 64, 12, 4, 4, 4, 4);
		add("panel", 128, 64, 7, 7, 7, 7);
		add("pill", 96, 16, 5, 5, 5, 5);
		add("primary", 96, 20, 5, 5, 5, 5);
		add("primary_hover", 96, 20, 5, 5, 5, 5);
		add("ring", 88, 50, 6, 6, 6, 6);
		add("ring_hover", 88, 50, 6, 6, 6, 6);
		add("ring_on", 88, 50, 7, 7, 7, 7);
		add("segment", 96, 20, 6, 6, 6, 6);
		add("soft", 96, 20, 5, 5, 5, 5);
		add("soft_hover", 96, 20, 5, 5, 5, 5);
		add("soft_off", 96, 20, 5, 5, 5, 5);
		add("tag", 64, 13, 4, 4, 4, 4);
		add("track", 64, 3, 2, 0, 2, 0);
		add("track_fill", 64, 3, 2, 0, 2, 0);
	}

	private Sprites() {
	}

	private static void add(String name, int width, int height, int left, int top, int right, int bottom) {
		SIZES.put(name, new Size(width, height, left, top, right, bottom));
	}

	static void paint(Gfx gfx, String name, int x, int y, int width, int height) {
		int argb = Gfx.faded(Theme.tint(name));

		if (argb >>> 24 < 2 || width <= 0 || height <= 0) {
			return;
		}

		String path = "textures/gui/ui/" + name + ".png";
		Size size = SIZES.get(name);

		if (size == null || size.left + size.right + size.top + size.bottom == 0) {
			gfx.part(path, x, y, width, height, 0F, 0F, width, height, width, height, argb);
			return;
		}

		int left = Math.min(size.left, width / 2);
		int right = Math.min(size.right, width - left);
		int top = Math.min(size.top, height / 2);
		int bottom = Math.min(size.bottom, height - top);
		int[] targetX = { x, x + left, x + width - right, x + width };
		int[] targetY = { y, y + top, y + height - bottom, y + height };
		int[] sourceX = { 0, left, size.width - right, size.width };
		int[] sourceY = { 0, top, size.height - bottom, size.height };

		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 3; column++) {
				int partWidth = targetX[column + 1] - targetX[column];
				int partHeight = targetY[row + 1] - targetY[row];

				if (partWidth > 0 && partHeight > 0 && sourceX[column + 1] > sourceX[column] && sourceY[row + 1] > sourceY[row]) {
					gfx.part(path, targetX[column], targetY[row], partWidth, partHeight, sourceX[column], sourceY[row],
							sourceX[column + 1] - sourceX[column], sourceY[row + 1] - sourceY[row], size.width, size.height, argb);
				}
			}
		}
	}
}
