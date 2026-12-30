package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.Join;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.FocusableTextWidget;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.gui.screens.Screen;

/** „Welt wird gespeichert“ und die Wartebildschirme vor dem Laden. */
@Mixin(GenericMessageScreen.class)
abstract class GenericMessageScreenMixin {
	@Shadow
	private FocusableTextWidget textWidget;

	@Inject(method = "extractBackground", at = @At("HEAD"), cancellable = true)
	private void naviramenus$loading(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if ((Join.active() || Join.saving(this.naviramenus$self())) && Join.loading(Compat.gfx(graphics), (Screen) (Object) this, this.naviramenus$self().getTitle(), -1F)) {
			// Der Text von Minecraft wäre sonst doppelt zu sehen.
			if (this.textWidget != null) {
				this.textWidget.setX(-5000);
			}

			ci.cancel();
		}
	}

	@Unique
	private Screen naviramenus$self() {
		return (Screen) (Object) this;
	}
}
