package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Overwrite;

import com.mojang.blaze3d.font.GlyphInfo;

/** Halber Schattenversatz: Bei der glatten Schrift wirkt ein ganzer Pixel wie doppelter Text. */
@Mixin(GlyphInfo.class)
public interface GlyphInfoMixin {
	/**
	 * @author allgame5
	 * @reason weicherer Schatten für glatte Schrift
	 */
	@Overwrite
	default float getShadowOffset() {
		return 0.4F;
	}
}
