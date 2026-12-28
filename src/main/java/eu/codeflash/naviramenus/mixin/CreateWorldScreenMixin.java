package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.CreateWorldLayout;
import eu.codeflash.naviramenus.MenuLayout;
import eu.codeflash.naviramenus.MenuView;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.worldselection.CreateWorldScreen;
import net.minecraft.client.gui.screens.worldselection.WorldCreationUiState;
import net.minecraft.network.chat.Component;

@Mixin(CreateWorldScreen.class)
abstract class CreateWorldScreenMixin extends Screen implements MenuView {
	@Unique
	private MenuLayout naviramenus$layout;

	private CreateWorldScreenMixin(Component title) {
		super(title);
	}

	@Shadow
	public abstract WorldCreationUiState getUiState();

	@Inject(method = "init", at = @At("TAIL"))
	private void naviramenus$create(CallbackInfo ci) {
		this.naviramenus$layout = CreateWorldLayout.create(this, getUiState());

		if (this.naviramenus$layout != null) {
			this.naviramenus$layout.widgets().forEach(this::addRenderableWidget);
		}
	}

	@Override
	public MenuLayout naviramenus$layout() {
		return this.naviramenus$layout;
	}
}
