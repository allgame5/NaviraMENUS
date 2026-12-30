package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.systems.RenderSystem;

import eu.codeflash.naviramenus.AnimatedPlayer;
import net.minecraft.client.gui.components.PlayerSkinWidget;

/** Taucht die Figur in das Licht der Tageszeit. */
@Mixin(PlayerSkinWidget.class)
abstract class FigureTintMixin {
	@Inject(method = "renderWidget", at = @At("HEAD"))
	private void naviramenus$tint(CallbackInfo ci) {
		int argb = AnimatedPlayer.TINT[0];
		RenderSystem.setShaderColor((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, 1F);
	}

	@Inject(method = "renderWidget", at = @At("RETURN"))
	private void naviramenus$reset(CallbackInfo ci) {
		RenderSystem.setShaderColor(1F, 1F, 1F, 1F);
	}
}
