package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.Join;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.ReceivingLevelScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Das Warten auf die ersten Teile der Welt. */
@Mixin(ReceivingLevelScreen.class)
abstract class ReceivingLevelScreenMixin {
	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void naviramenus$loading(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (Join.loading(Compat.gfx(graphics), (Screen) (Object) this, Component.translatable("multiplayer.downloadingTerrain"), 0.97F)) {
			ci.cancel();
		}
	}
}
