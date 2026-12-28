package eu.codeflash.naviramenus;

import net.minecraft.client.gui.screens.TitleScreen;

/** Zeichnet den Hintergrund des Navira Launchers: Lagerfeuer im Schnee, mit Flammen, Funken und Schnee. */
public final class SceneRenderer {
	// Ausschnitt des Bildes (1920 x 1080), den die acht Flammenbilder in fire.png (4 x 2) abdecken.
	private static final float FIRE_LEFT = 1040F / 1920F;
	private static final float FIRE_TOP = 710F / 1080F;
	private static final float FIRE_RIGHT = 1320F / 1920F;
	private static final float FIRE_BOTTOM = 980F / 1080F;
	private static final int FIRE_FRAMES = 8;
	private static final long FIRE_FRAME_MILLIS = 120;

	private static final int FLAKES = 34;
	private static final int SPARKS = 6;

	private SceneRenderer() {
	}

	/** {@code screen} darf jeder Bildschirm sein; die Startseite wird hier gleich mit angeordnet. */
	public static void paint(Gfx gfx, Object screen, int width, int height) {
		long millis = System.nanoTime() / 1_000_000L;
		// Umlauf nach einer Stunde, damit float genau genug bleibt.
		float seconds = Math.floorMod(millis, 3_600_000L) / 1000F;
		SceneView view = SceneView.cover(width, height);

		gfx.image(Gfx.Image.BACKGROUND, view.left(), view.top(), view.width(), view.height());
		paintFire(gfx, view, (int) Math.floorMod(millis / FIRE_FRAME_MILLIS, (long) FIRE_FRAMES));

		if (Settings.PARTICLES.on()) {
			paintSparks(gfx, view, seconds);
			paintSnow(gfx, width, height, seconds);
		}

		if (screen instanceof TitleScreen && screen instanceof MenuView view && view.naviramenus$layout() != null) {
			view.naviramenus$layout().frame(gfx);
		}

		gfx.finish();
	}

	private static void paintFire(Gfx gfx, SceneView view, int frame) {
		int x = view.x(FIRE_LEFT);
		int y = view.y(FIRE_TOP);
		int width = view.x(FIRE_RIGHT) - x;
		int height = view.y(FIRE_BOTTOM) - y;
		gfx.image(Gfx.Image.FIRE, x, y, width * (frame % 4), height * (frame / 4), width, height, width * 4, height * 2);
	}

	private static void paintSparks(Gfx gfx, SceneView view, float seconds) {
		for (int i = 0; i < SPARKS; i++) {
			float progress = fraction(seconds * (0.16F + 0.12F * random(i, 3)) + random(i, 4));
			float sway = 0.014F * (float) Math.sin(seconds * 1.6F + i * 1.7F) * progress;
			int x = view.x(0.605F + (random(i, 5) - 0.5F) * 0.03F + sway);
			int y = view.y(0.775F - progress * 0.32F);
			gfx.fill(x, y, x + 1, y + 1, argb((1F - progress) * 0.85F, 0xFFB45A));
		}
	}

	private static void paintSnow(Gfx gfx, int width, int height, float seconds) {
		for (int i = 0; i < FLAKES; i++) {
			float depth = random(i, 6);
			float fall = fraction(random(i, 7) + seconds * (0.015F + 0.035F * depth));
			float sway = 0.012F * (float) Math.sin(seconds * (0.4F + random(i, 8)) + i);
			int x = (int) (fraction(random(i, 9) + sway) * width);
			int y = (int) (fall * (height + 4)) - 2;
			gfx.fill(x, y, x + 1, y + 1, argb(0.10F + 0.32F * depth, 0xEEF2FA));
		}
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
