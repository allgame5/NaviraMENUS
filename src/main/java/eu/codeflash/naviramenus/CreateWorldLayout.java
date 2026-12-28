package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState.SelectedGameMode;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Difficulty;

/** Neue Welt: Der erste Reiter zeigt Spielmodus und Schwierigkeit als Umschalter statt als Knopf zum Durchklicken. */
public final class CreateWorldLayout extends MenuLayout {
	private static final int MIN_WIDTH = 340;
	private static final int MIN_HEIGHT = 226;
	private static final int WIDTH = 324;

	/** Ein Umschalter: ein Knopf je Möglichkeit. */
	private record Choice(String title, Supplier<Component> hint, List<AbstractWidget> buttons) {
	}

	private final WorldCreationUiState state;
	private final Choice gameMode;
	private final Choice difficulty;
	private final AbstractWidget commands;
	private final AbstractWidget bonusChest;

	private CreateWorldLayout(Screen screen, WorldCreationUiState state) {
		super(screen);
		this.state = state;
		this.gameMode = choice("selectWorld.gameMode", () -> state.getGameMode().getInfo(),
				List.of(SelectedGameMode.SURVIVAL, SelectedGameMode.HARDCORE, SelectedGameMode.CREATIVE),
				mode -> mode.displayName, state::getGameMode, state::setGameMode);
		this.difficulty = choice("options.difficulty", () -> state.getDifficulty().getInfo(),
				List.of(Difficulty.values()), Difficulty::getDisplayName, state::getDifficulty, state::setDifficulty);
		this.commands = toggle("naviramenus.allow_commands", state::isAllowCommands, () -> state.setAllowCommands(!state.isAllowCommands()));
		this.bonusChest = toggle("selectWorld.bonusItems", state::isBonusChest, () -> state.setBonusChest(!state.isBonusChest()));
	}

	public static CreateWorldLayout create(Screen screen, WorldCreationUiState state) {
		return screen.width >= MIN_WIDTH && screen.height >= MIN_HEIGHT ? new CreateWorldLayout(screen, state) : null;
	}

	private <T> Choice choice(String title, Supplier<Component> hint, List<T> values, java.util.function.Function<T, Component> name,
			Supplier<T> current, Consumer<T> choose) {
		List<AbstractWidget> buttons = new ArrayList<>();

		for (T value : values) {
			buttons.add(add(Ui.button(name.apply(value), button -> choose.accept(value),
					(gfx, widget, highlighted) -> Ui.segment(gfx, widget, widget.getMessage(), current.get() == value, highlighted))));
		}

		return new Choice(title, hint, buttons);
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
		gfx.sprite("panel", 6, 4, this.screen.width - 12, this.screen.height - 8);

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
		int top = 30;
		int content = 34 + 45 + 45 + 20;
		int spare = Math.max(0, this.screen.height - top - 36 - content);
		int gap = Math.min(10, spare / 4);
		int y = top + Math.min(24, (spare - 3 * gap) / 2);

		Ui.left(gfx, Component.translatable("selectWorld.enterName"), Ui.Type.SMALL, x, y + 5, WIDTH, Ui.MUTED);

		if (name != null) {
			place(name, x, y + 12, WIDTH, 20);
		}

		y += 34 + gap;
		choice(gfx, this.gameMode, x, y, true);
		y += 45 + gap;
		choice(gfx, this.difficulty, x, y, !hardcore);
		y += 45 + gap;
		place(this.commands, x, y, WIDTH / 2 - 3, 20);
		place(this.bonusChest, x + WIDTH / 2 + 3, y, WIDTH / 2 - 3, 20);
		this.commands.active = !hardcore;
		this.bonusChest.active = !hardcore;
	}

	private void choice(Gfx gfx, Choice choice, int x, int y, boolean active) {
		Ui.left(gfx, Component.translatable(choice.title()), Ui.Type.NORMAL, x, y + 5, WIDTH, Ui.INK);
		Ui.left(gfx, choice.hint().get(), Ui.Type.SMALL, x, y + 15.5F, WIDTH, Ui.MUTED);
		gfx.sprite("segment", x, y + 22, WIDTH, 20);
		int count = choice.buttons().size();

		for (int i = 0; i < count; i++) {
			AbstractWidget button = choice.buttons().get(i);
			int from = x + 2 + (WIDTH - 4) * i / count;
			place(button, from, y + 24, x + 2 + (WIDTH - 4) * (i + 1) / count - from, 16);
			button.active = active;
		}
	}
}
