package eu.codeflash.naviramenus;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.SpriteIconButton;
import net.minecraft.network.chat.Component;

/** Entscheidet für jeden Knopf, ob die Mod ihn zeichnet. */
public final class Buttons {
	private static final float GLOW_SECONDS = 0.14F;
	private static final java.util.Map<Object, float[]> GLOW = new java.util.WeakHashMap<>();

	/** Schlichte Knöpfe von Minecraft und anderen Mods. Direkt gezeichnet sind sie schärfer als aus dem Sammelbild. */
	private static final PaintedButton.Painter PLAIN = Ui.plain();
	private static Class<?> plain;

	/** Symbole in der Leiste oben rechts. Die Leiste ist schon ihre Fläche, ein eigener Kasten wäre doppelt. */
	private static final java.util.Set<Object> BARE = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

	private Buttons() {
	}

	/** Klasse gewöhnlicher Knöpfe. Knöpfe mit eigenem Bild haben eine andere, ihr Name wechselt je Version. */
	private static Class<?> plain() {
		if (plain == null) {
			plain = Button.builder(Component.empty(), button -> { }).build().getClass();
		}

		return plain;
	}

	public static boolean paint(Object button, Gfx gfx) {
		if (Theme.vanilla()) {
			return false;
		}

		PaintedButton.Painter painter = ((PaintedButton) button).naviramenus$painter();

		if (painter == null) {
			if (BARE.contains(button)) {
				return false;
			}

			if (button.getClass() != plain()) {
				return OptionRow.paintCycle(button, gfx);
			}

			painter = PLAIN;
		}

		AbstractWidget widget = (AbstractWidget) button;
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

	static void bare(AbstractWidget widget) {
		if (widget instanceof SpriteIconButton) {
			BARE.add(widget);
		}
	}

	/** Zeichnet statt des Kastens hinter einem Symbol nur das Leuchten beim Überfahren. {@code false}: Der Kasten bleibt. */
	public static boolean box(Object button, Gfx gfx) {
		if (Theme.vanilla() || !BARE.contains(button)) {
			return false;
		}

		AbstractWidget widget = (AbstractWidget) button;
		boolean highlighted = Ui.highlighted(widget);
		float glow = Settings.ANIMATIONS.on() ? glow(widget, highlighted) : highlighted ? 1F : 0F;

		if (glow > 0F) {
			float before = Gfx.FADE[0];
			Gfx.FADE[0] = before * glow;
			gfx.sprite("pill", widget.getX() + 1, widget.getY() + 1, widget.getWidth() - 2, widget.getHeight() - 2);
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
