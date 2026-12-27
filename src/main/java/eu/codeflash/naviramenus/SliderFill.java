package eu.codeflash.naviramenus;

import net.minecraft.client.gui.components.AbstractWidget;

/** Blauer Füllstand hinter jedem Schieberegler. */
public final class SliderFill {
	private static final int TEXTURE_WIDTH = 400;

	private SliderFill() {
	}

	public static void paint(Gfx gfx, AbstractWidget slider, double value) {
		int width = slider.getWidth() - 2;

		// Die Textur ist genau für die übliche Höhe von 20 gezeichnet.
		if (slider.getHeight() != 20 || width > TEXTURE_WIDTH || width < 20) {
			return;
		}

		double clamped = Math.max(0D, Math.min(1D, value));
		int visible = clamped >= 1D ? width : (int) Math.round(3 + clamped * (width - 6));
		gfx.bar(Gfx.Image.SLIDER_FILL, slider.getX() + 1, slider.getY() + 1, width, 18, visible, TEXTURE_WIDTH);
	}
}
