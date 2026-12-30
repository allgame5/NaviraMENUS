package eu.codeflash.naviramenus;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;

/** Bildkarten für Welten und Server. */
final class Cards {
	private static final String[] PICTURES = { "autumn", "bridge", "coral", "dropper", "camp", "bamboo" };

	private Cards() {
	}

	/** Jeder Eintrag behält möglichst sein Bild. Nah beieinander kommt keines doppelt vor. */
	static String picture(List<Recent.Entry> entries, int index) {
		Deque<Integer> near = new ArrayDeque<>();

		for (int i = 0; i <= index; i++) {
			int number = Math.floorMod(entries.get(i).id().hashCode(), PICTURES.length);

			while (near.contains(number)) {
				number = (number + 1) % PICTURES.length;
			}

			near.addLast(number);

			if (near.size() > PICTURES.length - 1) {
				near.removeFirst();
			}
		}

		return PICTURES[near.getLast()];
	}

	static void paint(Gfx gfx, AbstractWidget widget, String picture, Recent.Entry entry, boolean selected, boolean highlighted) {
		gfx.sprite("art_" + picture, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
		Ui.picture(gfx, widget, Ui.Type.NORMAL, entry.name(), selected, highlighted);

		if (entry.server() != null) {
			Icon.SERVER.paint(gfx, widget.getX() + widget.getWidth() - 16, widget.getY() + 6, 10);
		}
	}
}
