package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.MenuLayout;
import eu.codeflash.naviramenus.MenuView;
import eu.codeflash.naviramenus.PauseLayout;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

@Mixin(PauseScreen.class)
abstract class PauseScreenMixin extends Screen implements MenuView {
	@Unique
	private MenuLayout naviramenus$layout;

	private PauseScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void naviramenus$create(CallbackInfo ci) {
		this.naviramenus$layout = PauseLayout.create(this);

		if (this.naviramenus$layout != null) {
			this.naviramenus$layout.widgets().forEach(this::addRenderableWidget);
		}
	}

	@Override
	public MenuLayout naviramenus$layout() {
		return this.naviramenus$layout;
	}
}
