package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import eu.codeflash.naviramenus.Gfx;
import eu.codeflash.naviramenus.TitleLayout;
import eu.codeflash.naviramenus.TitleView;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen implements TitleView {
	@Unique
	private TitleLayout naviramenus$layout;

	private TitleScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void naviramenus$addPlayer(CallbackInfo ci) {
		this.naviramenus$layout = new TitleLayout(this);

		for (AbstractWidget widget : this.naviramenus$layout.widgets()) {
			this.addRenderableWidget(widget);
		}
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void naviramenus$arrange(CallbackInfo ci) {
		if (this.naviramenus$layout != null) {
			this.naviramenus$layout.apply();
		}
	}

	@Override
	public void naviramenus$paintTitle(Gfx gfx) {
		if (this.naviramenus$layout != null) {
			this.naviramenus$layout.paint(gfx);
		}
	}

	// Das Navira-Logo steht an ihrer Stelle: Logo und Splash-Text von Minecraft
	// richten sich nach der Bildschirmbreite und landen so außerhalb des Bildes.
	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"), index = 1, require = 0)
	private int naviramenus$hideLogo(int screenWidth) {
		return -10000;
	}

	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"), index = 1, require = 0)
	private int naviramenus$hideSplash(int screenWidth) {
		return -10000;
	}

	// Die Realms-Hinweissymbole kennen nur die Vanilla-Position und lägen sonst mitten im Bild.
	@Inject(method = "realmsNotificationsEnabled", at = @At("HEAD"), cancellable = true, require = 0)
	private void naviramenus$hideRealmsIcons(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}
}
