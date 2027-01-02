package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Die Schaltzentrale von {@link WorldLink}: Welt öffnen und beenden, Adresse weitergeben, speichern, Spieler verwalten. */
final class HostLayout extends MenuLayout {
	private static final int STATUS = 40;
	private static final int ADDRESS = 22;
	private static final int TOOLS = 20;
	private static final int ROW = 24;
	private static final int ROW_GAP = 4;
	private static final int SMALL_GAP = 6;
	private static final int FIXED = STATUS + SMALL_GAP + ADDRESS + SMALL_GAP + TOOLS + 28;
	private static final int ACTION = 62;
	private static final long COPIED_NANOS = 1_800_000_000L;

	private enum Kind {
		REQUEST, HOST, GUEST, ALLOWED, BLOCKED
	}

	private record Entry(Kind kind, UUID id, String name, Component info) {
		WorldLink.Person person() {
			return new WorldLink.Person(this.id, this.name);
		}
	}

	private record Key(Kind kind, UUID id) {
	}

	private final Map<Key, List<AbstractWidget>> actions = new HashMap<>();
	private final Scroller scroller = new Scroller();
	private final AbstractWidget done;
	private final AbstractWidget power;
	private final AbstractWidget copy;
	private final AbstractWidget renew;
	private final AbstractWidget ask;
	private final AbstractWidget save;
	private long copied;

	HostLayout(Screen screen) {
		super(screen);
		WorldLink.load();
		this.done = add(Ui.button(CommonComponents.GUI_DONE, button -> screen.onClose(), Ui.soft(null, Ui.Type.NORMAL, null)));
		this.power = add(Ui.button(Component.translatable("naviramenus.host.start"), button -> {
			if (WorldLink.on()) {
				WorldLink.stop();
			} else {
				WorldLink.start();
			}
		}, (gfx, widget, highlighted) -> (WorldLink.on() ? Ui.danger(null, widget.getMessage()) : Ui.primary(null, Ui.Type.NORMAL, null)).paint(gfx, widget, highlighted)));
		this.copy = Tone.on(add(Ui.button(Component.translatable("naviramenus.host.copy"), button -> {
			this.client.keyboardHandler.setClipboard(WorldLink.address());
			this.copied = System.nanoTime();
		}, (gfx, widget, highlighted) -> Ui.soft(copied() ? Icon.CHECK : Icon.LINK, Ui.Type.NORMAL, null).paint(gfx, widget, highlighted))), Tone.APPLY);
		this.renew = add(Ui.button(Component.translatable("naviramenus.host.renew"), button -> WorldLink.renew(), Ui.small(Icon.REFRESH, false)));
		this.renew.setTooltip(Tooltip.create(Component.translatable("naviramenus.host.renew.info")));
		Component only = Component.translatable("naviramenus.host.ask");
		this.ask = add(Ui.button(CommonComponents.optionStatus(only, WorldLink.ask()), button -> {
			WorldLink.setAsk(!WorldLink.ask());
			button.setMessage(CommonComponents.optionStatus(only, WorldLink.ask()));
		}, (gfx, widget, highlighted) -> Ui.toggle(gfx, widget, only, WorldLink.ask(), highlighted)));
		this.ask.setTooltip(Tooltip.create(Component.translatable("naviramenus.host.ask.info")));
		this.save = add(Ui.button(Component.translatable("naviramenus.host.save"), button -> WorldLink.save(), Ui.plain()));
	}

	private boolean copied() {
		return this.copied != 0L && System.nanoTime() - this.copied < COPIED_NANOS;
	}

	@Override
	public boolean scroll(double x, double y, double amount) {
		return this.scroller.scroll(x, y, amount);
	}

	@Override
	public void frame(Gfx gfx) {
		List<Entry> entries = entries();
		Panel panel = Panel.of(this.screen, FIXED + Math.max(3, entries.size()) * (ROW + ROW_GAP) - ROW_GAP);
		panel.paint(gfx, Component.translatable("naviramenus.host"));
		place(this.done, panel.right() - 68, panel.y() + Panel.PAD, 68, Panel.HEAD);
		int x = panel.left();
		int width = panel.inner();
		int y = panel.top();
		status(gfx, x, y, width);
		y += STATUS + SMALL_GAP;
		address(gfx, x, y, width);
		y += ADDRESS + SMALL_GAP;
		this.save.active = !WorldLink.saving();
		this.save.setMessage(WorldLink.saving() ? Component.translatable("naviramenus.host.saving") : WorldLink.saved() != null ? WorldLink.saved() : Component.translatable("naviramenus.host.save"));
		grid(List.of(this.ask, this.save), 2, x, y, width, TOOLS, 0);
		y += TOOLS + 14;
		int playing = (int) entries.stream().filter(entry -> entry.kind() == Kind.GUEST || entry.kind() == Kind.HOST).count();
		Ui.left(gfx, Component.translatable("naviramenus.host.players", Math.max(1, playing), seats()), Ui.Type.HEAD, x, y, width, Ui.INK);
		y += 14;
		players(gfx, entries, x, y, width, panel.bottom() - y);
	}

	private int seats() {
		return this.client.getSingleplayerServer() == null ? 8 : this.client.getSingleplayerServer().getPlayerList().getMaxPlayers();
	}

	private void status(Gfx gfx, int x, int y, int width) {
		gfx.sprite("field", x, y, width, STATUS);
		WorldLink.State state = WorldLink.state();
		int color = switch (state) {
			case ONLINE -> 0xFF4ADE80;
			case CONNECTING, WAITING -> 0xFFFBBF24;
			case FAILED -> 0xFFF87171;
			case OFF -> 0xFF7E8493;
		};
		// Beim Verbinden atmet der Punkt.
		boolean busy = state == WorldLink.State.CONNECTING || state == WorldLink.State.WAITING;
		float light = busy && Settings.ANIMATIONS.on() ? 0.65F + 0.35F * (float) Math.sin(System.nanoTime() / 2.2E8D) : 1F;
		dot(gfx, x + 12, y + 11, color & 0xFFFFFF | Math.round(255 * light) << 24);
		int space = width - 24 - 96 - 20;
		Ui.left(gfx, Component.translatable("naviramenus.host.state." + state.name().toLowerCase(java.util.Locale.ROOT)), Ui.Type.HEAD, x + 24, y + 14, space, Ui.INK);
		Component world = this.client.getSingleplayerServer() == null ? Component.empty() : Component.literal(this.client.getSingleplayerServer().getWorldData().getLevelName());
		Component info = switch (state) {
			case FAILED -> WorldLink.problem();
			case ONLINE -> world;
			case WAITING -> Component.translatable("naviramenus.host.retry");
			default -> Component.translatable("naviramenus.host.info", world);
		};
		Ui.left(gfx, MediaCard.shorten(info.getString(), Ui.Type.SMALL, space), Ui.Type.SMALL, x + 24, y + 27, space, state == WorldLink.State.FAILED ? 0xFFFCA5A5 : Ui.MUTED);
		this.power.active = this.client.getSingleplayerServer() != null;
		this.power.setMessage(Component.translatable(WorldLink.on() ? "naviramenus.host.stop" : "naviramenus.host.start"));
		place(this.power, x + width - 96 - 8, y + (STATUS - 24) / 2, 96, 24);
	}

	private static void dot(Gfx gfx, int x, int y, int argb) {
		int color = Gfx.faded(argb);
		gfx.fill(x + 1, y, x + 5, y + 6, color);
		gfx.fill(x, y + 1, x + 1, y + 5, color);
		gfx.fill(x + 5, y + 1, x + 6, y + 5, color);
	}

	private void address(Gfx gfx, int x, int y, int width) {
		String address = WorldLink.address();
		int buttons = 84 + 20 + 4;
		gfx.sprite("inset", x, y, width, ADDRESS);
		Icon.GLOBE.paint(gfx, x + 8, y + 6, 10, address.isEmpty() ? Ui.OFF : Ui.INK);

		if (address.isEmpty()) {
			Ui.left(gfx, Component.translatable("naviramenus.host.no_address"), Ui.Type.SMALL, x + 24, y + ADDRESS / 2F, width - 30 - buttons, Ui.MUTED);
		} else {
			Ui.left(gfx, Component.literal(address), Ui.Type.NORMAL, x + 24, y + ADDRESS / 2F, width - 30 - buttons, Ui.INK);
		}

		this.copy.active = !address.isEmpty();
		this.copy.setMessage(Component.translatable(copied() ? "naviramenus.host.copied" : "naviramenus.host.copy"));
		place(this.copy, x + width - 84 - 2, y + 2, 84, ADDRESS - 4);
		this.renew.active = WorldLink.state() == WorldLink.State.ONLINE;

		if (this.renew.active) {
			place(this.renew, x + width - 84 - 2 - 20, y + 2, 18, 18);
		} else {
			hide(this.renew);
		}
	}

	/** Wer etwas will, steht oben, danach alle im Spiel, dann die gespeicherten Listen. */
	private static List<Entry> entries() {
		List<Entry> entries = new ArrayList<>();
		WorldLink.requests().forEach(each -> entries.add(new Entry(Kind.REQUEST, each.id(), each.name(), Component.translatable("naviramenus.host.request"))));

		for (WorldLink.Guest each : WorldLink.guests()) {
			entries.add(each.host() ? new Entry(Kind.HOST, each.id(), each.name(), Component.translatable("naviramenus.host.you"))
					: new Entry(Kind.GUEST, each.id(), each.name(), Component.literal(each.ping() + " ms")));
		}

		if (WorldLink.ask()) {
			for (WorldLink.Person each : WorldLink.allowed()) {
				if (WorldLink.guests().stream().noneMatch(guest -> guest.id().equals(each.id()))) {
					entries.add(new Entry(Kind.ALLOWED, each.id(), each.name(), Component.translatable("naviramenus.host.allowed")));
				}
			}
		}

		WorldLink.blocked().forEach(each -> entries.add(new Entry(Kind.BLOCKED, each.id(), each.name(), Component.translatable("naviramenus.host.blocked"))));
		return entries;
	}

	private void players(Gfx gfx, List<Entry> entries, int x, int y, int width, int height) {
		boolean alone = entries.size() <= 1;
		this.scroller.area(x, y, width, Math.max(ROW, height), entries.size() * (ROW + ROW_GAP) - ROW_GAP);
		int top = this.scroller.start();
		List<AbstractWidget> shown = new ArrayList<>();
		this.actions.values().forEach(widgets -> widgets.forEach(MenuLayout::hide));

		for (int i = 0; i < entries.size(); i++) {
			int line = top + i * (ROW + ROW_GAP);
			int right = x + width - 6;

			for (AbstractWidget action : this.actions.computeIfAbsent(new Key(entries.get(i).kind(), entries.get(i).id()), key -> new ArrayList<>(buttons(entries, key)))) {
				right -= ACTION;
				place(action, right, line + 4, ACTION, ROW - 8);
				action.active = this.scroller.shows(line, ROW);
				right -= 4;
				shown.add(action);
			}
		}

		this.scroller.paint(gfx, () -> {
			for (int i = 0; i < entries.size(); i++) {
				row(gfx, entries.get(i), x, top + i * (ROW + ROW_GAP), width);
			}
		}, shown);

		if (alone && height > 2 * ROW) {
			Ui.center(gfx, Component.translatable(WorldLink.on() ? "naviramenus.host.alone" : "naviramenus.host.hint"), Ui.Type.SMALL, x + width / 2F, y + ROW + (height - ROW) / 2F, width - 20, Ui.MUTED);
		}
	}

	private static void row(Gfx gfx, Entry entry, int x, int y, int width) {
		gfx.sprite("field", x, y, width, ROW);
		boolean gone = entry.kind() == Kind.BLOCKED || entry.kind() == Kind.ALLOWED;
		Icon.USERS.paint(gfx, x + 8, y + 7, 10, gone ? Ui.MUTED : Ui.INK);
		Component name = Component.literal(entry.name());
		Ui.left(gfx, name, Ui.Type.NORMAL, x + 24, y + ROW / 2F, 130, gone ? Ui.MUTED : Ui.INK);
		int after = x + 24 + Math.min(130, Ui.width(name, Ui.Type.NORMAL)) + 8;

		if (entry.kind() == Kind.REQUEST) {
			Ui.chip(gfx, "tag", entry.info(), after, y + 6, 12, Ui.WHITE);
		} else {
			Ui.left(gfx, entry.info(), Ui.Type.SMALL, after, y + ROW / 2F + 0.5F, 110, Ui.MUTED);
		}
	}

	/** Die Knöpfe einer Zeile von rechts nach links. Jede Person behält ihre, damit beim Nachrücken niemand den falschen trifft. */
	private List<AbstractWidget> buttons(List<Entry> entries, Key key) {
		WorldLink.Person person = entries.stream().filter(entry -> entry.kind() == key.kind() && entry.id().equals(key.id())).findFirst().orElseThrow().person();
		return switch (key.kind()) {
			case REQUEST -> List.of(action("deny", () -> WorldLink.deny(person), Ui.soft(null, Ui.Type.SMALL, null)), action("accept", () -> WorldLink.allow(person), Ui.primary(null, Ui.Type.SMALL, null)));
			case GUEST -> List.of(action("block", () -> WorldLink.block(person), Ui.danger(null, Ui.Type.SMALL, Component.translatable("naviramenus.host.block"))), action("kick", () -> WorldLink.kick(person), Ui.soft(null, Ui.Type.SMALL, null)));
			case ALLOWED -> List.of(action("forget", () -> WorldLink.forget(person), Ui.soft(null, Ui.Type.SMALL, null)));
			case BLOCKED -> List.of(action("unblock", () -> WorldLink.unblock(person), Ui.soft(null, Ui.Type.SMALL, null)));
			case HOST -> List.of();
		};
	}

	private AbstractWidget action(String name, Runnable work, PaintedButton.Painter painter) {
		AbstractWidget button = addInner(Ui.button(Component.translatable("naviramenus.host." + name), pressed -> work.run(), painter));
		((MenuView) this.screen).naviramenus$adopt(button);
		return button;
	}
}
