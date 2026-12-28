package eu.codeflash.naviramenus;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Zeichnet die Einstellungen von Minecraft und anderen Mods: Name links, rechts Schalter oder Wert, Regler mit Schiene. */
public final class OptionRow {
	private static final int MIN_WIDTH = 90;
	private static final int KNOB = 8;

	private OptionRow() {
	}

	/** {@code false}: kein passender Knopf, Minecraft zeichnet ihn selbst. */
	static boolean paintCycle(Object button, Gfx gfx) {
		if (!(button instanceof CycleButton<?> cycle) || cycle.getWidth() < MIN_WIDTH || cycle.getHeight() < 16) {
			return false;
		}

		String message = cycle.getMessage().getString();
		int split = split(message);

		if (split < 0) {
			return false;
		}

		Component name = Component.literal(message.substring(0, split).stripTrailing());
		String value = message.substring(split + 1).strip();
		boolean highlighted = Ui.highlighted(cycle);
		boolean on = value.equals(CommonComponents.OPTION_ON.getString());

		if (on || value.equals(CommonComponents.OPTION_OFF.getString())) {
			Ui.toggle(gfx, cycle, name, on, highlighted);
			return true;
		}

		int x = cycle.getX();
		int width = cycle.getWidth();
		float middle = cycle.getY() + cycle.getHeight() / 2F;
		gfx.sprite(highlighted ? "field_hover" : "field", x, cycle.getY(), width, cycle.getHeight());
		int valueSpace = Math.min(Ui.width(Component.literal(value), Ui.Type.NORMAL), (width - 30) * 3 / 5);
		Ui.left(gfx, name, Ui.Type.NORMAL, x + 7, middle, width - 30 - valueSpace, cycle.active ? Ui.INK : Ui.OFF);
		Ui.right(gfx, Component.literal(value), Ui.Type.NORMAL, x + width - 16, middle, valueSpace, cycle.active ? Ui.MUTED : Ui.OFF);
		Icon.CHEVRON.paint(gfx, x + width - 14, Math.round(middle) - 4, 8);
		return true;
	}

	public static void paintSlider(Gfx gfx, AbstractWidget slider, double value) {
		int x = slider.getX();
		int y = slider.getY();
		int width = slider.getWidth();
		int height = slider.getHeight();
		boolean highlighted = Ui.highlighted(slider);
		int ink = slider.active ? Ui.INK : Ui.OFF;
		gfx.sprite(highlighted ? "field_hover" : "field", x, y, width, height);

		// Mitte des Griffs, so wie Minecraft die Maus auswertet: 4 Pixel Rand auf jeder Seite.
		int knob = 4 + (int) Math.round(Math.max(0D, Math.min(1D, value)) * (width - 8));
		int track = y + height - 6;
		gfx.sprite("track", x + 5, track, width - 10, 2);

		if (knob > 7) {
			gfx.sprite("track_fill", x + 5, track, Math.min(width - 10, knob - 3), 2);
		}

		gfx.sprite(highlighted ? "knob_hover" : "knob", x + Math.max(1, Math.min(width - KNOB - 1, knob - KNOB / 2)), track + 1 - KNOB / 2, KNOB, KNOB);

		String message = slider.getMessage().getString();
		int split = split(message);
		float middle = y + (height - 7) / 2F;

		if (split < 0) {
			Ui.left(gfx, slider.getMessage(), Ui.Type.SMALL, x + 7, middle, width - 14, ink);
			return;
		}

		Component amount = Component.literal(message.substring(split + 1).strip());
		int amountSpace = Math.min(Ui.width(amount, Ui.Type.SMALL), (width - 20) / 2);
		Ui.left(gfx, Component.literal(message.substring(0, split).stripTrailing()), Ui.Type.SMALL, x + 7, middle, width - 20 - amountSpace, ink);
		Ui.right(gfx, amount, Ui.Type.SMALL, x + width - 7, middle, amountSpace, slider.active ? Ui.MUTED : Ui.OFF);
	}

	/** Stelle des Doppelpunkts zwischen Name und Wert oder -1. */
	private static int split(String message) {
		int index = message.indexOf(": ");
		return index > 0 && index < message.length() - 2 ? index : -1;
	}
}
