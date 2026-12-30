package eu.codeflash.naviramenus;

import java.text.DateFormat;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Date;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import eu.codeflash.naviramenus.map.Walker;
import eu.codeflash.naviramenus.map.WorldMap;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelSummary;

/**
 * Die Startseite, das Gegenstück zur Startseite des Launchers: oben die Leiste mit den Bereichen, links die gewählte Welt
 * mit Startknopf, darunter die zuletzt gespielten. Dahinter ist die gewählte Welt zu sehen, in der die Spielfigur herumläuft.
 */
public final class TitleLayout extends MenuLayout {
	private static final int BAR = 26;
	private static final int CARD_HEIGHT = 46;
	/** Höhe der Vorschau im Verhältnis zur Figur, die darin etwas Luft hat. */
	private static final double FRAME = 2.125D * 0.9375D;
	private static final Gfx.Image[] PICTURES = { Gfx.Image.CARD_1, Gfx.Image.CARD_2, Gfx.Image.CARD_3 };

	private static final String VERSION = FabricLoader.getInstance().getModContainer("minecraft")
			.map(minecraft -> minecraft.getMetadata().getVersion().getFriendlyString()).orElse("");

	private static final String FOOTER = "Minecraft " + VERSION + " · Fabric · " + FabricLoader.getInstance().getAllMods().size() + " Mods";

	private enum Part {
		SINGLEPLAYER, MULTIPLAYER, QUIT, TAB, ICON, NONE
	}

	private final Map<AbstractWidget, Part> parts = new IdentityHashMap<>();
	private final AbstractWidget play;
	private final AbstractWidget player;
	private PlayerMotion motion;
	/** Liegt über der Figur und zeichnet, was vor ihr steht. */
	private final AbstractWidget front;
	/** Ob die gewählte Welt den Hintergrund bildet. Sonst steht rechts die große Figur. */
	private final boolean map;
	private final List<AbstractWidget> cards = new ArrayList<>();
	private List<Recent.Entry> entries = List.of();
	/** Kennung der gewählten Karte. {@code null}: die erste. */
	private String chosen;
	/** Ob der Einzelspieler-Knopf gerade der Hauptknopf ist. {@code null}: noch nicht festgelegt. */
	private Boolean first;

	public TitleLayout(Screen screen) {
		super(screen);
		Recent.refresh(this.client);
		this.play = add(Ui.button(Component.translatable("naviramenus.play"), button -> play(), Ui.primary(Icon.PLAY, Ui.Type.HEAD, null)));

		for (int i = 0; i < Recent.MAX; i++) {
			int index = i;
			this.cards.add(add(Ui.button(Component.empty(), button -> choose(index), (gfx, widget, highlighted) -> paintCard(gfx, widget, index, highlighted))));
		}

		this.map = Settings.MAP.on();
		this.player = this.map ? walkingFigure() : figure();
		this.front = this.map && this.player != null ? add(Ui.button(Component.empty(), button -> { }, (gfx, widget, highlighted) -> WorldMap.paintFront(gfx, this.screen.width, this.screen.height))) : null;
	}

	private Recent.Entry current() {
		for (Recent.Entry entry : this.entries) {
			if (entry.id().equals(this.chosen)) {
				return entry;
			}
		}

		return this.entries.isEmpty() ? null : this.entries.get(0);
	}

	private void choose(int index) {
		if (index < this.entries.size()) {
			this.chosen = this.entries.get(index).id();
		}
	}

	private void play() {
		Recent.Entry entry = current();

		if (entry == null) {
			return;
		}

		if (entry.world() != null) {
			this.client.createWorldOpenFlows().openWorld(entry.world().getLevelId(), () -> Compat.open(current -> this.screen));
		} else {
			ConnectScreen.startConnecting(this.screen, this.client, ServerAddress.parseString(entry.server().ip), entry.server(), false, null);
		}
	}

	private void paintCard(Gfx gfx, AbstractWidget widget, int index, boolean highlighted) {
		if (index < this.entries.size()) {
			Recent.Entry entry = this.entries.get(index);
			int x = widget.getX();
			int y = widget.getY();

			if (!WorldMap.card(gfx, PICTURES[index], place(entry), x, y, widget.getWidth(), widget.getHeight())) {
				gfx.sprite("card", x, y, widget.getWidth(), widget.getHeight());
			}

			Ui.picture(gfx, widget, Ui.Type.NORMAL, entry.name(), entry == current(), highlighted);

			if (entry.server() != null) {
				Icon.SERVER.paint(gfx, x + widget.getWidth() - 16, y + 6, 10);
			}
		}
	}

	@Override
	public void frame(Gfx gfx) {
		this.entries = Recent.entries();

		if (this.map) {
			world(gfx);
		} else {
			placeFigure(this.player);
		}

		AbstractWidget worlds = null;
		AbstractWidget servers = null;
		AbstractWidget quit = null;
		List<AbstractWidget> tabs = new ArrayList<>();
		List<AbstractWidget> icons = new ArrayList<>();

		for (AbstractWidget widget : foreign()) {
			switch (this.parts.computeIfAbsent(widget, this::identify)) {
				case SINGLEPLAYER -> worlds = widget;
				case MULTIPLAYER -> servers = widget;
				case QUIT -> quit = widget;
				case TAB -> tabs.add(widget);
				case ICON -> icons.add(widget);
				default -> { }
			}

			if (key(widget).equals("title.credits")) {
				// Der Hinweis von Mojang bleibt, nur auf einer Linie mit dem übrigen Rand.
				widget.setX(this.screen.width - margin() - widget.getWidth());
				widget.setAlpha(0.5F);
			}
		}

		boolean empty = this.entries.isEmpty();

		if (worlds != null && !Boolean.valueOf(empty).equals(this.first)) {
			// Ohne Welt wird der Knopf von Minecraft zum Hauptknopf, sonst steht er in der Leiste.
			Ui.paintWith(worlds, empty ? Ui.primary(null, Ui.Type.HEAD, Component.translatable("naviramenus.new_world")) : Ui.tab(null));
			this.first = empty;
		}

		if (servers != null) {
			tabs.add(0, servers);
		}

		if (worlds != null && !empty) {
			tabs.add(0, worlds);
		}

		int right = this.screen.width - margin();

		if (quit != null) {
			place(quit, right, BAR_TOP + 1, 20, 20);
			icons.add(quit);
		}

		icons.sort((a, b) -> Integer.compare(a.getX(), b.getX()));
		boolean below = bar(gfx, tabs, iconsFromRight(gfx, icons, right));
		int top = below ? BAR_TOP + 2 * BAR_HEIGHT + GAP : BAR_TOP + BAR_HEIGHT;

		content(gfx, empty ? worlds : null, top);
		Ui.left(gfx, Component.literal(FOOTER), Ui.Type.SMALL, margin(), this.screen.height - 6F, 200, Ui.MUTED & 0xFFFFFF | 0x99000000);
	}

	/** Leiste mit den Bereichen, möglichst in der Bildmitte. {@code true}: Sie brauchte eine eigene Zeile. */
	private boolean bar(Gfx gfx, List<AbstractWidget> tabs, int right) {
		int left = margin() + 16 + GAP;
		int natural = 4;

		for (AbstractWidget tab : tabs) {
			natural += Ui.width(text(tab), Ui.Type.NORMAL) + 14;
		}

		boolean below = right - GAP - left < natural * 3 / 4;
		int space = below ? this.screen.width - 2 * margin() : right - GAP - left;
		int width = Math.min(natural, space);
		int x = below ? margin() : Math.max(left, Math.min((this.screen.width - width) / 2, right - GAP - width));
		int y = below ? BAR_TOP + BAR_HEIGHT + GAP : BAR_TOP;
		brand(gfx, below || x >= margin() + 76);

		if (tabs.isEmpty()) {
			return false;
		}

		gfx.sprite("bar", x, y, width, BAR_HEIGHT);
		float scale = (width - 4F) / (natural - 4F);
		float start = x + 2;

		for (AbstractWidget tab : tabs) {
			float end = start + (Ui.width(text(tab), Ui.Type.NORMAL) + 14) * scale;
			place(tab, Math.round(start), y + 2, Math.round(end) - Math.round(start), BAR_HEIGHT - 4);
			start = end;
		}

		return below;
	}

	private static Component text(AbstractWidget tab) {
		return key(tab).equals("menu.online") ? Component.translatable("naviramenus.realms") : Ui.label(tab.getMessage());
	}

	private void content(Gfx gfx, AbstractWidget create, int top) {
		Recent.Entry entry = current();
		int bottom = this.screen.height - FOOT;
		int cardsTop = bottom - CARD_HEIGHT;
		boolean shelf = entry != null && cardsTop - 14 - HERO_HEIGHT >= top + GAP;
		// Mit Karten sitzt der Titel darüber, ohne Karten in der Mitte.
		int hero = shelf ? cardsTop - Math.min(22, cardsTop - HERO_HEIGHT - top - GAP) - HERO_HEIGHT : (top + bottom - HERO_HEIGHT) / 2;

		for (int i = 0; i < this.cards.size(); i++) {
			AbstractWidget card = this.cards.get(i);
			card.active = shelf && i < this.entries.size();

			if (card.active) {
				card.setMessage(this.entries.get(i).name());
			} else {
				hide(card);
			}
		}

		if (shelf) {
			grid(this.cards.subList(0, this.entries.size()), Recent.MAX, margin(), cardsTop, column(), CARD_HEIGHT, 0);
		}

		int buttons = hero(gfx, hero, tags(entry), entry == null ? Component.translatable("naviramenus.no_world") : entry.name(), info(entry), column());
		this.play.active = entry != null;

		if (entry == null) {
			hide(this.play);

			if (create != null) {
				place(create, margin(), buttons, 110, MAIN_BUTTON);
			}
		} else {
			this.play.setMessage(Component.translatable(entry.world() != null ? "naviramenus.play" : "naviramenus.join"));
			place(this.play, margin(), buttons, 110, MAIN_BUTTON);
		}
	}

	private Component info(Recent.Entry entry) {
		if (entry == null) {
			return greeting();
		}

		if (entry.world() == null) {
			return Component.literal(entry.server().ip);
		}

		return Component.translatable("naviramenus.last_played", DateFormat.getDateInstance(DateFormat.MEDIUM).format(new Date(entry.world().getLastPlayed())));
	}

	private static List<Component> tags(Recent.Entry entry) {
		if (entry == null) {
			return List.of(Component.literal("Fabric"), Component.literal("Minecraft " + VERSION));
		}

		if (entry.world() == null) {
			return List.of(Component.translatable("menu.multiplayer"));
		}

		LevelSummary world = entry.world();
		return List.of(Component.translatable("menu.singleplayer"),
				world.isHardcore() ? Component.translatable("gameMode.hardcore") : world.getGameMode().getShortDisplayName());
	}

	private WorldMap.Place place(Recent.Entry entry) {
		if (entry == null || entry.world() == null) {
			return new WorldMap.Place(entry == null ? "" : entry.id(), 0L, null);
		}

		return new WorldMap.Place(entry.id(), entry.world().getLastPlayed(), this.client.getLevelSource().getBaseDir().resolve(entry.id()));
	}

	private AbstractWidget walkingFigure() {
		if (!Settings.PLAYER.on()) {
			return null;
		}

		AbstractWidget figure = add(Compat.playerWidget(this.client, 20, 40));
		this.motion = new PlayerMotion(WorldMap::walker);
		((AnimatedPlayer) figure).naviramenus$setMotion(this.motion);
		return figure;
	}

	/** Die gewählte Welt im Hintergrund, abgedunkelt hinter der Schrift, und die Figur darin. */
	private void world(Gfx gfx) {
		int width = this.screen.width;
		int height = this.screen.height;
		WorldMap.request(place(current()));
		gfx.sprite("shade", 0, 0, width * 5 / 8, height);
		gfx.sprite("shade_down", 0, height * 5 / 8, width, height - height * 5 / 8);
		gfx.sprite("shade_up", 0, 0, width, 64);

		if (this.player == null) {
			return;
		}

		Walker walker = WorldMap.walker();

		if (walker == null) {
			hide(this.player);
			hide(this.front);
			return;
		}

		if (Settings.MOTION.on()) {
			walker.move();
		}

		WorldMap.Spot spot = WorldMap.spot(width, height);
		int shadow = (int) Math.round(spot.block() * 1.15D);
		gfx.image(Gfx.Image.SHADOW, (int) Math.round(spot.x() - shadow / 2D), (int) Math.round(spot.ground() - shadow / 7D), shadow, Math.max(2, shadow * 2 / 7));
		// Elemente liegen auf ganzen Pixeln. Den Rest gleicht die Figur selbst aus, sonst würde sie ruckeln.
		int size = (int) Math.ceil(spot.block() * FRAME);
		double left = spot.x() - size / 2D;
		double top = spot.y() - size * 0.985D;
		place(this.player, (int) Math.floor(left), (int) Math.floor(top), size, size);
		place(this.front, this.player.getX(), this.player.getY(), size, size);
		this.front.active = false;
		this.motion.shift(left - Math.floor(left), top - Math.floor(top), size / 2.125D);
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
				tab(widget, null);
				return Part.MULTIPLAYER;
			case "menu.quit":
				Ui.paintWith(widget, Ui.small(Icon.POWER, true));
				return Part.QUIT;
			case "menu.options", "modmenu.title":
				return tab(widget, null);
			case "menu.online":
				return tab(widget, text(widget));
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
			return tab(widget, null);
		}

		boolean inColumn = widget.getX() >= middle - 160 && widget.getX() + widget.getWidth() <= middle + 160;
		return inMenu && inColumn && widget.getWidth() >= 60 && widget.getHeight() <= 24 ? tab(widget, null) : Part.NONE;
	}

	private static Part tab(AbstractWidget widget, Component text) {
		Ui.paintWith(widget, Ui.tab(text));
		return Part.TAB;
	}
}
