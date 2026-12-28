package eu.codeflash.naviramenus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

/** Bausteine im Stil des Navira Launchers: flache dunkle Flächen, feine Kanten, Blau nur für das Wichtige. */
public final class Ui {
	public static final int INK = 0xFFEEF2FA;
	public static final int MUTED = 0xFFA3AEC4;
	public static final int OFF = 0xFF5F697D;
	public static final int WHITE = 0xFFFFFFFF;
	public static final int ACCENT_BRIGHT = 0xFF5B93FF;
	public static final int DANGER = 0xFFFF7A7A;

	/** Schriftgrößen. NORMAL ist die Schrift von Minecraft, die anderen gehören zur Mod. */
	public enum Type {
		SMALL("small", 4.5F), NORMAL(null, 4F), HEAD("head", 3F), TITLE("title", 1.75F);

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
		gfx.text(styled, x, snap(middle - type.middle * scale), scale, argb);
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
		int textWidth = Math.min(width - 10 - iconSpace, width(text, type));
		int start = x + (width - textWidth - iconSpace) / 2;

		if (icon != null) {
			icon.paint(gfx, start, y + (height - 10) / 2, 10);
		}

		left(gfx, text, type, start + iconSpace, y + height / 2F, textWidth, argb);
	}

	/** Zeile mit Symbol, wie in Seitenleiste und Pausemenü. */
	public static void row(Gfx gfx, AbstractWidget widget, Icon icon, Component text, boolean selected, boolean highlighted, int argb) {
		int x = widget.getX();
		int y = widget.getY();
		int height = widget.getHeight();

		if (selected || highlighted) {
			gfx.sprite(selected ? "pill" : "hover", x, y, widget.getWidth(), height);
		}

		icon.paint(gfx, x + 6, y + (height - 9) / 2, 9);
		left(gfx, text, Type.NORMAL, x + 20, y + height / 2F, widget.getWidth() - 26, argb);
	}

	/** Reiter der Kopfleiste mit blauem Strich, wenn er gewählt ist oder die Maus darauf steht. */
	public static void tab(Gfx gfx, AbstractWidget widget, Component text, boolean selected, boolean highlighted) {
		int x = widget.getX();
		int y = widget.getY();
		int width = widget.getWidth();
		center(gfx, text, Type.NORMAL, x + width / 2F, y + widget.getHeight() / 2F, width, !widget.active ? OFF : selected || highlighted ? INK : MUTED);

		if (selected || highlighted) {
			gfx.sprite("underline", x + 5, y + widget.getHeight() - 2, width - 10, 1);
		}
	}

	/** Teil eines Umschalters: Der gewählte liegt auf einer hellen Fläche. */
	public static void segment(Gfx gfx, AbstractWidget widget, Component text, boolean selected, boolean highlighted) {
		if (selected) {
			gfx.sprite("pill", widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
		}

		center(gfx, text, Type.NORMAL, widget.getX() + widget.getWidth() / 2F, widget.getY() + widget.getHeight() / 2F,
				widget.getWidth() - 6, !widget.active && !selected ? OFF : selected || highlighted ? INK : MUTED);
	}

	/** Einstellungszeile mit Schalter. */
	public static void toggle(Gfx gfx, AbstractWidget widget, Component text, boolean on, boolean highlighted) {
		int x = widget.getX();
		int y = widget.getY();
		int width = widget.getWidth();
		int height = widget.getHeight();
		gfx.sprite(highlighted ? "field_hover" : "field", x, y, width, height);
		left(gfx, text, Type.NORMAL, x + 7, y + height / 2F, width - 40, widget.active ? INK : OFF);
		gfx.sprite(on ? "switch_on" : "switch_off", x + width - 25, y + (height - 10) / 2, 19, 10);
	}

	/** Kleines Schild, zum Beispiel für den Spielernamen. */
	public static int chip(Gfx gfx, String sprite, Component text, int x, int y, int height, int argb) {
		int width = width(text, Type.SMALL) + 10;
		gfx.sprite(sprite, x, y, width, height);
		left(gfx, text, Type.SMALL, x + 5, y + height / 2F, width, argb);
		return width;
	}

	/** Navira-Zeichen und Schriftzug oben links. Gibt zurück, wo die Reiter beginnen. */
	public static int brand(Gfx gfx, int x, int middle) {
		gfx.image(Gfx.Image.MARK, x, middle - 7, 14, 14);
		return x + 19 + left(gfx, Component.literal("Navira"), Type.HEAD, x + 19, middle, 80, INK);
	}
}
