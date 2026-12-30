package eu.codeflash.naviramenus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * Der Bildschirm, während Minecraft startet oder Texturen neu lädt: Das Logo setzt sich aus seinen drei Teilen zusammen,
 * darunter füllen sich die Bausteine. Danach fliegt das Logo an seinen Platz oben links auf der Startseite.
 *
 * <p>Beim ersten Start gibt es noch keine Schrift, deshalb kommt alles ohne Text aus.
 */
public final class Start {
	private static final int SIZE = 84;
	private static final int LOADER = 140;
	private static final float FLIGHT_SECONDS = 0.8F;
	private static final long LANDED_NANOS = 450_000_000L;
	private static final int LEFT = 0xFF5B93FF;
	private static final int BEAM = 0xFFD5E3FF;
	private static final int RIGHT = 0xFF2F6FED;
	/** Abdunklung des Bildes, damit Logo und Bausteine im Mittelpunkt stehen. */
	private static final int VEIL = 0x070A10;
	private static final float VEIL_ALPHA = 0.55F;

	/** Der Ladebildschirm, der gerade zu sehen ist oder zuletzt war. */
	private static Object overlay;
	private static long begun = System.nanoTime() - 60_000_000_000L;
	/** Letztes gezeichnetes Bild; anfangs lange her, damit nichts nachläuft. */
	private static long last = begun;
	private static long finished;
	private static boolean done;
	private static boolean greeted;
	private static float shown;

	private Start() {
	}

	/**
	 * Liegt über dem Ladebildschirm von Minecraft.
	 *
	 * @param source der Ladebildschirm; jeder neue beginnt von vorn
	 * @param over ob er über einem offenen Menü einblendet
	 * @param ready ob alles geladen ist und Minecraft ausblendet
	 */
	public static void paint(Gfx gfx, Object source, int width, int height, boolean over, boolean ready, float progress) {
		long now = System.nanoTime();

		if (overlay != source) {
			overlay = source;
			begun = now;
			last = now;
			done = false;
			shown = 0F;
		}

		float delta = Math.min(0.1F, (now - last) / 1_000_000_000F);
		last = now;

		if (ready && !done) {
			done = true;
			finished = now;

			// Nur beim Start des Spiels, nicht jedes Mal, wenn Texturen neu laden.
			if (!greeted) {
				greeted = true;
				Tone.START.play();
			}
		}

		float goal = ready ? 1F : Math.max(shown, progress);
		shown += (goal - shown) * Math.min(1F, delta * (ready ? 14F : 6F));
		boolean title = Compat.screen(Minecraft.getInstance()) instanceof TitleScreen;
		float ended = done ? Ease.seconds(finished) : 0F;
		// Die Startseite hat dasselbe Bild, dort geht es ohne Überblenden weiter.
		float alpha = (over ? Ease.clamp(Ease.seconds(begun) / 0.3F) : 1F) * (title ? 1F : 1F - Ease.smooth((ended - 0.35F) / 0.45F));
		float time = Settings.ANIMATIONS.on() ? Ease.seconds(begun) : 10F;

		Gfx.FADE[0] = alpha;
		SceneRenderer.picture(gfx, width, height, 1F);
		MenuLayout.shades(gfx, width, height);
		veil(gfx, width, height, alpha);

		if (Settings.PARTICLES.on()) {
			SceneRenderer.paintSnow(gfx, width, height, 0F);
		}

		mark(gfx, width / 2F, middle(height), SIZE, time, 1F);
		int wide = Loader.width(LOADER);
		Gfx.FADE[0] = alpha * Ease.smooth((time - 0.5F) / 0.4F) * (1F - Ease.smooth((ended - 0.35F) / 0.3F));
		Loader.paint(gfx, (width - wide) / 2, Math.round(middle(height) + SIZE / 2F) + 14, wide, shown, time);
		Gfx.FADE[0] = 1F;
	}

	private static void veil(Gfx gfx, int width, int height, float alpha) {
		gfx.fill(0, 0, width, height, Math.round(255F * VEIL_ALPHA * alpha) << 24 | VEIL);
	}

	/** Mitte des Logos. Zusammen mit den Bausteinen sitzt es genau in der Bildmitte. */
	private static float middle(int height) {
		return height / 2F - 11F;
	}

	/** Ab wann sich die Startseite aufbauen soll: erst wenn das Logo die Mitte verlassen hat, sonst flöge es über den Titel. */
	static long later(long opened) {
		long landed = last + LANDED_NANOS;
		return landed - opened > 0L ? landed : opened;
	}

	/** Ob das Logo noch unterwegs zu seinem Platz ist. */
	static boolean flying() {
		return Settings.ANIMATIONS.on() && Ease.seconds(last) < FLIGHT_SECONDS;
	}

	/** Zeichnet das Logo auf dem Weg nach oben links. {@code x} und {@code y} sind die Mitte des Ziels. */
	static void land(Gfx gfx, int width, int height, float x, float y, float size) {
		float way = Ease.seconds(last) / FLIGHT_SECONDS;
		float t = Ease.smooth(way);
		veil(gfx, width, height, 1F - Ease.smooth(way * 1.4F));
		// Erst eher zur Seite, dann hinauf: ein Bogen statt einer geraden Linie.
		mark(gfx, Ease.mix(width / 2F, x, t), Ease.mix(middle(height), y, t * t), Ease.mix(SIZE, size, t), 10F, 1F - Ease.clamp(way * 4F));
	}

	/** Das Logo. Zuerst setzt es sich zusammen, danach wandert immer wieder ein Licht hindurch. */
	private static void mark(Gfx gfx, float centerX, float centerY, float size, float time, float life) {
		float glow = size * 3.2F;
		int breath = Math.round((70F + 18F * (float) Math.sin(time * 2F)) * life) << 24 | Theme.current().accent & 0xFFFFFF;
		gfx.at(centerX - glow / 2F, centerY - glow / 2F, glow / 64F, () -> gfx.image(Gfx.Image.FLAKE, 0, 0, 64, 64, breath));
		part(gfx, Gfx.Image.MARK_LEFT, LEFT, centerX, centerY, size, 0F, 0.55F * size, (time - 0.05F) / 0.55F, light(time, 0) * life);
		part(gfx, Gfx.Image.MARK_RIGHT, RIGHT, centerX, centerY, size, 0F, -0.55F * size, (time - 0.17F) / 0.55F, light(time, 2) * life);
		part(gfx, Gfx.Image.MARK_BEAM, BEAM, centerX, centerY, size, -0.22F * size, -0.11F * size, (time - 0.5F) / 0.4F, light(time, 1) * life);
	}

	/** Ein Teil des Logos, der aus der Richtung {@code from} an seinen Platz rutscht. */
	private static void part(Gfx gfx, Gfx.Image image, int color, float centerX, float centerY, float size, float fromX, float fromY, float step, float light) {
		float before = Gfx.FADE[0];
		float away = 1F - Ease.spring(step);
		Gfx.FADE[0] = before * Ease.smooth(step * 2F);
		gfx.at(centerX - size / 2F + fromX * away, centerY - size / 2F + fromY * away, size / 64F,
				() -> gfx.image(image, 0, 0, 64, 64, Loader.mix(color, 0xFFFFFFFF, light)));
		Gfx.FADE[0] = before;
	}

	private static float light(float time, int part) {
		if (time < 1F || !Settings.ANIMATIONS.on()) {
			return 0F;
		}

		float since = (time - 1F) % 1.8F - part * 0.17F;
		return since < 0F || since > 0.6F ? 0F : 0.6F * (float) Math.sin(since / 0.6F * Math.PI);
	}
}
