package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Painted;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Knopf für die Einstellungen von Navira Menus, oben rechts im Pausemenü. */
@Mixin(PauseScreen.class)
abstract class PauseScreenMixin extends Screen {
	private PauseScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void naviramenus$addSettings(CallbackInfo ci) {
		// Mit F3 + Esc pausiert das Spiel ohne Menü, dann bleibt das Bild frei.
		if (children().size() > 2) {
			addRenderableWidget(Painted.settingsButton(this.width - 26, 6));
		}
	}
}
