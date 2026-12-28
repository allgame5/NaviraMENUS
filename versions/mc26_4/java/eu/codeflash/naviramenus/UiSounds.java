package eu.codeflash.naviramenus;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Eigene Klänge für Knöpfe und Meldungen. */
public final class UiSounds {
	private static final Holder<SoundEvent> CLICK = Compat.sound("click");
	private static final Holder<SoundEvent> HOVER = Compat.sound("hover");
	private static final Holder<SoundEvent> TOAST_IN = Compat.sound("toast_in");
	private static final Holder<SoundEvent> TOAST_OUT = Compat.sound("toast_out");
	private static final float HOVER_VOLUME = 0.12F;

	private UiSounds() {
	}

	/** Tauscht nur die Klänge der Oberfläche aus, alle anderen bleiben unverändert. */
	public static Holder<SoundEvent> replace(Holder<SoundEvent> sound) {
		if (!Settings.SOUNDS.on()) {
			return sound;
		}

		if (sound == SoundEvents.UI_BUTTON_CLICK) {
			return CLICK;
		}

		if (sound == SoundEvents.UI_TOAST_IN) {
			return TOAST_IN;
		}

		return sound == SoundEvents.UI_TOAST_OUT ? TOAST_OUT : sound;
	}

	public static void hover() {
		if (Settings.HOVER.on()) {
			Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(HOVER, 1F, HOVER_VOLUME));
		}
	}
}
