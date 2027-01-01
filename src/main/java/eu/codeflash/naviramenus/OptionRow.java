package eu.codeflash.naviramenus;

import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Zeichnet die Einstellungen von Minecraft und anderen Mods: Name links, rechts Schalter oder Wert, Regler als gefüllter Balken. */
public final class OptionRow {
	private static final int MIN_WIDTH = 90;
	private static final int HANDLE = 4;

	/** Stehen in den Optionen rechts neben dem Namen und zeigen deshalb nur ihren Wert. */
	private static final Set<Object> COMPACT = Collections.newSetFromMap(new WeakHashMap<>());
	static final int VALUE = 42;

	private OptionRow() {
	}

	static void compact(AbstractWidget widget) {
		COMPACT.add(widget);
	}

	/** Name der Einstellung, zu der dieser Regler oder Schalter gehört. */
	static Component name(AbstractWidget widget) {
		String message = widget.getMessage().getString();
		int split = split(message);
		return Component.literal(split < 0 ? message : message.substring(0, split).stripTrailing());
	}

	private static String value(AbstractWidget widget) {
		String message = widget.getMessage().getString();
		int split = split(message);
		return split < 0 ? message : message.substring(split + 1).strip();
	}

	private static void paintChoice(Gfx gfx, AbstractWidget widget) {
		String value = value(widget);
		boolean highlighted = Ui.highlighted(widget);
		boolean on = value.equals(CommonComponents.OPTION_ON.getString());
		int right = widget.getX() + widget.getWidth();
		int y = widget.getY();

		if (on || value.equals(CommonComponents.OPTION_OFF.getString())) {
			gfx.sprite(on ? "switch_on" : "switch_off", right - 20, y + (widget.getHeight() - 11) / 2, 20, 11);

			if (on) {
				gfx.sprite("switch_dot", right - 9, y + (widget.getHeight() - 11) / 2 + 2, 7, 7);
			}

			return;
		}

		gfx.sprite(highlighted ? "field_hover" : "field", widget.getX(), y, widget.getWidth(), widget.getHeight());
		Ui.left(gfx, Component.literal(value), Ui.Type.SMALL, widget.getX() + 7, y + widget.getHeight() / 2F, widget.getWidth() - 24, widget.active ? Ui.INK : Ui.OFF);
		Icon.CHEVRON.paint(gfx, right - 14, y + (widget.getHeight() - 8) / 2, 8, highlighted ? 0xFFFFFFFF : 0xA0FFFFFF);
	}

	/** Nur die Schiene, der Wert steht rechts daneben. Sie füllt genau das Element, damit Maus und Griff zusammenpassen. */
	private static void paintTrack(Gfx gfx, AbstractWidget slider, double value) {
		boolean highlighted = Ui.highlighted(slider);
		int middle = slider.getY() + slider.getHeight() / 2;
		int now = 4 + (int) Math.round(Math.max(0D, Math.min(1D, value)) * (slider.getWidth() - 8));
		gfx.sprite("track", slider.getX(), middle - 1, slider.getWidth(), 3);
		gfx.sprite("track_fill", slider.getX(), middle - 1, Math.max(4, now), 3);
		gfx.sprite(highlighted ? "knob_hover" : "knob", slider.getX() + now - 2, middle - 4, 5, 9);
		int box = slider.getX() + slider.getWidth() + 6;
		gfx.sprite("inset", box, middle - 7, VALUE - 6, 14);
		Ui.center(gfx, Component.literal(value(slider)), Ui.Type.SMALL, box + (VALUE - 6) / 2F, middle, VALUE - 10, slider.active ? Ui.INK : Ui.OFF);
	}

	/** {@code false}: kein passender Knopf, Minecraft zeichnet ihn selbst. */
	static boolean paintCycle(Object button, Gfx gfx) {
		if (COMPACT.contains(button)) {
			paintChoice(gfx, (AbstractWidget) button);
			return true;
		}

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
		gfx.sprite("inset", x + width - 7 - box, cycle.getY() + (cycle.getHeight() - 12) / 2, box, 12);
		Ui.center(gfx, Component.literal(value), Ui.Type.SMALL, x + width - 7 - box / 2F, middle, box - 8, !cycle.active ? Ui.OFF : highlighted ? Ui.INK : Ui.MUTED);
		return true;
	}

	public static void paintSlider(Gfx gfx, AbstractWidget slider, double value) {
		if (COMPACT.contains(slider)) {
			paintTrack(gfx, slider, value);
			return;
		}

		int x = slider.getX();
		int y = slider.getY();
		int width = slider.getWidth();
		int height = slider.getHeight();
		boolean highlighted = Ui.highlighted(slider);
		int ink = slider.active ? Ui.INK : Ui.OFF;
		gfx.sprite(highlighted ? "field_hover" : "field", x, y, width, height);

		int start = x + 8;
		int length = width - 16;
		int top = y + height - 7;
		int now = (int) Math.round(Math.max(0D, Math.min(1D, value)) * (length - HANDLE));
		gfx.sprite("track", start, top, length, 3);

		if (now > 1) {
			gfx.sprite("track_fill", start, top, now + HANDLE, 3);
		}

		gfx.sprite(highlighted ? "knob_hover" : "knob", start + now, top - 2, HANDLE, 7);

		String message = slider.getMessage().getString();
		int split = split(message);
		float middle = y + (height - 7) / 2F;

		if (split < 0) {
			Ui.left(gfx, slider.getMessage(), Ui.Type.SMALL, x + 8, middle, width - 16, ink);
			return;
		}

		Component amount = Component.literal(message.substring(split + 1).strip());
		int amountSpace = Math.min(Ui.width(amount, Ui.Type.SMALL), (width - 20) / 2);
		Ui.left(gfx, Component.literal(message.substring(0, split).stripTrailing()), Ui.Type.SMALL, x + 8, middle, width - 24 - amountSpace, ink);
		Ui.right(gfx, amount, Ui.Type.SMALL, x + width - 8, middle, amountSpace, slider.active ? Ui.MUTED : Ui.OFF);
	}

	/** Stelle des Doppelpunkts zwischen Name und Wert oder -1. */
	private static int split(String message) {
		int index = message.indexOf(": ");
		return index > 0 && index < message.length() - 2 ? index : -1;
	}
}
