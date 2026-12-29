package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/** Das Pausemenü: Die Welt bleibt zu sehen, unten steht dasselbe Regal wie auf der Startseite. */
public final class PauseLayout extends MenuLayout {
	private static final int BAR = 26;
	private static final int MARGIN = 10;
	private static final int MIN_WIDTH = 380;
	private static final int MIN_HEIGHT = 200;

	private enum Part {
		BACK, QUIT, CARD, ICON, HIDDEN, NONE
	}

	private final Map<AbstractWidget, Part> parts = new IdentityHashMap<>();
	private final AbstractWidget player;

	private PauseLayout(Screen screen) {
		super(screen);
		this.player = figure(Math.max(90, Math.min(240, shelf() - 26)), 16F);
	}

	/** {@code null}: Mit F3 + Esc pausiert das Spiel ohne Menü, oder das Fenster ist zu klein. */
	public static PauseLayout create(Screen screen) {
		return screen.children().size() > 2 && screen.width >= MIN_WIDTH && screen.height >= MIN_HEIGHT ? new PauseLayout(screen) : null;
	}

	private int shelf() {
		return this.screen.height - MARGIN - SHELF_HEIGHT;
	}

	@Override
	public void frame(Gfx gfx) {
		AbstractWidget back = null;
		AbstractWidget quit = null;
		List<AbstractWidget> cards = new ArrayList<>();
		List<AbstractWidget> icons = new ArrayList<>();

		for (AbstractWidget widget : foreign()) {
			switch (this.parts.computeIfAbsent(widget, this::identify)) {
				case BACK -> back = widget;
				case QUIT -> quit = widget;
				case CARD -> cards.add(widget);
				case ICON -> icons.add(widget);
				case HIDDEN -> hide(widget);
				default -> { }
			}
		}

		if (quit != null) {
			cards.add(quit);
		}

		iconsFromRight(icons, this.screen.width - MARGIN, 6);
		header(gfx);

		if (this.player != null) {
			this.player.setX(Math.round(this.screen.width * 0.78F) - this.player.getWidth() / 2);
			this.player.setY(shelf() + 3 - this.player.getHeight());
		}

		int y = shelf();
		int width = this.screen.width - 2 * MARGIN;
		int hero = Math.max(122, Math.min(200, Math.round(width * 0.3F)));
		int x = MARGIN + 8;
		gfx.sprite("card_hero", MARGIN, y, hero, SHELF_HEIGHT);
		Ui.caption(gfx, Component.translatable(local() ? "menu.singleplayer" : "menu.multiplayer"), x, y + 11, hero - 16);
		Ui.left(gfx, place(), Ui.Type.HEAD, x, y + 24, hero - 16, Ui.WHITE);
		Ui.left(gfx, rules(), Ui.Type.SMALL, x, y + 35.5F, hero - 16, Ui.MUTED);

		if (back != null) {
			place(back, x, y + SHELF_HEIGHT - 30, hero - 16, 23);
		}

		cards(cards, MARGIN + hero + SHELF_GAP, y, width - hero - SHELF_GAP, SHELF_HEIGHT);
	}

	private void header(Gfx gfx) {
		gfx.image(Gfx.Image.MARK, MARGIN + 1, 11, 26, 26);
		Ui.left(gfx, Component.translatable("naviramenus.break"), Ui.Type.SMALL, MARGIN + 35, 15, 150, Ui.INK);
		Ui.left(gfx, Component.literal(this.client.getUser().getName()), Ui.Type.TITLE, MARGIN + 35, 29, this.screen.width / 2, Ui.WHITE);
		List<Component> chips = new ArrayList<>();

		// Server und Spielregeln können die Koordinaten verbergen, dann bleiben sie auch hier weg.
		if (this.client.player != null && !this.client.showOnlyReducedInfo()) {
			chips.add(Component.literal("XYZ  " + this.client.player.getBlockX() + " / " + this.client.player.getBlockY() + " / " + this.client.player.getBlockZ()));
		}

		chips.add(Component.literal(this.client.getFps() + " FPS"));
		chips(gfx, MARGIN, 44, chips);
	}

	private boolean local() {
		return this.client.getSingleplayerServer() != null;
	}

	private Component place() {
		ServerData server = this.client.getCurrentServer();
		return local() ? Component.literal(this.client.getSingleplayerServer().getWorldData().getLevelName())
				: server != null ? Component.literal(server.name) : Component.translatable("menu.multiplayer");
	}

	private Component rules() {
		String mode = this.client.gameMode == null ? "" : this.client.gameMode.getPlayerMode().getShortDisplayName().getString();
		return Component.literal(this.client.level == null ? mode : mode + " · " + this.client.level.getDifficulty().getDisplayName().getString());
	}

	private Part identify(AbstractWidget widget) {
		String key = key(widget);

		switch (key) {
			case "menu.returnToGame":
				Ui.paintWith(widget, Ui.primary(null, Ui.Type.HEAD, null));
				return Part.BACK;
			case "menu.returnToMenu", "menu.disconnect":
				Ui.paintWith(widget, Ui.card(Icon.EXIT, Component.translatable("naviramenus.leave"), true));
				return Part.QUIT;
			case "menu.game", "menu.paused":
				return Part.HIDDEN;
			default:
				break;
		}

		if (!(widget instanceof PaintedButton)) {
			return Part.NONE;
		}

		if (widget.getWidth() <= 24) {
			return Part.ICON;
		}

		if (widget.getY() < BAR && widget.getWidth() <= 110) {
			Ui.paintWith(widget, Ui.card(Icon.USERS, null, false));
			return Part.CARD;
		}

		Icon icon = switch (key) {
			case "menu.options" -> Icon.SETTINGS;
			case "options.worldOptions.button" -> Icon.WORLD;
			case "menu.shareToLan", "menu.multiplayerOptions.button", "menu.other_players" -> Icon.USERS;
			case "gui.advancements" -> Icon.TROPHY;
			case "gui.stats" -> Icon.CHART;
			case "modmenu.title" -> Icon.BLOCKS;
			case "menu.sendFeedback", "menu.feedback" -> Icon.FEEDBACK;
			case "menu.reportBugs" -> Icon.BUG;
			case "menu.server_links" -> Icon.LINK;
			case "menu.playerReporting" -> Icon.FLAG;
			default -> Icon.MORE;
		};
		// Selten gebrauchte Knöpfe werden zu kleinen Symbolen oben rechts. Beim Überfahren hilft der Tooltip.
		if (icon == Icon.FEEDBACK || icon == Icon.BUG || icon == Icon.LINK || icon == Icon.FLAG) {
			Ui.paintWith(widget, Ui.small(icon, false));
			widget.setTooltip(Tooltip.create(widget.getMessage()));
			widget.setWidth(20);
			return Part.ICON;
		}

		Ui.paintWith(widget, Ui.card(icon, null, false));
		return Part.CARD;
	}
}
