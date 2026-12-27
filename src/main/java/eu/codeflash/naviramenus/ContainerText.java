package eu.codeflash.naviramenus;

/**
 * Minecraft beschriftet Inventar, Truhen und Co. dunkelgrau, passend zu hellen Fenstern. Unsere Fenster
 * sind dunkel, also werden genau diese Farben aufgehellt. Fenster anderer Mods behalten ihre Farben.
 */
public final class ContainerText {
	private static boolean active;

	private ContainerText() {
	}

	public static void begin(Object screen) {
		active = screen.getClass().getName().startsWith("net.minecraft.");
	}

	public static void end() {
		active = false;
	}

	public static int color(int argb) {
		if (!active) {
			return argb;
		}

		return switch (argb & 0xFFFFFF) {
			case 0x404040 -> argb & 0xFF000000 | 0xDDE6F6;
			// Verzauberungstisch: Runen normal, gesperrt und Kosten gesperrt
			case 0x685E4A -> argb & 0xFF000000 | 0xB9C6E0;
			case 0x342F25 -> argb & 0xFF000000 | 0x59647C;
			case 0x407F10 -> argb & 0xFF000000 | 0x5F8F45;
			default -> argb;
		};
	}
}
