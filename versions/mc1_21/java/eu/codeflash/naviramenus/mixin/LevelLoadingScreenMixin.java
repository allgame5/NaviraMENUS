package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.Join;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.server.level.progress.StoringChunkProgressListener;

/** Das Laden einer Welt mit eigenem Balken. */
@Mixin(LevelLoadingScreen.class)
abstract class LevelLoadingScreenMixin {
	@Shadow
	@Final
	private StoringChunkProgressListener progressListener;

	@Inject(method = "render", at = @At("HEAD"), cancellable = true)
	private void naviramenus$loading(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (Join.loading(Compat.gfx(graphics), (Screen) (Object) this, null, this.progressListener.getProgress() / 100F * 0.92F)) {
			ci.cancel();
		}
	}
}
