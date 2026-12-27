package eu.codeflash.naviramenus;

import net.minecraft.client.gui.components.AbstractWidget;

/** Schieberegler als feine Linie mit rundem Griff. Die Griffe von Minecraft sind dafür unsichtbar. */
public final class SliderFill {
	private static final int TEXTURE_WIDTH = 400;
	private static final int MARGIN = 9;

	private SliderFill() {
	}

	public static void paint(Gfx gfx, AbstractWidget slider, double value) {
		int width = slider.getWidth() - 2 * MARGIN;

		if (width <= 0) {
			return;
		}

		double clamped = Math.max(0D, Math.min(1D, value));
		int filled = (int) Math.round(clamped * width);
		int x = slider.getX() + MARGIN;
		int y = slider.getY() + slider.getHeight() - 5;

		if (width <= TEXTURE_WIDTH) {
			gfx.bar(Gfx.Image.SLIDER_TRACK, x, y, width, 2, width, TEXTURE_WIDTH);
			gfx.bar(Gfx.Image.SLIDER_FILL, x, y, width, 2, filled, TEXTURE_WIDTH);
		} else {
			gfx.fill(x, y, x + width, y + 2, 0x28FFFFFF);
			gfx.fill(x, y, x + filled, y + 2, 0xFF5B93FF);
		}

		int size = slider.isHovered() || slider.isFocused() ? 6 : 4;
		gfx.image(Gfx.Image.SLIDER_KNOB, x + filled - size / 2, y + 1 - size / 2, size, size);
	}
}
