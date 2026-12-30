package eu.codeflash.naviramenus;

/**
 * Der Ladebalken des Startbildschirms: eine Reihe kleiner Bausteine, die nacheinander einrasten. Eine Welle läuft immer wieder
 * über die fertigen Steine, damit auch bei langen Ladezeiten zu sehen ist, dass es weitergeht.
 */
final class Loader {
	private static final int BLOCK = 8;
	private static final int GAP = 3;
	private static final int EMPTY = 0x2EFFFFFF;

	private Loader() {
	}

	/** Breite einer Reihe, die in {@code space} passt und ohne halben Stein endet. */
	static int width(int space) {
		return count(space) * (BLOCK + GAP) - GAP;
	}

	private static int count(int space) {
		return Math.max(3, (space + GAP) / (BLOCK + GAP));
	}

	/** {@code progress} von 0 bis 1, {@code time} in Sekunden. */
	static void paint(Gfx gfx, int x, int y, int space, float progress, float time) {
		int count = count(space);
		float filled = progress * count;
		float wave = time * 0.55F % 1.5F * (count + 4F) - 2F;
		int accent = Theme.current().accent;
		int bright = Theme.current().bright;

		for (int i = 0; i < count; i++) {
			float done = Ease.clamp(filled - i);
			float centerX = x + i * (BLOCK + GAP) + BLOCK / 2F;
			float centerY = y + BLOCK / 2F;
			block(gfx, centerX, centerY, 1F, EMPTY);

			if (done <= 0F) {
				continue;
			}

			if (!Settings.ANIMATIONS.on()) {
				block(gfx, centerX, centerY, done, accent);
				continue;
			}

			float crest = Ease.smooth(1F - Math.abs(i - wave) / 2.4F) * done;
			// Der vorderste Stein pulsiert, frisch gesetzte leuchten noch nach.
			float fresh = done < 1F ? 0.55F + 0.25F * (float) Math.sin(time * 6F) : 0.6F * (1F - Ease.clamp((filled - i - 1F) / 2.5F));
			float light = Math.max(fresh, 0.75F * crest);
			float lift = 2.5F * crest;

			if (light > 0.3F) {
				int shine = Math.round(110F * (light - 0.3F)) << 24 | bright & 0xFFFFFF;
				gfx.at(centerX - 11F, centerY - lift - 11F, 22F / 16F, () -> gfx.image(Gfx.Image.FLAKE, 0, 0, 16, 16, shine));
			}

			block(gfx, centerX, centerY - lift, Ease.spring(done), mix(accent, mix(bright, 0xFFFFFFFF, 0.35F), light));
		}
	}

	private static void block(Gfx gfx, float centerX, float centerY, float size, int argb) {
		if (size > 0.02F) {
			gfx.at(centerX - BLOCK * size / 2F, centerY - BLOCK * size / 2F, size, () -> gfx.image(Gfx.Image.BLOCK, 0, 0, BLOCK, BLOCK, argb));
		}
	}

	/** Deckende Mischfarbe. */
	static int mix(int from, int to, float amount) {
		int result = 0xFF;

		for (int shift = 16; shift >= 0; shift -= 8) {
			result = result << 8 | Math.round(Ease.mix(from >> shift & 255, to >> shift & 255, amount));
		}

		return result;
	}
}
