package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.mojang.blaze3d.systems.RenderSystem;

import eu.codeflash.naviramenus.ContainerText;
import net.minecraft.client.gui.GuiGraphics;

@Mixin(GuiGraphics.class)
abstract class GuiGraphicsMixin {
	@ModifyVariable(method = {
			"drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)I",
			"drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)I"
	}, at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int naviramenus$containerText(int color) {
		return ContainerText.color(color);
	}

	// 1.21 und 1.21.1 zeichnen Fenster ohne Transparenz, feine Ränder würden sonst grellweiß.
	@Inject(method = "innerBlit(Lnet/minecraft/resources/ResourceLocation;IIIIIFFFF)V", at = @At("HEAD"))
	private void naviramenus$blend(CallbackInfo ci) {
		RenderSystem.enableBlend();
	}
}
