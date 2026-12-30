package eu.codeflash.naviramenus;

/** Verläufe für Bewegungen, alle von 0 bis 1. */
public final class Ease {
	private Ease() {
	}

	public static float seconds(long since) {
		return (System.nanoTime() - since) / 1_000_000_000F;
	}

	public static float clamp(float value) {
		return Math.max(0F, Math.min(1F, value));
	}

	/** Beginnt schnell und kommt sanft zum Stehen. */
	public static float out(float value) {
		float rest = 1F - clamp(value);
		return 1F - rest * rest * rest * rest;
	}

	/** Beginnt sanft und wird schnell. */
	public static float in(float value) {
		float t = clamp(value);
		return t * t * t;
	}

	public static float smooth(float value) {
		float t = clamp(value);
		return t * t * (3F - 2F * t);
	}

	/** Schießt ein wenig über das Ziel hinaus und federt zurück. */
	public static float spring(float value) {
		float t = clamp(value) - 1F;
		return 1F + 2.4F * t * t * t + 1.4F * t * t;
	}

	public static float mix(float from, float to, float t) {
		return from + (to - from) * t;
	}

	/** Verschiebung eines Elements, das sich nacheinander mit anderen hereinbewegt, 1 (weg) bis 0 (am Platz). */
	public static float away(long since, float delay, float length) {
		return Settings.ANIMATIONS.on() ? 1F - out((seconds(since) - delay) / length) : 0F;
	}
}
