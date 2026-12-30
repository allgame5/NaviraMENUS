package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.realmsclient.gui.screens.RealmsNotificationsScreen;

import eu.codeflash.naviramenus.Theme;

/**
 * Die Hinweissymbole kennen nur die Position des ursprünglichen Realms-Knopfs. Nur das Zeichnen entfällt:
 * Der Bildschirm selbst muss weiterlaufen, weil die Startseite ihn bei jeder Rückkehr anspricht.
 */
@Mixin(RealmsNotificationsScreen.class)
abstract class RealmsNotificationsScreenMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void naviramenus$hideIcons(CallbackInfo ci) {
		if (!Theme.vanilla()) {
			ci.cancel();
		}
	}
}
