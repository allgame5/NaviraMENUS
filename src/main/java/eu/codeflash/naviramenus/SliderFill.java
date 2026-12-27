package eu.codeflash.naviramenus;

import net.minecraft.client.gui.components.AbstractWidget;

/**
 * Schieberegler: dunkle Rinne, blaue Füllung bis zum Wert und ein heller Griff. Wird vor Minecraft
 * gezeichnet, dessen eigene Reglerbilder durchsichtig sind. So liegt nur noch der Text darüber.
 */
public final class SliderFill {
	private static final int TEXTURE_WIDTH = 400;
	private static final int HEIGHT = 20;
	/** Abstand der Füllung zum Rand des Reglers. */
	private static final int INSET = 3;
	private static final int KNOB_WIDTH = 6;
	private static final int KNOB_HEIGHT = 16;

	private SliderFill() {
	}

	public static void paint(Gfx gfx, AbstractWidget slider, double value) {
		int x = slider.getX();
		int y = slider.getY();
		int width = slider.getWidth();
		int height = slider.getHeight();
		int inner = width - 2 * INSET;
		boolean highlighted = slider.active && (slider.isHovered() || slider.isFocused());
		int state = highlighted ? 1 : 0;

		if (inner <= KNOB_WIDTH) {
			return;
		}

		// Mitte des Griffs, so wie Minecraft die Maus auswertet: 4 Pixel Rand auf jeder Seite.
		double clamped = Math.max(0D, Math.min(1D, value));
		int knob = 4 + (int) Math.round(clamped * (width - 8));
		int filled = Math.max(0, Math.min(inner, clamped >= 1D ? inner : knob - INSET));

		if (height == HEIGHT && width <= TEXTURE_WIDTH) {
			gfx.bar(Gfx.Image.SLIDER_BASE, x, y, width, HEIGHT, width, TEXTURE_WIDTH, state, 2);
			gfx.bar(Gfx.Image.SLIDER_FILL, x + INSET, y + INSET, inner, 14, filled, TEXTURE_WIDTH - 4, state, 2);
		} else {
			gfx.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xCD0B0E14);
			gfx.fill(x + INSET, y + INSET, x + INSET + filled, y + height - INSET, highlighted ? 0xFF3D7DFA : 0xFF2F6FED);
		}

		int knobX = Math.max(2, Math.min(width - KNOB_WIDTH - 2, knob - KNOB_WIDTH / 2));
		gfx.image(Gfx.Image.SLIDER_KNOB, x + knobX, y + (height - KNOB_HEIGHT) / 2, KNOB_WIDTH, KNOB_HEIGHT);
	}
}
