package eu.codeflash.naviramenus.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

import eu.codeflash.naviramenus.Theme;
import net.minecraft.client.gui.components.tabs.MenuTabBar;

/** Ohne die Reiterform von Minecraft sähe der gewählte Reiter nur verrutscht aus, deshalb stehen alle auf einer Höhe. */
@Mixin(MenuTabBar.MenuTabButton.class)
abstract class TabButtonMixin {
	@ModifyConstant(method = { "extractLabel", "renderLabel" }, constant = @Constant(intValue = 3), require = 0)
	private int naviramenus$level(int offset) {
		return Theme.vanilla() ? offset : 0;
	}
}
