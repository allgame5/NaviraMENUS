package eu.codeflash.naviramenus.mixin;

import java.util.function.IntSupplier;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.Start;
import eu.codeflash.naviramenus.Theme;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.LoadingOverlay;

/** Eigene Ladeanimation beim Start und beim Neuladen der Texturen. Geladen wird weiterhin von Minecraft. */
@Mixin(LoadingOverlay.class)
abstract class LoadingOverlayMixin {
	/** So viel früher blendet der Ladebildschirm aus. Minecraft wartet sonst eine Sekunde, ohne noch etwas zu laden. */
	@Unique
	private static final long NAVIRAMENUS_SOONER = 1200L;

	@Shadow
	@Final
	private boolean fadeIn;

	@Shadow
	private float currentProgress;

	@Shadow
	private long fadeOutStart;

	@Unique
	private boolean naviramenus$ready;

	@Redirect(method = "render", at = @At(value = "INVOKE", target = "Ljava/util/function/IntSupplier;getAsInt()I", remap = false), require = 0)
	private int naviramenus$dark(IntSupplier color) {
		return Theme.vanilla() ? color.getAsInt() : 0xFF070A10;
	}

	@Inject(method = "render", at = @At("TAIL"))
	private void naviramenus$paint(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (Theme.vanilla()) {
			return;
		}

		if (this.fadeOutStart > -1L && !this.naviramenus$ready) {
			this.naviramenus$ready = true;
			this.fadeOutStart = Math.max(0L, this.fadeOutStart - NAVIRAMENUS_SOONER);
		}

		// Auch über der Spielfigur der Startseite, die weit vorne gezeichnet wird.
		graphics.pose().pushPose();
		graphics.pose().translate(0F, 0F, 1000F);
		Start.paint(Compat.gfx(graphics), this, graphics.guiWidth(), graphics.guiHeight(), this.fadeIn, this.fadeOutStart > -1L, this.currentProgress);
		graphics.pose().popPose();
	}
}
