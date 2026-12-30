package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Tone;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.AbstractWidget;

/** Leiser Klang, sobald die Maus auf einen Knopf oder Regler fährt, und passende Klänge beim Klicken. */
@Mixin(AbstractWidget.class)
abstract class AbstractWidgetMixin {
	@Unique
	private boolean naviramenus$drawn;
	@Unique
	private boolean naviramenus$hovered;

	@Inject(method = "extractRenderState", at = @At("TAIL"))
	private void naviramenus$hoverSound(CallbackInfo ci) {
		Object self = this;

		if (!(self instanceof AbstractButton) && !(self instanceof AbstractSliderButton)) {
			return;
		}

		AbstractWidget widget = (AbstractWidget) self;
		boolean hovered = widget.active && widget.isHovered();

		// Liegt der Knopf beim Öffnen schon unter der Maus, bleibt es still.
		if (hovered && !this.naviramenus$hovered && this.naviramenus$drawn) {
			Tone.hover();
		}

		this.naviramenus$hovered = hovered;
		this.naviramenus$drawn = true;
	}

	@Inject(method = "playDownSound", at = @At("HEAD"))
	private void naviramenus$pressed(CallbackInfo ci) {
		Tone.press(this);
	}
}
