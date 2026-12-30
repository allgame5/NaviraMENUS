package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Join;
import net.minecraft.client.gui.screens.worldselection.WorldOpenFlows;

/** Merkt sich, dass jetzt eine Welt geladen wird, auch aus der Weltenliste heraus. */
@Mixin(WorldOpenFlows.class)
abstract class WorldOpenFlowsMixin {
	@Inject(method = "openWorld", at = @At("HEAD"))
	private void naviramenus$entering(String id, Runnable cancelled, CallbackInfo ci) {
		Join.entering(id, false);
	}
}
