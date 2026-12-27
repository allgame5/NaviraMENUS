package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import eu.codeflash.naviramenus.ContainerText;
import net.minecraft.client.gui.GuiGraphics;

@Mixin(GuiGraphics.class)
abstract class GuiGraphicsMixin {
	@ModifyVariable(method = {
			"drawString(Lnet/minecraft/client/gui/Font;Ljava/lang/String;IIIZ)V",
			"drawString(Lnet/minecraft/client/gui/Font;Lnet/minecraft/util/FormattedCharSequence;IIIZ)V"
	}, at = @At("HEAD"), argsOnly = true, ordinal = 2)
	private int naviramenus$containerText(int color) {
		return ContainerText.color(color);
	}
}
