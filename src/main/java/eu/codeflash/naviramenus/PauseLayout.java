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

/** Das Pausemenü: Die Welt bleibt zu sehen, aufgebaut ist es wie die Startseite. */
public final class PauseLayout extends MenuLayout {
	private static final int BAR = 26;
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
		return this.screen.height - 14 - SHELF_HEIGHT;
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

		iconsFromRight(icons, this.screen.width - MARGIN, 6);
		brand(gfx);

		if (this.player != null) {
			this.player.setX(Math.round(this.screen.width * 0.74F) - this.player.getWidth() / 2);
			this.player.setY(shelf() + 3 - this.player.getHeight());
		}

		List<Component> tags = new ArrayList<>();
		tags.add(Component.translatable(local() ? "menu.singleplayer" : "menu.multiplayer"));

		if (this.client.gameMode != null) {
			tags.add(this.client.gameMode.getPlayerMode().getShortDisplayName());
		}

		if (this.client.level != null) {
			tags.add(this.client.level.getDifficulty().getDisplayName());
		}

		String note = this.client.getFps() + " FPS";

		// Server und Spielregeln können die Koordinaten verbergen, dann bleiben sie auch hier weg.
		if (this.client.player != null && !this.client.showOnlyReducedInfo()) {
			note = "XYZ " + this.client.player.getBlockX() + " / " + this.client.player.getBlockY() + " / " + this.client.player.getBlockZ() + " · " + note;
		}

		int buttons = hero(gfx, shelf(), tags, place(), Component.translatable("naviramenus.break", this.client.getUser().getName()), Component.literal(note));

		if (back != null) {
			place(back, MARGIN, buttons, 110, 26);
		}

		if (quit != null) {
			place(quit, MARGIN + 115, buttons, 84, 26);
		}

		cards(cards, MARGIN, shelf(), this.screen.width - 2 * MARGIN, SHELF_HEIGHT);
	}

	private boolean local() {
		return this.client.getSingleplayerServer() != null;
	}

	private Component place() {
		ServerData server = this.client.getCurrentServer();
		return local() ? Component.literal(this.client.getSingleplayerServer().getWorldData().getLevelName())
				: server != null ? Component.literal(server.name) : Component.translatable("menu.multiplayer");
	}

	private Part identify(AbstractWidget widget) {
		String key = key(widget);

		switch (key) {
			case "menu.returnToGame":
				Ui.paintWith(widget, Ui.primary(null, Ui.Type.HEAD, null));
				return Part.BACK;
			case "menu.returnToMenu", "menu.disconnect":
				Ui.paintWith(widget, Ui.danger(Icon.EXIT, Component.translatable("naviramenus.leave")));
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
			Ui.paintWith(widget, Ui.card(null, Icon.USERS, null));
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

		Ui.paintWith(widget, Ui.card(null, icon, null));
		return Part.CARD;
	}
}
