package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.TitleLayout;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;

/** Zeichnet die Hauptknöpfe der Startseite als Kacheln. Alle anderen Knöpfe bleiben unberührt. */
@Mixin(AbstractButton.class)
abstract class AbstractButtonMixin {
	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
	private void naviramenus$paintTile(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (TitleLayout.paintTile(this, Compat.gfx(graphics))) {
			ci.cancel();
		}
	}
}
