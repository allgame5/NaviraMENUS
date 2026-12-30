package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Ordnet die Knöpfe eines Bildschirms von Minecraft neu an.
 *
 * <p>Es bleiben die Knöpfe von Minecraft und anderen Mods. Sie werden nur verschoben und anders gezeichnet,
 * deshalb funktionieren Tastatur, Vorlesefunktion, Sperren und Tooltips weiter.
 */
public abstract class MenuLayout {
	/** Weit außerhalb des Bildes, denn „visible“ ist nicht in jeder Version zugänglich. */
	private static final int AWAY = -5000;
	/** Raster: Abstand zwischen Elementen, Breite der linken Spalte und Höhe der Leiste oben. */
	protected static final int GAP = 8;
	protected static final int COLUMN = 256;
	protected static final int BAR_TOP = 14;
	protected static final int BAR_HEIGHT = 22;
	protected static final int FOOT = 24;
	/** Höhe des großen Titels samt Knöpfen, die 26 hoch sind. */
	protected static final int HERO_HEIGHT = 93;
	protected static final int MAIN_BUTTON = 26;
	private static final int DIM = 0x8C070A10;
	private static final int PLAIN = 0xA00D121B;
	private static final int DIM_PAUSE = 0x59070A10;
	private static final int DIM_WORLD = 0xB8070A10;

	protected final Screen screen;
	protected final Minecraft client = Minecraft.getInstance();
	private final List<AbstractWidget> own = new ArrayList<>();

	protected MenuLayout(Screen screen) {
		this.screen = screen;
	}

	/** Eigene Elemente, die der Bildschirm noch aufnehmen muss. */
	public final List<AbstractWidget> widgets() {
		return this.own;
	}

	/** Läuft vor jedem Bild, damit auch Knöpfe ihren Platz finden, die andere Mods erst später einfügen. */
	public abstract void frame(Gfx gfx);

	/** Hintergrund aller Menüs außer der Startseite. */
	public static void background(Gfx gfx, Screen screen, int width, int height) {
		if (screen instanceof PauseScreen && screen instanceof MenuView view && view.naviramenus$layout() != null) {
			// Beim Pausieren bleibt die Welt gut zu sehen, nur hinter der linken Spalte wird es dunkler.
			gfx.fill(0, 0, width, height, DIM_PAUSE);
			gfx.sprite("shade", 0, 0, Math.min(width, COLUMN * 3 / 2), height);
			view.naviramenus$layout().frame(gfx);
			return;
		}

		gfx.fill(0, 0, width, height, Minecraft.getInstance().level == null ? DIM : DIM_WORLD);

		if (screen instanceof MenuView view && view.naviramenus$layout() != null) {
			view.naviramenus$layout().frame(gfx);
		} else if (screen.getClass().getName().startsWith("net.minecraft.")) {
			gfx.sprite("panel", 6, 4, width - 12, height - 8);
		} else {
			// Bildschirme anderer Mods nutzen oft die ganze Fläche, ein Rahmen würde sie zerschneiden.
			gfx.fill(0, 0, width, height, PLAIN);
		}
	}

	protected final <T extends AbstractWidget> T add(T widget) {
		this.own.add(widget);
		hide(widget);
		return widget;
	}

	/** Alle Elemente, die nicht von dieser Mod stammen. */
	protected final List<AbstractWidget> foreign() {
		List<AbstractWidget> widgets = new ArrayList<>();

		for (GuiEventListener child : this.screen.children()) {
			if (child instanceof AbstractWidget widget && !this.own.contains(widget)) {
				widgets.add(widget);
			}
		}

		return widgets;
	}

	protected static void place(AbstractWidget widget, int x, int y, int width, int height) {
		widget.setX(x);
		widget.setY(y);
		widget.setWidth(width);
		widget.setHeight(height);
	}

	protected static void hide(AbstractWidget widget) {
		widget.setX(AWAY);
	}

	/** Schlüssel der Beschriftung. Bei „Name: Wert“ zählt der Name. Leer, wenn es keinen gibt. */
	protected static String key(AbstractWidget widget) {
		return widget.getMessage() == null ? "" : key(widget.getMessage());
	}

	private static String key(Component message) {
		if (!(message.getContents() instanceof TranslatableContents contents)) {
			return "";
		}

		if (contents.getKey().equals("options.generic_value") && contents.getArgs().length > 0 && contents.getArgs()[0] instanceof Component name) {
			return key(name);
		}

		return contents.getKey();
	}

	/** Rand rundherum. Auf großen Bildschirmen wird er breiter. */
	public final int margin() {
		return Math.max(14, Math.min(40, this.screen.width / 24));
	}

	/** Breite der linken Spalte, an der sich Titel, Knöpfe und Karten ausrichten. */
	protected final int column() {
		return Math.min(COLUMN, this.screen.width - 2 * margin());
	}

	/** Spielfigur, die sich bewegt. {@code null}, wenn sie abgeschaltet ist oder neben der Spalte kein Platz wäre. */
	protected final AbstractWidget figure() {
		if (!Settings.PLAYER.on() || this.screen.width - 2 * margin() - column() < 110) {
			return null;
		}

		int height = Math.max(90, Math.min(300, this.screen.height - BAR_TOP - BAR_HEIGHT - 12 - FOOT));
		AbstractWidget figure = add(Compat.playerWidget(this.client, Math.round(height * 0.86F), height));
		((AnimatedPlayer) figure).naviramenus$setMotion(new PlayerMotion(16F));
		return figure;
	}

	/** Stellt die Figur mittig in den freien Platz neben der Spalte. */
	protected final void placeFigure(AbstractWidget figure) {
		if (figure != null) {
			AnimatedPlayer.tint(-1);
			figure.setX((margin() + column() + this.screen.width - margin() - figure.getWidth()) / 2);
			figure.setY(this.screen.height - FOOT - figure.getHeight());
		}
	}

	/** Verteilt Elemente gleich breit auf Spalten, mit {@link #GAP} dazwischen. */
	protected static void grid(List<AbstractWidget> widgets, int columns, int x, int y, int width, int height, int gap) {
		for (int i = 0; i < widgets.size(); i++) {
			int left = x + (width + GAP) * (i % columns) / columns;
			int right = x + (width + GAP) * (i % columns + 1) / columns - GAP;
			place(widgets.get(i), left, y + i / columns * (height + gap), right - left, height);
		}
	}

	/**
	 * Der große Titel links, wie auf der Startseite des Launchers: Schilder, Name und eine Zeile dazu.
	 * Gibt zurück, wo die Knöpfe darunter stehen sollen.
	 */
	protected final int hero(Gfx gfx, int y, List<Component> tags, Component title, Component info, int space) {
		int x = margin();

		for (int i = 0; i < tags.size(); i++) {
			x += Ui.chip(gfx, i == 0 ? "tag" : "chip", tags.get(i), x, y, 13, i == 0 ? Ui.WHITE : Ui.INK) + 4;
		}

		Ui.left(gfx, title, Ui.Type.HERO, margin() - 1, y + 30, space, Ui.WHITE);
		Ui.left(gfx, info, Ui.Type.NORMAL, margin(), y + 51, space, 0xCCEEF2FA);
		return y + HERO_HEIGHT - MAIN_BUTTON;
	}

	/** Zeichen und Schriftzug oben links. */
	protected final void brand(Gfx gfx, boolean name) {
		gfx.image(Gfx.Image.MARK, margin(), BAR_TOP + (BAR_HEIGHT - 16) / 2, 16, 16);

		if (name) {
			Ui.left(gfx, Component.literal("Navira"), Ui.Type.HEAD, margin() + 22, BAR_TOP + BAR_HEIGHT / 2F, 60, Ui.INK);
		}
	}

	/** Kleine Knöpfe rechtsbündig in einer gemeinsamen Leiste. Gibt deren linke Kante zurück. */
	protected static int iconsFromRight(Gfx gfx, List<AbstractWidget> icons, int right) {
		if (icons.isEmpty()) {
			return right;
		}

		int width = 4;

		for (AbstractWidget icon : icons) {
			width += icon.getWidth();
		}

		int left = right - width;
		int x = left + 2;
		gfx.sprite("bar", left, BAR_TOP, width, BAR_HEIGHT);

		for (AbstractWidget icon : icons) {
			icon.setX(x);
			icon.setY(BAR_TOP + (BAR_HEIGHT - icon.getHeight()) / 2);
			x += icon.getWidth();
		}

		return left;
	}
}
