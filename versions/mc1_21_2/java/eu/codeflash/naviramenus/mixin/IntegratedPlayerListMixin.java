package eu.codeflash.naviramenus.mixin;

import java.net.SocketAddress;

import com.mojang.authlib.GameProfile;

import eu.codeflash.naviramenus.WorldLink;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.server.IntegratedPlayerList;
import net.minecraft.network.chat.Component;

/** Wer in eine geöffnete Welt darf, entscheidet der Host. */
@Mixin(IntegratedPlayerList.class)
abstract class IntegratedPlayerListMixin {
	@Inject(method = "canPlayerLogin", at = @At("HEAD"), cancellable = true)
	private void naviramenus$check(SocketAddress address, GameProfile player, CallbackInfoReturnable<Component> cir) {
		Component reason = WorldLink.check(address, player.getId(), player.getName());

		if (reason != null) {
			cir.setReturnValue(reason);
		}
	}
}
