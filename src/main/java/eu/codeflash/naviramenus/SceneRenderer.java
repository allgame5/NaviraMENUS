package eu.codeflash.naviramenus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;

/**
 * Zeichnet den Hintergrund des gewählten Designs mit weichen Teilchen, beim Lagerfeuer im Schnee auch mit Flammen und Funken.
 * Das Bild bewegt sich ganz langsam und folgt ein wenig der Maus.
 */
public final class SceneRenderer {
	// Ausschnitt des Bildes (1920 x 1080), den die acht Flammenbilder in fire.png (4 x 2) abdecken.
	private static final float FIRE_LEFT = 1040F / 1920F;
	private static final float FIRE_TOP = 570F / 1080F;
	private static final float FIRE_RIGHT = 1320F / 1920F;
	private static final float FIRE_BOTTOM = 840F / 1080F;
	private static final int FIRE_FRAMES = 8;
	private static final long FIRE_FRAME_MILLIS = 130;

	private static final int FLAKES = 46;
	private static final int SPARKS = 9;

	private static long last;
	private static float lookX;
	private static float lookY;

	private SceneRenderer() {
	}

	/** {@code screen} darf jeder Bildschirm sein; die Startseite wird hier gleich mit angeordnet. */
	public static void paint(Gfx gfx, Object screen, int width, int height) {
		long millis = System.nanoTime() / 1_000_000L;
		// Umlauf nach einer Stunde, damit float genau genug bleibt.
		float seconds = Math.floorMod(millis, 3_600_000L) / 1000F;
		SceneView view = SceneView.cover(width, height);
		Join.menu(screen);
		picture(gfx, view, width, height, millis, seconds, 1F);

		if (Settings.PARTICLES.on()) {
			paintSnow(gfx, width, height, seconds, 0F);
		}

		if (screen instanceof TitleScreen && screen instanceof MenuView menu && menu.naviramenus$layout() != null) {
			menu.naviramenus$layout().frame(gfx);
		}

		gfx.finish();
	}

	/** Nur das Bild, um {@code zoom} um die Mitte vergrößert. */
	public static void picture(Gfx gfx, int width, int height, float zoom) {
		long millis = System.nanoTime() / 1_000_000L;
		picture(gfx, SceneView.cover(width, height), width, height, millis, Math.floorMod(millis, 3_600_000L) / 1000F, zoom);
	}

	private static void picture(Gfx gfx, SceneView view, int width, int height, long millis, float seconds, float zoom) {
		float scale = zoom;
		float shiftX = 0F;
		float shiftY = 0F;

		if (Settings.ANIMATIONS.on()) {
			Minecraft client = Minecraft.getInstance();
			float delta = Math.min(0.1F, (millis - last) / 1000F);
			last = millis;
			float mouseX = Math.max(-1F, Math.min(1F, (float) (Compat.mouseX(client) / width * 2D - 1D)));
			float mouseY = Math.max(-1F, Math.min(1F, (float) (Compat.mouseY(client) / height * 2D - 1D)));
			lookX += (mouseX - lookX) * Math.min(1F, delta * 3F);
			lookY += (mouseY - lookY) * Math.min(1F, delta * 3F);
			// Immer etwas größer als der Bildschirm, damit beim Verschieben kein Rand entsteht.
			scale *= 1.045F + 0.015F * (float) Math.sin(seconds * 0.09F);
			shiftX = -lookX * width * 0.010F;
			shiftY = -lookY * height * 0.010F;
		}

		float x = width / 2F * (1F - scale) + shiftX;
		float y = height / 2F * (1F - scale) + shiftY;
		gfx.at(x, y, scale, () -> {
			Theme theme = Theme.current();
			gfx.part(theme.background(), view.left(), view.top(), view.width(), view.height(), 0F, 0F, view.width(), view.height(), view.width(), view.height(), Gfx.faded(0xFFFFFFFF));

			// Beim Ausblenden reicht die Flamme im Bild, zwei halbe Schichten würden sonst als Rechteck auffallen.
			if (theme == Theme.WINTER && Gfx.FADE[0] >= 1F) {
				paintFire(gfx, view, millis / (float) FIRE_FRAME_MILLIS);

				if (Settings.PARTICLES.on()) {
					paintSparks(gfx, view, seconds);
				}
			}
		});
	}

	/** Zwischen zwei Flammenbildern wird weich übergeblendet. */
	private static void paintFire(Gfx gfx, SceneView view, float time) {
		int frame = (int) Math.floorMod((long) time, (long) FIRE_FRAMES);
		float next = time - (float) Math.floor(time);
		flame(gfx, view, frame, 1F);
		flame(gfx, view, (frame + 1) % FIRE_FRAMES, next);
	}

	private static void flame(Gfx gfx, SceneView view, int frame, float alpha) {
		int x = view.x(FIRE_LEFT);
		int y = view.y(FIRE_TOP);
		int width = view.x(FIRE_RIGHT) - x;
		int height = view.y(FIRE_BOTTOM) - y;
		gfx.part(Gfx.Image.FIRE.path, x, y, width, height, width * (frame % 4), height * (frame / 4), width, height, width * 4, height * 2, Gfx.faded(argb(alpha, 0xFFFFFF)));
	}

	private static void paintSparks(Gfx gfx, SceneView view, float seconds) {
		for (int i = 0; i < SPARKS; i++) {
			float progress = fraction(seconds * (0.16F + 0.12F * random(i, 3)) + random(i, 4));
			float sway = 0.014F * (float) Math.sin(seconds * 1.6F + i * 1.7F) * progress;
			float x = view.left() + view.width() * (0.605F + (random(i, 5) - 0.5F) * 0.03F + sway);
			float y = view.top() + view.height() * (0.775F - progress * 0.32F);
			dot(gfx, x, y, 2.6F, argb((1F - progress) * 0.95F, 0xFFB45A));
		}
	}

	/** Schnee. {@code wind} ab 0 lässt ihn schräg nach links wehen, als würde man rennen. */
	public static void paintSnow(Gfx gfx, int width, int height, float wind) {
		paintSnow(gfx, width, height, Math.floorMod(System.nanoTime() / 1_000_000L, 3_600_000L) / 1000F, wind);
	}

	private static void paintSnow(Gfx gfx, int width, int height, float seconds, float wind) {
		Theme theme = Theme.current();
		boolean rise = theme.drift == Theme.Drift.RISE;
		boolean leaves = theme.drift == Theme.Drift.LEAVES;

		for (int i = 0; i < FLAKES; i++) {
			float depth = random(i, 6);
			float fall = fraction(random(i, 7) + seconds * (0.015F + 0.035F * depth) * (rise ? 0.7F : 1F));
			float sway = (leaves ? 0.035F : 0.012F) * (float) Math.sin(seconds * (0.4F + random(i, 8)) + i);
			float x = fraction(random(i, 9) + sway - seconds * wind * (0.10F + 0.35F * depth)) * (width + 20F) - 10F;
			float y = (rise ? 1F - fall : fall) * (height + 12F) - 6F;
			// Aufsteigende Lichter glimmen auf und verlöschen wieder.
			float light = rise ? 0.45F + 0.55F * (float) Math.sin(seconds * (0.8F + random(i, 5)) + i * 2.1F) : 1F;
			dot(gfx, x, y, 1.6F + (leaves ? 3.4F : 2.6F) * depth, argb((0.20F + 0.50F * depth) * Math.max(0F, light), theme.particle));
		}
	}

	/** Weicher runder Punkt, auch zwischen den Pixeln. */
	private static void dot(Gfx gfx, float x, float y, float size, int argb) {
		gfx.at(x - size / 2F, y - size / 2F, size / 16F, () -> gfx.image(Gfx.Image.FLAKE, 0, 0, 16, 16, argb));
	}

	private static int argb(float alpha, int rgb) {
		return Math.round(Math.max(0F, Math.min(1F, alpha)) * 255F) << 24 | rgb & 0xFFFFFF;
	}

	private static float fraction(float value) {
		return value - (float) Math.floor(value);
	}

	/** Fester Zufallswert je Teilchen, damit nichts gespeichert werden muss. */
	private static float random(int index, int salt) {
		int hash = index * 374761393 + salt * 668265263;
		hash = (hash ^ hash >>> 13) * 1274126177;
		return ((hash ^ hash >>> 16) & 0xFFFF) / 65536F;
	}
}
