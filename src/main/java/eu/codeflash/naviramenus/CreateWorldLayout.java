package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;

/** Neue Welt: Der erste Reiter zeigt den Spielmodus als Bildkarten und die Schwierigkeit als Umschalter. */
public final class CreateWorldLayout extends MenuLayout {
	private static final int MIN_WIDTH = 340;
	private static final int MIN_HEIGHT = 226;
	private static final int WIDTH = 308;

	private final WorldCreationUiState state;
	private final List<AbstractWidget> modes = new ArrayList<>();
	private final List<AbstractWidget> difficulties = new ArrayList<>();
	private final AbstractWidget commands;
	private final AbstractWidget bonusChest;

	private CreateWorldLayout(Screen screen, WorldCreationUiState state) {
		super(screen);
		this.state = state;
		mode(SelectedGameMode.SURVIVAL, "camp");
		mode(SelectedGameMode.CREATIVE, "coral");
		mode(SelectedGameMode.HARDCORE, "city");

		for (Difficulty difficulty : Difficulty.values()) {
			this.difficulties.add(add(Ui.button(difficulty.getDisplayName(), button -> state.setDifficulty(difficulty),
					(gfx, widget, highlighted) -> Ui.segment(gfx, widget, widget.getMessage(), state.getDifficulty() == difficulty, highlighted))));
		}

		this.commands = toggle("naviramenus.allow_commands", state::isAllowCommands, () -> state.setAllowCommands(!state.isAllowCommands()));
		this.bonusChest = toggle("selectWorld.bonusItems", state::isBonusChest, () -> state.setBonusChest(!state.isBonusChest()));
	}

	public static CreateWorldLayout create(Screen screen, WorldCreationUiState state) {
		return !Theme.vanilla() && screen.width >= MIN_WIDTH && screen.height >= MIN_HEIGHT ? new CreateWorldLayout(screen, state) : null;
	}

	private void mode(SelectedGameMode mode, String picture) {
		this.modes.add(add(Ui.button(mode.displayName, button -> this.state.setGameMode(mode), (gfx, widget, highlighted) -> {
			boolean selected = this.state.getGameMode() == mode;
			gfx.sprite("mode_" + picture, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
			Ui.picture(gfx, widget, Ui.Type.HEAD, widget.getMessage(), selected, highlighted);
		})));
	}

	private AbstractWidget toggle(String key, BooleanSupplier on, Runnable flip) {
		Component name = Component.translatable(key);
		return add(Ui.button(CommonComponents.optionStatus(name, on.getAsBoolean()), button -> {
			flip.run();
			button.setMessage(CommonComponents.optionStatus(name, on.getAsBoolean()));
		}, (gfx, widget, highlighted) -> Ui.toggle(gfx, widget, name, on.getAsBoolean(), highlighted)));
	}

	@Override
	public void frame(Gfx gfx) {
		int panel = Math.min(WIDTH + 44, this.screen.width - 12);
		gfx.sprite("panel", (this.screen.width - panel) / 2, 26, panel, this.screen.height - 30);

		AbstractWidget name = null;
		List<AbstractWidget> replaced = new ArrayList<>();
		boolean gameTab = false;

		for (AbstractWidget widget : foreign()) {
			if (widget instanceof EditBox) {
				name = widget;
				continue;
			}

			switch (key(widget)) {
				case "selectWorld.create" -> Ui.paintWith(widget, Ui.primary(null, Ui.Type.NORMAL, null));
				case "selectWorld.gameMode" -> {
					gameTab = true;
					replaced.add(widget);
				}
				case "options.difficulty", "selectWorld.allowCommands", "selectWorld.allowCommands.new", "selectWorld.enterName" -> replaced.add(widget);
				default -> { }
			}
		}

		if (!gameTab) {
			widgets().forEach(widget -> {
				widget.active = false;
				hide(widget);
			});
			return;
		}

		replaced.forEach(MenuLayout::hide);
		boolean hardcore = this.state.isHardcore();
		int x = (this.screen.width - WIDTH) / 2;
		int top = 36;
		int content = 34 + 62 + 45 + 20;
		int spare = Math.max(0, this.screen.height - top - 36 - content);
		int gap = Math.min(10, spare / 4);
		int y = top + Math.min(24, (spare - 3 * gap) / 2);

		Ui.left(gfx, Component.translatable("selectWorld.enterName"), Ui.Type.SMALL, x, y + 5, WIDTH, Ui.MUTED);

		if (name != null) {
			place(name, x, y + 12, WIDTH, 20);
		}

		y += 34 + gap;
		grid(this.modes, this.modes.size(), x, y, WIDTH, 48, 0);
		Ui.left(gfx, this.state.getGameMode().getInfo(), Ui.Type.SMALL, x, y + 56, WIDTH, Ui.MUTED);
		this.modes.forEach(mode -> mode.active = true);
		y += 62 + gap;
		Ui.left(gfx, Component.translatable("options.difficulty"), Ui.Type.NORMAL, x, y + 5, WIDTH, Ui.INK);
		Ui.left(gfx, this.state.getDifficulty().getInfo(), Ui.Type.SMALL, x, y + 40, WIDTH, Ui.MUTED);
		gfx.sprite("segment", x, y + 13, WIDTH, 20);

		for (int i = 0; i < this.difficulties.size(); i++) {
			int from = x + 2 + (WIDTH - 4) * i / this.difficulties.size();
			place(this.difficulties.get(i), from, y + 15, x + 2 + (WIDTH - 4) * (i + 1) / this.difficulties.size() - from, 16);
		}

		this.difficulties.forEach(difficulty -> difficulty.active = !hardcore);
		y += 45 + gap;
		place(this.commands, x, y, (WIDTH - GAP) / 2, 20);
		place(this.bonusChest, x + (WIDTH + GAP) / 2, y, (WIDTH - GAP) / 2, 20);
		this.commands.active = !hardcore;
		this.bonusChest.active = !hardcore;
	}
}
