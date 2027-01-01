package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;

import com.mojang.blaze3d.platform.InputConstants;

import eu.codeflash.naviramenus.OptionsLayout;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.network.chat.Component;

/** Fängt die nächste Taste ab, wenn in den Optionen gerade eine neu belegt wird. */
@Mixin(OptionsScreen.class)
abstract class OptionsInputMixin extends Screen {
	private OptionsInputMixin(Component title) {
		super(title);
	}

	@Override
	public boolean keyPressed(int key, int scancode, int modifiers) {
		return OptionsLayout.capture(InputConstants.getKey(key, scancode), key == InputConstants.KEY_ESCAPE) || super.keyPressed(key, scancode, modifiers);
	}

	@Override
	public boolean mouseClicked(double x, double y, int button) {
		return OptionsLayout.capture(InputConstants.Type.MOUSE.getOrCreate(button), false) || super.mouseClicked(x, y, button);
	}
}
