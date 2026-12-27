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
 * Die Startseite: links Logo, Kacheln und eine Leiste mit den kleinen Knöpfen, rechts die Spielfigur.
 *
 * <p>Die Kacheln sind weiterhin die Knöpfe von Minecraft. Sie werden nur verschoben und anders
 * gezeichnet, deshalb bleiben Tastatur, Vorlesefunktion, Sperren und Tooltips erhalten.
 */
public final class TitleLayout {
	private static final int WIDTH = 216;
	private static final int GAP = 6;
	private static final int HALF = (WIDTH - GAP) / 2;
	private static final int HERO_HEIGHT = 46;
	private static final int TILE_HEIGHT = 40;
	private static final int ROW_HEIGHT = 22;
	private static final int LOGO_WIDTH = 120;
	private static final int LOGO_HEIGHT = 30;
	private static final int STAGE_WIDTH = 170;
	private static final int STAGE_HEIGHT = 44;

	/** Unter dieser Breite stehen die Kacheln mittig und die Figur entfällt. */
	private static final int MIN_WIDTH = 400;
	/** Halbe Breite des Bereichs, in dem Minecraft und Mods ihre Menüknöpfe ablegen. */
	private static final int COLUMN = 160;

	private static final int WHITE = 0xFFFFFFFF;
	private static final int INK = 0xFFEEF2FA;
	private static final int MUTED = 0xFFA3AEC4;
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
					.bounds(0, 0, 104, 20)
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

		int content = LOGO_HEIGHT + 12
				+ (singleplayer == null ? 0 : HERO_HEIGHT + GAP)
				+ (multiplayer == null && realms == null ? 0 : TILE_HEIGHT + GAP)
				+ others.size() * (20 + 3)
				+ (options == null && quit == null ? 0 : ROW_HEIGHT + GAP)
				+ (icons.isEmpty() ? 0 : 24);
		int x = left();
		int y = Math.max(4, (this.screen.height - 10 - content) / 2);
		this.logoY = y;
		y += LOGO_HEIGHT + 12;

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
			pair(options, quit, x, y, ROW_HEIGHT);
			y += ROW_HEIGHT + GAP;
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
			this.appearance.setY(top + this.player.getHeight() + 14);
		}
	}

	/** Alles, was hinter den Knöpfen liegt. */
	public void paint(Gfx gfx) {
		gfx.image(Gfx.Image.LOGO, left(), this.logoY, LOGO_WIDTH, LOGO_HEIGHT);

		if (this.player != null) {
			int feet = playerTop() + this.player.getHeight() - 3;
			gfx.image(Gfx.Image.STAGE, playerX() - STAGE_WIDTH / 2, feet - STAGE_HEIGHT / 2, STAGE_WIDTH, STAGE_HEIGHT);

			Component name = Component.literal(this.client.getUser().getName());
			int textWidth = this.client.font.width(name);
			int width = Math.min(200, textWidth + 20);
			gfx.bar(Gfx.Image.PILL, playerX() - width / 2, playerTop() - 20, width, 16, width, 200);
			gfx.text(name, playerX() - textWidth / 2F, playerTop() - 16, 1F, INK);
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
		int state = !widget.active ? 2 : hovered ? 1 : 0;
		int ink = widget.active ? WHITE : OFF;

		switch (tile) {
			case SINGLEPLAYER -> {
				gfx.state(Gfx.Image.HERO, hovered ? 1 : 0, 2, x, y, WIDTH, HERO_HEIGHT);
				icon(gfx, 0, x + 13, y + 13, 20);
				label(gfx, widget.getMessage(), x + 43, y + 11, 1.45F, WIDTH - 72, WHITE);
				label(gfx, Component.translatable("naviramenus.singleplayer"), x + 43, y + 27, 0.95F, WIDTH - 72, 0xFFD5E3FF);
			}
			case MULTIPLAYER -> card(gfx, 1, state, x, y, widget.getMessage(), "naviramenus.multiplayer", ink);
			case REALMS -> card(gfx, 2, state, x, y, Component.translatable("naviramenus.realms"), "naviramenus.realms_subtitle", ink);
			default -> {
				gfx.state(Gfx.Image.ROW, state, 3, x, y, HALF, ROW_HEIGHT);
				icon(gfx, tile == Tile.OPTIONS ? 3 : 4, x + 8, y + 5, 12);
				label(gfx, widget.getMessage(), x + 26, y + 7, 1F, HALF - 32, ink);
			}
		}
	}

	private void card(Gfx gfx, int icon, int state, int x, int y, Component title, String subtitle, int ink) {
		gfx.state(Gfx.Image.TILE, state, 3, x, y, HALF, TILE_HEIGHT);
		icon(gfx, icon, x + 10, y + 12, 16);
		label(gfx, title, x + 34, y + 10, 1.1F, HALF - 40, ink);
		label(gfx, Component.translatable(subtitle), x + 34, y + 22, 0.9F, HALF - 40, ink == OFF ? OFF : MUTED);
	}

	private void label(Gfx gfx, Component text, int x, int y, float scale, int maxWidth, int argb) {
		int width = Math.max(1, this.client.font.width(text));
		gfx.text(text, x, y, Math.min(scale, (float) maxWidth / width), argb);
	}

	private static void icon(Gfx gfx, int index, int x, int y, int size) {
		gfx.image(Gfx.Image.ICONS, x, y, size * index, 0F, size, size, size * 5, size);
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
		return Math.round(this.screen.width * 0.745F);
	}

	private int playerHeight() {
		return Math.max(90, Math.min(160, this.screen.height - 108));
	}

	private int playerTop() {
		return Math.max(24, (this.screen.height - this.player.getHeight() - 24) / 2 + 2);
	}
}
