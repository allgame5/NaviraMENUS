package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.sounds.SoundSource;

/**
 * Die Optionen: links die Bereiche, rechts die Einstellungen mit Erklärung, oben eine Suche über alles.
 * Die Regler und Schalter baut Minecraft selbst. Was Minecraft oder andere Mods sonst noch anbieten, steht links unten.
 */
public final class OptionsLayout extends MenuLayout {
	private static final int MIN_WIDTH = 400;
	private static final int MIN_HEIGHT = 230;
	private static final int SIDE = 118;
	private static final int PAD = 8;
	private static final int ROW = 28;
	private static final int KEY_ROW = 20;
	private static final int TITLE = 22;
	private static final int CONTROL = 108;
	private static final int LINE_HEIGHT = 9;
	private static final int LINE = 0x14FFFFFF;

	private enum Page {
		VIDEO(Icon.MONITOR, "options.video"), SOUND(Icon.VOLUME, "options.sounds"), CONTROLS(Icon.MOUSE, "options.controls"),
		KEYS(Icon.KEYBOARD, "controls.keybinds"), CHAT(Icon.MESSAGE, "options.chat"), ACCESS(Icon.ACCESSIBILITY, "options.accessibility");

		private final Icon icon;
		/** Knopf von Minecraft, den diese Seite ersetzt, zugleich die Beschriftung. */
		private final String key;

		Page(Icon icon, String key) {
			this.icon = icon;
			this.key = key;
		}
	}

	/** Eine Zeile. {@code mapping} nur bei Tasten, {@code control} kann ein Knopf von Minecraft sein. */
	private static final class Row {
		private final Page page;
		private final String section;
		private final Component name;
		private final Component info;
		private final KeyMapping mapping;
		private final OptionInstance<?> option;
		private AbstractWidget control;
		private List<Component> lines = List.of();
		private int wrapped;

		private Row(Page page, String section, Component name, Component info, AbstractWidget control, KeyMapping mapping, OptionInstance<?> option) {
			this.page = page;
			this.section = section;
			this.name = name;
			this.info = info;
			this.control = control;
			this.mapping = mapping;
			this.option = option;
		}

		private int height() {
			return this.mapping == null ? ROW + Math.max(0, this.lines.size() - 1) * LINE_HEIGHT : KEY_ROW;
		}

		/** Bricht die Erklärung um, statt lange Texte winzig zu machen. */
		private void wrap(int space) {
			if (this.info == null || this.wrapped == space) {
				return;
			}

			this.wrapped = space;
			this.lines = new ArrayList<>();

			for (String part : this.info.getString().split("\n")) {
				String rest = part.strip();

				while (!rest.isEmpty()) {
					int end = NewsLayout.fit(rest, space);
					this.lines.add(Component.literal(rest.substring(0, end)));
					rest = rest.substring(end).strip();
				}
			}
		}
	}

	/** Bleibt beim Verlassen und Zurückkehren erhalten. */
	private static Page page = Page.VIDEO;
	private static KeyMapping listening;

	private final List<Row> rows = new ArrayList<>();
	private final Map<Page, AbstractWidget> tabs = new HashMap<>();
	private final List<AbstractWidget> painted = new ArrayList<>();
	private final Map<AbstractWidget, Boolean> usable = new IdentityHashMap<>();
	private final Scroller scroller = new Scroller();
	private final Keyboard keyboard = new Keyboard();
	private final EditBox search;
	private final AbstractWidget design;
	private final AbstractWidget keys;
	private int guiScale;

	private OptionsLayout(Screen screen) {
		super(screen);
		listening = null;
		Options options = this.client.options;
		this.guiScale = options.guiScale().get();

		for (Page each : Page.values()) {
			this.tabs.put(each, Tone.on(add(Ui.button(Ui.label(Component.translatable(each.key)), button -> show(each), (gfx, widget, highlighted) -> item(gfx, widget, each.icon, page == each && query().isEmpty(), highlighted))), Tone.PAGE));
		}

		this.design = add(Ui.button(Component.translatable("naviramenus.design"), button -> LayoutScreen.design(), side(Icon.PALETTE)));
		Tone.on(this.design, Tone.PAGE);

		this.search = new EditBox(this.client.font, 0, 0, 110, 16, Component.translatable("naviramenus.options.search"));
		this.search.setHint(Ui.hint("naviramenus.options.search"));
		this.search.setMaxLength(40);
		this.search.setResponder(text -> this.scroller.top());
		add(this.search);

		this.keys = addInner(Ui.button(Component.translatable("controls.keybinds"), button -> this.keyboard.click(this.client), this.keyboard::paint));
		Tone.on(this.keys, Tone.SELECT);

		video(options);
		for (Settings setting : new Settings[] { Settings.MUSIC, Settings.MUSIC_TITLE, Settings.MUSIC_PAUSE, Settings.MUSIC_COVER, Settings.MUSIC_PROGRESS }) {
			toggle(Page.SOUND, "player", setting.title, setting::on, on -> {
				setting.set(on);
				Settings.save();
			});
		}

		options(Page.SOUND, "volume", Arrays.stream(SoundSource.values()).map(options::getSoundSourceOptionInstance).toArray(OptionInstance<?>[]::new));
		options(Page.SOUND, "playback", options.soundDevice(), options.showSubtitles(), options.directionalAudio());
		more(Page.SOUND, "playback", "sound");
		options(Page.CONTROLS, "mouse", options.sensitivity(), options.mouseWheelSensitivity(), options.discreteMouseScroll());
		more(Page.CONTROLS, "mouse", "controls");
		options(Page.CONTROLS, "movement", options.toggleCrouch(), options.toggleSprint(), options.autoJump(), options.operatorItemsTab());
		options(Page.CHAT, "view", options.chatVisibility(), options.chatColors(), options.chatOpacity(), options.textBackgroundOpacity(), options.backgroundForChatOnly());
		options(Page.CHAT, "size", options.chatScale(), options.chatWidth(), options.chatHeightFocused(), options.chatHeightUnfocused(), options.chatLineSpacing(), options.chatDelay());
		options(Page.CHAT, "behavior", options.chatLinks(), options.chatLinksPrompt(), options.autoSuggestions(), options.hideMatchedNames(), options.onlyShowSecureChat(), options.reducedDebugInfo());
		more(Page.CHAT, "behavior", "chat");
		options(Page.ACCESS, "reading", options.narrator(), options.narratorHotkey(), options.highContrast(), options.menuBackgroundBlurriness(), options.notificationDisplayTime(), options.forceUnicodeFont(), options.japaneseGlyphVariants());
		options(Page.ACCESS, "effects", options.screenEffectScale(), options.fovEffectScale(), options.darknessEffectScale(), options.damageTiltStrength(), options.glintSpeed(), options.glintStrength(), options.hideLightningFlash());
		more(Page.ACCESS, "effects", "access");
		options(Page.ACCESS, "start", options.darkMojangStudiosBackground(), options.hideSplashTexts(), options.panoramaSpeed());
		mappings(options);
	}

	/** {@code null}: Vanilla-Design oder zu wenig Platz, dann bleibt alles wie in Minecraft. */
	public static OptionsLayout create(Screen screen) {
		return !Theme.vanilla() && screen.width >= MIN_WIDTH && screen.height >= MIN_HEIGHT ? new OptionsLayout(screen) : null;
	}

	private void video(Options options) {
		toggle(Page.VIDEO, "display", "naviramenus.boost", Boost::on, on -> {
			Boost.set(on);
			// Die anderen Regler zeigen sonst noch die Werte von vorher.
			refresh();
		});
		options(Page.VIDEO, "display", options.fov(), options.guiScale(), options.gamma(), options.framerateLimit(), options.enableVsync(), options.fullscreen());
		more(Page.VIDEO, "display", "display");
		options(Page.VIDEO, "quality", options.renderDistance(), options.simulationDistance());
		more(Page.VIDEO, "quality", "quality");
		options(Page.VIDEO, "quality", options.cloudStatus(), options.particles(), options.ambientOcclusion(), options.entityShadows(), options.entityDistanceScaling(), options.biomeBlendRadius(), options.prioritizeChunkUpdates());
		options(Page.VIDEO, "play", options.bobView(), options.attackIndicator(), options.mainHand(), options.showAutosaveIndicator());
	}

	/** Ein eigener Schalter zwischen denen von Minecraft. */
	private void toggle(Page page, String section, String key, BooleanSupplier on, Consumer<Boolean> set) {
		Component name = Component.translatable(key);
		AbstractWidget toggle = Ui.button(CommonComponents.optionStatus(name, on.getAsBoolean()), button -> {
			set.accept(!on.getAsBoolean());
			button.setMessage(CommonComponents.optionStatus(name, on.getAsBoolean()));
		}, (gfx, widget, highlighted) -> { });
		OptionRow.compact(toggle);
		Ui.paintWith(toggle, (gfx, widget, highlighted) -> OptionRow.paintCycle(widget, gfx));
		this.rows.add(new Row(page, section, name, info(key), addInner(toggle), null, null));
	}

	/** Regler, deren Wert sich woanders geändert hat, werden durch neue ersetzt. */
	private void refresh() {
		for (Row row : this.rows) {
			if (row.option != null) {
				AbstractWidget fresh = row.option.createButton(this.client.options, 0, 0, CONTROL);

				if (!fresh.getMessage().getString().equals(row.control.getMessage().getString())) {
					OptionRow.compact(fresh);
					row.control = addInner(fresh);
					((MenuView) this.screen).naviramenus$adopt(fresh);
				}
			}
		}
	}

	private void more(Page page, String section, String name) {
		options(page, section, Compat.more(name, this.client.options).toArray(OptionInstance<?>[]::new));
	}

	private void options(Page page, String section, OptionInstance<?>... options) {
		for (OptionInstance<?> option : options) {
			AbstractWidget control = option.createButton(this.client.options, 0, 0, CONTROL);
			OptionRow.compact(control);
			String key = caption(control.getMessage());
			this.rows.add(new Row(page, section, OptionRow.name(control), info(key), addInner(control), null, option));
		}
	}

	private void mappings(Options options) {
		KeyMapping[] sorted = options.keyMappings.clone();
		Arrays.sort(sorted);

		for (KeyMapping mapping : sorted) {
			Component name = Component.translatable(mapping.getName());
			AbstractWidget control = Ui.button(name, button -> listening = mapping, (gfx, widget, highlighted) -> key(gfx, widget, mapping, highlighted));
			this.rows.add(new Row(Page.KEYS, null, name, null, addInner(control), mapping, null));
		}
	}

	/** Übersetzungsschlüssel der Einstellung, auch bei „Name: 50 %“. */
	private static String caption(Component message) {
		if (message.getContents() instanceof TranslatableContents contents) {
			return contents.getArgs().length > 0 && contents.getArgs()[0] instanceof Component name ? caption(name) : contents.getKey();
		}

		return "";
	}

	/** Eigene Erklärung, sonst die von Minecraft, sonst keine. */
	private static Component info(String key) {
		for (String name : new String[] { "naviramenus.info." + key, key + ".info", key + ".tooltip", key + ".description" }) {
			if (Language.getInstance().has(name)) {
				return Component.translatable(name);
			}
		}

		return null;
	}

	private void show(Page next) {
		page = next;
		listening = null;
		this.keyboard.chosen = null;
		this.search.setValue("");
		this.scroller.top();
	}

	private String query() {
		return this.search == null ? "" : this.search.getValue().strip().toLowerCase(Locale.ROOT);
	}

	/** Nächste Taste oder Maustaste für die Belegung. {@code false}: Gerade wird keine gesucht. */
	public static boolean capture(InputConstants.Key key, boolean escape) {
		KeyMapping mapping = listening;

		if (mapping == null) {
			return false;
		}

		listening = null;
		// Wie in Minecraft: Esc nimmt die Taste weg.
		mapping.setKey(escape ? InputConstants.UNKNOWN : key);
		KeyMapping.resetMapping();
		net.minecraft.client.Minecraft.getInstance().options.save();
		Tone.SELECT.play();
		return true;
	}

	@Override
	public boolean scroll(double x, double y, double amount) {
		return this.scroller.scroll(x, y, amount);
	}

	private static PaintedButton.Painter side(Icon icon) {
		return (gfx, widget, highlighted) -> item(gfx, widget, icon, false, highlighted);
	}

	/** Eintrag links: Symbol und Name, der gewählte liegt auf einer hellen Fläche mit Strich in der Designfarbe. */
	private static void item(Gfx gfx, AbstractWidget widget, Icon icon, boolean selected, boolean highlighted) {
		int x = widget.getX();
		int y = widget.getY();
		int height = widget.getHeight();

		if (selected || highlighted) {
			gfx.sprite("pill", x, y, widget.getWidth(), height);
		}

		if (selected) {
			gfx.sprite("bar_fill", x, y + 3, 2, height - 6);
		}

		int ink = selected || highlighted ? Ui.INK : Ui.MUTED;
		icon.paint(gfx, x + 7, y + (height - 9) / 2, 9, ink);
		Ui.left(gfx, Ui.label(widget.getMessage()), Ui.Type.NORMAL, x + 21, y + height / 2F, widget.getWidth() - 25, ink);
	}

	private void key(Gfx gfx, AbstractWidget widget, KeyMapping mapping, boolean highlighted) {
		boolean waiting = listening == mapping;
		boolean clash = this.keyboard.clashes(mapping);
		gfx.sprite(waiting ? "primary" : clash ? "danger" : highlighted ? "field_hover" : "field", widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
		Component text = waiting ? Component.translatable("naviramenus.options.press") : mapping.getTranslatedKeyMessage();
		Ui.center(gfx, text, Ui.Type.SMALL, widget.getX() + widget.getWidth() / 2F, widget.getY() + widget.getHeight() / 2F, widget.getWidth() - 10,
				waiting ? Ui.WHITE : clash ? Ui.DANGER : mapping.isUnbound() ? Ui.OFF : Ui.INK);
	}

	private List<Row> visible() {
		String query = query();
		List<Row> list = new ArrayList<>();

		for (Row row : this.rows) {
			boolean match = query.isEmpty() ? row.page == page : row.name.getString().toLowerCase(Locale.ROOT).contains(query)
					|| row.info != null && row.info.getString().toLowerCase(Locale.ROOT).contains(query);

			if (match && query.isEmpty() && page == Page.KEYS && this.keyboard.chosen != null) {
				match = row.mapping.saveString().equals(this.keyboard.chosen);
			}

			if (match) {
				list.add(row);
			}
		}

		return list;
	}

	private Component heading(Row row) {
		if (row.mapping != null) {
			return Compat.category(row.mapping);
		}

		return Component.translatable("naviramenus.section." + row.section);
	}

	@Override
	public void frame(Gfx gfx) {
		int width = Math.min(this.screen.width - 24, 660);
		int height = this.screen.height - 20;
		int left = (this.screen.width - width) / 2;
		int top = 10;
		gfx.sprite("panel", left, top, width, height);
		gfx.fill(left + SIDE, top + 1, left + SIDE + 1, top + height - 1, LINE);
		gfx.image(Gfx.Image.MARK, left + PAD + 4, top + 8, 12, 12);
		Ui.left(gfx, Component.translatable("options.title"), Ui.Type.HEAD, left + PAD + 22, top + 14, SIDE - 36, Ui.INK);
		sidebar(left + PAD, top + 26, SIDE - 2 * PAD, top + height - PAD);
		content(gfx, left + SIDE + PAD + 2, top, width - SIDE - 2 * PAD - 8, height);
		scale();
	}

	private void sidebar(int x, int y, int width, int bottom) {
		List<AbstractWidget> items = new ArrayList<>();

		for (Page each : Page.values()) {
			items.add(this.tabs.get(each));
		}

		items.add(this.design);
		AbstractWidget done = null;
		AbstractWidget lock = null;
		AbstractWidget difficulty = null;

		for (AbstractWidget widget : foreign()) {
			String key = key(widget);

			if (key.equals("gui.done")) {
				done = widget;
			} else if (widget instanceof CycleButton<?>) {
				difficulty = widget;
			} else if (widget.getWidth() <= 20 && widget.getHeight() <= 20) {
				lock = widget;
			} else if (!(widget instanceof PaintedButton) || Arrays.stream(Page.values()).anyMatch(each -> each.key.equals(key))) {
				hide(widget);
			} else {
				if (!this.painted.contains(widget)) {
					this.painted.add(widget);
					Ui.paintWith(widget, side(icon(key)));
					Tone.on(widget, Tone.PAGE);
				}

				items.add(widget);
			}
		}

		int foot = 20 + (difficulty == null ? 0 : 20);
		int size = Math.max(11, Math.min(17, (bottom - y - foot) / items.size()));

		for (AbstractWidget item : items) {
			place(item, x, y, width, size - 1);
			y += size;
		}

		if (difficulty != null) {
			int space = lock == null ? 0 : 20;
			place(difficulty, x, bottom - 38, width - space, 17);

			if (lock != null) {
				lock.setX(x + width - 18);
				lock.setY(bottom - 39);
			}
		} else if (lock != null) {
			hide(lock);
		}

		if (done != null) {
			place(done, x, bottom - 18, width, 18);
		}
	}

	private static Icon icon(String key) {
		return switch (key) {
			case "options.skinCustomisation" -> Icon.SHIRT;
			case "options.language" -> Icon.LANGUAGES;
			case "options.resourcepack" -> Icon.PACKAGE;
			case "options.online" -> Icon.GLOBE;
			case "options.telemetry" -> Icon.CHART;
			case "options.credits_and_attribution" -> Icon.INFO;
			case "options.worldOptions.button" -> Icon.WORLD;
			default -> Icon.MORE;
		};
	}

	private void content(Gfx gfx, int x, int top, int width, int height) {
		String query = query();
		Component title = query.isEmpty() ? Ui.label(Component.translatable(page.key)) : Component.translatable("naviramenus.options.results");
		Ui.left(gfx, title, Ui.Type.TITLE, x, top + 15, width - 124, Ui.INK);
		place(this.search, x + width - 112, top + 7, 112, 16);

		List<Row> rows = visible();
		boolean board = query.isEmpty() && page == Page.KEYS;
		int keyboardHeight = board ? this.keyboard.height(width) + 18 : 0;
		int total = keyboardHeight;
		Component before = null;

		for (Row row : rows) {
			row.wrap(width - CONTROL - 26);
			Component heading = heading(row);
			total += row.height() + (heading.equals(before) ? 0 : TITLE);
			before = heading;
		}

		int from = top + 30;
		this.scroller.area(x, from, width, height - 30 - PAD, total);
		this.inner().forEach(widget -> {
			this.usable.putIfAbsent(widget, widget.active);
			hide(widget);
		});
		Set<AbstractWidget> shown = new HashSet<>();

		if (board) {
			this.keyboard.prepare(this.client.options.keyMappings);
			place(this.keys, x, this.scroller.start(), width, this.keyboard.height(width));
			shown.add(this.keys);
		}

		this.scroller.paint(gfx, () -> list(gfx, rows, x, this.scroller.start() + keyboardHeight, width, shown), inner());
		// Was gerade nicht zu sehen ist, soll auch die Tabulatortaste überspringen.
		inner().forEach(widget -> widget.active = shown.contains(widget) && this.usable.get(widget));

		if (rows.isEmpty()) {
			Ui.center(gfx, Component.translatable("naviramenus.options.nothing"), Ui.Type.NORMAL, x + width / 2F, top + height / 2F, width, Ui.MUTED);
		}
	}

	private void list(Gfx gfx, List<Row> rows, int x, int y, int width, Set<AbstractWidget> shown) {
		if (!rows.isEmpty() && rows.get(0).page == Page.KEYS && query().isEmpty()) {
			this.keyboard.legend(gfx, x, y - 10, width);
		}

		for (int i = 0; i < rows.size(); i++) {
			Row row = rows.get(i);
			Component heading = heading(row);

			if (i == 0 || !heading.equals(heading(rows.get(i - 1)))) {
				int end = i;
				int tall = 0;

				while (end < rows.size() && heading(rows.get(end)).equals(heading)) {
					tall += rows.get(end++).height();
				}

				if (this.scroller.shows(y, TITLE + tall)) {
					Ui.left(gfx, heading, Ui.Type.HEAD, x + 1, y + TITLE / 2F + 1, width, Ui.INK);
					gfx.sprite("soft_off", x, y + TITLE - 2, width, tall + 2);
				}

				y += TITLE;
			} else if (this.scroller.shows(y, 1)) {
				gfx.fill(x + 8, y - 1, x + width - 8, y, LINE);
			}

			if (this.scroller.shows(y, row.height())) {
				row(gfx, row, x, y, width);
				shown.add(row.control);
			}

			y += row.height();
		}
	}

	private void row(Gfx gfx, Row row, int x, int y, int width) {
		int height = row.height();
		int space = width - CONTROL - 26;
		float middle = y + height / 2F - 1;

		if (row.info == null) {
			Ui.left(gfx, row.name, Ui.Type.NORMAL, x + 9, middle, space, Ui.INK);
		} else {
			float line = y + 8;
			Ui.left(gfx, row.name, Ui.Type.NORMAL, x + 9, line, space, Ui.INK);
			line += 11;

			for (Component each : row.lines) {
				Ui.left(gfx, each, Ui.Type.SMALL, x + 9, line, space, Ui.MUTED);
				line += LINE_HEIGHT;
			}
		}

		int tall = row.mapping == null ? 16 : 14;
		int right = x + width - 9;
		boolean slider = row.control instanceof AbstractSliderButton;
		place(row.control, right - CONTROL, y + (height - tall) / 2 - 1, slider ? CONTROL - OptionRow.VALUE : CONTROL, tall);
	}

	/** Eine neue GUI-Größe gilt sofort, aber erst nach dem Loslassen der Maus. */
	private void scale() {
		int now = this.client.options.guiScale().get();

		if (now != this.guiScale) {
			this.guiScale = now;
			this.client.execute(() -> Compat.resize(this.client));
		}
	}
}
