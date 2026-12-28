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
 * Die Optionen: links eine Seitenleiste, rechts die wichtigsten Einstellungen des gewählten Bereichs.
 *
 * <p>Unter jedem Bereich führt der Knopf von Minecraft weiter zum vollständigen Bildschirm. So bleiben auch
 * die Seiten anderer Mods erreichbar, etwa die Grafikeinstellungen von Sodium.
 */
public final class OptionsLayout extends MenuLayout {
	private static final int MIN_WIDTH = 400;
	private static final int MIN_HEIGHT = 226;
	private static final int MAX_WIDTH = 720;
	private static final int MAX_HEIGHT = 330;
	private static final int SIDEBAR = 116;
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
					(gfx, widget, highlighted) -> Ui.row(gfx, widget, section.icon, widget.getMessage(), selected == section, highlighted,
							selected == section || highlighted ? Ui.INK : Ui.MUTED))));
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
		int contentX = x + SIDEBAR + 2 * PAD + 1;
		int contentWidth = x + width - PAD - contentX;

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
		gfx.fill(contentX - PAD, y + PAD, contentX - PAD + 1, y + height - PAD, 0x16FFFFFF);
		sidebar(gfx, links, left, y, height);

		Ui.left(gfx, selected.title(), Ui.Type.TITLE, contentX, y + 18, contentWidth - 80, Ui.INK);

		if (done != null) {
			Ui.paintWith(done, Ui.primary(null, Ui.Type.NORMAL, null));
			place(done, contentX + contentWidth - 68, y + PAD, 68, 18);
		}

		content(gfx, general, lock, full, contentX, y + 33, contentWidth, y + height - PAD);
	}

	private void sidebar(Gfx gfx, List<AbstractWidget> links, int x, int y, int height) {
		int rows = Section.values().length + links.size();
		int step = Math.max(12, Math.min(19, (height - 24 - 2 * 11 - PAD) / rows));
		int top = y + 26;
		Ui.brand(gfx, x + 4, y + 15);
		caption(gfx, "naviramenus.options.game", x, top + 4);
		top += 11;

		for (Section section : Section.values()) {
			if (section == Section.INTERFACE) {
				for (AbstractWidget link : links) {
					Ui.paintWith(link, linkPainter(this.keys.get(link)));
					place(link, x, top, SIDEBAR, step);
					top += step;
				}

				caption(gfx, "naviramenus.options.navira", x, top + 6);
				top += 11;
			}

			place(this.sections.get(section), x, top, SIDEBAR, step);
			top += step;
		}
	}

	private static void caption(Gfx gfx, String key, int x, float middle) {
		Ui.left(gfx, Component.translatable(key), Ui.Type.SMALL, x + 6, middle, SIDEBAR, Ui.OFF);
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
		return (gfx, widget, highlighted) -> Ui.row(gfx, widget, icon, name == null ? Ui.label(widget.getMessage()) : name, false, highlighted,
				!widget.active ? Ui.OFF : highlighted ? Ui.INK : Ui.MUTED);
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
