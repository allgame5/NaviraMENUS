package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;

/**
 * Die Startseite: links Logo, Hauptknöpfe und eine Reihe kleiner Knöpfe, rechts die Spielfigur.
 *
 * <p>Die Hauptknöpfe sind weiterhin die Knöpfe von Minecraft. Sie werden nur verschoben und anders
 * gezeichnet, deshalb bleiben Tastatur, Vorlesefunktion, Sperren und Tooltips erhalten.
 */
public final class TitleLayout {
	private static final int WIDTH = 216;
	private static final int GAP = 6;
	private static final int HALF = (WIDTH - GAP) / 2;
	private static final int HERO_HEIGHT = 32;
	private static final int TILE_HEIGHT = 26;
	private static final int LOGO_WIDTH = 144;
	private static final int LOGO_HEIGHT = 36;
	private static final int SHADOW_WIDTH = 120;
	private static final int SHADOW_HEIGHT = 24;

	/** Unter dieser Breite stehen die Kacheln mittig und die Figur entfällt. */
	private static final int MIN_WIDTH = 400;
	/** Halbe Breite des Bereichs, in dem Minecraft und Mods ihre Menüknöpfe ablegen. */
	private static final int COLUMN = 160;

	private static final int WHITE = 0xFFFFFFFF;
	private static final int INK = 0xFFEEF2FA;
	private static final int OFF = 0xFF6B7488;

	private static TitleLayout current;

	private enum Tile {
		SINGLEPLAYER, MULTIPLAYER, REALMS, OPTIONS, QUIT, ICON, OTHER
	}

	private final Screen screen;
	private final Minecraft client = Minecraft.getInstance();
	private final List<AbstractWidget> own = new ArrayList<>();
	private final Map<AbstractWidget, Tile> tiles = new IdentityHashMap<>();
	private AbstractWidget player;
	private AbstractWidget appearance;
	private int logoY;

	public TitleLayout(Screen screen) {
		this.screen = screen;
		current = this;

		if (screen.width >= MIN_WIDTH && screen.height >= 200) {
			int height = playerHeight();
			this.player = Compat.playerWidget(this.client, Math.round(height * 0.66F), height);
			this.appearance = Button.builder(Component.translatable("naviramenus.change_appearance"),
							button -> Compat.open(this.client, new SkinCustomizationScreen(screen, this.client.options)))
					.bounds(0, 0, 100, 20)
					.build();
			this.own.add(this.player);
			this.own.add(this.appearance);
		}

		apply();
	}

	/** Eigene Elemente, die der Bildschirm noch aufnehmen muss. */
	public List<AbstractWidget> widgets() {
		return this.own;
	}

	/** Läuft vor jedem Bild, damit auch Knöpfe ihren Platz finden, die andere Mods erst später einfügen. */
	public void apply() {
		List<AbstractWidget> icons = new ArrayList<>();
		List<AbstractWidget> others = new ArrayList<>();
		AbstractWidget[] main = new AbstractWidget[Tile.values().length];

		for (GuiEventListener child : this.screen.children()) {
			if (!(child instanceof AbstractWidget widget) || this.own.contains(widget)) {
				continue;
			}

			Tile tile = this.tiles.get(widget);

			if (tile == null) {
				tile = identify(widget);

				if (tile == null) {
					continue;
				}

				this.tiles.put(widget, tile);
			}

			if (tile == Tile.ICON) {
				icons.add(widget);
			} else if (tile == Tile.OTHER) {
				others.add(widget);
			} else {
				main[tile.ordinal()] = widget;
			}
		}

		AbstractWidget singleplayer = main[Tile.SINGLEPLAYER.ordinal()];
		AbstractWidget multiplayer = main[Tile.MULTIPLAYER.ordinal()];
		AbstractWidget realms = main[Tile.REALMS.ordinal()];
		AbstractWidget options = main[Tile.OPTIONS.ordinal()];
		AbstractWidget quit = main[Tile.QUIT.ordinal()];

		int content = LOGO_HEIGHT + 16
				+ (singleplayer == null ? 0 : HERO_HEIGHT + GAP)
				+ (multiplayer == null && realms == null ? 0 : TILE_HEIGHT + GAP)
				+ others.size() * (20 + 3)
				+ (options == null && quit == null ? 0 : TILE_HEIGHT + GAP)
				+ (icons.isEmpty() ? 0 : 24);
		int x = left();
		int y = Math.max(4, (this.screen.height - 10 - content) / 2);
		this.logoY = y;
		y += LOGO_HEIGHT + 16;

		if (singleplayer != null) {
			place(singleplayer, x, y, WIDTH, HERO_HEIGHT);
			y += HERO_HEIGHT + GAP;
		}

		if (multiplayer != null || realms != null) {
			pair(multiplayer, realms, x, y, TILE_HEIGHT);
			y += TILE_HEIGHT + GAP;
		}

		for (AbstractWidget other : others) {
			place(other, x, y, WIDTH, 20);
			y += 20 + 3;
		}

		if (options != null || quit != null) {
			pair(options, quit, x, y, TILE_HEIGHT);
			y += TILE_HEIGHT + GAP;
		}

		icons.sort((a, b) -> Integer.compare(a.getX(), b.getX()));

		for (int i = 0; i < icons.size(); i++) {
			icons.get(i).setX(x + 24 * i);
			icons.get(i).setY(y);
		}

		if (this.player != null) {
			int top = playerTop();
			this.player.setX(playerX() - this.player.getWidth() / 2);
			this.player.setY(top);
			this.appearance.setX(playerX() - this.appearance.getWidth() / 2);
			this.appearance.setY(top + this.player.getHeight() + 9);
		}
	}

	/** Alles, was hinter den Knöpfen liegt. */
	public void paint(Gfx gfx) {
		gfx.image(Gfx.Image.LOGO, left(), this.logoY, LOGO_WIDTH, LOGO_HEIGHT);

		if (this.player != null) {
			int feet = playerTop() + this.player.getHeight() - 3;
			gfx.image(Gfx.Image.SHADOW, playerX() - SHADOW_WIDTH / 2, feet - SHADOW_HEIGHT / 2, SHADOW_WIDTH, SHADOW_HEIGHT);

			Component name = Component.literal(this.client.getUser().getName());
			gfx.text(name, Math.round(playerX() - this.client.font.width(name) / 2F), playerTop() - 12, 1F, INK);
		}
	}

	/** Zeichnet einen Knopf als Kachel. {@code false}: kein Knopf der Startseite, Minecraft zeichnet ihn selbst. */
	public static boolean paintTile(Object button, Gfx gfx) {
		if (current == null || !(button instanceof AbstractWidget widget)) {
			return false;
		}

		Tile tile = current.tiles.get(widget);

		if (tile == null || tile == Tile.ICON || tile == Tile.OTHER) {
			return false;
		}

		current.paintTile(gfx, tile, widget);
		return true;
	}

	private void paintTile(Gfx gfx, Tile tile, AbstractWidget widget) {
		int x = widget.getX();
		int y = widget.getY();
		boolean hovered = widget.active && (widget.isHovered() || widget.isFocused());
		int ink = widget.active ? WHITE : OFF;

		if (tile == Tile.SINGLEPLAYER) {
			gfx.state(Gfx.Image.HERO, hovered ? 1 : 0, 2, x - 1, y - 1, WIDTH + 2, HERO_HEIGHT + 2);
			label(gfx, tile.ordinal(), widget.getMessage(), x, y, WIDTH, HERO_HEIGHT, 14, 1F, ink);
		} else {
			Component text = tile == Tile.REALMS ? Component.translatable("naviramenus.realms") : widget.getMessage();
			gfx.state(Gfx.Image.TILE, !widget.active ? 2 : hovered ? 1 : 0, 3, x - 1, y - 1, HALF + 2, TILE_HEIGHT + 2);
			label(gfx, tile.ordinal(), text, x, y, HALF, TILE_HEIGHT, 11, 1F, ink);
		}
	}

	/** Symbol und Text, zusammen mittig wie bei den Knöpfen der Website. */
	private void label(Gfx gfx, int icon, Component text, int x, int y, int width, int height, int iconSize, float scale, int argb) {
		int gap = 6;
		int textWidth = Math.max(1, this.client.font.width(text));
		float fitted = Math.min(scale, (float) (width - 20 - iconSize - gap) / textWidth);
		float start = x + (width - iconSize - gap - textWidth * fitted) / 2F;
		gfx.image(Gfx.Image.ICONS, Math.round(start), y + (height - iconSize) / 2, iconSize * icon, 0F, iconSize, iconSize, iconSize * 5, iconSize);
		gfx.text(text, Math.round(start) + iconSize + gap, Math.round(y + height / 2F - 4F * fitted), fitted, argb);
	}

	private Tile identify(AbstractWidget widget) {
		if (widget.getMessage() != null && widget.getMessage().getContents() instanceof TranslatableContents contents) {
			switch (contents.getKey()) {
				case "menu.singleplayer":
					return Tile.SINGLEPLAYER;
				case "menu.multiplayer":
					return Tile.MULTIPLAYER;
				case "menu.online":
					return Tile.REALMS;
				case "menu.options":
					return Tile.OPTIONS;
				case "menu.quit":
					return Tile.QUIT;
				default:
					break;
			}
		}

		int middle = this.screen.width / 2;
		boolean inColumn = widget.getX() >= middle - COLUMN && widget.getX() + widget.getWidth() <= middle + COLUMN;
		boolean inMenu = widget.getY() >= this.screen.height / 4 && widget.getY() < this.screen.height - 12;

		if (!inColumn || !inMenu) {
			return null;
		}

		if (widget.getWidth() <= 24 && widget.getHeight() <= 24) {
			return Tile.ICON;
		}

		return widget.getWidth() >= 90 && widget.getHeight() == 20 ? Tile.OTHER : null;
	}

	private static void pair(AbstractWidget first, AbstractWidget second, int x, int y, int height) {
		if (first != null) {
			place(first, x, y, HALF, height);
		}

		if (second != null) {
			place(second, x + HALF + GAP, y, HALF, height);
		}
	}

	private static void place(AbstractWidget widget, int x, int y, int width, int height) {
		widget.setX(x);
		widget.setY(y);
		widget.setWidth(width);
		widget.setHeight(height);
	}

	private int left() {
		return this.player == null ? (this.screen.width - WIDTH) / 2 : Math.max(20, Math.round(this.screen.width * 0.06F));
	}

	private int playerX() {
		return Math.round(this.screen.width * 0.74F);
	}

	private int playerHeight() {
		return Math.max(90, Math.min(160, this.screen.height - 108));
	}

	private int playerTop() {
		return Math.max(24, (this.screen.height - this.player.getHeight() - 24) / 2 + 2);
	}
}
