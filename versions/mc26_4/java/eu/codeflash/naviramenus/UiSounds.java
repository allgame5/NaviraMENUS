package eu.codeflash.naviramenus;

import java.util.EnumMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

/** Spielt die Klänge aus {@link Tone}. */
public final class UiSounds {
	private static final Map<Tone, Holder<SoundEvent>> EVENTS = new EnumMap<>(Tone.class);

	private UiSounds() {
	}

	private static Holder<SoundEvent> event(Tone tone) {
		return EVENTS.computeIfAbsent(tone, key -> Compat.sound(key.file));
	}

	/** Tauscht nur den Klick von Minecraft aus, alle anderen Klänge bleiben unverändert. */
	public static Holder<SoundEvent> replace(Holder<SoundEvent> sound) {
		return sound == SoundEvents.UI_BUTTON_CLICK && Tone.enabled() ? event(Tone.pressed()) : sound;
	}

	static void play(Tone tone, float pitch) {
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event(tone), pitch, tone.volume));
	}
}
