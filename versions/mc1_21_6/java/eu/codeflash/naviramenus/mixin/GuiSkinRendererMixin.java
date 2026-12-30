package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.mojang.blaze3d.platform.Window;

import eu.codeflash.naviramenus.AnimatedPlayer;
import eu.codeflash.naviramenus.Theme;
import net.minecraft.client.gui.render.pip.GuiSkinRenderer;

/** Gehört zu {@link SmoothFigureMixin}: Auch der Drehpunkt der Figur richtet sich nach der feineren Auflösung. */
@Mixin(GuiSkinRenderer.class)
abstract class GuiSkinRendererMixin {
	@Redirect(method = "renderToTexture", at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/platform/Window;getGuiScale()I"), require = 0)
	private int naviramenus$finer(Window window) {
		return Theme.vanilla() ? window.getGuiScale() : window.getGuiScale() * AnimatedPlayer.DETAIL;
	}
}
