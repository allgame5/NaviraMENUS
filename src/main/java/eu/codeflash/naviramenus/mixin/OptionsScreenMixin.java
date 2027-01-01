package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.LayoutScreen;
import eu.codeflash.naviramenus.MenuLayout;
import eu.codeflash.naviramenus.MenuView;
import eu.codeflash.naviramenus.OptionsLayout;
import eu.codeflash.naviramenus.Theme;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;

/** Die Optionen im Navira-Design. Im Vanilla-Design und auf sehr kleinen Fenstern bleibt die Anordnung von Minecraft. */
@Mixin(OptionsScreen.class)
abstract class OptionsScreenMixin extends Screen implements MenuView {
	@Unique
	private MenuLayout naviramenus$layout;
	@Unique
	private Button naviramenus$design;

	private OptionsScreenMixin(Component title) {
		super(title);
	}

	@Inject(method = "init", at = @At("TAIL"))
	private void naviramenus$create(CallbackInfo ci) {
		this.naviramenus$layout = OptionsLayout.create(this);

		if (this.naviramenus$layout != null) {
			this.naviramenus$layout.widgets().forEach(this::addRenderableWidget);
			this.naviramenus$layout.inner().forEach(this::addWidget);
			return;
		}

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

	@Override
	public void naviramenus$adopt(AbstractWidget widget) {
		addWidget(widget);
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double amount) {
		return this.naviramenus$layout != null && this.naviramenus$layout.scroll(x, y, amount) || super.mouseScrolled(x, y, sideways, amount);
	}

	@Override
	public MenuLayout naviramenus$layout() {
		return this.naviramenus$layout;
	}

	/** Bündig mit den Knöpfen von Minecraft, in der Zeile des Titels. */
	@Unique
	private void naviramenus$place() {
		if (this.naviramenus$design != null) {
			this.naviramenus$design.setX(Math.min(this.width / 2 + 155, this.width - 6) - 84);
			this.naviramenus$design.setY(8);
		}
	}
}
