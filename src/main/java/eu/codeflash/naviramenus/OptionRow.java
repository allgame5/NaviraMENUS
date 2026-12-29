package eu.codeflash.naviramenus;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Zeichnet die Einstellungen von Minecraft und anderen Mods: Name links, rechts Schalter oder Wert, Regler aus schrägen Strichen. */
public final class OptionRow {
	private static final int MIN_WIDTH = 90;
	/** Breite eines Strichs samt Lücke. */
	private static final int TICK = 5;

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
		int box = Math.min(Ui.width(Component.literal(value), Ui.Type.SMALL) + 12, (width - 20) * 3 / 5);
		Ui.left(gfx, name, Ui.Type.NORMAL, x + 8, middle, width - 20 - box, cycle.active ? Ui.INK : Ui.OFF);
		gfx.sprite("inset", x + width - 6 - box, cycle.getY() + (cycle.getHeight() - 12) / 2, box, 12);
		Ui.center(gfx, Component.literal(value), Ui.Type.SMALL, x + width - 6 - box / 2F, middle, box - 8, !cycle.active ? Ui.OFF : highlighted ? Ui.INK : Ui.MUTED);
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

		int count = Math.max(2, (width - 14) / TICK);
		int start = x + (width - count * TICK + 1) / 2;
		int now = (int) Math.round(Math.max(0D, Math.min(1D, value)) * (count - 1));
		int top = y + height - 8;
		gfx.sprite("ticks", start, top, count * TICK, 5);

		if (now > 0) {
			gfx.sprite("ticks_on", start, top, now * TICK, 5);
		}

		gfx.sprite("tick_now", start + now * TICK - 1, top - 2, 6, 8);

		String message = slider.getMessage().getString();
		int split = split(message);
		float middle = y + (height - 8) / 2F;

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
