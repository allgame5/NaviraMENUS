package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.mojang.blaze3d.platform.InputConstants;

import eu.codeflash.naviramenus.OptionsLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Fängt die nächste Taste ab, wenn in den Optionen gerade eine neu belegt wird. */
@Mixin(OptionsScreen.class)
abstract class OptionsInputMixin extends Screen {
	private OptionsInputMixin(Component title) {
		super(title);
	}

	@Override
	public boolean keyPressed(KeyEvent event) {
		return OptionsLayout.capture(InputConstants.getKey(event), event.key() == InputConstants.KEY_ESCAPE) || super.keyPressed(event);
	}

	@Override
	public boolean mouseClicked(MouseButtonEvent event, boolean again) {
		return OptionsLayout.capture(InputConstants.Type.MOUSE.getOrCreate(event.button()), false) || super.mouseClicked(event, again);
	}
}
