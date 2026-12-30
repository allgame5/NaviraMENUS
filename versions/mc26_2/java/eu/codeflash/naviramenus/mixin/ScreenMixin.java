package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.MenuLayout;
import eu.codeflash.naviramenus.SceneRenderer;
import eu.codeflash.naviramenus.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;

/** Ersetzt das Panorama und die Abdunklung hinter allen Menüs. */
@Mixin(Screen.class)
abstract class ScreenMixin {
	@Shadow
	public int width;
	@Shadow
	public int height;

	@Inject(method = "extractPanorama", at = @At("HEAD"), cancellable = true)
	private void naviramenus$paintScene(GuiGraphicsExtractor graphics, float partialTick, CallbackInfo ci) {
		if (Theme.vanilla()) {
			return;
		}

		SceneRenderer.paint(Compat.gfx(graphics), this, this.width, this.height);
		ci.cancel();
	}

	@Inject(method = "extractMenuBackground(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IIII)V", at = @At("HEAD"), cancellable = true)
	private void naviramenus$paintMenu(GuiGraphicsExtractor graphics, int x, int y, int width, int height, CallbackInfo ci) {
		if (Theme.vanilla()) {
			return;
		}

		MenuLayout.background(Compat.gfx(graphics), (Screen) (Object) this, this.width, this.height);
		ci.cancel();
	}
}
