package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.mojang.renderpearl.api.textures.FilterMode;

import eu.codeflash.naviramenus.AnimatedPlayer;
import eu.codeflash.naviramenus.Theme;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;

/** Zeichnet die Spielfigur doppelt so fein und verkleinert sie weich. So hat sie glatte Kanten statt Treppen. */
@Mixin(PictureInPictureRenderer.class)
abstract class SmoothFigureMixin {
	@ModifyVariable(method = "prepare", at = @At("HEAD"), argsOnly = true, require = 0)
	private int naviramenus$finer(int guiScale) {
		return !Theme.vanilla() && (Object) this instanceof GuiSkinRenderer ? guiScale * AnimatedPlayer.DETAIL : guiScale;
	}

	@ModifyArg(method = "blitTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/systems/SamplerCache;getRepeat(Lcom/mojang/renderpearl/api/textures/FilterMode;)Lcom/mojang/renderpearl/api/textures/GpuSampler;"), index = 0, require = 0)
	private FilterMode naviramenus$smooth(FilterMode mode) {
		return !Theme.vanilla() && (Object) this instanceof GuiSkinRenderer ? FilterMode.LINEAR : mode;
	}
}
