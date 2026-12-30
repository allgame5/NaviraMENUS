package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import eu.codeflash.naviramenus.AnimatedPlayer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;

/** Taucht die Figur in das Licht der Tageszeit. */
@Mixin(PictureInPictureRenderer.class)
abstract class FigureTintMixin {
	@ModifyConstant(method = "blitTexture", constant = @Constant(intValue = -1), require = 0)
	private int naviramenus$tint(int white) {
		return AnimatedPlayer.TINT[0];
	}
}
