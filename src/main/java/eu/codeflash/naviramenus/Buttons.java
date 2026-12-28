package eu.codeflash.naviramenus;

/** Entscheidet für jeden Knopf, ob die Mod ihn zeichnet. */
public final class Buttons {
	private Buttons() {
	}

	public static boolean paint(Object button, Gfx gfx) {
		PaintedButton.Painter painter = ((PaintedButton) button).naviramenus$painter();

		if (painter == null) {
			return OptionRow.paintCycle(button, gfx);
		}

		net.minecraft.client.gui.components.AbstractWidget widget = (net.minecraft.client.gui.components.AbstractWidget) button;
		painter.paint(gfx, widget, Ui.highlighted(widget));
		return true;
	}
}
