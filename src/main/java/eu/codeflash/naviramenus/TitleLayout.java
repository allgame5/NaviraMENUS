package eu.codeflash.naviramenus;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelSummary;

/**
 * Die Startseite: oben links die Begrüßung, rechts die Spielfigur am Feuer und unten ein Regal mit Karten.
 * Auf der großen Karte geht es dort weiter, wo man zuletzt gespielt hat.
 */
public final class TitleLayout extends MenuLayout {
	private static final int BAR = 26;
	private static final int MARGIN = 10;

	private static final String VERSION = FabricLoader.getInstance().getModContainer("minecraft")
			.map(minecraft -> minecraft.getMetadata().getVersion().getFriendlyString()).orElse("");

	private enum Part {
		SINGLEPLAYER, MULTIPLAYER, QUIT, CARD, ICON, OTHER, NONE
	}

	private final Map<AbstractWidget, Part> parts = new IdentityHashMap<>();
	private final AbstractWidget play;
	private final AbstractWidget join;
	private final AbstractWidget player;
	/** Aussehen, das der Einzelspieler-Knopf gerade hat. {@code null}: noch keines. */
	private Boolean firstWorld;

	public TitleLayout(Screen screen) {
		super(screen);
		Recent.refresh(this.client);
		this.play = add(Ui.button(Component.translatable("naviramenus.play"), button -> play(), Ui.primary(Icon.PLAY, Ui.Type.HEAD, null)));
		this.join = add(Ui.button(Component.translatable("menu.multiplayer"), button -> join(),
				(gfx, widget, highlighted) -> Ui.soft(Icon.SERVER, Ui.Type.SMALL, widget.getMessage()).paint(gfx, widget, highlighted)));
		this.player = figure(Math.max(90, Math.min(240, shelf() - 26)), 16F);
	}

	private int shelf() {
		return this.screen.height - 14 - SHELF_HEIGHT;
	}

	private void play() {
		LevelSummary world = Recent.world();

		if (world != null) {
			this.client.createWorldOpenFlows().openWorld(world.getLevelId(), () -> Compat.open(current -> this.screen));
		}
	}

	private void join() {
		ServerData server = Recent.server();

		if (server != null) {
			ConnectScreen.startConnecting(this.screen, this.client, ServerAddress.parseString(server.ip), server, false, null);
		}
	}

	@Override
	public void frame(Gfx gfx) {
		AbstractWidget worlds = null;
		AbstractWidget servers = null;
		AbstractWidget quit = null;
		List<AbstractWidget> cards = new ArrayList<>();
		List<AbstractWidget> icons = new ArrayList<>();
		List<AbstractWidget> others = new ArrayList<>();

		for (AbstractWidget widget : foreign()) {
			switch (this.parts.computeIfAbsent(widget, this::identify)) {
				case SINGLEPLAYER -> worlds = widget;
				case MULTIPLAYER -> servers = widget;
				case QUIT -> quit = widget;
				case CARD -> cards.add(widget);
				case ICON -> icons.add(widget);
				case OTHER -> others.add(widget);
				default -> { }
			}
		}

		greeting(gfx);

		if (this.player != null) {
			this.player.setX(Math.round(this.screen.width * 0.72F) - this.player.getWidth() / 2);
			this.player.setY(shelf() + 3 - this.player.getHeight());
		}

		int right = this.screen.width - MARGIN;

		if (quit != null) {
			place(quit, right - 20, 6, 20, 20);
			right -= 23;
		}

		icons.sort((a, b) -> Integer.compare(a.getX(), b.getX()));
		iconsFromRight(icons, right, 6);

		// Knöpfe anderer Mods stehen links über dem Regal.
		int y = shelf() - 6;

		for (int i = others.size() - 1; i >= 0; i--) {
			y -= 20;
			place(others.get(i), MARGIN, y, 120, 20);
			y -= 3;
		}

		shelf(gfx, worlds, servers, cards);
	}

	private void greeting(Gfx gfx) {
		int hour = LocalTime.now().getHour();
		String time = hour < 5 || hour >= 22 ? "night" : hour < 11 ? "morning" : hour < 18 ? "day" : "evening";
		int space = this.screen.width / 2;
		gfx.image(Gfx.Image.MARK, MARGIN + 1, 11, 26, 26);
		Ui.left(gfx, Component.translatable("naviramenus.greeting." + time), Ui.Type.SMALL, MARGIN + 35, 15, space, Ui.INK);
		Ui.left(gfx, Component.literal(this.client.getUser().getName()), Ui.Type.TITLE, MARGIN + 35, 29, space, Ui.WHITE);
		chips(gfx, MARGIN, 44, List.of(Component.literal("Fabric " + VERSION), Component.literal(this.client.getFps() + " FPS")));
	}

	private void shelf(Gfx gfx, AbstractWidget worlds, AbstractWidget servers, List<AbstractWidget> cards) {
		LevelSummary world = Recent.world();
		ServerData server = Recent.server();
		boolean first = world == null;

		if (worlds != null && !Boolean.valueOf(first).equals(this.firstWorld)) {
			// Ohne Welt wird der Knopf von Minecraft zum Hauptknopf, sonst ist er eine Karte wie die anderen.
			Ui.paintWith(worlds, first ? Ui.primary(null, Ui.Type.HEAD, Component.translatable("naviramenus.new_world")) : Ui.card(Icon.WORLD, null, false));
			this.firstWorld = first;
		}

		if (servers != null) {
			cards.add(0, servers);
		}

		if (worlds != null && !first) {
			cards.add(0, worlds);
		}

		int y = shelf();
		int width = this.screen.width - 2 * MARGIN;
		int hero = Math.max(122, Math.min(220, Math.round(width * 0.33F)));
		int inner = hero - 16;
		int x = MARGIN + 8;
		gfx.sprite("card_hero", MARGIN, y, hero, SHELF_HEIGHT);
		Ui.caption(gfx, Component.translatable(first ? "naviramenus.welcome" : "naviramenus.continue"), x, y + 11, inner);
		Ui.left(gfx, first ? Component.translatable("naviramenus.no_world") : Component.literal(world.getLevelName()), Ui.Type.HEAD, x, y + 24, inner, Ui.WHITE);
		Ui.left(gfx, first ? Component.translatable("naviramenus.no_world.hint")
				: world.isHardcore() ? Component.translatable("gameMode.hardcore") : world.getGameMode().getShortDisplayName(), Ui.Type.SMALL, x, y + 35.5F, inner, Ui.MUTED);

		int buttonY = y + SHELF_HEIGHT - 30;
		int main = server == null ? inner : inner * 3 / 5 - 2;

		if (first && worlds != null) {
			hide(this.play);
			place(worlds, x, buttonY, main, 23);
		} else {
			place(this.play, x, buttonY, main, 23);
		}

		this.play.active = !first;
		this.join.active = server != null && (servers == null || servers.active);

		if (server == null) {
			hide(this.join);
		} else {
			this.join.setMessage(Component.literal(server.name));
			place(this.join, x + main + 4, buttonY, inner - main - 4, 23);
		}

		cards(cards, MARGIN + hero + SHELF_GAP, y, width - hero - SHELF_GAP, SHELF_HEIGHT);
	}

	private Part identify(AbstractWidget widget) {
		switch (key(widget)) {
			case "menu.singleplayer":
				return Part.SINGLEPLAYER;
			case "menu.multiplayer":
				Ui.paintWith(widget, Ui.card(Icon.GLOBE, null, false));
				return Part.MULTIPLAYER;
			case "menu.quit":
				Ui.paintWith(widget, Ui.small(Icon.POWER, true));
				return Part.QUIT;
			case "menu.options":
				return card(widget, Icon.SETTINGS, null);
			case "menu.online":
				return card(widget, Icon.CLOUD, Component.translatable("naviramenus.realms"));
			case "modmenu.title":
				return card(widget, Icon.BLOCKS, null);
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
			return card(widget, Icon.USERS, null);
		}

		boolean inColumn = widget.getX() >= middle - 160 && widget.getX() + widget.getWidth() <= middle + 160;
		return inMenu && inColumn && widget.getWidth() >= 60 && widget.getHeight() <= 24 ? Part.OTHER : Part.NONE;
	}

	private static Part card(AbstractWidget widget, Icon icon, Component text) {
		Ui.paintWith(widget, Ui.card(icon, text, false));
		return Part.CARD;
	}
}
