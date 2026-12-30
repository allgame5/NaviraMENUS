package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.Join;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

/** Verbinden mit einem Server im Stil der Mod. */
@Mixin(ConnectScreen.class)
abstract class ConnectScreenMixin {
	@Shadow
	private Component status;

	@Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
	private void naviramenus$loading(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick, CallbackInfo ci) {
		if (Join.loading(Compat.gfx(graphics), (Screen) (Object) this, this.status, -1F)) {
			ci.cancel();
		}
	}

	/** Der Bildschirm selbst kennt nur die Adresse, den Namen des Servers gibt es hier. */
	@ModifyVariable(method = "startConnecting", at = @At("HEAD"), argsOnly = true)
	private static ServerData naviramenus$entering(ServerData server) {
		if (server != null) {
			Join.entering(server.name, true);
		}

		return server;
	}
}
