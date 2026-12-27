package eu.codeflash.wintercamp;

/** Zeichnet das Winterlager: Hintergrund, Feuer, Lichterketten, Funken und Schnee. */
public final class SceneRenderer {
	private static final int FIRE_FRAMES = 8;
	private static final long FIRE_FRAME_MILLIS = 110;
	private static final int FLAKES = 110;
	private static final int SPARKS = 9;

	private SceneRenderer() {
	}

	public static void paint(Gfx gfx, int width, int height) {
		long millis = System.nanoTime() / 1_000_000L;
		// Umlauf nach rund einer Stunde, damit float genau genug bleibt.
		float seconds = (millis % 3_600_000L) / 1000F;
		SceneView view = SceneView.cover(width, height);

		gfx.image(Gfx.Image.BACKGROUND, view.left(), view.top(), 0F, 0F, view.width(), view.height(), view.width(), view.height());
		paintFire(gfx, view, (int) (millis / FIRE_FRAME_MILLIS % FIRE_FRAMES));
		paintLights(gfx, view, seconds);
		paintSparks(gfx, view, seconds);
		paintSnow(gfx, width, height, seconds);
		gfx.finish();
	}

	private static void paintFire(Gfx gfx, SceneView view, int frame) {
		int x = view.x(SceneData.FIRE_X);
		int y = view.y(SceneData.FIRE_Y);
		int width = view.x(SceneData.FIRE_X + SceneData.FIRE_WIDTH) - x;
		int height = view.y(SceneData.FIRE_Y + SceneData.FIRE_HEIGHT) - y;
		gfx.image(Gfx.Image.FIRE, x, y, width * (frame % 4), height * (frame / 4), width, height, width * 4, height * 2);
	}

	private static void paintLights(Gfx gfx, SceneView view, float seconds) {
		for (int i = 0; i < SceneData.LIGHTS.length; i++) {
			float[] light = SceneData.LIGHTS[i];
			float pulse = 0.5F + 0.5F * (float) Math.sin(seconds * (0.9F + 0.7F * random(i, 1)) + 6.28F * random(i, 2));
			int color = (int) light[2];
			int x = view.x(light[0]);
			int y = view.y(light[1]);
			gfx.fill(x - 2, y - 1, x + 2, y + 1, argb(pulse * 0.30F, color));
			gfx.fill(x - 1, y - 2, x + 1, y + 2, argb(pulse * 0.30F, color));
		}
	}

	private static void paintSparks(Gfx gfx, SceneView view, float seconds) {
		for (int i = 0; i < SPARKS; i++) {
			float progress = fraction(seconds * (0.22F + 0.16F * random(i, 3)) + random(i, 4));
			float sway = 0.012F * (float) Math.sin(seconds * 2F + i * 1.7F) * progress;
			int x = view.x(SceneData.FLAME_X + (random(i, 5) - 0.5F) * 0.05F + sway);
			int y = view.y(SceneData.FLAME_Y - progress * 0.30F);
			gfx.fill(x, y, x + 1, y + 1, argb((1F - progress) * 0.9F, 0xFFA030));
		}
	}

	private static void paintSnow(Gfx gfx, int width, int height, float seconds) {
		for (int i = 0; i < FLAKES; i++) {
			float depth = random(i, 6);
			float fall = fraction(random(i, 7) + seconds * (0.025F + 0.055F * depth));
			float sway = 0.012F * (float) Math.sin(seconds * (0.5F + random(i, 8)) + i);
			int x = (int) (fraction(random(i, 9) + sway + seconds * 0.006F * depth) * width);
			int y = (int) (fall * (height + 8)) - 4;
			int size = depth > 0.86F ? 2 : 1;
			gfx.fill(x, y, x + size, y + size, argb(0.25F + 0.6F * depth, 0xEAF2FF));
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
