package eu.codeflash.naviramenus;

import java.util.HashMap;
import java.util.Map;

import net.minecraft.client.gui.components.AbstractWidget;

/** Bildkarten für Welten und Server. */
final class Cards {
	private static final String[] PICTURES = { "autumn", "bridge", "coral", "dropper", "camp", "bamboo" };

	private static final Map<String, Integer> GIVEN = new HashMap<>();

	private Cards() {
	}

	/** Jeder Eintrag behält sein Bild, auf der Startseite wie beim schnellen Wechsel. Doppelt wird es erst, wenn alle vergeben sind. */
	private static String picture(Recent.Entry entry) {
		return PICTURES[GIVEN.computeIfAbsent(entry.id(), id -> {
			int number = Math.floorMod(id.hashCode(), PICTURES.length);

			for (int i = 0; i < PICTURES.length && GIVEN.size() < PICTURES.length && GIVEN.containsValue(number); i++) {
				number = (number + 1) % PICTURES.length;
			}

			return number;
		})];
	}

	static void paint(Gfx gfx, AbstractWidget widget, Recent.Entry entry, boolean selected, boolean highlighted) {
		Sprites.picture(gfx, "art_" + picture(entry), 640, 368, widget);
		Ui.picture(gfx, widget, Ui.Type.NORMAL, entry.name(), selected, highlighted);

		if (entry.server() != null) {
			Icon.SERVER.paint(gfx, widget.getX() + widget.getWidth() - 16, widget.getY() + 6, 10);
		}
	}
}
