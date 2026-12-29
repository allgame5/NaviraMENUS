package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BooleanSupplier;

import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.sounds.SoundSource;

/**
 * Die Optionen: oben die Bereiche als Umschalter, darunter die wichtigsten Einstellungen, rechts der Schnellzugriff.
 *
 * <p>Unter jedem Bereich führt der Knopf von Minecraft weiter zum vollständigen Bildschirm. So bleiben auch
 * die Seiten anderer Mods erreichbar, etwa die Grafikeinstellungen von Sodium.
 */
public final class OptionsLayout extends MenuLayout {
	private static final int MIN_WIDTH = 400;
	private static final int MIN_HEIGHT = 226;
	private static final int MAX_WIDTH = 720;
	private static final int MAX_HEIGHT = 330;
	private static final int QUICK = 104;
	private static final int TABS = 32;
	private static final int PAD = 8;
	private static final int GAP = 6;

	private enum Section {
		GENERAL(Icon.SETTINGS, null), VIDEO(Icon.MONITOR, "options.video"), SOUND(Icon.VOLUME, "options.sounds"),
		CONTROLS(Icon.KEYBOARD, "options.controls"), CHAT(Icon.MESSAGE, "options.chat"),
		ACCESSIBILITY(Icon.ACCESSIBILITY, "options.accessibility"), INTERFACE(Icon.PALETTE, null);

		private final Icon icon;
		/** Knopf von Minecraft, der alle Einstellungen dieses Bereichs öffnet. */
		private final String full;

		Section(Icon icon, String full) {
			this.icon = icon;
			this.full = full;
		}

		private Component title() {
			return Component.translatable("naviramenus.options." + name().toLowerCase(java.util.Locale.ROOT));
		}
	}

	/** Bleibt gewählt, wenn man aus einem Unterbildschirm zurückkommt. */
	private static Section selected = Section.GENERAL;

	private final Map<Section, AbstractWidget> sections = new EnumMap<>(Section.class);
	private final Map<Section, List<AbstractWidget>> settings = new EnumMap<>(Section.class);
	private final Map<AbstractWidget, String> keys = new IdentityHashMap<>();
	/** Erst beim Verlassen übernommen, weil Minecraft dafür alle Texturen neu lädt. */
	private final Map<Pack, Boolean> packs = new EnumMap<>(Pack.class);

	private OptionsLayout(Screen screen) {
		super(screen);

		for (Section section : Section.values()) {
			this.sections.put(section, add(Ui.button(section.title(), button -> selected = section,
					(gfx, widget, highlighted) -> Ui.tile(gfx, widget, section.icon, widget.getMessage(), selected == section, highlighted, true))));
			this.settings.put(section, new ArrayList<>());
		}

		Options options = this.client.options;
		options(Section.GENERAL, options.sensitivity(), options.gamma(), options.mainHand(), options.autoJump(), options.showSubtitles(),
				options.showAutosaveIndicator(), options.attackIndicator(), options.bobView());
		options(Section.VIDEO, options.renderDistance(), options.simulationDistance(), options.framerateLimit(), options.entityDistanceScaling(),
				options.enableVsync(), options.fullscreen(), options.cloudStatus(), options.particles(), options.entityShadows(),
				options.ambientOcclusion(), options.biomeBlendRadius());

		for (SoundSource source : SoundSource.values()) {
			options(Section.SOUND, options.getSoundSourceOptionInstance(source));
		}

		options(Section.SOUND, options.soundDevice(), options.directionalAudio());
		options(Section.CONTROLS, options.toggleCrouch(), options.toggleSprint(), options.mouseWheelSensitivity(), options.discreteMouseScroll(),
				options.operatorItemsTab());
		options(Section.CHAT, options.chatVisibility(), options.chatColors(), options.chatLinks(), options.chatLinksPrompt(), options.chatOpacity(),
				options.textBackgroundOpacity(), options.chatScale(), options.chatLineSpacing(), options.chatDelay(), options.chatWidth(),
				options.chatHeightFocused(), options.chatHeightUnfocused(), options.autoSuggestions(), options.hideMatchedNames());
		options(Section.ACCESSIBILITY, options.narrator(), options.highContrast(), options.menuBackgroundBlurriness(), options.notificationDisplayTime(),
				options.screenEffectScale(), options.fovEffectScale(), options.darknessEffectScale(), options.damageTiltStrength(),
				options.glintSpeed(), options.glintStrength(), options.hideLightningFlash(), options.darkMojangStudiosBackground());

		for (Settings setting : Settings.values()) {
			toggle(setting.title, setting::on, () -> setting.set(!setting.on()));
		}

		for (Pack pack : Pack.values()) {
			this.packs.put(pack, pack.selected());
			toggle(pack.title, () -> this.packs.get(pack), () -> this.packs.put(pack, !this.packs.get(pack)));
		}
	}

	/** {@code null}, wenn das Fenster zu klein ist. Dann bleibt die Anordnung von Minecraft. */
	public static OptionsLayout create(Screen screen) {
		return screen.width >= MIN_WIDTH && screen.height >= MIN_HEIGHT ? new OptionsLayout(screen) : null;
	}

	private void options(Section section, OptionInstance<?>... options) {
		for (OptionInstance<?> option : options) {
			this.settings.get(section).add(add(option.createButton(this.client.options, 0, 0, 150)));
		}
	}

	private void toggle(String key, BooleanSupplier state, Runnable flip) {
		Component name = Component.translatable(key);
		this.settings.get(Section.INTERFACE).add(add(Ui.button(CommonComponents.optionStatus(name, state.getAsBoolean()), button -> {
			flip.run();
			button.setMessage(CommonComponents.optionStatus(name, state.getAsBoolean()));
		}, (gfx, widget, highlighted) -> Ui.toggle(gfx, widget, name, state.getAsBoolean(), highlighted))));
	}

	@Override
	public void frame(Gfx gfx) {
		int width = Math.min(MAX_WIDTH, this.screen.width - 16);
		int height = Math.min(MAX_HEIGHT, this.screen.height - 12);
		int x = (this.screen.width - width) / 2;
		int y = (this.screen.height - height) / 2;
		int left = x + PAD;
		int inner = width - 2 * PAD;

		AbstractWidget done = null;
		AbstractWidget lock = null;
		AbstractWidget full = null;
		List<AbstractWidget> links = new ArrayList<>();
		List<AbstractWidget> general = new ArrayList<>();

		for (AbstractWidget widget : foreign()) {
			String key = this.keys.computeIfAbsent(widget, MenuLayout::key);
			Section section = section(key);

			if (key.equals("gui.done")) {
				done = widget;
			} else if (key.equals("options.title")) {
				hide(widget);
			} else if (section != null) {
				if (section == selected) {
					full = widget;
				} else {
					hide(widget);
				}
			} else if (key.equals("options.fov") || key.equals("options.difficulty")) {
				general.add(widget);
			} else if (widget.getWidth() <= 24) {
				lock = widget;
			} else if (widget instanceof PaintedButton) {
				links.add(widget);
			} else {
				hide(widget);
			}
		}

		gfx.sprite("panel", x, y, width, height);
		Ui.left(gfx, Component.translatable("options.title"), Ui.Type.TITLE, left + 2, y + 17, inner - 100, Ui.INK);

		if (done != null) {
			Ui.paintWith(done, Ui.primary(null, Ui.Type.NORMAL, null));
			place(done, left + inner - 68, y + PAD, 68, 18);
		}

		int top = y + PAD + 24;
		int count = Section.values().length;
		gfx.sprite("segment", left, top, inner, TABS);

		for (Section section : Section.values()) {
			int from = left + 2 + (inner - 4) * section.ordinal() / count;
			place(this.sections.get(section), from, top + 2, left + 2 + (inner - 4) * (section.ordinal() + 1) / count - from, TABS - 4);
		}

		top += TABS + 7;
		quick(gfx, links, left + inner - QUICK, top, y + height - PAD);
		content(gfx, general, lock, full, left, top, inner - QUICK - 9, y + height - PAD);
	}

	/** Knöpfe, die einen eigenen Bildschirm öffnen, als Kacheln in zwei Spalten. */
	private void quick(Gfx gfx, List<AbstractWidget> links, int x, int y, int bottom) {
		gfx.fill(x - 5, y, x - 4, bottom, 0x16FFFFFF);
		Ui.left(gfx, Component.translatable("naviramenus.options.quick"), Ui.Type.SMALL, x + 1, y + 4, QUICK, Ui.OFF);
		int rows = Math.max(1, (links.size() + 1) / 2);
		int step = Math.min(38, (bottom - y - 12 + 4) / rows);

		for (int i = 0; i < links.size(); i++) {
			AbstractWidget link = links.get(i);
			boolean wide = i == links.size() - 1 && i % 2 == 0;
			Ui.paintWith(link, linkPainter(this.keys.get(link)));
			place(link, x + i % 2 * (QUICK / 2 + 2), y + 12 + i / 2 * step, wide ? QUICK : QUICK / 2 - 2, step - 4);
		}
	}

	private static PaintedButton.Painter linkPainter(String key) {
		Icon icon = switch (key) {
			case "options.skinCustomisation" -> Icon.SHIRT;
			case "options.language" -> Icon.LANGUAGES;
			case "options.resourcepack" -> Icon.PACKAGE;
			case "options.online" -> Icon.CLOUD;
			case "options.telemetry" -> Icon.ACTIVITY;
			case "options.credits_and_attribution" -> Icon.INFO;
			case "options.worldOptions.button" -> Icon.WORLD;
			default -> Icon.MORE;
		};
		Component name = switch (icon) {
			case SHIRT -> Component.translatable("naviramenus.options.skin");
			case LANGUAGES -> Component.translatable("naviramenus.options.language");
			case ACTIVITY -> Component.translatable("naviramenus.options.telemetry");
			case INFO -> Component.translatable("naviramenus.options.credits");
			default -> null;
		};
		return (gfx, widget, highlighted) -> Ui.tile(gfx, widget, icon, name == null ? Ui.label(widget.getMessage()) : name, false, highlighted, false);
	}

	private void content(Gfx gfx, List<AbstractWidget> general, AbstractWidget lock, AbstractWidget full, int x, int y, int width, int bottom) {
		for (Map.Entry<Section, List<AbstractWidget>> entry : this.settings.entrySet()) {
			boolean shown = entry.getKey() == selected;

			for (AbstractWidget widget : entry.getValue()) {
				// Auch mit der Tabulatortaste soll man nur erreichen, was zu sehen ist.
				widget.active = shown;

				if (!shown) {
					hide(widget);
				}
			}
		}

		List<AbstractWidget> shown = new ArrayList<>(this.settings.get(selected));

		if (selected == Section.GENERAL) {
			shown.addAll(0, general);
		} else {
			general.forEach(MenuLayout::hide);
		}

		if (lock != null) {
			hide(lock);
		}

		int column = (width - GAP) / 2;
		int rows = (shown.size() + 1) / 2;
		int step = Math.min(26, (bottom - 20 - y) / Math.max(1, rows));

		for (int i = 0; i < shown.size(); i++) {
			AbstractWidget widget = shown.get(i);
			int left = x + i % 2 * (column + GAP);
			int top = y + i / 2 * step;
			boolean locked = lock != null && "options.difficulty".equals(this.keys.get(widget));
			place(widget, left, top, locked ? column - 22 : column, 20);

			if (locked) {
				lock.setX(left + column - 20);
				lock.setY(top);
			}
		}

		if (full != null) {
			Ui.paintWith(full, Ui.soft(Icon.MORE, Ui.Type.NORMAL, Component.translatable("naviramenus.options.all")));
			place(full, x + width - 120, bottom - 18, 120, 18);
		}
	}

	private static Section section(String key) {
		for (Section section : Section.values()) {
			if (key.equals(section.full)) {
				return section;
			}
		}

		return null;
	}

	/** Beim Verlassen: Schalter speichern und geänderte Teile der Oberfläche neu laden. */
	public void close() {
		Settings.save();
		this.client.execute(this::applyPacks);
	}

	private void applyPacks() {
		PackRepository repository = this.client.getResourcePackRepository();
		boolean changed = false;

		for (Map.Entry<Pack, Boolean> entry : this.packs.entrySet()) {
			Pack pack = entry.getKey();

			if (entry.getValue() != pack.selected()) {
				changed |= entry.getValue() ? repository.addPack(pack.id) : repository.removePack(pack.id);
			}
		}

		if (changed) {
			this.client.options.updateResourcePacks(repository);
		}
	}
}
