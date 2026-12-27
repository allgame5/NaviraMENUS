package eu.codeflash.wintercamp.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import eu.codeflash.wintercamp.TitleLayout;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen {
	@Unique
	private TitleLayout wintercamp$layout;

	private TitleScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void wintercamp$addPlayer(CallbackInfo ci) {
		this.wintercamp$layout = new TitleLayout(this);

		for (AbstractWidget widget : this.wintercamp$layout.widgets()) {
			this.addRenderableWidget(widget);
		}
	}

	@Inject(method = "extractRenderState", at = @At("HEAD"))
	private void wintercamp$arrange(CallbackInfo ci) {
		if (this.wintercamp$layout != null) {
			this.wintercamp$layout.apply();
		}
	}

	// Logo und Splash-Text richten sich nach der Bildschirmbreite. Eine schmalere
	// Breite rückt beide über die linke Menüspalte.
	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"), index = 1, require = 0)
	private int wintercamp$moveLogo(int screenWidth) {
		return TitleLayout.centerX(screenWidth) * 2;
	}

	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"), index = 1, require = 0)
	private int wintercamp$moveSplash(int screenWidth) {
		return TitleLayout.centerX(screenWidth) * 2;
	}

	// Die Realms-Hinweissymbole kennen nur die Vanilla-Position und lägen sonst mitten im Bild.
	@Inject(method = "realmsNotificationsEnabled", at = @At("HEAD"), cancellable = true, require = 0)
	private void wintercamp$hideRealmsIcons(CallbackInfoReturnable<Boolean> cir) {
		cir.setReturnValue(false);
	}
}
