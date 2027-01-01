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

/** Das Pausemenü: Die Welt bleibt zu sehen, links stehen Titel und Knöpfe in einer Spalte, rechts die Spielfigur. */
public final class PauseLayout extends MenuLayout {
	private static final int BAR = 26;
	private static final int ROW = 24;
	private static final int LEAVE = 84;
	private static final int MIN_WIDTH = 300;
	private static final int MIN_HEIGHT = 220;

	private enum Part {
		BACK, QUIT, BUTTON, ICON, HIDDEN, NONE
	}

	private final Map<AbstractWidget, Part> parts = new IdentityHashMap<>();
	private final AbstractWidget player;
	private final AbstractWidget change;
	private final AbstractWidget host;
	private final MediaCard media;

	private PauseLayout(Screen screen) {
		super(screen);
		this.player = figure();
		this.change = add(Ui.button(Component.translatable("naviramenus.switch"), button -> LayoutScreen.change(), Ui.row(Icon.SERVER)));
		WorldLink.load();
		this.host = add(Ui.button(Component.translatable("naviramenus.host"), button -> LayoutScreen.host(), Ui.row(Icon.GLOBE)));
		this.media = new MediaCard(this, Settings.MUSIC_PAUSE);
	}

	/** {@code null}: Mit F3 + Esc pausiert das Spiel ohne Menü, oder das Fenster ist zu klein. */
	public static PauseLayout create(Screen screen) {
		return !Theme.vanilla() && screen.children().size() > 2 && screen.width >= MIN_WIDTH && screen.height >= MIN_HEIGHT ? new PauseLayout(screen) : null;
	}

	@Override
	public void frame(Gfx gfx) {
		AbstractWidget back = null;
		AbstractWidget quit = null;
		List<AbstractWidget> buttons = new ArrayList<>(List.of(this.change));
		List<AbstractWidget> icons = new ArrayList<>();

		if (local() && WorldLink.available()) {
			int others = Math.max(0, WorldLink.guests().size() - 1);
			this.host.setMessage(WorldLink.on() ? Component.translatable("naviramenus.host.button", others) : Component.translatable("naviramenus.host"));
			buttons.add(this.host);
		} else {
			hide(this.host);
		}

		for (AbstractWidget widget : foreign()) {
			switch (this.parts.computeIfAbsent(widget, this::identify)) {
				case BACK -> back = widget;
				case QUIT -> quit = widget;
				case BUTTON -> buttons.add(widget);
				case ICON -> icons.add(widget);
				case HIDDEN -> hide(widget);
				default -> { }
			}
		}

		this.raised = Ease.away(this.opened, 0F, 0.4F);
		this.aside = Ease.away(this.opened, 0F, 0.45F);
		iconsFromRight(gfx, icons, this.screen.width - margin());
		brand(gfx, true);
		placeFigure(gfx, this.player, Ease.away(this.opened, 0F, 0.5F));

		List<Component> tags = new ArrayList<>();
		tags.add(Component.translatable(local() ? "menu.singleplayer" : "menu.multiplayer"));

		if (WorldLink.state() == WorldLink.State.ONLINE) {
			tags.add(Component.translatable("naviramenus.host.live"));
		}

		if (this.client.gameMode != null) {
			tags.add(this.client.gameMode.getPlayerMode().getShortDisplayName());
		}

		if (this.client.level != null) {
			tags.add(this.client.level.getDifficulty().getDisplayName());
		}

		Component info = Component.translatable("naviramenus.break", this.client.getUser().getName());

		// Server und Spielregeln können die Koordinaten verbergen, dann bleiben sie auch hier weg.
		if (this.client.player != null && !this.client.showOnlyReducedInfo()) {
			info = Component.literal("XYZ  " + this.client.player.getBlockX() + " / " + this.client.player.getBlockY() + " / " + this.client.player.getBlockZ());
		}

		// Bei ungerader Zahl bekommt der schnelle Wechsel eine ganze Zeile, so bleibt unten keine Lücke.
		boolean wide = buttons.size() % 2 == 1;
		int rows = (buttons.size() + 1) / 2;
		int top = BAR_TOP + BAR_HEIGHT;
		boolean music = this.media.visible();
		int bottom = this.screen.height - (music ? 12 : margin());
		int content = HERO_HEIGHT + rows * ROW + (music ? MediaCard.FLAT : 0);
		int gaps = rows + (music ? 1 : 0);
		int gap = Math.max(3, Math.min(GAP, (bottom - top - content) / (gaps + 1)));
		int height = content + gaps * gap;
		int y = hero(gfx, Math.max(top + 4, (top + bottom - height) / 2), tags, place(), info, column());
		int leave = quit == null ? 0 : LEAVE + GAP;

		if (back != null) {
			place(back, edge(), y, column() - leave, MAIN_BUTTON);
		}

		if (quit != null) {
			place(quit, edge() + column() - LEAVE, y, LEAVE, MAIN_BUTTON);
		}

		int below = y + MAIN_BUTTON + gap;

		if (wide) {
			place(this.change, edge(), below, column(), ROW);
			buttons.remove(this.change);
			below += ROW + gap;
		}

		grid(buttons, 2, edge(), below, column(), ROW, gap);

		if (music) {
			this.media.paintFlat(gfx, edge(), below + (buttons.size() + 1) / 2 * (ROW + gap), column());
		} else {
			this.media.hide();
		}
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
			Ui.paintWith(widget, Ui.row(Icon.USERS));
			return Part.BUTTON;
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

		Ui.paintWith(widget, Ui.row(icon));
		return Part.BUTTON;
	}
}
