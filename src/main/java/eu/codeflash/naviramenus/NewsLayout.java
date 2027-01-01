package eu.codeflash.naviramenus;

import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Alle Neuigkeiten untereinander. Ein Klick öffnet die Seite dazu im Browser. */
final class NewsLayout extends MenuLayout {
	private static final int PAD = 14;
	private static final int ROW = 56;

	private final Map<News.Item, AbstractWidget> cards = new HashMap<>();
	private final Scroller scroller = new Scroller();
	private final AbstractWidget done;

	NewsLayout(Screen screen) {
		super(screen);
		this.done = add(Ui.button(CommonComponents.GUI_DONE, button -> screen.onClose(), Ui.primary(null, Ui.Type.NORMAL, null)));
	}

	static String date(News.Item item) {
		return DateFormat.getDateInstance(DateFormat.MEDIUM).format(Date.from(item.date()));
	}

	@Override
	public boolean scroll(double x, double y, double amount) {
		return this.scroller.scroll(x, y, amount);
	}

	@Override
	public void frame(Gfx gfx) {
		int width = Math.min(this.screen.width - 24, 560);
		int height = this.screen.height - 20;
		int x = (this.screen.width - width) / 2;
		gfx.sprite("panel", x, 10, width, height);
		Ui.left(gfx, Component.translatable("naviramenus.news"), Ui.Type.TITLE, x + PAD, 10 + PAD + 9, width - 120, Ui.INK);
		place(this.done, x + width - PAD - 68, 10 + PAD, 68, 18);
		List<News.Item> items = News.items();
		News.read();
		List<AbstractWidget> shown = new ArrayList<>();

		for (News.Item item : items) {
			shown.add(this.cards.computeIfAbsent(item, each -> {
				AbstractWidget card = addInner(Ui.button(Component.literal(each.title()), button -> open(each), (g, widget, highlighted) -> paint(g, widget, each, highlighted)));
				((MenuView) this.screen).naviramenus$adopt(card);
				return card;
			}));
		}

		int top = 10 + PAD + 28;
		int inner = width - 2 * PAD - 6;
		this.scroller.area(x + PAD, top, inner, 10 + height - PAD - top, items.size() * (ROW + GAP) - GAP);
		grid(shown, 1, x + PAD, this.scroller.start(), inner, ROW, GAP);
		shown.forEach(card -> card.active = this.scroller.shows(card.getY(), ROW));
		this.scroller.paint(gfx, () -> { }, shown);

		if (items.isEmpty()) {
			Ui.center(gfx, Component.translatable(News.loading() ? "naviramenus.news.loading" : "naviramenus.news.none"), Ui.Type.NORMAL, this.screen.width / 2F, this.screen.height / 2F, inner, Ui.MUTED);
		}
	}

	private static void open(News.Item item) {
		// Nur sichere Adressen, denn sie kommen aus dem Internet.
		if (item.url().startsWith("https://")) {
			Compat.browse(item.url());
		}
	}

	private static void paint(Gfx gfx, AbstractWidget widget, News.Item item, boolean highlighted) {
		int x = widget.getX();
		int y = widget.getY();
		int width = widget.getWidth();
		gfx.sprite(highlighted ? "field_hover" : "field", x, y, width, widget.getHeight());
		int tag = Ui.chip(gfx, item.navira() ? "tag" : "chip", Component.literal(item.navira() ? "Navira" : "Minecraft"), x + 8, y + 7, 12, item.navira() ? Ui.WHITE : Ui.INK);
		Ui.left(gfx, Component.literal(date(item)), Ui.Type.SMALL, x + 14 + tag, y + 13, 90, Ui.MUTED);
		Icon.OPEN.paint(gfx, x + width - 17, y + 8, 9, highlighted ? Ui.INK : Ui.MUTED);
		Ui.left(gfx, MediaCard.shorten(item.title(), Ui.Type.NORMAL, width - 16), Ui.Type.NORMAL, x + 8, y + 28, width - 16, Ui.INK);
		String rest = item.text();

		for (int line = 0; line < 2 && !rest.isEmpty(); line++) {
			int end = line == 1 ? rest.length() : fit(rest, width - 16);
			Ui.left(gfx, MediaCard.shorten(rest.substring(0, end), Ui.Type.SMALL, width - 16), Ui.Type.SMALL, x + 8, y + 39 + line * 9, width - 16, Ui.MUTED);
			rest = rest.substring(end).strip();
		}
	}

	/** So viele Zeichen passen in eine Zeile, möglichst bis zum Ende eines Worts. */
	static int fit(String text, int space) {
		int end = 0;

		for (int next = text.indexOf(' '); end < text.length(); next = text.indexOf(' ', end + 1)) {
			int to = next < 0 ? text.length() : next;

			if (Ui.width(Component.literal(text.substring(0, to)), Ui.Type.SMALL) > space) {
				return end == 0 ? to : end;
			}

			end = to;
		}

		return text.length();
	}
}
