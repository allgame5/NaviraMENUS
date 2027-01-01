package eu.codeflash.naviramenus.mixin;

import com.mojang.blaze3d.systems.RenderSystem;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;

/** Eingabefelder zeichnet 1.21 ohne Durchsichtigkeit, unser dunkles Feld wäre sonst schwarz. */
@Mixin(EditBox.class)
abstract class EditBoxMixin {
	@Inject(method = "renderWidget", at = @At("HEAD"))
	private void naviramenus$blend(GuiGraphics graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		RenderSystem.enableBlend();
	}
}
