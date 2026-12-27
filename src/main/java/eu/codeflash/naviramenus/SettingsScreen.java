package eu.codeflash.naviramenus;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.BooleanSupplier;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.repository.PackRepository;

/** Einstellungen von Navira Menus: links Menüs und Klänge, rechts die Oberfläche im Spiel. */
public final class SettingsScreen extends Screen {
	private static final int COLUMN = 150;
	private static final int GAP = 8;
	private static final int PANEL_WIDTH = 2 * COLUMN + 3 * GAP;
	private static final int PANEL_HEIGHT = 140;
	private static final int ROW = 20;
	private static final int STEP = ROW + 4;
	private static final int SWITCH_WIDTH = 22;
	private static final int SWITCH_HEIGHT = 12;
	private static final int FIRST_ICON = 6;

	private static final int INK = 0xFFEEF2FA;
	private static final int DIM = 0xFF9AA6BD;

	private final Screen parent;
	/** Erst beim Schließen übernommen, weil Minecraft dafür alle Texturen neu lädt. */
	private final Map<Pack, Boolean> packs = new EnumMap<>(Pack.class);

	public SettingsScreen(Screen parent) {
		super(Component.translatable("naviramenus.settings"));
		this.parent = parent;

		for (Pack pack : Pack.values()) {
			this.packs.put(pack, pack.selected());
		}
	}

	@Override
	protected void init() {
		int x = (this.width - PANEL_WIDTH) / 2;
		int y = Math.max(2, (this.height - PANEL_HEIGHT) / 2);
		int left = x + GAP;
		int right = left + COLUMN + GAP;
		int top = y + 40;

		// Zuerst die Fläche mit den Überschriften, damit die Schalter darüber liegen.
		AbstractWidget panel = Painted.button(this.title, left, y + 2, 1, 1, button -> { }, (gfx, widget, highlighted) -> {
			gfx.image(Gfx.Image.PANEL, x, y, PANEL_WIDTH, PANEL_HEIGHT);
			gfx.text(Component.translatable("naviramenus.settings"), left, y + 9, 1F, INK);
			gfx.text(Component.translatable("naviramenus.settings.menus"), left, y + 27, 1F, DIM);
			gfx.text(Component.translatable("naviramenus.settings.game"), right, y + 27, 1F, DIM);
		});
		panel.active = false;
		addRenderableWidget(panel);

		for (Settings setting : Settings.values()) {
			int row = top + STEP * setting.ordinal();
			toggle(setting.title, FIRST_ICON + setting.ordinal(), left, row, setting::on, () -> setting.set(!setting.on()));
		}

		for (Pack pack : Pack.values()) {
			int row = top + STEP * pack.ordinal();
			toggle(pack.title, FIRST_ICON + Settings.values().length + pack.ordinal(), right, row,
					() -> this.packs.get(pack), () -> this.packs.put(pack, !this.packs.get(pack)));
		}

		addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, button -> onClose())
				.bounds(right, top + STEP * 3, COLUMN, ROW).build());
	}

	private void toggle(String key, int icon, int x, int y, BooleanSupplier state, Runnable flip) {
		Component name = Component.translatable(key);
		addRenderableWidget(Painted.button(CommonComponents.optionStatus(name, state.getAsBoolean()), x, y, COLUMN, ROW, button -> {
			flip.run();
			button.setMessage(CommonComponents.optionStatus(name, state.getAsBoolean()));
		}, (gfx, widget, highlighted) -> {
			gfx.state(Gfx.Image.ROW, highlighted ? 1 : 0, 2, x, y, COLUMN, ROW);
			Painted.icon(gfx, icon, x + 6, y + 5, 10);
			int space = COLUMN - 22 - SWITCH_WIDTH - 10;
			float scale = Math.min(1F, (float) space / Math.max(1, Minecraft.getInstance().font.width(name)));
			gfx.text(name, x + 21, Math.round(y + ROW / 2F - 4F * scale), scale, INK);
			gfx.state(Gfx.Image.SWITCH, state.getAsBoolean() ? 1 : 0, 2, x + COLUMN - SWITCH_WIDTH - 5, y + 4, SWITCH_WIDTH, SWITCH_HEIGHT);
		}));
	}

	@Override
	public void onClose() {
		Settings.save();
		Compat.open(current -> this.parent);
		applyPacks();
	}

	private void applyPacks() {
		Minecraft client = Minecraft.getInstance();
		PackRepository repository = client.getResourcePackRepository();
		boolean changed = false;

		for (Map.Entry<Pack, Boolean> entry : this.packs.entrySet()) {
			Pack pack = entry.getKey();

			if (entry.getValue() != pack.selected()) {
				changed |= entry.getValue() ? repository.addPack(pack.id) : repository.removePack(pack.id);
			}
		}

		if (changed) {
			client.options.updateResourcePacks(repository);
		}
	}
}
