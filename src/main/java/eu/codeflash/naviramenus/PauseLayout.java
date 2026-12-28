package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/** Das Pausemenü: links die Spielfigur, rechts Welt und Knöpfe untereinander. */
public final class PauseLayout extends MenuLayout {
	private static final int BAR = 26;
	private static final int MARGIN = 10;
	private static final int COLUMN = 168;
	private static final int HEADER = 44;
	private static final int MIN_WIDTH = 380;
	private static final int MIN_HEIGHT = 220;

	private enum Part {
		BACK, QUIT, ROW, TAB, ICON, HIDDEN, NONE
	}

	private final Map<AbstractWidget, Part> parts = new IdentityHashMap<>();
	private final AbstractWidget player;

	private PauseLayout(Screen screen) {
		super(screen);

		if (Settings.PLAYER.on()) {
			int height = Math.min(260, screen.height - BAR - 44);
			this.player = add(Compat.playerWidget(this.client, Math.round(height * 0.62F), height));
		} else {
			this.player = null;
		}
	}

	/** {@code null}: Mit F3 + Esc pausiert das Spiel ohne Menü, oder das Fenster ist zu klein. */
	public static PauseLayout create(Screen screen) {
		return screen.children().size() > 2 && screen.width >= MIN_WIDTH && screen.height >= MIN_HEIGHT ? new PauseLayout(screen) : null;
	}

	@Override
	public void frame(Gfx gfx) {
		AbstractWidget back = null;
		AbstractWidget quit = null;
		List<AbstractWidget> rows = new ArrayList<>();
		List<AbstractWidget> tabs = new ArrayList<>();
		List<AbstractWidget> icons = new ArrayList<>();

		for (AbstractWidget widget : foreign()) {
			switch (this.parts.computeIfAbsent(widget, this::identify)) {
				case BACK -> back = widget;
				case QUIT -> quit = widget;
				case ROW -> rows.add(widget);
				case TAB -> tabs.add(widget);
				case ICON -> icons.add(widget);
				case HIDDEN -> hide(widget);
				default -> { }
			}
		}

		int middle = BAR / 2 + 1;
		int tabX = Ui.brand(gfx, MARGIN, middle) + 14;

		for (AbstractWidget tab : tabs) {
			int width = Ui.width(Ui.label(tab.getMessage()), Ui.Type.NORMAL) + 12;
			place(tab, tabX, middle - 10, width, 20);
			tabX += width;
		}

		iconsFromRight(icons, this.screen.width - MARGIN, middle - 10);

		int x = this.screen.width - COLUMN - Math.max(MARGIN + 6, Math.round(this.screen.width * 0.05F));
		int available = this.screen.height - BAR - 10 - HEADER - 26 - 4 - 7 - 19;
		int step = Math.max(12, Math.min(20, available / Math.max(1, rows.size())));
		int content = HEADER + 26 + 4 + rows.size() * step + 7 + 19;
		int y = BAR + Math.max(0, (this.screen.height - BAR - 10 - content) / 2);

		header(gfx, x, y);
		y += HEADER;

		if (back != null) {
			place(back, x, y, COLUMN, 26);
		}

		y += 30;

		for (AbstractWidget row : rows) {
			place(row, x, y, COLUMN, step);
			y += step;
		}

		gfx.fill(x, y + 3, x + COLUMN, y + 4, 0x1CFFFFFF);

		if (quit != null) {
			place(quit, x, y + 7, COLUMN, 19);
		}

		if (this.player != null) {
			int center = x / 2;
			int top = BAR + 24;
			this.player.setX(center - this.player.getWidth() / 2);
			this.player.setY(top);
			TitleLayout.name(gfx, this.client.getUser().getName(), center, top - 12);
		}
	}

	private void header(Gfx gfx, int x, int y) {
		ServerData server = this.client.getCurrentServer();
		boolean local = this.client.getSingleplayerServer() != null;
		Component place = local ? Component.literal(this.client.getSingleplayerServer().getWorldData().getLevelName())
				: server != null ? Component.literal(server.name) : Component.translatable("menu.multiplayer");
		StringBuilder detail = new StringBuilder();

		if (this.client.gameMode != null) {
			detail.append(this.client.gameMode.getPlayerMode().getShortDisplayName().getString());
		}

		if (this.client.level != null) {
			detail.append(" · ").append(this.client.level.getDifficulty().getDisplayName().getString());
		}

		Ui.left(gfx, Component.translatable(local ? "menu.singleplayer" : "menu.multiplayer"), Ui.Type.SMALL, x, y + 5, COLUMN, Ui.ACCENT_BRIGHT);
		Ui.left(gfx, place, Ui.Type.TITLE, x, y + 17, COLUMN, Ui.INK);
		Ui.left(gfx, Component.literal(detail.toString()), Ui.Type.SMALL, x, y + 32, COLUMN, Ui.MUTED);
	}

	private Part identify(AbstractWidget widget) {
		String key = key(widget);

		switch (key) {
			case "menu.returnToGame":
				Ui.paintWith(widget, Ui.primary(null, Ui.Type.HEAD, null));
				return Part.BACK;
			case "menu.returnToMenu", "menu.disconnect":
				Ui.paintWith(widget, (gfx, button, highlighted) -> {
					gfx.sprite(highlighted ? "danger_hover" : "danger", button.getX(), button.getY(), button.getWidth(), button.getHeight());
					Icon.EXIT.paint(gfx, button.getX() + 6, button.getY() + (button.getHeight() - 9) / 2, 9);
					Ui.left(gfx, button.getMessage(), Ui.Type.NORMAL, button.getX() + 20, button.getY() + button.getHeight() / 2F, button.getWidth() - 26, Ui.DANGER);
				});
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
			Ui.paintWith(widget, (gfx, button, highlighted) -> Ui.tab(gfx, button, Ui.label(button.getMessage()), false, highlighted));
			return Part.TAB;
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
		Ui.paintWith(widget, (gfx, button, highlighted) -> Ui.row(gfx, button, icon, Ui.label(button.getMessage()), false, highlighted,
				!button.active ? Ui.OFF : Ui.INK));
		return Part.ROW;
	}
}
