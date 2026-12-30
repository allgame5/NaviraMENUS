package eu.codeflash.naviramenus.mixin;

import java.util.List;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import eu.codeflash.naviramenus.AnimatedPlayer;
import eu.codeflash.naviramenus.PlayerMotion;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.model.Model;

/** Lässt die Skin-Vorschau sich bewegen, wenn die Mod ihr eine Bewegung mitgibt. */
@Mixin(PlayerSkinWidget.class)
abstract class PlayerSkinWidgetMixin implements AnimatedPlayer {
	@Shadow
	@Final
	private Model.Simple wideModel;
	@Shadow
	@Final
	private Model.Simple slimModel;
	@Shadow
	private float rotationX;
	@Shadow
	private float rotationY;
	@Unique
	private PlayerMotion naviramenus$motion;

	@Override
	public void naviramenus$setMotion(PlayerMotion motion) {
		this.naviramenus$motion = motion;
		this.rotationX = motion.tilt();
		this.rotationY = motion.startYaw();
	}

	@Inject(method = "extractWidgetRenderState", at = @At("HEAD"))
	private void naviramenus$pose(CallbackInfo ci) {
		PlayerMotion motion = this.naviramenus$motion;

		if (motion == null) {
			return;
		}

		if (motion.steers()) {
			this.rotationX = motion.tilt();
			this.rotationY = motion.yaw();
		}

		motion.frame((AbstractWidget) (Object) this, this.rotationY);

		for (Model.Simple model : List.of(this.wideModel, this.slimModel)) {
			motion.apply(PlayerMotion.Limb.HEAD, model.root().getChild("head"));
			motion.apply(PlayerMotion.Limb.BODY, model.root().getChild("body"));
			motion.apply(PlayerMotion.Limb.RIGHT_ARM, model.root().getChild("right_arm"));
			motion.apply(PlayerMotion.Limb.LEFT_ARM, model.root().getChild("left_arm"));
			motion.apply(PlayerMotion.Limb.RIGHT_LEG, model.root().getChild("right_leg"));
			motion.apply(PlayerMotion.Limb.LEFT_LEG, model.root().getChild("left_leg"));
		}
	}

	/** Minecraft ruft das bei jedem Klick auf die Figur auf. */
	@Inject(method = "playDownSound", at = @At("HEAD"))
	private void naviramenus$clicked(CallbackInfo ci) {
		if (this.naviramenus$motion != null) {
			this.naviramenus$motion.next();
		}
	}
}
