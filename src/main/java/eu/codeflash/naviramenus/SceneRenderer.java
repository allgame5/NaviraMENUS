package eu.codeflash.naviramenus;

import eu.codeflash.naviramenus.stage.Theater;
import net.minecraft.client.gui.screens.TitleScreen;

/** Zeichnet den Hintergrund: eine 3D-Welt mit Tag und Nacht oder, solange sie lädt, das unscharfe Bild des Navira Launchers. */
public final class SceneRenderer {
	private static final int FLAKES = 34;

	private SceneRenderer() {
	}

	/** {@code screen} darf jeder Bildschirm sein; die Startseite wird hier gleich mit angeordnet. */
	public static void paint(Gfx gfx, Object screen, int width, int height) {
		long millis = System.nanoTime() / 1_000_000L;
		// Umlauf nach einer Stunde, damit float genau genug bleibt.
		float seconds = Math.floorMod(millis, 3_600_000L) / 1000F;
		SceneView view = SceneView.cover(width, height);

		boolean world = Settings.MAP.on() && Theater.paint(gfx, width, height);

		if (!world) {
			gfx.image(Gfx.Image.BACKGROUND, view.left(), view.top(), view.width(), view.height());
		}

		if (!world && Settings.PARTICLES.on()) {
			paintSnow(gfx, width, height, seconds);
		}

		AnimatedPlayer.tint(-1);

		if (screen instanceof TitleScreen && screen instanceof MenuView menu && menu.naviramenus$layout() != null) {
			menu.naviramenus$layout().frame(gfx);
		}

		gfx.finish();
	}

	private static void paintSnow(Gfx gfx, int width, int height, float seconds) {
		for (int i = 0; i < FLAKES; i++) {
			float depth = random(i, 6);
			float fall = fraction(random(i, 7) + seconds * (0.015F + 0.035F * depth));
			float sway = 0.012F * (float) Math.sin(seconds * (0.4F + random(i, 8)) + i);
			int x = (int) (fraction(random(i, 9) + sway) * width);
			int y = (int) (fall * (height + 4)) - 2;
			gfx.fill(x, y, x + 1, y + 1, argb(0.06F + 0.24F * depth, 0xEEF2FA));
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
