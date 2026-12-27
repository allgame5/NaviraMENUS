package eu.codeflash.naviramenus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

/**
 * Minecraft beschriftet Inventar, Truhen und Co. dunkelgrau, passend zu hellen Fenstern. Unsere Fenster
 * sind dunkel, also werden genau diese Farben aufgehellt. Fenster anderer Mods behalten ihre Farben.
 */
public final class ContainerText {
	private ContainerText() {
	}

	public static int color(int argb) {
		int rgb = argb & 0xFFFFFF;

		// Nur bei diesen vier Farben lohnt der Blick auf das offene Fenster.
		if (rgb != 0x404040 && rgb != 0x685E4A && rgb != 0x342F25 && rgb != 0x407F10 || !inOwnContainer()) {
			return argb;
		}

		return switch (rgb) {
			case 0x404040 -> argb & 0xFF000000 | 0xDDE6F6;
			// Verzauberungstisch: Runen normal, gesperrt und Kosten gesperrt
			case 0x685E4A -> argb & 0xFF000000 | 0xB9C6E0;
			case 0x342F25 -> argb & 0xFF000000 | 0x59647C;
			case 0x407F10 -> argb & 0xFF000000 | 0x5F8F45;
			default -> argb;
		};
	}

	private static boolean inOwnContainer() {
		return Pack.WINDOWS.active()
				&& Compat.screen(Minecraft.getInstance()) instanceof AbstractContainerScreen<?> screen
				&& screen.getClass().getName().startsWith("net.minecraft.");
	}
}
