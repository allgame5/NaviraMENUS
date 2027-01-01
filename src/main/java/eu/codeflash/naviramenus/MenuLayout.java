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
	static final int FOOT = 24;
	/** Höhe des großen Titels samt Knöpfen, die 26 hoch sind. */
	protected static final int HERO_HEIGHT = 93;
	protected static final int MAIN_BUTTON = 26;
	private static final int DIM = 0xA8070A10;
	private static final int PLAIN = 0xA00D121B;
	private static final int VEIL = 0x660D121B;
	private static final int DIM_PAUSE = 0x59070A10;
	private static final int DIM_WORLD = 0xB8070A10;

	protected final Screen screen;
	protected final Minecraft client = Minecraft.getInstance();
	private final List<AbstractWidget> own = new ArrayList<>();
	private final List<AbstractWidget> inner = new ArrayList<>();
	private static Screen shown;
	/** Seit wann dieser Bildschirm zu sehen ist. Beim Vergrößern des Fensters oder Zurückkehren steht alles sofort. */
	protected long opened;
	/** Wie weit die Leisten oben und die linke Spalte noch von ihrem Platz entfernt sind, 1 bis 0. */
	protected float raised;
	protected float aside;
	protected PlayerMotion motion;

	protected MenuLayout(Screen screen) {
		this.screen = screen;
		this.opened = System.nanoTime() - (shown == screen ? 60_000_000_000L : 0L);
		shown = screen;
	}

	/** Oberkante der Leisten, beim Hereingleiten noch oberhalb des Bildes. */
	protected final int barTop() {
		return BAR_TOP - Math.round(this.raised * (BAR_TOP + 2 * BAR_HEIGHT + 2 * GAP));
	}

	/** Linke Kante der Spalte, beim Hereingleiten noch links vom Bild. */
	protected final int edge() {
		return margin() - Math.round(this.aside * (margin() + column() + 2 * GAP));
	}

	/** Eigene Elemente, die der Bildschirm noch aufnehmen muss. */
	public final List<AbstractWidget> widgets() {
		return this.own;
	}

	/** Elemente, die nur hier im Rollbereich gezeichnet werden. Der Bildschirm gibt ihnen Klicks und Tasten. */
	public final List<AbstractWidget> inner() {
		return this.inner;
	}

	protected final <T extends AbstractWidget> T addInner(T widget) {
		this.inner.add(widget);
		hide(widget);
		return widget;
	}

	/** Mausrad. {@code true}: Die Seite hat sich bewegt. */
	public boolean scroll(double x, double y, double amount) {
		return false;
	}

	/** Beim Schließen eigener Seiten. */
	void close() {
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
			// Volle Fläche statt Rahmen, denn die Knöpfe von Minecraft reichen bis kurz vor den Rand.
			gfx.fill(0, 0, width, height, VEIL);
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
			if (child instanceof AbstractWidget widget && !this.own.contains(widget) && !this.inner.contains(widget)) {
				widgets.add(widget);
			}
		}

		return widgets;
	}

	static void place(AbstractWidget widget, int x, int y, int width, int height) {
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

	static String key(Component message) {
		if (!(message.getContents() instanceof TranslatableContents contents)) {
			return "";
		}

		if (contents.getKey().equals("options.generic_value") && contents.getArgs().length > 0 && contents.getArgs()[0] instanceof Component name) {
			return key(name);
		}

		return contents.getKey();
	}

	/** Rand rundherum. Auf großen Bildschirmen wird er breiter. */
	static int margin(int width) {
		return Math.max(14, Math.min(40, width / 24));
	}

	/** Breite der linken Spalte, an der sich Titel, Knöpfe und Karten ausrichten. */
	static int column(int width) {
		return Math.min(COLUMN, width - 2 * margin(width));
	}

	public final int margin() {
		return margin(this.screen.width);
	}

	protected final int column() {
		return column(this.screen.width);
	}

	/** Dunkle Verläufe, damit Schrift auf dem Bild gut zu lesen ist. */
	static void shades(Gfx gfx, int width, int height) {
		gfx.sprite("shade", 0, 0, width * 5 / 8, height);
		gfx.sprite("shade_down", 0, height * 5 / 8, width, height - height * 5 / 8);
		gfx.sprite("shade_up", 0, 0, width, 64);
	}

	/** Spielfigur, die sich bewegt. {@code null}, wenn sie abgeschaltet ist oder neben der Spalte kein Platz wäre. */
	protected final AbstractWidget figure() {
		if (!Settings.PLAYER.on() || this.screen.width - 2 * margin() - column() < 110) {
			return null;
		}

		AbstractWidget figure = add(Compat.playerWidget(this.client, 20, 20, Wardrobe::worn));
		this.motion = new PlayerMotion(16F);
		this.motion.onClick(LayoutScreen::wardrobe);
		((AnimatedPlayer) figure).naviramenus$setMotion(this.motion);
		return figure;
	}

	/** Höhe der Figur auf einem Bildschirm dieser Größe. */
	static float figureHeight(int height) {
		return Math.max(90F, Math.min(330F, height - BAR_TOP - BAR_HEIGHT - 10F - FOOT));
	}

	/** Stellt die Figur mittig in den freien Platz neben der Spalte. {@code away} schiebt sie nach rechts aus dem Bild. */
	protected final void placeFigure(Gfx gfx, AbstractWidget figure, float away) {
		if (figure != null) {
			float center = (margin() + column() + this.screen.width - margin()) / 2F;
			placeFigure(figure, this.motion, center + away * (this.screen.width - center) * 1.4F, this.screen.height - FOOT, figureHeight(this.screen.height));

			if (figure.isHovered() && away == 0F) {
				Component hint = Component.translatable("naviramenus.wardrobe.open");
				int wide = Ui.width(hint, Ui.Type.SMALL) + 10;
				Ui.chip(gfx, "tag", hint, Math.round(center - wide / 2F), this.screen.height - FOOT - 7, 13, Ui.WHITE);
			}
		}
	}

	/** {@code center} und {@code feet} dürfen zwischen den Pixeln liegen. */
	static void placeFigure(AbstractWidget figure, PlayerMotion motion, float center, float feet, float height) {
		int tall = Math.round(height);
		int wide = Math.round(height * 0.86F);
		float block = height / 2.125F;
		float left = center - wide / 2F;
		float top = feet - tall - motion.lift() * block;
		int x = (int) Math.floor(left);
		int y = (int) Math.floor(top);
		place(figure, x, y, wide, tall);
		motion.shift(left - x, top - y, block);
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
		int left = edge();
		int x = left;

		for (int i = 0; i < tags.size(); i++) {
			x += Ui.chip(gfx, i == 0 ? "tag" : "chip", tags.get(i), x, y, 13, i == 0 ? Ui.WHITE : Ui.INK) + 4;
		}

		Ui.left(gfx, title, Ui.Type.HERO, left - 1, y + 30, space, Ui.WHITE);
		Ui.left(gfx, info, Ui.Type.NORMAL, left, y + 51, space, 0xCCEEF2FA);
		return y + HERO_HEIGHT - MAIN_BUTTON;
	}

	/** Zeichen und Schriftzug oben links. */
	protected final void brand(Gfx gfx, boolean name) {
		// Nach dem Start fliegt das Logo erst noch hierher.
		if (!Start.flying()) {
			gfx.image(Gfx.Image.MARK, margin(), barTop() + (BAR_HEIGHT - 16) / 2, 16, 16);
		}

		if (name) {
			Ui.left(gfx, Component.literal("Navira"), Ui.Type.HEAD, margin() + 22, barTop() + BAR_HEIGHT / 2F, 60, Ui.INK);
		}
	}

	/** Kleine Knöpfe rechtsbündig in einer gemeinsamen Leiste. Gibt deren linke Kante zurück. */
	protected final int iconsFromRight(Gfx gfx, List<AbstractWidget> icons, int right) {
		if (icons.isEmpty()) {
			return right;
		}

		int width = 4;

		for (AbstractWidget icon : icons) {
			width += icon.getWidth();
		}

		int left = right - width;
		int x = left + 2;
		gfx.sprite("bar", left, barTop(), width, BAR_HEIGHT);

		for (AbstractWidget icon : icons) {
			Buttons.bare(icon);
			icon.setX(x);
			icon.setY(barTop() + (BAR_HEIGHT - icon.getHeight()) / 2);
			x += icon.getWidth();
		}

		return left;
	}
}
