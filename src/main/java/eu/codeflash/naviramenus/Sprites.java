package eu.codeflash.naviramenus;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;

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

	/** Rundung der Bildkarten, passend zu ihrem Rahmen. */
	private static final float ROUND = 4.5F;
	/** So viel vom Rand der Bilder bleibt weg, denn dort sind ihre eigenen runden Ecken. */
	private static final float EDGE = 11F;

	/**
	 * Füllt eine Karte mit einem Bild, ohne es zu verzerren: Was nicht passt, wird oben abgeschnitten.
	 * Die Ecken entstehen aus einzelnen Zeilen, deshalb sind sie bei jeder Kartengröße gleich rund.
	 */
	static void picture(Gfx gfx, String name, int imageWidth, int imageHeight, AbstractWidget widget) {
		int argb = Gfx.faded(0xFFFFFFFF);

		if (argb >>> 24 < 2) {
			return;
		}

		double zoom = Minecraft.getInstance().getWindow().getGuiScale();
		int dots = Math.max(1, (int) Math.round(zoom));
		int width = widget.getWidth() * dots;
		int height = widget.getHeight() * dots;
		// Feiner gerechnet als in Bildpunkten, damit die Zeilen nahtlos aneinander passen.
		int fine = 64;
		float step = Math.min((imageWidth - 2F * EDGE) / width, (imageHeight - 2F * EDGE) / height);
		float left = (imageWidth - step * width) / 2F;
		float top = imageHeight - EDGE - step * height;
		String path = "textures/gui/ui/" + name + ".png";
		Strip strip = (x, y, wide, tall, color) -> gfx.part(path, x, y, wide, tall, (left + x * step) * fine, (top + y * step) * fine,
				Math.round(wide * step * fine), Math.round(tall * step * fine), imageWidth * fine, imageHeight * fine, color);
		float round = ROUND * dots;
		int rows = (int) Math.ceil(round);

		gfx.at(widget.getX(), widget.getY(), 1F / dots, () -> {
			strip.paint(0, rows, width, height - 2 * rows, argb);

			for (int row = 0; row < rows; row++) {
				float up = round - row - 0.5F;
				float inset = round - (float) Math.sqrt(Math.max(0F, round * round - up * up));
				int start = (int) Math.ceil(inset);
				// Der angeschnittene Bildpunkt am Rand wird nur so deckend, wie er in der Rundung liegt.
				int soft = Math.round((argb >>> 24) * (start - inset)) << 24 | 0xFFFFFF;

				for (int y : new int[] { row, height - 1 - row }) {
					strip.paint(start, y, width - 2 * start, 1, argb);

					if (soft >>> 24 > 8) {
						strip.paint(start - 1, y, 1, 1, soft);
						strip.paint(width - start, y, 1, 1, soft);
					}
				}
			}
		});
	}

	private interface Strip {
		void paint(int x, int y, int width, int height, int argb);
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
