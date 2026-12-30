package eu.codeflash.naviramenus;

/** Entscheidet für jeden Knopf, ob die Mod ihn zeichnet. */
public final class Buttons {
	private static final float GLOW_SECONDS = 0.14F;
	private static final java.util.Map<Object, float[]> GLOW = new java.util.WeakHashMap<>();

	private Buttons() {
	}

	public static boolean paint(Object button, Gfx gfx) {
		if (Theme.vanilla()) {
			return false;
		}

		PaintedButton.Painter painter = ((PaintedButton) button).naviramenus$painter();

		if (painter == null) {
			return OptionRow.paintCycle(button, gfx);
		}

		net.minecraft.client.gui.components.AbstractWidget widget = (net.minecraft.client.gui.components.AbstractWidget) button;
		boolean highlighted = Ui.highlighted(widget);
		float glow = Settings.ANIMATIONS.on() ? glow(widget, highlighted) : highlighted ? 1F : 0F;

		if (glow < 1F) {
			painter.paint(gfx, widget, false);
		}

		if (glow > 0F) {
			float before = Gfx.FADE[0];
			Gfx.FADE[0] = before * glow;
			painter.paint(gfx, widget, true);
			Gfx.FADE[0] = before;
		}

		return true;
	}

	/** Wie hell der Knopf gerade leuchtet. Wert und Zeitpunkt des letzten Bildes merkt sich {@link #GLOW}. */
	private static float glow(Object widget, boolean highlighted) {
		long now = System.nanoTime();
		float[] state = GLOW.computeIfAbsent(widget, key -> new float[] { 0F, 0F });
		float time = now / 1_000_000L % 1_000_000L / 1000F;
		float delta = Math.max(0F, Math.min(0.1F, time - state[1]));
		state[1] = time;
		state[0] = Ease.clamp(state[0] + (highlighted ? delta : -delta) / GLOW_SECONDS);
		return Ease.smooth(state[0]);
	}
}
