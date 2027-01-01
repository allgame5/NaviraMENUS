package eu.codeflash.naviramenus;

import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.network.chat.Component;

/**
 * Der Weg vom Menü ins Spiel in einem Guss: Die Figur rennt los und das Menü gleitet weg, ein eigener Ladebildschirm
 * zeigt den Fortschritt, und zum Schluss blendet die Welt mit ihrem Namen ein.
 */
public final class Join {
	private static final float LEAVE_SECONDS = 0.55F;
	private static final float HOLD_SECONDS = 0.25F;
	private static final float REVEAL_SECONDS = 1.1F;
	private static final float TITLE_SECONDS = 4.2F;

	private enum Phase {
		NONE, LEAVING, LOADING, REVEALING
	}

	private static Phase phase = Phase.NONE;
	private static long since;
	private static Component title = Component.empty();
	private static Component kind = Component.empty();
	private static Component text = Component.empty();
	private static Runnable open;
	/** Wohin der Balken will und wo er gerade steht. Er läuft nie zurück. */
	private static float progress;
	private static float shown;
	private static long last;
	private static boolean saving;
	/** Vom Startknopf aus steht der Name schon fest. */
	private static boolean fromTitle;

	private static AbstractWidget player;
	private static PlayerMotion motion;

	private Join() {
	}

	/** Beginnt den Übergang. {@code action} betritt die Welt, sobald das Menü weggeglitten ist. */
	static void start(Component name, Component where, Runnable action) {
		begin(Phase.LEAVING, name, where);
		open = action;
		fromTitle = true;
		Tone.launch();
	}

	private static void begin(Phase next, Component name, Component where) {
		phase = next;
		since = System.nanoTime();
		last = since;
		title = name;
		kind = where;
		progress = 0F;
		shown = 0F;
		saving = false;
		fromTitle = false;
		open = null;
	}

	/** Das Hauptmenü ist wieder da. */
	static void reset() {
		phase = Phase.NONE;
		saving = false;
		open = null;
	}

	static boolean leaving() {
		return phase == Phase.LEAVING;
	}

	/** Wie weit das Menü schon weggeglitten ist, 0 bis 1. */
	static float left() {
		return phase == Phase.LOADING ? 1F : phase != Phase.LEAVING ? 0F : Settings.ANIMATIONS.on() ? Ease.clamp(Ease.seconds(since) / LEAVE_SECONDS) : 1F;
	}

	/** Vom Hauptmenü in jedem Bild aufgerufen: Ist das Menü weg, geht es in die Welt. */
	static void advance() {
		if (phase == Phase.LEAVING && left() >= 1F && open != null) {
			Runnable action = open;
			open = null;
			phase = Phase.LOADING;
			since = System.nanoTime();
			Minecraft.getInstance().execute(action);
		}
	}

	// ---- Ladebildschirm ----

	/** Eine Welt oder ein Server aus einer der Listen wird betreten. */
	public static void entering(String name, boolean server) {
		if (Theme.vanilla()) {
			return;
		}

		if (phase != Phase.LOADING || !fromTitle) {
			begin(Phase.LOADING, Component.literal(name), Component.translatable(server ? "menu.multiplayer" : "menu.singleplayer"));
			Tone.launch();
		}
	}

	/** Ob gerade eine Welt lädt. Nur dann gehören auch die allgemeinen Wartebildschirme von Minecraft dazu. */
	public static boolean active() {
		return phase == Phase.LOADING;
	}

	public static boolean saving(Screen screen) {
		return MenuLayout.key(screen.getTitle()).equals("menu.savingLevel");
	}

	/** Von allen Menüs außerhalb des Spiels: Zurück in einer Liste ist der Weg ins Spiel abgebrochen. */
	static void menu(Object screen) {
		if (phase == Phase.LOADING && (screen instanceof SelectWorldScreen || screen instanceof JoinMultiplayerScreen)) {
			reset();
		}
	}

	/**
	 * Zeichnet einen Ladebildschirm von Minecraft im eigenen Stil.
	 *
	 * @param status Text darunter oder {@code null}
	 * @param value Fortschritt von 0 bis 1, negativ, wenn unbekannt
	 * @return {@code false}, wenn Minecraft ihn selbst zeichnen soll, etwa beim Wechsel in den Nether
	 */
	public static boolean loading(Gfx gfx, Screen screen, Component status, float value) {
		Minecraft client = Minecraft.getInstance();

		if (Theme.vanilla()) {
			return false;
		}

		if (saving(screen)) {
			if (phase != Phase.LOADING || !saving) {
				Component name = name(client);
				begin(Phase.LOADING, name.getString().isEmpty() ? title : name, Component.translatable("menu.singleplayer"));
				saving = true;
			}
		} else if (phase == Phase.NONE || phase == Phase.REVEALING) {
			if (client.level != null) {
				return false;
			}

			begin(Phase.LOADING, name(client), Component.translatable(client.getSingleplayerServer() != null ? "menu.singleplayer" : "menu.multiplayer"));
		} else if (phase == Phase.LEAVING) {
			phase = Phase.LOADING;
		}

		// Erst wenn die Welt offen ist, steht ihr richtiger Name fest.
		if (client.getSingleplayerServer() != null || title.getString().isEmpty()) {
			title = name(client);
		}

		Component line = status == null || status.getString().isEmpty() ? Component.translatable(saving ? "menu.savingLevel" : "naviramenus.joining") : status;
		text = line;
		paint(gfx, screen, value);
		return true;
	}

	private static Component name(Minecraft client) {
		return client.getSingleplayerServer() != null ? Component.literal(client.getSingleplayerServer().getWorldData().getLevelName())
				: client.getCurrentServer() != null ? Component.literal(client.getCurrentServer().name) : Component.empty();
	}

	private static void paint(Gfx gfx, Screen screen, float value) {
		int width = screen.width;
		int height = screen.height;
		SceneRenderer.picture(gfx, width, height, 1F);
		MenuLayout.shades(gfx, width, height);

		if (Settings.PARTICLES.on()) {
			SceneRenderer.paintSnow(gfx, width, height, saving ? 0F : 1.3F);
		}

		long now = System.nanoTime();
		float delta = Math.min(0.1F, (now - last) / 1_000_000_000F);
		last = now;
		// Auch bei unbekanntem Fortschritt: Der Balken schleicht voran, ohne je anzukommen.
		progress = Math.max(progress, Math.max(Ease.clamp(value), 0.55F * (1F - (float) Math.exp(-Ease.seconds(since) * 0.2F))));
		shown += (progress - shown) * Math.min(1F, delta * 5F);

		runner(gfx, width, height, 0F);
		words(gfx, width, height, Ease.away(since, 0F, 0.45F));

		for (GuiEventListener child : List.copyOf(screen.children())) {
			// Abbrechen gibt es nur beim Verbinden mit einem Server.
			if (child instanceof PaintedButton painted && child instanceof AbstractWidget button) {
				if (painted.naviramenus$painter() == null) {
					Ui.paintWith(button, Ui.soft(null, Ui.Type.NORMAL, null));
				}

				MenuLayout.place(button, MenuLayout.margin(width), height / 2 + 46, 84, 22);
				gfx.widget(button);
			}
		}
	}

	/** Schild, Name, Stand und Balken. {@code away}: 0 am Platz, 1 weg. */
	private static void words(Gfx gfx, int width, int height, float away) {
		int margin = MenuLayout.margin(width);
		int column = MenuLayout.column(width);
		int y = height / 2 - 40;
		float before = Gfx.FADE[0];
		Gfx.FADE[0] = before * (1F - away);
		gfx.at(-24F * away, 0F, 1F, () -> {
			Ui.chip(gfx, "tag", kind, margin, y, 13, Ui.WHITE);
			Ui.left(gfx, title, Ui.Type.HERO, margin - 1, y + 30, column, Ui.WHITE);
			Ui.left(gfx, text, Ui.Type.NORMAL, margin, y + 51, column, 0xCCEEF2FA);
			bar(gfx, margin, y + 67, Math.min(column, 220));
		});
		Gfx.FADE[0] = before;
	}

	/** Die Figur rennt auf der Stelle, {@code ahead} von 0 bis 1 lässt sie rechts aus dem Bild laufen. */
	private static void runner(Gfx gfx, int width, int height, float ahead) {
		int margin = MenuLayout.margin(width);
		int column = MenuLayout.column(width);

		if (!Settings.PLAYER.on() || width - 2 * margin - column < 110) {
			return;
		}

		if (player == null) {
			player = Compat.playerWidget(Minecraft.getInstance(), 20, 20, () -> null);
			motion = new PlayerMotion(16F);
			((AnimatedPlayer) player).naviramenus$setMotion(motion);
		}

		float center = (column + width) / 2F;
		motion.run(!saving, 1);
		MenuLayout.placeFigure(player, motion, center + ahead * (width - center) * 1.8F, height - MenuLayout.FOOT, MenuLayout.figureHeight(height));
		gfx.widget(player);
	}

	private static void bar(Gfx gfx, int x, int y, int width) {
		gfx.sprite("bar_track", x, y, width, 6);
		float filled = Math.max(6F, width * shown);
		int whole = (int) Math.ceil(filled);
		gfx.sprite("bar_fill", x, y, whole, 6);

		// Heller Schein, der immer wieder über den Balken läuft.
		float way = Ease.seconds(since) * 0.7F % 1.6F;

		if (whole > 30 && way < 1F) {
			int glow = Math.round(170F * (float) Math.sin(way * Math.PI)) << 24 | 0xFFFFFF;
			gfx.at(x + (filled - 30F) * way, y, 1F, () -> gfx.image(Gfx.Image.GLOW, 0, 0, 30, 6, glow));
		}
	}

	// ---- Ankunft in der Welt ----

	public static boolean arriving() {
		return phase == Phase.LOADING || phase == Phase.REVEALING;
	}

	/** Liegt nach der Ankunft kurz über dem Spiel. */
	public static void arrive(Gfx gfx) {
		Minecraft client = Minecraft.getInstance();

		if (phase == Phase.LOADING && !saving && client.player != null) {
			if (Compat.screen(client) == null) {
				phase = Phase.REVEALING;
				since = System.nanoTime();
				Tone.ARRIVE.play();
			} else if (Ease.seconds(last) > 1F) {
				// Ein anderer Bildschirm kam dazwischen, dann stört das Einblenden nur noch.
				phase = Phase.NONE;
			}
		}

		if (phase != Phase.REVEALING) {
			return;
		}

		float time = Ease.seconds(since);

		if (time > TITLE_SECONDS || !Settings.ANIMATIONS.on()) {
			phase = Phase.NONE;
			return;
		}

		int width = client.getWindow().getGuiScaledWidth();
		int height = client.getWindow().getGuiScaledHeight();
		float gone = Ease.smooth((time - HOLD_SECONDS) / REVEAL_SECONDS);

		if (gone < 1F) {
			Gfx.FADE[0] = 1F - gone;
			// Das Bild kommt dem Betrachter entgegen, als ginge man hindurch.
			SceneRenderer.picture(gfx, width, height, 1F + 0.22F * Ease.in(gone * 1.1F));
			MenuLayout.shades(gfx, width, height);
			words(gfx, width, height, Ease.smooth(time / 0.35F));
			Gfx.FADE[0] = 1F;
			// Die Figur läuft voraus in die Welt.
			runner(gfx, width, height, Ease.in(time / 0.8F));
		}

		float in = Ease.out((time - 0.55F) / 0.8F);
		float out = Ease.in((time - TITLE_SECONDS + 0.7F) / 0.7F);
		Gfx.FADE[0] = Ease.clamp(in * (1F - out));
		float middle = height * 0.27F;
		int line = Math.round(Math.min(150F, width * 0.3F) * in);
		// Weicher dunkler Schein, damit die Schrift auch vor hellem Himmel zu lesen ist.
		int glow = Math.min(width, 340);
		gfx.image(Gfx.Image.FLAKE, (width - glow) / 2, Math.round(middle) - 62, glow, 130, 0x8C070A10);
		Ui.center(gfx, kind, Ui.Type.NORMAL, width / 2F, middle - 22F - 6F * (1F - in), width - 40, Theme.current().bright);
		Ui.center(gfx, title, Ui.Type.HERO, width / 2F, middle, width - 40, Ui.WHITE);
		gfx.sprite("bar_fill", (width - line) / 2, Math.round(middle + 16F), line, 2);
		Ui.center(gfx, Component.translatable("naviramenus.welcome", client.getUser().getName()), Ui.Type.NORMAL, width / 2F, middle + 28F + 6F * (1F - in), width - 40, Ui.INK);
		Gfx.FADE[0] = 1F;
	}
}
