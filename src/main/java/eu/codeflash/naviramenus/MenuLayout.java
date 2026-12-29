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
	protected static final int SHELF_GAP = 5;
	protected static final int SHELF_HEIGHT = 70;
	private static final int MAX_CARD = 104;
	private static final int HERO_HEIGHT = 104;
	protected static final int MARGIN = 14;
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
			// Beim Pausieren bleibt die Welt gut zu sehen, nur unten wird es für das Regal dunkler.
			gfx.fill(0, 0, width, height, DIM_PAUSE);
			gfx.sprite("shade", 0, height - 150, width, 150);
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

	/** Spielfigur, die sich bewegt. {@code null}, wenn sie abgeschaltet ist. */
	protected final AbstractWidget figure(int height, float yaw) {
		if (!Settings.PLAYER.on()) {
			return null;
		}

		AbstractWidget figure = add(Compat.playerWidget(this.client, Math.round(height * 0.86F), height));
		((AnimatedPlayer) figure).naviramenus$setMotion(new PlayerMotion(yaw));
		return figure;
	}

	/** Karten nebeneinander, gleich breit und linksbündig. */
	protected static void cards(List<AbstractWidget> cards, int x, int y, int space, int height) {
		int count = cards.size();
		int width = Math.min(space, (MAX_CARD + SHELF_GAP) * count - SHELF_GAP);

		for (int i = 0; i < count; i++) {
			int left = x + (width + SHELF_GAP) * i / count;
			place(cards.get(i), left, y, x + (width + SHELF_GAP) * (i + 1) / count - SHELF_GAP - left, height);
		}
	}

	/**
	 * Der große Titel links, wie auf der Startseite des Launchers: Schilder, Name, ein Satz, Knöpfe und eine kleine Zeile.
	 * Gibt zurück, wo die Knöpfe stehen sollen.
	 */
	protected final int hero(Gfx gfx, int shelf, List<Component> tags, Component title, Component sentence, Component note) {
		int space = this.screen.width / 2 - MARGIN;
		int y = 28 + Math.max(0, (shelf - 28 - HERO_HEIGHT) / 2);
		int x = MARGIN;

		for (int i = 0; i < tags.size(); i++) {
			x += Ui.chip(gfx, i == 0 ? "tag" : "chip", tags.get(i), x, y, 13, i == 0 ? Ui.WHITE : Ui.INK) + 4;
		}

		Ui.left(gfx, title, Ui.Type.HERO, MARGIN, y + 30, space, Ui.WHITE);
		Ui.left(gfx, sentence, Ui.Type.NORMAL, MARGIN, y + 50, space, 0xCCEEF2FA);
		Ui.left(gfx, note, Ui.Type.SMALL, MARGIN, y + 99, space, Ui.MUTED);
		return y + 62;
	}

	/** Zeichen und Schriftzug oben links. */
	protected static void brand(Gfx gfx) {
		gfx.image(Gfx.Image.MARK, MARGIN, 7, 16, 16);
		Ui.left(gfx, Component.literal("Navira"), Ui.Type.HEAD, MARGIN + 22, 15, 100, Ui.INK);
	}

	/** Kleine Knöpfe rechtsbündig nebeneinander. Gibt die linke Kante zurück. */
	protected static int iconsFromRight(List<AbstractWidget> icons, int right, int y) {
		int x = right;

		for (int i = icons.size() - 1; i >= 0; i--) {
			AbstractWidget icon = icons.get(i);
			x -= icon.getWidth();
			icon.setX(x);
			icon.setY(y);
			x -= 3;
		}

		return x;
	}
}
