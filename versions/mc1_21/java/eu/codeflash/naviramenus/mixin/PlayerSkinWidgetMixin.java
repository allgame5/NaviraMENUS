package eu.codeflash.naviramenus.mixin;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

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
import net.minecraft.client.model.PlayerModel;

/** Lässt die Skin-Vorschau sich bewegen, wenn die Mod ihr eine Bewegung mitgibt. */
@Mixin(PlayerSkinWidget.class)
abstract class PlayerSkinWidgetMixin implements AnimatedPlayer {
	@Unique
	private List<PlayerModel<?>> naviramenus$models;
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

	@Inject(method = "renderWidget", at = @At("HEAD"))
	private void naviramenus$pose(CallbackInfo ci) {
		PlayerMotion motion = this.naviramenus$motion;

		if (motion == null) {
			return;
		}

		if (motion.steers()) {
			this.rotationX = motion.tilt();
			this.rotationY = motion.yaw();
		}

		if (this.naviramenus$models == null) {
			this.naviramenus$models = naviramenus$findModels();
		}

		motion.frame((AbstractWidget) (Object) this, this.rotationY);

		for (PlayerModel<?> model : this.naviramenus$models) {
			motion.apply(PlayerMotion.Limb.HEAD, model.head, model.hat);
			motion.apply(PlayerMotion.Limb.BODY, model.body, model.jacket);
			motion.apply(PlayerMotion.Limb.RIGHT_ARM, model.rightArm, model.rightSleeve);
			motion.apply(PlayerMotion.Limb.LEFT_ARM, model.leftArm, model.leftSleeve);
			motion.apply(PlayerMotion.Limb.RIGHT_LEG, model.rightLeg, model.rightPants);
			motion.apply(PlayerMotion.Limb.LEFT_LEG, model.leftLeg, model.leftPants);
		}
	}

	/** Minecraft ruft das bei jedem Klick auf die Figur auf. */
	@Inject(method = "playDownSound", at = @At("HEAD"))
	private void naviramenus$clicked(CallbackInfo ci) {
		if (this.naviramenus$motion != null) {
			this.naviramenus$motion.next();
		}
	}

	/** Die Modelle liegen hier in einer Klasse, die nur Minecraft selbst sehen darf. */
	@Unique
	private List<PlayerModel<?>> naviramenus$findModels() {
		List<PlayerModel<?>> models = new ArrayList<>();

		try {
			for (Field holder : PlayerSkinWidget.class.getDeclaredFields()) {
				if (!holder.getType().isRecord()) {
					continue;
				}

				holder.setAccessible(true);
				Object record = holder.get(this);

				for (Field field : record.getClass().getDeclaredFields()) {
					field.setAccessible(true);

					if (field.get(record) instanceof PlayerModel<?> model) {
						models.add(model);
					}
				}
			}
		} catch (ReflectiveOperationException | RuntimeException e) {
			System.err.println("[Navira Menus] Spielfigur bleibt unbewegt: " + e);
		}

		return models;
	}
}
