package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import eu.codeflash.naviramenus.UiSounds;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.Holder;
import net.minecraft.sounds.SoundEvent;

/** Alle Klänge der Oberfläche laufen durch diese Methode. */
@Mixin(SimpleSoundInstance.class)
abstract class SimpleSoundInstanceMixin {
	@ModifyVariable(method = "forUI(Lnet/minecraft/core/Holder;FF)Lnet/minecraft/client/resources/sounds/SimpleSoundInstance;", at = @At("HEAD"), argsOnly = true)
	private static Holder<SoundEvent> naviramenus$uiSound(Holder<SoundEvent> sound) {
		return UiSounds.replace(sound);
	}
}
