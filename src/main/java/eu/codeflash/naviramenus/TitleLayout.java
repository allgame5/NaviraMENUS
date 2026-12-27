package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.network.chat.Component;

/** Schiebt das Hauptmenü nach links unter das Navira-Logo und zeigt rechts eine Karte mit der Spielfigur. */
public final class TitleLayout {
	/** Unter dieser Breite bleibt alles mittig wie in Vanilla. */
	private static final int MIN_WIDTH = 400;
	/** Halbe Breite der Vanilla-Spalte samt der kleinen Knöpfe daneben. */
	private static final int COLUMN = 160;
	private static final int CARD_WIDTH = 128;
	private static final int CARD_HEIGHT = 168;
	private static final int LOGO_WIDTH = 160;
	private static final int LOGO_HEIGHT = 40;

	private final Screen screen;
	private final List<AbstractWidget> own = new ArrayList<>();
	private final Map<AbstractWidget, Integer> placed = new IdentityHashMap<>();
	private AbstractWidget player;
	private AbstractWidget name;
	private AbstractWidget appearance;

	public TitleLayout(Screen screen) {
		this.screen = screen;

		if (screen.width < MIN_WIDTH || screen.height < CARD_HEIGHT + 30 || cardX() < centerX(screen.width) + 128) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		this.player = Compat.playerWidget(client, 70, 106);
		this.name = new StringWidget(Component.literal(client.getUser().getName()), client.font);
		this.appearance = Button.builder(Component.translatable("naviramenus.change_appearance"),
						button -> Compat.open(client, new SkinCustomizationScreen(screen, client.options)))
				.bounds(0, 0, CARD_WIDTH - 16, 18)
				.build();
		this.own.add(this.player);
		this.own.add(this.name);
		this.own.add(this.appearance);
		apply();
	}

	/** Mitte der Menüspalte bei gegebener Bildschirmbreite. */
	public static int centerX(int screenWidth) {
		return screenWidth < MIN_WIDTH ? screenWidth / 2 : Math.max(136, Math.round(screenWidth * 0.265F));
	}

	/** Eigene Elemente, die der Bildschirm noch aufnehmen muss. */
	public List<AbstractWidget> widgets() {
		return this.own;
	}

	/** Logo über der Menüspalte und die Glaskarte hinter der Spielfigur. */
	public void paint(Gfx gfx) {
		int left = centerX(this.screen.width) - 100;
		gfx.image(Gfx.Image.LOGO, left, Math.max(8, this.screen.height / 4 - 12), LOGO_WIDTH, LOGO_HEIGHT);

		if (this.player != null) {
			gfx.image(Gfx.Image.CARD, cardX(), cardY(), CARD_WIDTH, CARD_HEIGHT);
		}
	}

	/**
	 * Läuft vor jedem Bild, damit auch Knöpfe mitwandern, die andere Mods
	 * (z. B. Mod Menu) erst nachträglich einfügen oder verschieben.
	 */
	public void apply() {
		int middle = this.screen.width / 2;
		int shift = centerX(this.screen.width) - middle;

		if (shift != 0) {
			for (GuiEventListener child : this.screen.children()) {
				if (child instanceof AbstractWidget widget && !this.own.contains(widget)) {
					shift(widget, middle, shift);
				}
			}
		}

		if (this.player != null) {
			int x = cardX() + CARD_WIDTH / 2;
			int y = cardY();
			center(this.name, x, y + 10);
			center(this.player, x, y + 26);
			center(this.appearance, x, y + CARD_HEIGHT - 26);
		}
	}

	private void shift(AbstractWidget widget, int middle, int shift) {
		Integer last = this.placed.get(widget);
		int x = widget.getX();

		if (last != null && last == x) {
			return;
		}

		boolean inColumn = x >= middle - COLUMN && x + widget.getWidth() <= middle + COLUMN;
		boolean footer = widget.getY() >= this.screen.height - 12;

		if (inColumn && !footer) {
			widget.setX(x + shift);
			this.placed.put(widget, x + shift);
		}
	}

	private int cardX() {
		return Math.min(Math.round(this.screen.width * 0.79F) - CARD_WIDTH / 2, this.screen.width - CARD_WIDTH - 12);
	}

	private int cardY() {
		return (this.screen.height - CARD_HEIGHT) / 2;
	}

	private static void center(AbstractWidget widget, int x, int y) {
		widget.setX(x - widget.getWidth() / 2);
		widget.setY(y);
	}
}
