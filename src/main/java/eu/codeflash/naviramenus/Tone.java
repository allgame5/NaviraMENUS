package eu.codeflash.naviramenus;

import java.util.Locale;
import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.network.chat.CommonComponents;

/** Die Klänge der Oberfläche und welcher zu welchem Knopf gehört. */
public enum Tone {
	CLICK(0.25F), HOVER(0.1F), SELECT(0.25F), ON(0.25F), OFF(0.25F), BACK(0.25F), PAGE(0.14F), APPLY(0.3F), LAUNCH(0.3F), ARRIVE(0.3F), START(0.35F);

	private static final long HOVER_NANOS = 45_000_000L;
	private static final long LAUNCH_NANOS = 3_000_000_000L;
	private static final Map<Object, Tone> OWN = new WeakHashMap<>();

	private static AbstractWidget pressed;
	private static long hovered;
	private static long launched = System.nanoTime() - LAUNCH_NANOS;

	public final String file = name().toLowerCase(Locale.ROOT);
	public final float volume;

	Tone(float volume) {
		this.volume = volume;
	}

	/** Ob die Mod die Klänge von Minecraft ersetzt. */
	public static boolean enabled() {
		return Settings.SOUNDS.on() && !Theme.vanilla();
	}

	/** Eigener Klang für einen Knopf, wenn er sich nicht aus der Beschriftung ergibt. */
	static <T extends AbstractWidget> T on(T widget, Tone tone) {
		OWN.put(widget, tone);
		return widget;
	}

	/** Minecraft spielt gleich den Klang dieses Knopfs. */
	public static void press(Object widget) {
		pressed = (AbstractWidget) widget;
	}

	/** Der Klang für den zuletzt gedrückten Knopf. */
	public static Tone pressed() {
		AbstractWidget widget = pressed;
		pressed = null;
		Tone tone = widget == null ? CLICK : of(widget);

		if (tone == LAUNCH) {
			launched = System.nanoTime();
		}

		return tone;
	}

	private static Tone of(AbstractWidget widget) {
		Tone own = OWN.get(widget);

		if (own != null) {
			return own;
		}

		// Der Klang kommt vor dem Umschalten: Was noch an ist, geht gleich aus.
		String text = widget.getMessage().getString();

		if (text.endsWith(": " + CommonComponents.OPTION_ON.getString())) {
			return OFF;
		}

		if (text.endsWith(": " + CommonComponents.OPTION_OFF.getString())) {
			return ON;
		}

		if (widget.getClass().getName().contains("TabButton")) {
			return SELECT;
		}

		return switch (MenuLayout.key(widget)) {
			case "gui.back", "gui.cancel", "gui.done", "gui.no", "gui.toMenu", "gui.toTitle", "menu.returnToGame", "menu.returnToMenu", "menu.disconnect", "menu.quit" -> BACK;
			case "selectWorld.select", "selectWorld.create", "selectServer.select" -> LAUNCH;
			default -> CLICK;
		};
	}

	/** Leise und jedes Mal etwas anders hoch, damit schnelles Überfahren nicht rattert. */
	public static void hover() {
		long now = System.nanoTime();

		if (Settings.HOVER.on() && !Theme.vanilla() && now - hovered > HOVER_NANOS) {
			hovered = now;
			UiSounds.play(HOVER, 0.96F + (float) Math.random() * 0.08F);
		}
	}

	void play() {
		if (enabled()) {
			UiSounds.play(this, 1F);
		}
	}

	/** Der Weg ins Spiel beginnt. Kam der Klang schon vom Knopf, bleibt es dabei. */
	static void launch() {
		if (System.nanoTime() - launched > LAUNCH_NANOS) {
			launched = System.nanoTime();
			LAUNCH.play();
		}
	}
}
