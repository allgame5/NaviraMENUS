package eu.codeflash.naviramenus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import com.google.gson.JsonObject;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/**
 * Was gerade auf dem PC läuft. Der Navira Launcher fragt das System und schreibt es nach ~/.navira/playing,
 * Befehle gehen auf demselben Weg zurück. Ohne offenen Launcher ist die Karte nicht zu sehen.
 */
final class MediaCard {
	static final int HEIGHT = 32;
	static final int FLAT = 24;
	private static final String COVER = "dynamic/cover.png";
	private static final long POLL = 400_000_000L;
	/** Der Launcher meldet sich alle zehn Sekunden. Danach gilt er als beendet. */
	private static final long FRESH = 30_000L;

	private record Song(String title, String artist, boolean playing, long position, long duration, long at, boolean cover) {
	}

	private static Song song;
	private static String cover = "";
	private static long polled = System.nanoTime() - POLL;

	private final AbstractWidget previous;
	private final AbstractWidget toggle;
	private final AbstractWidget next;

	MediaCard(MenuLayout layout) {
		this.previous = button(layout, "previous", Icon.PREVIOUS);
		this.toggle = layout.add(Ui.button(Component.translatable("naviramenus.media.toggle"), button -> send("toggle"),
				(gfx, widget, highlighted) -> Ui.small(song != null && song.playing ? Icon.PAUSE : Icon.PLAY, false).paint(gfx, widget, highlighted)));
		this.next = button(layout, "next", Icon.NEXT);
	}

	private static AbstractWidget button(MenuLayout layout, String action, Icon icon) {
		return layout.add(Ui.button(Component.translatable("naviramenus.media." + action), button -> send(action), Ui.small(icon, false)));
	}

	private static void send(String action) {
		JsonObject command = new JsonObject();
		command.addProperty("action", action);
		command.addProperty("at", System.currentTimeMillis());

		try {
			Shared.write("playing/command.json", command.toString().getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			System.err.println("[Navira Menus] Player nicht erreicht: " + e);
		}
	}

	private static void poll() {
		if (System.nanoTime() - polled < POLL) {
			return;
		}

		polled = System.nanoTime();

		try {
			if (System.currentTimeMillis() - Files.getLastModifiedTime(Shared.file("playing/now.json")).toMillis() > FRESH) {
				song = null;
				return;
			}
		} catch (IOException e) {
			song = null;
			return;
		}

		JsonObject now = Shared.json("playing/now.json");

		// Wird gerade geschrieben: Der letzte Stand bleibt stehen.
		if (Shared.text(now, "title").isEmpty()) {
			return;
		}

		String key = Shared.text(now, "cover");
		boolean known = !key.isEmpty() && key.equals(cover);

		if (!key.isEmpty() && !known) {
			try {
				known = Pictures.load(COVER, Files.readAllBytes(Shared.file("playing/cover.png")));
				cover = known ? key : "";
			} catch (IOException e) {
				known = false;
			}
		}

		try {
			song = new Song(Shared.text(now, "title"), Shared.text(now, "artist"), Shared.flag(now, "playing"), now.get("position").getAsLong(), now.get("duration").getAsLong(), now.get("at").getAsLong(), known);
		} catch (RuntimeException e) {
			song = null;
		}
	}

	boolean visible() {
		poll();
		return song != null;
	}

	void hide() {
		MenuLayout.hide(this.previous);
		MenuLayout.hide(this.toggle);
		MenuLayout.hide(this.next);
	}

	void paint(Gfx gfx, int x, int y, int width) {
		gfx.sprite("bar", x, y, width, HEIGHT);

		if (song.cover) {
			gfx.part(COVER, x + 4, y + 4, 24, 24, 0F, 0F, 128, 128, 128, 128, Gfx.faded(0xFFFFFFFF));
		} else {
			gfx.sprite("inset", x + 4, y + 4, 24, 24);
			Icon.MUSIC.paint(gfx, x + 11, y + 11, 10, Ui.MUTED);
		}

		int buttons = 48;
		int space = width - 34 - buttons - 4;
		Ui.wandering(gfx, Component.literal(song.title), Ui.Type.NORMAL, x + 33, y + 10, space, Ui.INK);
		Ui.left(gfx, shorten(song.artist, Ui.Type.SMALL, space), Ui.Type.SMALL, x + 33, y + 19.5F, space, Ui.MUTED);

		progress(gfx, x + 33, y + 26, width - 37);
		place(x + width - buttons - 2, y + 5);
	}

	/** Flache Fassung für das Pausemenü: Titel und Künstler stehen nebeneinander. */
	void paintFlat(Gfx gfx, int x, int y, int width) {
		gfx.sprite("bar", x, y, width, FLAT);

		if (song.cover) {
			gfx.part(COVER, x + 4, y + 4, 16, 16, 0F, 0F, 128, 128, 128, 128, Gfx.faded(0xFFFFFFFF));
		} else {
			Icon.MUSIC.paint(gfx, x + 7, y + 7, 10, Ui.MUTED);
		}

		int buttons = 48;
		int space = width - 26 - buttons - 6;
		Component title = Component.literal(song.title);
		int name = Math.min(space, Ui.width(title, Ui.Type.NORMAL));
		Ui.wandering(gfx, title, Ui.Type.NORMAL, x + 26, y + 11, name, Ui.INK);

		if (space - name > 30) {
			Ui.left(gfx, shorten(song.artist, Ui.Type.SMALL, space - name - 7), Ui.Type.SMALL, x + 33 + name, y + 11.5F, space - name - 7, Ui.MUTED);
		}

		progress(gfx, x + 26, y + FLAT - 4, width - 32);
		place(x + width - buttons - 2, y + 3);
	}

	private static void progress(Gfx gfx, int x, int y, int length) {
		if (song.duration > 0) {
			double position = song.position + (song.playing ? (System.currentTimeMillis() - song.at) / 1000D : 0D);
			gfx.sprite("track", x, y, length, 2);
			gfx.sprite("track_fill", x, y, Math.max(4, (int) (length * Math.max(0D, Math.min(1D, position / song.duration)))), 2);
		}
	}

	private void place(int x, int y) {
		MenuLayout.place(this.previous, x, y, 16, 16);
		MenuLayout.place(this.toggle, x + 16, y, 16, 16);
		MenuLayout.place(this.next, x + 32, y, 16, 16);
	}

	/** Kürzt mit Punkten, statt die Schrift winzig zu machen. */
	static Component shorten(String text, Ui.Type type, int space) {
		Component whole = Component.literal(text);

		if (Ui.width(whole, type) <= space) {
			return whole;
		}

		int end = text.length();

		while (end > 1 && Ui.width(Component.literal(text.substring(0, end).stripTrailing() + "..."), type) > space) {
			end--;
		}

		return Component.literal(text.substring(0, end).stripTrailing() + "...");
	}
}
