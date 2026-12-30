package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Buttons;
import eu.codeflash.naviramenus.Compat;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;

/** Zeichnet Knöpfe, für die die Mod ein eigenes Aussehen hat. Alle anderen zeichnet Minecraft. */
@Mixin(AbstractButton.class)
abstract class AbstractButtonMixin {
	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
	private void naviramenus$paint(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (Buttons.paint(this, Compat.gfx(graphics))) {
			ci.cancel();
		}
	}

	/** Der Kasten hinter einem Symbol. */
	@Inject(method = "extractDefaultSprite", at = @At("HEAD"), cancellable = true)
	private void naviramenus$box(GuiGraphicsExtractor graphics, CallbackInfo ci) {
		if (Buttons.box(this, Compat.gfx(graphics))) {
			ci.cancel();
		}
	}
}
