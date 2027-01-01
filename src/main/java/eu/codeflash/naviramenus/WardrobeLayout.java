package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Die Garderobe: links Outfits, Capes und Bewegungen als Karten, rechts die Figur zum Drehen. */
final class WardrobeLayout extends MenuLayout {
	private static final int PAD = 12;
	private static final int STAGE = 146;
	private static final int HEAD = 20;
	private static final int CARD = 78;
	private static final int ROW = 22;

	private enum Tab {
		LOOKS, CAPES, EMOTES
	}

	private static Tab tab = Tab.LOOKS;

	private final Map<Tab, AbstractWidget> tabs = new HashMap<>();
	private final Map<String, AbstractWidget> looks = new HashMap<>();
	private final Map<String, AbstractWidget> capes = new HashMap<>();
	private final List<AbstractWidget> emotes = new ArrayList<>();
	private final Scroller scroller = new Scroller();
	private final EditBox player;
	private final AbstractWidget find;
	private final AbstractWidget reload;
	private final AbstractWidget done;
	private final AbstractWidget previous;
	private final AbstractWidget next;
	private final AbstractWidget arms;
	private final AbstractWidget trash;
	private final AbstractWidget wear;
	private final AbstractWidget figure;
	private final PlayerMotion moves = new PlayerMotion(16F);
	private final String discord = Shared.text(Shared.json("discord.json"), "name");
	private String chosen;

	WardrobeLayout(Screen screen) {
		super(screen);
		Wardrobe.refresh(false);

		for (Tab each : Tab.values()) {
			this.tabs.put(each, Tone.on(add(Ui.button(Component.translatable("naviramenus.wardrobe." + each.name().toLowerCase(java.util.Locale.ROOT)), button -> {
				tab = each;
				this.scroller.top();
			}, (gfx, widget, highlighted) -> Ui.segment(gfx, widget, widget.getMessage(), tab == each, highlighted))), Tone.PAGE));
		}

		this.player = new EditBox(this.client.font, 0, 0, 120, 16, Component.translatable("naviramenus.wardrobe.player"));
		this.player.setHint(Ui.hint("naviramenus.wardrobe.player"));
		this.player.setMaxLength(16);
		add(this.player);
		this.find = add(Ui.button(Component.translatable("naviramenus.wardrobe.add"), button -> Wardrobe.add(this.player.getValue(), look -> {
			this.player.setValue("");
			choose(look.id());
		}), Ui.soft(Icon.PLUS, Ui.Type.NORMAL, null)));
		this.reload = icon("naviramenus.wardrobe.reload", Icon.REFRESH, () -> Wardrobe.refresh(true));
		this.done = Tone.on(icon("gui.done", Icon.CLOSE, screen::onClose), Tone.BACK);
		this.previous = Tone.on(icon("naviramenus.wardrobe.previous", Icon.PREVIOUS, () -> step(-1)), Tone.SELECT);
		this.next = Tone.on(icon("naviramenus.wardrobe.next", Icon.NEXT, () -> step(1)), Tone.SELECT);
		this.arms = add(Ui.button(Component.translatable("naviramenus.wardrobe.arms"), button -> {
			Wardrobe.Look look = look();

			if (look != null) {
				Wardrobe.change(look, !look.slim(), look.cape());
			}
		}, (gfx, widget, highlighted) -> {
			gfx.sprite(highlighted ? "field_hover" : "field", widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
			Ui.center(gfx, Component.translatable(look() != null && look().slim() ? "naviramenus.wardrobe.slim" : "naviramenus.wardrobe.wide"), Ui.Type.SMALL,
					widget.getX() + widget.getWidth() / 2F, widget.getY() + widget.getHeight() / 2F, widget.getWidth() - 8, widget.active ? Ui.INK : Ui.OFF);
		}));
		this.trash = icon("naviramenus.wardrobe.remove", Icon.TRASH, () -> {
			if (look() != null) {
				Wardrobe.remove(look());
			}
		});
		this.wear = add(Ui.button(Component.translatable("naviramenus.wardrobe.wear"), button -> {
			Wardrobe.Look look = look();

			if (look != null) {
				Wardrobe.wear(look, () -> {
					Tone.APPLY.play();
					this.moves.cheer();
				});
			}
		}, (gfx, widget, highlighted) -> Ui.primary(look() != null && Wardrobe.isWorn(look()) ? Icon.CHECK : Icon.SHIRT, Ui.Type.NORMAL, widget.getMessage()).paint(gfx, widget, highlighted)));

		for (PlayerMotion.Emote emote : PlayerMotion.Emote.values()) {
			this.emotes.add(Tone.on(addInner(Ui.button(Component.translatable("naviramenus.emote." + emote.name().toLowerCase(java.util.Locale.ROOT)), button -> this.moves.perform(emote), Ui.row(Icon.PERSON))), Tone.SELECT));
		}

		this.figure = add(Compat.playerWidget(this.client, 20, 20, this::look));
		((AnimatedPlayer) this.figure).naviramenus$setMotion(this.moves);
	}

	private AbstractWidget icon(String name, Icon icon, Runnable action) {
		AbstractWidget button = add(Ui.button(Component.translatable(name), pressed -> action.run(), (gfx, widget, highlighted) -> {
			gfx.sprite(!widget.active ? "soft_off" : highlighted ? "soft_hover" : "soft", widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
			icon.paint(gfx, widget.getX() + (widget.getWidth() - 9) / 2, widget.getY() + (widget.getHeight() - 9) / 2, 9, widget.active ? Ui.INK : Ui.OFF);
		}));
		button.setTooltip(Tooltip.create(Component.translatable(name)));
		return button;
	}

	/** Das gewählte Outfit, sonst das angezogene, sonst das erste. */
	private Wardrobe.Look look() {
		Wardrobe.Look fallback = null;

		for (Wardrobe.Look look : Wardrobe.looks()) {
			if (look.id().equals(this.chosen)) {
				return look;
			}

			if (fallback == null || Wardrobe.isWorn(look)) {
				fallback = look;
			}
		}

		return fallback;
	}

	private void choose(String id) {
		this.chosen = id;
		this.moves.perform(PlayerMotion.Emote.JUMP);
	}

	private void step(int by) {
		List<Wardrobe.Look> all = Wardrobe.looks();

		if (!all.isEmpty()) {
			choose(all.get(Math.floorMod(all.indexOf(look()) + by, all.size())).id());
		}
	}

	@Override
	public boolean scroll(double x, double y, double amount) {
		return this.scroller.scroll(x, y, amount);
	}

	@Override
	public void frame(Gfx gfx) {
		int width = Math.min(this.screen.width - 24, 660);
		int height = this.screen.height - 20;
		int left = (this.screen.width - width) / 2;
		int top = 10;
		float away = Ease.away(this.opened, 0F, 0.45F);
		gfx.sprite("panel", left, top, width, height);
		Ui.left(gfx, Component.translatable("naviramenus.wardrobe"), Ui.Type.TITLE, left + PAD, top + PAD + HEAD / 2F - 1, 90, Ui.INK);

		int stage = left + width - PAD - STAGE;
		stage(gfx, stage, top + PAD, height - 2 * PAD, away);
		int inner = width - 3 * PAD - STAGE;
		int x = left + PAD;
		int bar = Math.min(174, inner - 100);
		gfx.sprite("inset", x + inner - bar, top + PAD - 1, bar, HEAD);
		int at = x + inner - bar + 2;

		for (Tab each : Tab.values()) {
			place(this.tabs.get(each), at, top + PAD + 1, (bar - 4) / 3, HEAD - 4);
			at += (bar - 4) / 3;
		}

		int from = top + PAD + HEAD + 8;

		if (tab == Tab.LOOKS) {
			place(this.player, x + 1, from, inner - 96, 16);
			place(this.find, x + inner - 90, from - 1, 66, 18);
			place(this.reload, x + inner - 20, from - 1, 20, 18);
			from += 26;
		} else {
			hide(this.player);
			hide(this.find);
			hide(this.reload);
		}

		this.find.active = !Wardrobe.busy();
		this.reload.active = !Wardrobe.busy();
		cards(gfx, x, from, inner - 8, top + height - PAD - from);
	}

	/** Rechte Seite: Figur, darunter Name, Armbreite und der Knopf zum Anziehen. */
	private void stage(Gfx gfx, int x, int y, int height, float away) {
		Wardrobe.Look look = look();
		gfx.sprite("inset", x, y, STAGE, height);
		place(this.done, x + STAGE - 22, y + 4, 18, 18);
		int foot = y + height - 72;
		placeFigure(this.figure, this.moves, x + STAGE / 2F, foot - 6 + away * 14F, Math.min(190F, foot - y - 26F));
		place(this.previous, x + 6, foot, 18, 18);
		place(this.next, x + STAGE - 24, foot, 18, 18);
		Component name = Component.literal(look == null ? this.client.getUser().getName() : look.name());
		Ui.center(gfx, name, Ui.Type.NORMAL, x + STAGE / 2F, foot + 9, STAGE - 56, Ui.INK);
		place(this.arms, x + 6, foot + 23, STAGE - 34, 16);
		place(this.trash, x + STAGE - 24, foot + 23, 18, 16);
		place(this.wear, x + 6, foot + 43, STAGE - 12, 20);
		this.wear.active = look != null && !Wardrobe.busy();
		this.arms.active = look != null;
		this.trash.active = look != null;
		this.previous.active = Wardrobe.looks().size() > 1;
		this.next.active = this.previous.active;
		boolean on = look != null && Wardrobe.isWorn(look);
		this.wear.setMessage(Wardrobe.busy() ? Component.translatable("naviramenus.wardrobe.busy") : Component.translatable(on ? "naviramenus.wardrobe.again" : "naviramenus.wardrobe.wear"));

		// Meldungen stehen über der Figur, sonst das verknüpfte Discord-Konto.
		Component note = Wardrobe.note();

		if (note != null) {
			Ui.left(gfx, note, Ui.Type.SMALL, x + 8, y + 13, STAGE - 34, Wardrobe.failed() ? Ui.DANGER : 0xFF58D39B);
		} else if (!this.discord.isEmpty()) {
			Ui.left(gfx, Component.literal("Discord: " + this.discord), Ui.Type.SMALL, x + 8, y + 13, STAGE - 34, Ui.MUTED);
		}
	}

	private void cards(Gfx gfx, int x, int y, int width, int height) {
		List<AbstractWidget> shown = switch (tab) {
			case LOOKS -> Wardrobe.looks().stream().map(this::card).toList();
			case CAPES -> capeCards();
			case EMOTES -> this.emotes;
		};
		int columns = tab == Tab.EMOTES ? 2 : Math.max(2, width / 72);
		// So passen genau zwei Reihen ins Bild, wenn es nicht zu eng wird.
		int tall = tab == Tab.EMOTES ? ROW : Math.max(CARD, Math.min(104, (height - GAP) / 2));
		int rows = (shown.size() + columns - 1) / columns;
		this.scroller.area(x, y, width, height, rows * (tall + GAP) - GAP);
		inner().forEach(MenuLayout::hide);
		grid(shown, columns, x, this.scroller.start(), width, tall, GAP);
		this.scroller.paint(gfx, () -> { }, shown);
		Set<AbstractWidget> visible = new HashSet<>();

		for (AbstractWidget widget : shown) {
			if (this.scroller.shows(widget.getY(), tall)) {
				visible.add(widget);
			}
		}

		inner().forEach(widget -> widget.active = visible.contains(widget));

		if (shown.isEmpty()) {
			Ui.center(gfx, Component.translatable(tab == Tab.CAPES ? "naviramenus.wardrobe.no_capes" : "naviramenus.wardrobe.empty"), Ui.Type.SMALL, x + width / 2F, y + height / 2F, width, Ui.MUTED);
		}
	}

	private AbstractWidget card(Wardrobe.Look look) {
		return this.looks.computeIfAbsent(look.id(), id -> adopt(Ui.button(Component.literal(look.name()), button -> choose(id), (gfx, widget, highlighted) -> {
			for (Wardrobe.Look each : Wardrobe.looks()) {
				if (each.id().equals(id)) {
					paint(gfx, widget, each, highlighted);
				}
			}
		})));
	}

	private AbstractWidget adopt(AbstractWidget widget) {
		addInner(widget);
		Tone.on(widget, Tone.SELECT);
		((MenuView) this.screen).naviramenus$adopt(widget);
		return widget;
	}

	private void paint(Gfx gfx, AbstractWidget widget, Wardrobe.Look look, boolean highlighted) {
		int x = widget.getX();
		int y = widget.getY();
		int width = widget.getWidth();
		gfx.sprite("card", x, y, width, widget.getHeight());
		float scale = (widget.getHeight() - 24F) / 32F;
		doll(gfx, look, x + width / 2F, y + 7F, highlighted ? scale * 1.04F : scale);

		if (Wardrobe.isWorn(look)) {
			gfx.sprite("tag", x + 5, y + 5, 13, 13);
			Icon.CHECK.paint(gfx, x + 7, y + 7, 9);
		}

		gfx.sprite(look.equals(look()) ? "ring_on" : highlighted ? "ring_hover" : "ring", x, y, width, widget.getHeight());
		Ui.center(gfx, Component.literal(look.name()), Ui.Type.SMALL, x + width / 2F, y + widget.getHeight() - 9, width - 8, look.equals(look()) || highlighted ? Ui.WHITE : Ui.MUTED);
	}

	/** Der Skin von vorn, flach gezeichnet: erst die Haut, dann die zweite Schicht. */
	private static void doll(Gfx gfx, Wardrobe.Look look, float center, float y, float scale) {
		String skin = look.texture();
		int arm = look.slim() ? 3 : 4;
		int[][] parts = { { 4, 0, 8, 8, 8, 8 }, { 4, 8, 20, 20, 8, 12 }, { 4 - arm, 8, 44, 20, arm, 12 }, { 12, 8, 36, 52, arm, 12 }, { 4, 20, 4, 20, 4, 12 }, { 8, 20, 20, 52, 4, 12 },
				{ 4, 0, 40, 8, 8, 8 }, { 4, 8, 20, 36, 8, 12 }, { 4 - arm, 8, 44, 36, arm, 12 }, { 12, 8, 52, 52, arm, 12 }, { 4, 20, 4, 36, 4, 12 }, { 8, 20, 4, 52, 4, 12 } };
		gfx.at(center - 8F * scale, y, scale, () -> {
			for (int[] part : parts) {
				gfx.part(skin, part[0], part[1], part[4], part[5], part[2], part[3], part[4], part[5], 64, 64, Gfx.faded(0xFFFFFFFF));
			}
		});
	}

	private List<AbstractWidget> capeCards() {
		if (Wardrobe.capes().isEmpty()) {
			return List.of();
		}

		List<AbstractWidget> list = new ArrayList<>();
		list.add(cape("", CommonComponents.GUI_NO, null));

		for (Wardrobe.Cape each : Wardrobe.capes()) {
			list.add(cape(each.id(), Component.literal(each.name()), each));
		}

		return list;
	}

	private AbstractWidget cape(String id, Component name, Wardrobe.Cape cape) {
		return this.capes.computeIfAbsent(id, key -> adopt(Ui.button(cape == null ? Component.translatable("naviramenus.wardrobe.no_cape") : name, button -> {
			if (look() != null) {
				Wardrobe.change(look(), look().slim(), cape == null ? null : id);
			}
		}, (gfx, widget, highlighted) -> {
			boolean selected = look() != null && id.equals(look().cape() == null ? "" : look().cape());
			int x = widget.getX();
			int y = widget.getY();
			gfx.sprite("card", x, y, widget.getWidth(), widget.getHeight());

			if (cape != null && cape.texture() != null) {
				int tall = widget.getHeight() - 24;
				gfx.part(cape.texture(), x + (widget.getWidth() - tall * 10 / 16) / 2, y + 7, tall * 10 / 16, tall, 1F, 1F, 10, 16, 64, 32, Gfx.faded(0xFFFFFFFF));
			}

			gfx.sprite(selected ? "ring_on" : highlighted ? "ring_hover" : "ring", x, y, widget.getWidth(), widget.getHeight());
			Ui.center(gfx, widget.getMessage(), Ui.Type.SMALL, x + widget.getWidth() / 2F, y + widget.getHeight() - 9, widget.getWidth() - 8, selected || highlighted ? Ui.WHITE : Ui.MUTED);
		})));
	}
}
