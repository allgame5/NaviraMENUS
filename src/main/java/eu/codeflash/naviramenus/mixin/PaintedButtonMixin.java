package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;

import eu.codeflash.naviramenus.PaintedButton;
import net.minecraft.client.gui.components.AbstractButton;

@Mixin(AbstractButton.class)
abstract class PaintedButtonMixin implements PaintedButton {
	@Unique
	private Painter naviramenus$painter;

	@Override
	public Painter naviramenus$painter() {
		return this.naviramenus$painter;
	}

	@Override
	public void naviramenus$setPainter(Painter painter) {
		this.naviramenus$painter = painter;
	}
}
