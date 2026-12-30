package eu.codeflash.naviramenus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/**
 * Bausteine im Stil des Navira Launchers: Bildkarten mit blauem Rahmen, helle Auswahlflächen, flache Knöpfe
 * und Blau nur für das Wichtige.
 */
public final class Ui {
	public static final int INK = 0xFFEEF2FA;
	public static final int MUTED = 0xFFA3AEC4;
	public static final int OFF = 0xFF5F697D;
	public static final int WHITE = 0xFFFFFFFF;
	public static final int DANGER = 0xFFFF7A7A;

	/** Schriftgrößen. NORMAL ist die Schrift von Minecraft, die anderen gehören zur Mod. */
	public enum Type {
		SMALL("small", 4.5F), NORMAL(null, 4F), HEAD("head", 3F), TITLE("title", 1.75F), HERO("hero", -1.5F);

		private final String font;
		/** Abstand von der Oberkante zur Mitte der Großbuchstaben. Die Grundlinie liegt bei jeder Größe gleich tief. */
		private final float middle;

		Type(String font, float middle) {
			this.font = font;
			this.middle = middle;
		}
	}

	private Ui() {
	}

	public static Component font(Component text, Type type) {
		return type.font == null ? text : Component.literal(text.getString()).withStyle(style -> Compat.font(style, type.font));
	}

	public static int width(Component text, Type type) {
		return Minecraft.getInstance().font.width(font(text, type));
	}

	/** Text ab {@code x}, mittig zu {@code middle}. Zu lange Texte werden verkleinert. Gibt die Breite zurück. */
	public static int left(Gfx gfx, Component text, Type type, float x, float middle, int space, int argb) {
		Component styled = font(text, type);
		int width = Math.max(1, Minecraft.getInstance().font.width(styled));
		float scale = Math.min(1F, (float) Math.max(1, space) / width);
		int color = Gfx.faded(argb);

		// Fast durchsichtigen Text zeichnen ältere Versionen voll deckend.
		if (color >>> 24 > 7) {
			gfx.text(styled, x, snap(middle - type.middle * scale), scale, color);
		}

		return Math.round(width * scale);
	}

	public static void right(Gfx gfx, Component text, Type type, int right, float middle, int space, int argb) {
		left(gfx, text, type, right - Math.min(space, width(text, type)), middle, space, argb);
	}

	public static void center(Gfx gfx, Component text, Type type, float center, float middle, int space, int argb) {
		left(gfx, text, type, center - Math.min(space, width(text, type)) / 2F, middle, space, argb);
	}

	/** Auf halbe GUI-Pixel runden, damit die Schrift scharf bleibt. */
	private static float snap(float value) {
		return Math.round(value * 2F) / 2F;
	}

	public static boolean highlighted(AbstractWidget widget) {
		return widget.active && (widget.isHovered() || widget.isFocused());
	}

	/** Beschriftung ohne die Punkte, mit denen Minecraft Untermenüs kennzeichnet. */
	public static Component label(Component text) {
		String plain = text.getString();
		String trimmed = plain.replaceAll("\\s*(\\.\\.\\.|…)$", "");
		return trimmed.equals(plain) ? text : Component.literal(trimmed);
	}

	public static AbstractWidget button(Component message, Button.OnPress action, PaintedButton.Painter painter) {
		AbstractWidget button = Button.builder(message, action).bounds(0, 0, 20, 20).build();
		paintWith(button, painter);
		return button;
	}

	public static void paintWith(AbstractWidget button, PaintedButton.Painter painter) {
		if (button instanceof PaintedButton painted) {
			painted.naviramenus$setPainter(painter);
		}
	}

	/** Der blaue Hauptknopf, den es je Bildschirm nur einmal gibt. */
	public static PaintedButton.Painter primary(Icon icon, Type type, Component text) {
		return (gfx, widget, highlighted) -> filled(gfx, widget, !widget.active ? "soft_off" : highlighted ? "primary_hover" : "primary",
				icon, type, text == null ? label(widget.getMessage()) : text, widget.active ? WHITE : OFF);
	}

	public static PaintedButton.Painter soft(Icon icon, Type type, Component text) {
		return (gfx, widget, highlighted) -> filled(gfx, widget, !widget.active ? "soft_off" : highlighted ? "soft_hover" : "soft",
				icon, type, text == null ? label(widget.getMessage()) : text, widget.active ? INK : OFF);
	}

	private static void filled(Gfx gfx, AbstractWidget widget, String sprite, Icon icon, Type type, Component text, int argb) {
		int x = widget.getX();
		int y = widget.getY();
		int width = widget.getWidth();
		int height = widget.getHeight();
		int iconSpace = icon == null ? 0 : 14;
		gfx.sprite(sprite, x, y, width, height);
		int textWidth = Math.min(width - 12 - iconSpace, width(text, type));
		int start = x + (width - textWidth - iconSpace) / 2;

		if (icon != null) {
			icon.paint(gfx, start, y + (height - 10) / 2, 10);
		}

		left(gfx, text, type, start + iconSpace, y + height / 2F, textWidth, argb);
	}

	/** Rahmen und Name einer Bildkarte, wie bei den Profilen im Launcher. Die gewählte bekommt den blauen Rahmen. */
	public static void picture(Gfx gfx, AbstractWidget widget, Type type, Component name, boolean selected, boolean highlighted) {
		int x = widget.getX();
		int y = widget.getY();
		int width = widget.getWidth();
		int height = widget.getHeight();
		gfx.sprite(selected ? "ring_on" : highlighted ? "ring_hover" : "ring", x, y, width, height);
		left(gfx, name, type, x + 8, y + height - 11, width - 16, selected || highlighted ? WHITE : 0xCCEEF2FA);
	}

	/** Knopf im Raster: Symbol links, Name daneben. */
	public static PaintedButton.Painter row(Icon icon) {
		return (gfx, widget, highlighted) -> {
			int y = widget.getY();
			int height = widget.getHeight();
			gfx.sprite(!widget.active ? "soft_off" : highlighted ? "soft_hover" : "soft", widget.getX(), y, widget.getWidth(), height);
			icon.paint(gfx, widget.getX() + 9, y + (height - 10) / 2, 10);
			left(gfx, label(widget.getMessage()), Type.NORMAL, widget.getX() + 26, y + height / 2F, widget.getWidth() - 34, widget.active ? INK : OFF);
		};
	}

	/** Eintrag der Leiste oben. */
	public static PaintedButton.Painter tab(Component text) {
		return (gfx, widget, highlighted) -> segment(gfx, widget, text == null ? label(widget.getMessage()) : text, highlighted, highlighted);
	}

	/** Teil des großen Umschalters: Symbol oben, Name darunter. */
	public static void tile(Gfx gfx, AbstractWidget widget, Icon icon, Component text, boolean selected, boolean highlighted) {
		int x = widget.getX();
		int y = widget.getY();
		int width = widget.getWidth();
		int height = widget.getHeight();

		if (selected || highlighted) {
			gfx.sprite(selected ? "pill" : "field", x, y, width, height);
		}

		int content = 10 + 3 + 5;
		icon.paint(gfx, x + (width - 10) / 2, y + (height - content) / 2, 10);
		center(gfx, text, Type.SMALL, x + width / 2F, y + (height + content) / 2F - 2F, width - 6,
				!widget.active ? OFF : selected || highlighted ? INK : MUTED);
	}

	/** Kleiner Knopf nur mit Symbol, Teil der Leiste oben rechts. */
	public static PaintedButton.Painter small(Icon icon, boolean danger) {
		return (gfx, widget, highlighted) -> {
			if (highlighted) {
				gfx.sprite(danger ? "danger_hover" : "pill", widget.getX() + 1, widget.getY() + 1, widget.getWidth() - 2, widget.getHeight() - 2);
			}

			icon.paint(gfx, widget.getX() + (widget.getWidth() - 10) / 2, widget.getY() + (widget.getHeight() - 10) / 2, 10);
		};
	}

	/** Teil eines Umschalters: Der gewählte liegt auf einer hellen Fläche. */
	public static void segment(Gfx gfx, AbstractWidget widget, Component text, boolean selected, boolean highlighted) {
		int width = widget.getWidth();

		if (selected) {
			gfx.sprite("pill", widget.getX(), widget.getY(), width, widget.getHeight());
		}

		center(gfx, text, Type.NORMAL, widget.getX() + width / 2F, widget.getY() + widget.getHeight() / 2F, width - 8,
				!widget.active && !selected ? OFF : selected || highlighted ? INK : MUTED);
	}

	/** Verlassen und Ähnliches. */
	public static PaintedButton.Painter danger(Icon icon, Component text) {
		return (gfx, widget, highlighted) -> filled(gfx, widget, highlighted ? "danger_hover" : "danger", icon, Type.NORMAL, text, DANGER);
	}

	/** Einstellungszeile mit Schalter. */
	public static void toggle(Gfx gfx, AbstractWidget widget, Component text, boolean on, boolean highlighted) {
		int x = widget.getX();
		int y = widget.getY();
		int width = widget.getWidth();
		int height = widget.getHeight();
		gfx.sprite(highlighted ? "field_hover" : "field", x, y, width, height);
		left(gfx, text, Type.NORMAL, x + 8, y + height / 2F, width - 42, widget.active ? INK : OFF);
		gfx.sprite(on ? "switch_on" : "switch_off", x + width - 27, y + (height - 11) / 2, 20, 11);

		if (on) {
			gfx.sprite("switch_dot", x + width - 27 + 11, y + (height - 11) / 2 + 2, 7, 7);
		}
	}

	/** Kleines Schild, zum Beispiel für den Spielernamen. */
	public static int chip(Gfx gfx, String sprite, Component text, int x, int y, int height, int argb) {
		int width = width(text, Type.SMALL) + 10;
		gfx.sprite(sprite, x, y, width, height);
		left(gfx, text, Type.SMALL, x + 5, y + height / 2F, width, argb);
		return width;
	}
}
