package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.OptionRow;
import eu.codeflash.naviramenus.Theme;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;

@Mixin(AbstractSliderButton.class)
abstract class AbstractSliderButtonMixin {
	@Shadow
	protected double value;

	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"), cancellable = true)
	private void naviramenus$paint(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (Theme.vanilla()) {
			return;
		}

		OptionRow.paintSlider(Compat.gfx(graphics), (AbstractWidget) (Object) this, this.value);
		ci.cancel();
	}
}
