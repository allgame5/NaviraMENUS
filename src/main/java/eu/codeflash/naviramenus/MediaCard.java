package eu.codeflash.naviramenus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.Component;

/**
 * Was gerade auf dem PC läuft. Der Navira Launcher fragt das System und schreibt es nach ~/.navira/playing,
 * Befehle gehen auf demselben Weg zurück. Ohne offenen Launcher ist die Karte nicht zu sehen.
 */
final class MediaCard {
	static final int HEIGHT = 32;
	static final int FLAT = 24;
	private static final int BUTTONS = 48;
	private static final String COVER = "dynamic/cover.png";
	private static final long POLL = 400_000_000L;
	/** Der Launcher meldet sich alle zehn Sekunden. Danach gilt er als beendet. */
	private static final long FRESH = 30_000L;

	private record Song(String title, String artist, String app, boolean seek, boolean playing, long position, long duration, long at, boolean cover) {
	}

	private static Song song;
	private static String cover = "";
	private static long polled = System.nanoTime() - POLL;

	private final AbstractWidget previous;
	private final AbstractWidget toggle;
	private final AbstractWidget next;
	private final AbstractWidget seek;
	/** Ob die Karte an diesem Ort erwünscht ist. */
	private final Settings wanted;

	MediaCard(MenuLayout layout, Settings wanted) {
		this.wanted = wanted;
		this.previous = button(layout, "previous", Icon.PREVIOUS);
		this.toggle = layout.add(Ui.button(Component.translatable("naviramenus.media.toggle"), button -> send("toggle"),
				(gfx, widget, highlighted) -> {
					gfx.sprite(highlighted ? "primary_hover" : "primary", widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
					(song != null && song.playing ? Icon.PAUSE : Icon.PLAY).paint(gfx, widget.getX() + 4, widget.getY() + 4, 8, Ui.WHITE);
				}));
		this.next = button(layout, "next", Icon.NEXT);
		this.seek = layout.add(Ui.button(Component.translatable("naviramenus.media.seek"), button -> jump(), (gfx, widget, highlighted) -> { }));
	}

	private static AbstractWidget button(MenuLayout layout, String action, Icon icon) {
		return layout.add(Ui.button(Component.translatable("naviramenus.media." + action), button -> send(action), Ui.small(icon, false)));
	}

	/** Springt an die Stelle, auf die geklickt wurde. */
	private void jump() {
		if (song != null && song.seek && song.duration > 0) {
			double part = (Compat.mouseX(Minecraft.getInstance()) - this.seek.getX()) / Math.max(1, this.seek.getWidth());
			long position = Math.round(song.duration * Math.max(0D, Math.min(1D, part)));
			song = new Song(song.title, song.artist, song.app, true, song.playing, position, song.duration, System.currentTimeMillis(), song.cover);
			polled = System.nanoTime() + POLL;
			send("seek", position);
		}
	}

	private static void send(String action) {
		send(action, 0L);
	}

	private static void send(String action, long position) {
		JsonObject command = new JsonObject();
		command.addProperty("position", position);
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
			song = new Song(Shared.text(now, "title"), Shared.text(now, "artist"), Shared.text(now, "app"), Shared.flag(now, "seek"), Shared.flag(now, "playing"), now.get("position").getAsLong(), now.get("duration").getAsLong(), now.get("at").getAsLong(), known);
		} catch (RuntimeException e) {
			song = null;
		}
	}

	boolean visible() {
		if (!Settings.MUSIC.on() || !this.wanted.on()) {
			return false;
		}

		poll();
		return song != null;
	}

	void hide() {
		MenuLayout.hide(this.previous);
		MenuLayout.hide(this.toggle);
		MenuLayout.hide(this.next);
		MenuLayout.hide(this.seek);
	}

	void paint(Gfx gfx, int x, int y, int width) {
		gfx.sprite("bar", x, y, width, HEIGHT);
		int start = Settings.MUSIC_COVER.on() ? 34 : 9;
		cover(gfx, x + 4, y + 4, 24);
		int space = width - start - BUTTONS - 8;
		// Ohne Leiste rückt der Text in die Mitte.
		float line = progress(gfx, x + start, y + 26, width - start - 5) ? y + 9F : y + 11F;
		Ui.wandering(gfx, Component.literal(song.title), Ui.Type.NORMAL, x + start, line, space, Ui.INK);
		beat(gfx, x + start, Math.round(line + 7F));
		String from = song.artist.isEmpty() || song.app.isEmpty() ? song.artist + song.app : song.artist + " \u00b7 " + song.app;
		Ui.left(gfx, shorten(from, Ui.Type.SMALL, space - 12), Ui.Type.SMALL, x + start + 12, line + 9.5F, space - 12, Ui.MUTED);
		place(x + width - BUTTONS - 3, y + 5);
	}

	/** Flache Fassung für das Pausemenü: Titel und Künstler stehen nebeneinander. */
	void paintFlat(Gfx gfx, int x, int y, int width) {
		gfx.sprite("bar", x, y, width, FLAT);
		int start = Settings.MUSIC_COVER.on() ? 26 : 9;
		cover(gfx, x + 4, y + 4, 16);
		int space = width - start - BUTTONS - 9;
		float line = progress(gfx, x + start, y + FLAT - 4, width - start - 6) ? y + 10F : y + FLAT / 2F;
		beat(gfx, x + start, Math.round(line - 4F));
		Component title = Component.literal(song.title);
		int name = Math.min(space - 13, Ui.width(title, Ui.Type.NORMAL));
		Ui.wandering(gfx, title, Ui.Type.NORMAL, x + start + 13, line, name, Ui.INK);

		if (space - name > 45) {
			Ui.left(gfx, shorten(song.artist, Ui.Type.SMALL, space - name - 20), Ui.Type.SMALL, x + start + 20 + name, line + 0.5F, space - name - 20, Ui.MUTED);
		}

		place(x + width - BUTTONS - 3, y + (Settings.MUSIC_PROGRESS.on() ? 2 : 4));
	}

	/** Das Cover oder, wenn der Player keines liefert, eine Note auf der Designfarbe. */
	private static void cover(Gfx gfx, int x, int y, int size) {
		if (!Settings.MUSIC_COVER.on()) {
			return;
		}

		if (song.cover) {
			gfx.part(COVER, x, y, size, size, 0F, 0F, 128, 128, 128, 128, Gfx.faded(0xFFFFFFFF));
		} else {
			gfx.sprite("primary", x, y, size, size);
			Icon.MUSIC.paint(gfx, x + (size - 10) / 2, y + (size - 10) / 2, 10, Ui.WHITE);
		}
	}

	/** Drei Balken, die sich zur Musik bewegen und bei Pause flach liegen. */
	private static void beat(Gfx gfx, int x, int y) {
		double time = System.nanoTime() / 1.0E9D;
		int color = Gfx.faded(Theme.current().bright);

		for (int i = 0; i < 3; i++) {
			double high = song.playing && Settings.ANIMATIONS.on() ? 0.5D + 0.5D * Math.sin(time * (5.5D + i * 1.7D) + i * 2D) : song.playing ? 0.3D + 0.3D * i : 0D;
			int tall = 2 + (int) Math.round(high * 5D);
			gfx.fill(x + i * 3, y + 7 - tall, x + i * 3 + 2, y + 7, color);
		}
	}

	/** Die Leiste mit der Stelle im Lied. Ein Klick springt dorthin, wenn der Player das kann. */
	private boolean progress(Gfx gfx, int x, int y, int length) {
		if (song.duration <= 0 || !Settings.MUSIC_PROGRESS.on()) {
			MenuLayout.hide(this.seek);
			return false;
		}

		double position = song.position + (song.playing ? (System.currentTimeMillis() - song.at) / 1000D : 0D);
		int done = (int) (length * Math.max(0D, Math.min(1D, position / song.duration)));
		gfx.sprite("track", x, y, length, 2);
		gfx.sprite("track_fill", x, y, Math.max(4, done), 2);

		if (song.seek) {
			MenuLayout.place(this.seek, x, y - 3, length, 7);

			if (Ui.highlighted(this.seek)) {
				gfx.sprite("knob_hover", x + Math.max(0, Math.min(length - 4, done - 2)), y - 2, 4, 6);
			}
		} else {
			MenuLayout.hide(this.seek);
		}

		return true;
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
