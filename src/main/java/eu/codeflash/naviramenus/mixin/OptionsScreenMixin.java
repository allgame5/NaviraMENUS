package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.MenuLayout;
import eu.codeflash.naviramenus.MenuView;
import eu.codeflash.naviramenus.OptionsLayout;
import eu.codeflash.naviramenus.Theme;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;

@Mixin(OptionsScreen.class)
abstract class OptionsScreenMixin extends Screen implements MenuView {
	@Unique
	private OptionsLayout naviramenus$layout;

	private OptionsScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void naviramenus$create(CallbackInfo ci) {
		this.naviramenus$layout = OptionsLayout.create(this);

		if (Theme.vanilla()) {
			// Der einzige Zusatz im Vanilla-Design: der Weg zurück.
			addRenderableWidget(Button.builder(Component.translatable("naviramenus.theme.restore"), button -> Theme.restore()).bounds(8, 8, 120, 20).build());
		}

		if (this.naviramenus$layout != null) {
			this.naviramenus$layout.widgets().forEach(this::addRenderableWidget);
		}
	}

	@Inject(method = "removed", at = @At("TAIL"))
	private void naviramenus$close(CallbackInfo ci) {
		if (this.naviramenus$layout != null) {
			this.naviramenus$layout.close();
		}
	}

	@Override
	public MenuLayout naviramenus$layout() {
		return this.naviramenus$layout;
	}
}
