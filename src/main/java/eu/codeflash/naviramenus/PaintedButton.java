package eu.codeflash.naviramenus;

import net.minecraft.client.gui.components.AbstractWidget;

/** Trägt jeder Knopf. Ist ein Zeichner gesetzt, zeichnet er den Knopf anstelle von Minecraft. */
public interface PaintedButton {
	Painter naviramenus$painter();

	void naviramenus$setPainter(Painter painter);

	@FunctionalInterface
	interface Painter {
		void paint(Gfx gfx, AbstractWidget widget, boolean highlighted);
	}
}
