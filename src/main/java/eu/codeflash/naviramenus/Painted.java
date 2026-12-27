package eu.codeflash.naviramenus;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Eigene Knöpfe: normale Knöpfe von Minecraft (Tastatur, Vorlesefunktion), aber selbst gezeichnet. */
public final class Painted {
	public static final int ICONS = 13;
	private static final int SETTINGS_ICON = 5;
	private static final int SMALL = 20;

	private Painted() {
	}

	public static AbstractWidget button(Component message, int x, int y, int width, int height, Button.OnPress action, PaintedButton.Painter painter) {
		AbstractWidget button = Button.builder(message, action).bounds(x, y, width, height).build();
		((PaintedButton) button).naviramenus$setPainter(painter);
		return button;
	}

	/** Der kleine Knopf auf Startseite und Pausemenü, der die Einstellungen öffnet. */
	public static AbstractWidget settingsButton(int x, int y) {
		return button(Component.translatable("naviramenus.settings"), x, y, SMALL, SMALL,
				pressed -> Compat.open(SettingsScreen::new),
				(gfx, widget, highlighted) -> {
					gfx.state(Gfx.Image.SMALL, highlighted ? 1 : 0, 2, widget.getX(), widget.getY(), SMALL, SMALL);
					icon(gfx, SETTINGS_ICON, widget.getX() + 4, widget.getY() + 4, 12);
				});
	}

	public static void icon(Gfx gfx, int index, int x, int y, int size) {
		gfx.image(Gfx.Image.ICONS, x, y, size * index, 0F, size, size, size * ICONS, size);
	}

	static boolean paint(Object button, Gfx gfx) {
		PaintedButton.Painter painter = ((PaintedButton) button).naviramenus$painter();

		if (painter == null) {
			return false;
		}

		AbstractWidget widget = (AbstractWidget) button;
		painter.paint(gfx, widget, widget.active && (widget.isHovered() || widget.isFocused()));
		return true;
	}
}
