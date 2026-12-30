package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelResource;

/** Schneller Wechsel: alle Server der Liste und die zuletzt gespielten Welten als Karten. Ein Klick genügt. */
final class SwitchLayout extends MenuLayout {
	private static final int CARD = 54;

	private final List<Recent.Entry> entries;
	private final List<AbstractWidget> cards = new ArrayList<>();
	private final AbstractWidget back;
	private final AbstractWidget more;
	private int page;

	SwitchLayout(Screen screen) {
		super(screen);
		this.entries = Recent.all(this.client);

		for (int i = 0; i < this.entries.size(); i++) {
			Recent.Entry entry = this.entries.get(i);
			String picture = Cards.picture(this.entries, i);
			boolean here = here(entry);
			AbstractWidget card = add(Ui.button(entry.name(), button -> go(entry), (gfx, widget, highlighted) -> {
				Cards.paint(gfx, widget, picture, entry, here, highlighted);

				if (here) {
					Ui.chip(gfx, "tag", Component.translatable("naviramenus.switch.here"), widget.getX() + 6, widget.getY() + 6, 13, Ui.WHITE);
				}
			}));
			card.active = !here;
			this.cards.add(card);
		}

		this.back = add(Ui.button(CommonComponents.GUI_BACK, button -> screen.onClose(), Ui.primary(null, Ui.Type.NORMAL, null)));
		this.more = add(Ui.button(Component.translatable("naviramenus.switch.more"), button -> this.page++, Ui.soft(Icon.MORE, Ui.Type.NORMAL, null)));
		// Im Vanilla-Design zeichnet Minecraft die Knöpfe, der Platz kommt trotzdem von hier.
		arrange(panel());
	}

	private boolean here(Recent.Entry entry) {
		if (entry.world() != null) {
			// Der Ordner zählt, denn zwei Welten können gleich heißen.
			return this.client.getSingleplayerServer() != null && this.client.getSingleplayerServer().getWorldPath(LevelResource.ROOT)
					.toAbsolutePath().normalize().endsWith(entry.world().getLevelId());
		}

		ServerData server = this.client.getCurrentServer();
		return this.client.getSingleplayerServer() == null && server != null && server.ip.equalsIgnoreCase(entry.server().ip);
	}

	private void go(Recent.Entry entry) {
		if (this.client.level != null) {
			Compat.leave(this.client);
		}

		Compat.open(current -> new TitleScreen());
		entry.open(this.client, Compat.screen(this.client));
	}

	@Override
	public void frame(Gfx gfx) {
		Panel panel = panel();
		panel.paint(gfx, Component.translatable("naviramenus.switch"));
		arrange(panel);

		if (this.entries.isEmpty()) {
			Ui.center(gfx, Component.translatable("naviramenus.switch.empty"), Ui.Type.NORMAL, this.screen.width / 2F, (panel.top() + panel.bottom()) / 2F, panel.inner(), Ui.MUTED);
		}
	}

	private int columns() {
		return this.screen.width >= 440 ? 3 : 2;
	}

	/** So viele Zeilen, wie die Karten brauchen, höchstens so viele, wie auf den Bildschirm passen. */
	private int rows() {
		int most = Math.max(1, (Panel.room(this.screen) + GAP) / (CARD + GAP));
		return Math.max(1, Math.min(most, (this.entries.size() + columns() - 1) / columns()));
	}

	private Panel panel() {
		return Panel.of(this.screen, rows() * (CARD + GAP) - GAP);
	}

	private void arrange(Panel panel) {
		int columns = columns();
		int rows = rows();
		int size = columns * rows;
		int pages = Math.max(1, (this.cards.size() + size - 1) / size);
		int from = this.page % pages * size;
		int to = Math.min(this.cards.size(), from + size);
		this.cards.forEach(MenuLayout::hide);
		grid(this.cards.subList(from, to), columns, panel.left(), panel.top(), panel.inner(), CARD, GAP);
		place(this.back, panel.right() - 68, panel.y() + Panel.PAD, 68, Panel.HEAD);
		this.more.active = pages > 1;

		if (pages > 1) {
			place(this.more, panel.right() - 68 - GAP - 72, panel.y() + Panel.PAD, 72, Panel.HEAD);
		} else {
			hide(this.more);
		}
	}
}
