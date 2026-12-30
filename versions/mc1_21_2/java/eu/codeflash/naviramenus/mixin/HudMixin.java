package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.Join;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;

/** Blendet nach dem Betreten die Welt mit ihrem Namen ein. */
@Mixin(Gui.class)
abstract class HudMixin {
	@Inject(method = "render", at = @At("TAIL"))
	private void naviramenus$arrive(GuiGraphics graphics, DeltaTracker delta, CallbackInfo ci) {
		// Über allem anderen, auch über den Gegenständen der Schnellleiste.
		graphics.pose().pushPose();
		graphics.pose().translate(0F, 0F, 1000F);
		Join.arrive(Compat.gfx(graphics));
		graphics.pose().popPose();
	}
}
