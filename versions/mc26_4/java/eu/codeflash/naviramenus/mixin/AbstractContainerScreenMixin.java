package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.ContainerText;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

@Mixin(AbstractContainerScreen.class)
abstract class AbstractContainerScreenMixin {
	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void naviramenus$beginText(CallbackInfo ci) {
		ContainerText.begin(this);
	}

	@Inject(method = "extractRenderState", at = @At("RETURN"))
	private void naviramenus$endText(CallbackInfo ci) {
		ContainerText.end();
	}
}
