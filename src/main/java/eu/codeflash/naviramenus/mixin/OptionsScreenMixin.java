package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.LayoutScreen;
import eu.codeflash.naviramenus.Theme;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;

/** Die Optionen behalten die Anordnung von Minecraft. Dazu kommt nur der Weg zum Design. */
@Mixin(OptionsScreen.class)
abstract class OptionsScreenMixin extends Screen {
	@Unique
	private Button naviramenus$design;

	private OptionsScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void naviramenus$create(CallbackInfo ci) {
		this.naviramenus$design = addRenderableWidget(Button.builder(Component.translatable("naviramenus.design"), button -> {
			if (Theme.vanilla()) {
				Theme.restore();
			} else {
				LayoutScreen.design();
			}
		}).bounds(0, 0, 84, 16).build());
		naviramenus$place();
	}

	@Inject(method = "repositionElements", at = @At("TAIL"))
	private void naviramenus$resize(CallbackInfo ci) {
		naviramenus$place();
	}

	/** Bündig mit den Knöpfen von Minecraft, in der Zeile des Titels. */
	@Unique
	private void naviramenus$place() {
		if (this.naviramenus$design != null) {
			this.naviramenus$design.setX(Math.min(this.width / 2 + 155, this.width - 6) - 84);
			this.naviramenus$design.setY(4);
		}
	}
}
