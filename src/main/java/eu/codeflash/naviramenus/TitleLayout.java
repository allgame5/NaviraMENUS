package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelSummary;

/** Die Startseite: Kopfleiste mit Reitern, die Spielfigur in der Mitte und unten rechts der Schnellstart. */
public final class TitleLayout extends MenuLayout {
	private static final int BAR = 26;
	private static final int MARGIN = 10;
	private static final int CARD_WIDTH = 160;
	private static final int CARD_HEIGHT = 104;
	private static final int SIDE_WIDTH = 116;
	/** Darunter zeigen die Reiter nur Symbole. */
	private static final int WIDE = 400;
	private static final int SHADOW_WIDTH = 110;
	private static final int SHADOW_HEIGHT = 20;

	private static final String VERSION = FabricLoader.getInstance().getModContainer("minecraft")
			.map(minecraft -> minecraft.getMetadata().getVersion().getFriendlyString()).orElse("");

	/** Bleibt über Bildschirmwechsel hinweg gewählt. */
	private static boolean multiplayer;

	private enum Part {
		SINGLEPLAYER, MULTIPLAYER, QUIT, TAB, ICON, OTHER, NONE
	}

	private final Map<AbstractWidget, Part> parts = new IdentityHashMap<>();
	private final AbstractWidget home;
	private final AbstractWidget chooseWorlds;
	private final AbstractWidget chooseServers;
	private final AbstractWidget play;
	private final AbstractWidget player;

	public TitleLayout(Screen screen) {
		super(screen);
		Recent.refresh(this.client);

		this.home = add(Ui.button(Component.translatable("naviramenus.home"), button -> { },
				(gfx, widget, highlighted) -> Ui.tab(gfx, widget, widget.getMessage(), true, highlighted)));
		this.chooseWorlds = add(mode(false, "menu.singleplayer"));
		this.chooseServers = add(mode(true, "menu.multiplayer"));
		this.play = add(Ui.button(Component.translatable("naviramenus.play"), button -> start(), Ui.primary(Icon.PLAY, Ui.Type.HEAD, null)));

		if (Settings.PLAYER.on()) {
			int height = Math.max(96, Math.min(230, Math.round((screen.height - BAR) * 0.66F)));
			this.player = add(Compat.playerWidget(this.client, Math.round(height * 0.62F), height));
		} else {
			this.player = null;
		}
	}

	private static AbstractWidget mode(boolean server, String key) {
		return Ui.button(Component.translatable(key), button -> multiplayer = server,
				(gfx, widget, highlighted) -> Ui.segment(gfx, widget, widget.getMessage(), multiplayer == server, highlighted));
	}

	private void start() {
		LevelSummary world = Recent.world();
		ServerData server = Recent.server();

		if (!multiplayer && world != null) {
			this.client.createWorldOpenFlows().openWorld(world.getLevelId(), () -> Compat.open(current -> this.screen));
		} else if (multiplayer && server != null) {
			ConnectScreen.startConnecting(this.screen, this.client, ServerAddress.parseString(server.ip), server, false, null);
		}
	}

	@Override
	public void frame(Gfx gfx) {
		AbstractWidget worlds = null;
		AbstractWidget servers = null;
		AbstractWidget quit = null;
		List<AbstractWidget> tabs = new ArrayList<>();
		List<AbstractWidget> icons = new ArrayList<>();
		List<AbstractWidget> others = new ArrayList<>();

		for (AbstractWidget widget : foreign()) {
			switch (this.parts.computeIfAbsent(widget, this::identify)) {
				case SINGLEPLAYER -> worlds = widget;
				case MULTIPLAYER -> servers = widget;
				case QUIT -> quit = widget;
				case TAB -> tabs.add(widget);
				case ICON -> icons.add(widget);
				case OTHER -> others.add(widget);
				default -> { }
			}
		}

		bar(gfx, tabs, icons, quit);
		player(gfx);
		side(gfx, others);
		card(gfx, worlds, servers);
	}

	private void bar(Gfx gfx, List<AbstractWidget> tabs, List<AbstractWidget> icons, AbstractWidget quit) {
		int middle = BAR / 2 + 1;
		int x = Ui.brand(gfx, MARGIN, middle) + 14;
		tabs.add(0, this.home);

		for (AbstractWidget tab : tabs) {
			int width = this.screen.width < WIDE && tab != this.home ? 18 : Ui.width(tabText(tab), Ui.Type.NORMAL) + 12;
			place(tab, x, middle - 10, width, 20);
			x += width;
		}

		int right = this.screen.width - MARGIN + 4;

		if (quit != null) {
			place(quit, right - 20, middle - 10, 20, 20);
			right -= 23;
		}

		icons.sort((a, b) -> Integer.compare(a.getX(), b.getX()));
		iconsFromRight(icons, right, middle - 10);
	}

	private void player(Gfx gfx) {
		if (this.player == null) {
			return;
		}

		int center = playerCenter();
		int top = this.screen.height - 20 - this.player.getHeight();
		this.player.setX(center - this.player.getWidth() / 2);
		this.player.setY(top);
		gfx.image(Gfx.Image.SHADOW, center - SHADOW_WIDTH / 2, top + this.player.getHeight() - 3 - SHADOW_HEIGHT / 2, SHADOW_WIDTH, SHADOW_HEIGHT);
		name(gfx, this.client.getUser().getName(), center, top - 12);
	}

	/** Namensschild über der Figur. */
	static void name(Gfx gfx, String name, int center, int y) {
		Component text = Component.literal(name);
		int width = Ui.width(text, Ui.Type.NORMAL) + 14;
		gfx.sprite("chip", center - width / 2, y - 3, width, 15);
		Ui.center(gfx, text, Ui.Type.NORMAL, center, y + 4.5F, width, Ui.INK);
	}

	private int playerCenter() {
		int left = this.screen.width < WIDE ? MARGIN : MARGIN + SIDE_WIDTH;
		return (left + this.screen.width - MARGIN - CARD_WIDTH) / 2;
	}

	/** Unten links: Version, Bildrate und Knöpfe, die andere Mods mitbringen. */
	private void side(Gfx gfx, List<AbstractWidget> others) {
		int y = this.screen.height - 14 - 18;

		if (this.screen.width >= WIDE) {
			int fps = this.client.getFps();
			gfx.sprite("panel", MARGIN, y, SIDE_WIDTH, 18);
			Icon.GAUGE.paint(gfx, MARGIN + 6, y + 4, 10);
			Ui.left(gfx, Component.literal(fps + " FPS"), Ui.Type.NORMAL, MARGIN + 21, y + 9, 50, Ui.INK);
			Ui.right(gfx, Component.literal(fps <= 0 ? "" : String.format(Locale.getDefault(), "%.1f ms", 1000F / fps)), Ui.Type.SMALL, MARGIN + SIDE_WIDTH - 7, y + 9, 40, Ui.MUTED);
			y -= 17;
			int x = MARGIN + Ui.chip(gfx, "primary", Component.literal("Fabric"), MARGIN, y, 13, Ui.WHITE) + 3;
			Ui.chip(gfx, "chip", Component.literal("Minecraft " + VERSION), x, y, 13, Ui.INK);
			y -= 5;
		}

		for (int i = others.size() - 1; i >= 0; i--) {
			y -= 20;
			place(others.get(i), MARGIN, y, SIDE_WIDTH, 20);
			y -= 3;
		}
	}

	private void card(Gfx gfx, AbstractWidget worlds, AbstractWidget servers) {
		int x = this.screen.width - MARGIN - CARD_WIDTH;
		int y = this.screen.height - 14 - CARD_HEIGHT;
		int inner = CARD_WIDTH - 12;
		gfx.sprite("panel", x, y, CARD_WIDTH, CARD_HEIGHT);
		gfx.sprite("segment", x + 6, y + 6, inner, 18);
		place(this.chooseWorlds, x + 8, y + 8, inner / 2 - 2, 14);
		place(this.chooseServers, x + 6 + inner / 2, y + 8, inner / 2 - 2, 14);

		LevelSummary world = Recent.world();
		ServerData server = Recent.server();
		boolean quick = multiplayer ? server != null : world != null;
		AbstractWidget list = multiplayer ? servers : worlds;
		AbstractWidget unused = multiplayer ? worlds : servers;
		Component title;
		Component detail;

		if (multiplayer) {
			title = quick ? Component.literal(server.name) : Component.translatable("naviramenus.no_server");
			detail = quick ? Component.literal(server.ip) : Component.translatable("naviramenus.no_server.hint");
		} else {
			title = quick ? Component.literal(world.getLevelName()) : Component.translatable("naviramenus.no_world");
			detail = quick ? (world.isHardcore() ? Component.translatable("gameMode.hardcore") : world.getGameMode().getShortDisplayName())
					: Component.translatable("naviramenus.no_world.hint");
		}

		gfx.sprite("tile", x + 6, y + 29, 38, 38);
		(multiplayer ? Icon.GLOBE : Icon.WORLD).paint(gfx, x + 16, y + 39, 18);
		int text = x + 50;
		int space = CARD_WIDTH - 56;
		Ui.left(gfx, title, Ui.Type.HEAD, text, y + 34.5F, space, Ui.INK);
		Ui.left(gfx, detail, Ui.Type.SMALL, text, y + 45, space, Ui.MUTED);

		if (unused != null) {
			hide(unused);
		}

		if (list != null && quick) {
			place(list, text, y + 53, space, 14);
			Ui.paintWith(list, Ui.soft(null, Ui.Type.SMALL, Component.translatable(multiplayer ? "naviramenus.all_servers" : "naviramenus.all_worlds")));
		} else if (list != null) {
			// Noch nichts zum Starten da: Der Knopf von Minecraft führt zur Auswahl oder zur ersten Welt.
			place(list, x + 6, y + 73, inner, 25);
			Ui.paintWith(list, Ui.primary(null, Ui.Type.HEAD, Component.translatable(multiplayer ? "naviramenus.choose_server" : "selectWorld.create")));
		}

		if (quick) {
			place(this.play, x + 6, y + 73, inner, 25);
			this.play.active = list == null || list.active;
		} else {
			hide(this.play);
			this.play.active = false;
		}
	}

	private Component tabText(AbstractWidget tab) {
		return key(tab).equals("menu.online") ? Component.translatable("naviramenus.realms") : Ui.label(tab.getMessage());
	}

	private Part identify(AbstractWidget widget) {
		switch (key(widget)) {
			case "menu.singleplayer":
				return Part.SINGLEPLAYER;
			case "menu.multiplayer":
				return Part.MULTIPLAYER;
			case "menu.quit":
				Ui.paintWith(widget, (gfx, button, highlighted) -> {
					gfx.sprite(highlighted ? "danger_hover" : "chip", button.getX(), button.getY(), button.getWidth(), button.getHeight());
					Icon.POWER.paint(gfx, button.getX() + 5, button.getY() + 5, 10);
				});
				return Part.QUIT;
			case "menu.options":
				return tab(widget, Icon.SETTINGS);
			case "menu.online":
				return tab(widget, Icon.CLOUD);
			case "modmenu.title":
				return tab(widget, Icon.BLOCKS);
			default:
				break;
		}

		if (!(widget instanceof PaintedButton)) {
			return Part.NONE;
		}

		int middle = this.screen.width / 2;
		boolean inMenu = widget.getY() >= this.screen.height / 4 && widget.getY() < this.screen.height - 12;

		if (widget.getWidth() <= 24 && widget.getHeight() <= 24) {
			return inMenu || widget.getY() < BAR ? Part.ICON : Part.NONE;
		}

		if (widget.getY() < BAR && widget.getWidth() <= 110) {
			return tab(widget, Icon.USERS);
		}

		boolean inColumn = widget.getX() >= middle - 160 && widget.getX() + widget.getWidth() <= middle + 160;
		return inMenu && inColumn && widget.getWidth() >= 60 && widget.getHeight() <= 24 ? Part.OTHER : Part.NONE;
	}

	private Part tab(AbstractWidget widget, Icon icon) {
		Ui.paintWith(widget, (gfx, button, highlighted) -> {
			if (this.screen.width >= WIDE) {
				Ui.tab(gfx, button, tabText(button), false, highlighted);
			} else {
				icon.paint(gfx, button.getX() + 4, button.getY() + 5, 10);
			}
		});
		return Part.TAB;
	}
}
