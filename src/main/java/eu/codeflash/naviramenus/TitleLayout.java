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
import net.minecraft.client.gui.screens.CreditsAndAttributionScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelSummary;

/**
 * Die Startseite, das Gegenstück zur Startseite des Launchers: oben die Leiste mit den Bereichen, links die gewählte Welt
 * mit Startknopf, darunter die zuletzt gespielten Welten als Bildkarten, rechts die Spielfigur.
 */
public final class TitleLayout extends MenuLayout {
	private static final int BAR = 26;
	private static final int CARD_HEIGHT = 46;

	private static final String VERSION = FabricLoader.getInstance().getModContainer("minecraft")
			.map(minecraft -> minecraft.getMetadata().getVersion().getFriendlyString()).orElse("");

	private static final String FOOTER = "Minecraft " + VERSION + " · Fabric · " + FabricLoader.getInstance().getAllMods().size() + " Mods";

	private enum Part {
		SINGLEPLAYER, MULTIPLAYER, QUIT, TAB, ICON, NONE
	}

	private final Map<AbstractWidget, Part> parts = new IdentityHashMap<>();
	private final AbstractWidget play;
	private final AbstractWidget player;
	private final AbstractWidget credits;
	private final AbstractWidget news;
	private final MediaCard media;
	private final List<AbstractWidget> cards = new ArrayList<>();
	private List<Recent.Entry> entries = List.of();
	/** Kennung der gewählten Karte. {@code null}: die erste. */
	private String chosen;
	/** Wie weit die Karten noch unter dem Bild sind, 1 bis 0. */
	private float lowered;
	/** Ob der Einzelspieler-Knopf gerade der Hauptknopf ist. {@code null}: noch nicht festgelegt. */
	private Boolean first;

	public TitleLayout(Screen screen) {
		super(screen);
		Join.reset();
		Recent.refresh(this.client);
		this.play = add(Ui.button(Component.translatable("naviramenus.play"), button -> play(), Ui.primary(Icon.PLAY, Ui.Type.HEAD, null)));
		Tone.on(this.play, Tone.LAUNCH);
		this.credits = add(Ui.button(Component.translatable("title.credits"), button -> Compat.open(CreditsAndAttributionScreen::new),
				(gfx, widget, highlighted) -> Ui.left(gfx, widget.getMessage(), Ui.Type.SMALL, widget.getX(), widget.getY() + widget.getHeight() / 2F, widget.getWidth(), faint(highlighted))));

		for (int i = 0; i < Recent.MAX; i++) {
			int index = i;
			this.cards.add(Tone.on(add(Ui.button(Component.empty(), button -> choose(index), (gfx, widget, highlighted) -> paintCard(gfx, widget, index, highlighted))), Tone.SELECT));
		}

		this.news = Tone.on(add(Ui.button(Component.translatable("naviramenus.news"), button -> LayoutScreen.news(), (gfx, widget, highlighted) -> {
			if (!News.items().isEmpty()) {
				headline(gfx, widget, News.items().get(0), highlighted);
			}
		})), Tone.PAGE);
		this.media = new MediaCard(this);
		this.player = figure();
	}

	/** Farbe der Fußzeile, blendet mit der Leiste oben ein. */
	private int faint(boolean highlighted) {
		return (highlighted ? Ui.INK : Ui.MUTED) & 0xFFFFFF | Math.round((highlighted ? 0xFF : 0x99) * (1F - this.raised)) << 24;
	}

	/** Die neueste Meldung als schmale Karte. */
	private static void headline(Gfx gfx, AbstractWidget widget, News.Item item, boolean highlighted) {
		int x = widget.getX();
		int y = widget.getY();
		int width = widget.getWidth();
		gfx.sprite("bar", x, y, width, widget.getHeight());

		if (highlighted) {
			gfx.sprite("pill", x + 2, y + 2, width - 4, widget.getHeight() - 4);
		}

		gfx.sprite("inset", x + 4, y + 4, 24, 24);
		Icon.NEWS.paint(gfx, x + 11, y + 11, 10);
		Ui.left(gfx, Component.literal(NewsLayout.date(item)), Ui.Type.SMALL, x + 33, y + 10, width - 40, Ui.MUTED);
		Ui.left(gfx, MediaCard.shorten(item.title(), Ui.Type.NORMAL, width - 40), Ui.Type.NORMAL, x + 33, y + 21, width - 40, Ui.INK);
	}

	/** Über dem Titel: links die Musik, rechts die News. Fehlt eines, bekommt das andere mehr Platz. */
	private void strip(Gfx gfx, int top, int bottom) {
		boolean room = bottom - top >= MediaCard.HEIGHT + 2 * GAP;
		boolean playing = this.media.visible() && room;
		boolean news = !News.items().isEmpty() && room;
		int y = Math.min(top + GAP + 2, bottom - GAP - MediaCard.HEIGHT);
		int width = column();
		int split = playing && news ? (width - GAP) * 11 / 20 : 0;

		if (playing) {
			this.media.paint(gfx, edge(), y, split == 0 ? Math.min(width, 190) : split);
		} else {
			this.media.hide();
		}

		this.news.active = news;

		if (news) {
			place(this.news, edge() + (split == 0 ? 0 : split + GAP), y, split == 0 ? Math.min(width, 150) : width - GAP - split, MediaCard.HEIGHT);
		} else {
			hide(this.news);
		}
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

		// Während des Übergangs nicht noch einmal starten.
		if (Join.leaving()) {
			return;
		}

		Join.start(entry.name(), Component.translatable(entry.world() != null ? "menu.singleplayer" : "menu.multiplayer"), () -> entry.open(this.client, this.screen));
	}

	private void paintCard(Gfx gfx, AbstractWidget widget, int index, boolean highlighted) {
		if (index < this.entries.size()) {
			Recent.Entry entry = this.entries.get(index);
			Cards.paint(gfx, widget, entry, entry == current(), highlighted);
		}
	}

	@Override
	public void frame(Gfx gfx) {
		this.entries = Recent.entries();

		Join.advance();
		this.opened = Start.later(this.opened);
		// Beim Öffnen gleitet alles nacheinander herein, beim Betreten einer Welt wieder hinaus.
		float left = Ease.in(Join.left());
		this.raised = Math.max(Ease.away(this.opened, 0.05F, 0.55F), left);
		this.aside = Math.max(Ease.away(this.opened, 0.15F, 0.55F), left);
		this.lowered = Math.max(Ease.away(this.opened, 0.25F, 0.6F), left);
		shades(gfx, this.screen.width, this.screen.height);

		if (this.player != null) {
			boolean arriving = Settings.ANIMATIONS.on() && Ease.seconds(this.opened) < 0.75F;
			// Sie kommt von rechts angerannt. Geht es ins Spiel, rennt sie nach rechts los.
			this.motion.run(arriving || Join.leaving(), arriving ? -1 : 1);
			placeFigure(gfx, this.player, Ease.away(this.opened, 0F, 1.2F) * 1.2F);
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
				// Der Hinweis von Mojang bleibt, nur in der kleinen Schrift der Fußzeile.
				hide(widget);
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
			place(quit, right, barTop() + 1, 20, 20);
			icons.add(quit);
		}

		icons.sort((a, b) -> Integer.compare(a.getX(), b.getX()));
		boolean below = bar(gfx, tabs, iconsFromRight(gfx, icons, right));
		int top = below ? BAR_TOP + 2 * BAR_HEIGHT + GAP : BAR_TOP + BAR_HEIGHT;

		content(gfx, empty ? worlds : null, top);
		Ui.left(gfx, Component.literal(FOOTER), Ui.Type.SMALL, margin(), this.screen.height - 6F, 200, faint(false));
		int wide = Math.min(Ui.width(this.credits.getMessage(), Ui.Type.SMALL), Math.max(1, this.screen.width - 2 * margin() - 208));
		place(this.credits, right - wide, this.screen.height - 12, wide, 12);

		if (Start.flying()) {
			Start.land(gfx, this.screen.width, this.screen.height, margin() + 8F, BAR_TOP + BAR_HEIGHT / 2F, 16F);
		}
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
		int y = below ? barTop() + BAR_HEIGHT + GAP : barTop();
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
			grid(this.cards.subList(0, this.entries.size()), Recent.MAX, margin(), cardsTop + Math.round(this.lowered * (this.screen.height - cardsTop + GAP)), column(), CARD_HEIGHT, 0);
		}

		strip(gfx, top, hero);
		int buttons = hero(gfx, hero, tags(entry), entry == null ? Component.translatable("naviramenus.no_world") : entry.name(), info(entry), column());
		this.play.active = entry != null;

		if (entry == null) {
			hide(this.play);

			if (create != null) {
				place(create, edge(), buttons, 110, MAIN_BUTTON);
			}
		} else {
			this.play.setMessage(Component.translatable(entry.world() != null ? "naviramenus.play" : "naviramenus.join"));
			place(this.play, edge(), buttons, 110, MAIN_BUTTON);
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
