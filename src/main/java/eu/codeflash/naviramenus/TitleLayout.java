package eu.codeflash.naviramenus;

import java.text.DateFormat;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Date;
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
 * Die Startseite, das Gegenstück zur Startseite des Launchers: links die zuletzt gespielte Welt mit Startknopf,
 * rechts die Spielfigur am Feuer und unten Bildkarten.
 */
public final class TitleLayout extends MenuLayout {
	private static final int BAR = 26;

	private static final String VERSION = FabricLoader.getInstance().getModContainer("minecraft")
			.map(minecraft -> minecraft.getMetadata().getVersion().getFriendlyString()).orElse("");

	private enum Part {
		SINGLEPLAYER, MULTIPLAYER, QUIT, CARD, ICON, NONE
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
				(gfx, widget, highlighted) -> Ui.soft(Icon.SERVER, Ui.Type.NORMAL, widget.getMessage()).paint(gfx, widget, highlighted)));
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

		for (AbstractWidget widget : foreign()) {
			switch (this.parts.computeIfAbsent(widget, this::identify)) {
				case SINGLEPLAYER -> worlds = widget;
				case MULTIPLAYER -> servers = widget;
				case QUIT -> quit = widget;
				case CARD -> cards.add(widget);
				case ICON -> icons.add(widget);
				default -> { }
			}
		}

		brand(gfx);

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

		shelf(gfx, worlds, servers, cards);
	}

	private void shelf(Gfx gfx, AbstractWidget worlds, AbstractWidget servers, List<AbstractWidget> cards) {
		LevelSummary world = Recent.world();
		ServerData server = Recent.server();
		boolean first = world == null;

		if (worlds != null && !Boolean.valueOf(first).equals(this.firstWorld)) {
			// Ohne Welt wird der Knopf von Minecraft zum Hauptknopf, sonst ist er eine Karte wie die anderen.
			Ui.paintWith(worlds, first ? Ui.primary(null, Ui.Type.HEAD, Component.translatable("naviramenus.new_world")) : Ui.card("autumn", Icon.WORLD, null));
			this.firstWorld = first;
		}

		if (servers != null) {
			cards.add(0, servers);
		}

		if (worlds != null && !first) {
			cards.add(0, worlds);
		}

		Component note = Component.literal(this.client.getFps() + " FPS");

		if (!first) {
			Component mode = world.isHardcore() ? Component.translatable("gameMode.hardcore") : world.getGameMode().getShortDisplayName();
			note = Component.literal(mode.getString() + " · " + DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(world.getLastPlayed())) + " · " + note.getString());
		}

		int buttons = hero(gfx, shelf(), List.of(Component.literal("Fabric"), Component.literal("Minecraft " + VERSION)),
				first ? Component.translatable("naviramenus.no_world") : Component.literal(world.getLevelName()), greeting(), note);
		AbstractWidget main = first && worlds != null ? worlds : this.play;
		place(main, MARGIN, buttons, 96, 26);

		if (main != this.play) {
			hide(this.play);
		}

		this.play.active = !first;
		this.join.active = server != null && (servers == null || servers.active);

		if (server == null) {
			hide(this.join);
		} else {
			this.join.setMessage(Component.literal(server.name));
			place(this.join, MARGIN + 101, buttons, Math.min(96, Ui.width(this.join.getMessage(), Ui.Type.NORMAL) + 30), 26);
		}

		cards(cards, MARGIN, shelf(), this.screen.width - 2 * MARGIN, SHELF_HEIGHT);
	}

	private Component greeting() {
		int hour = LocalTime.now().getHour();
		String time = hour < 5 || hour >= 22 ? "night" : hour < 11 ? "morning" : hour < 18 ? "day" : "evening";
		return Component.translatable("naviramenus.greeting." + time, this.client.getUser().getName());
	}

	private Part identify(AbstractWidget widget) {
		switch (key(widget)) {
			case "menu.singleplayer":
				return Part.SINGLEPLAYER;
			case "menu.multiplayer":
				Ui.paintWith(widget, Ui.card("bridge", Icon.GLOBE, null));
				return Part.MULTIPLAYER;
			case "menu.quit":
				Ui.paintWith(widget, Ui.small(Icon.POWER, true));
				return Part.QUIT;
			case "menu.options":
				return card(widget, "bamboo", Icon.SETTINGS, null);
			case "menu.online":
				return card(widget, "coral", Icon.CLOUD, Component.translatable("naviramenus.realms"));
			case "modmenu.title":
				return card(widget, "dropper", Icon.BLOCKS, null);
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
			return card(widget, "camp", Icon.USERS, null);
		}

		boolean inColumn = widget.getX() >= middle - 160 && widget.getX() + widget.getWidth() <= middle + 160;
		return inMenu && inColumn && widget.getWidth() >= 60 && widget.getHeight() <= 24 ? card(widget, null, Icon.MORE, null) : Part.NONE;
	}

	private static Part card(AbstractWidget widget, String picture, Icon icon, Component text) {
		Ui.paintWith(widget, Ui.card(picture, icon, text));
		return Part.CARD;
	}
}
