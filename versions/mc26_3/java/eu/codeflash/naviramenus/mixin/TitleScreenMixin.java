package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.MenuLayout;
import eu.codeflash.naviramenus.MenuView;
import eu.codeflash.naviramenus.Theme;
import eu.codeflash.naviramenus.TitleLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.network.chat.Component;

@Mixin(TitleScreen.class)
abstract class TitleScreenMixin extends Screen implements MenuView {
	@Unique
	private MenuLayout naviramenus$layout;

	private TitleScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void naviramenus$create(CallbackInfo ci) {
		this.naviramenus$layout = Theme.vanilla() ? null : new TitleLayout(this);

		if (this.naviramenus$layout != null) {
			this.naviramenus$layout.widgets().forEach(this::addRenderableWidget);
		}
	}

	@Override
	public MenuLayout naviramenus$layout() {
		return this.naviramenus$layout;
	}

	// Das Navira-Logo steht an ihrer Stelle: Logo und Splash-Text von Minecraft
	// richten sich nach der Bildschirmbreite und landen so außerhalb des Bildes.
	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/LogoRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;IF)V"), index = 1, require = 0)
	private int naviramenus$hideLogo(int screenWidth) {
		return this.naviramenus$layout == null ? screenWidth : -10000;
	}

	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/components/SplashRenderer;extractRenderState(Lnet/minecraft/client/gui/GuiGraphicsExtractor;ILnet/minecraft/client/gui/Font;F)V"), index = 1, require = 0)
	private int naviramenus$hideSplash(int screenWidth) {
		return this.naviramenus$layout == null ? screenWidth : -10000;
	}

	// Die Versionszeile zeichnet die Mod selbst, kleiner und auf einer Linie mit dem übrigen Rand.
	@ModifyArg(method = "extractRenderState", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;text(Lnet/minecraft/client/gui/Font;Ljava/lang/String;III)V"), index = 2, require = 0)
	private int naviramenus$hideVersion(int x) {
		return this.naviramenus$layout == null ? x : -10000;
	}
}
