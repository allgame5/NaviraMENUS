package eu.codeflash.naviramenus;

import java.util.IdentityHashMap;
import java.util.Map;
import java.util.function.Supplier;

import eu.codeflash.naviramenus.stage.Walker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;

/**
 * Bewegt die Spielfigur: Sie atmet, schaut zum Mauszeiger und macht ab und zu etwas, etwa winken oder sich strecken.
 * Ein Klick auf die Figur löst die nächste Bewegung sofort aus.
 */
public final class PlayerMotion {
	public enum Limb {
		HEAD, BODY, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG
	}

	private enum Emote {
		WAVE(2.8F), STRETCH(3.2F), LOOK_AROUND(3.6F), SNEAK(1.6F), DANCE(4F);

		private final float seconds;

		Emote(float seconds) {
			this.seconds = seconds;
		}
	}

	private static final float FIRST_EMOTE = 0.7F;
	private static final float PAUSE = 8F;
	private static final float BLEND = 0.35F;
	private static final float MAX_HEAD_TURN = 0.85F;

	/** Drehung des ganzen Körpers beim Öffnen, in Grad. Positiv: zur linken Bildseite. */
	private final float startYaw;
	private final long start = System.nanoTime();
	private final Map<ModelPart, float[]> bases = new IdentityHashMap<>();
	private final float[][] rotation = new float[Limb.values().length][3];
	private final float[][] offset = new float[Limb.values().length][3];

	private Emote emote = Emote.WAVE;
	private float emoteStart = FIRST_EMOTE;
	private float last;
	private float lookX;
	private float lookY;
	private float shiftX;
	private float shiftY;
	private float shiftZ;

	/** Figur, die auf der Karte herumläuft. {@code null}: Sie steht und schaut zur Maus. */
	private final Supplier<Walker> walker;

	public PlayerMotion(float startYaw) {
		this.startYaw = startYaw;
		this.walker = null;
	}

	public PlayerMotion(Supplier<Walker> walker) {
		this.startYaw = 0F;
		this.walker = walker;
	}

	/** Ob Drehung und Neigung vorgegeben sind, statt mit der Maus verändert zu werden. */
	public boolean steers() {
		return this.walker != null && this.walker.get() != null;
	}

	public float yaw() {
		return this.walker.get().yaw();
	}

	/** Die Kamera schaut etwas von oben auf die Figur. */
	public float tilt() {
		return -this.walker.get().tilt();
	}

	/**
	 * Verschiebt die Figur um Bruchteile eines Pixels nach rechts und unten, damit sie gleichmäßig läuft.
	 * {@code block} ist die Größe eines Blocks auf dem Bildschirm.
	 */
	public void shift(double right, double down, double block) {
		double yaw = Math.toRadians(yaw());
		double pixels = 16D / block;
		this.shiftX = (float) (right * pixels * Math.cos(yaw));
		this.shiftY = (float) (down * pixels / Math.cos(Math.toRadians(tilt())));
		this.shiftZ = (float) (right * pixels * Math.sin(yaw));
	}

	public float startYaw() {
		return this.startYaw;
	}

	/** Nächste Bewegung, sofern gerade keine läuft. */
	public void next() {
		float now = seconds();

		if (now < this.emoteStart || now > this.emoteStart + this.emote.seconds) {
			this.emote = Emote.values()[(this.emote.ordinal() + 1) % Emote.values().length];
			this.emoteStart = now;
		}
	}

	private float seconds() {
		return (System.nanoTime() - this.start) / 1_000_000_000F;
	}

	/** Berechnet die Haltung für dieses Bild. {@code yaw} ist die Drehung des Körpers in Grad. */
	public void frame(AbstractWidget widget, float yaw) {
		for (int limb = 0; limb < this.rotation.length; limb++) {
			java.util.Arrays.fill(this.rotation[limb], 0F);
			java.util.Arrays.fill(this.offset[limb], 0F);
		}

		float now = seconds();
		float delta = Math.min(0.1F, now - this.last);
		this.last = now;

		for (Limb limb : Limb.values()) {
			move(limb, this.shiftX, this.shiftY, this.shiftZ);
		}

		if (!Settings.MOTION.on()) {
			return;
		}

		if (this.walker == null) {
			look(widget, delta);
			float body = (float) Math.toRadians(yaw);
			add(Limb.HEAD, clamp(this.lookY * 0.32F, 0.35F), clamp(-this.lookX * 0.7F - body, MAX_HEAD_TURN), 0F);
		} else if (this.walker.get() != null) {
			walk(this.walker.get(), now);
		}

		float breath = sin(now * 1.9F);
		add(Limb.RIGHT_ARM, 0.05F * sin(now * 1.1F), 0F, 0.07F + 0.035F * breath);
		add(Limb.LEFT_ARM, -0.05F * sin(now * 1.1F), 0F, -0.07F - 0.035F * breath);
		move(Limb.HEAD, 0F, -0.12F * breath, 0F);
		move(Limb.RIGHT_ARM, 0F, -0.12F * breath, 0F);
		move(Limb.LEFT_ARM, 0F, -0.12F * breath, 0F);

		if (now > this.emoteStart + this.emote.seconds + PAUSE) {
			this.emote = Emote.values()[(this.emote.ordinal() + 1) % Emote.values().length];
			this.emoteStart = now;
		}

		float time = now - this.emoteStart;

		if (time > 0F && time < this.emote.seconds) {
			float strength = smooth(Math.min(time, this.emote.seconds - time) / BLEND);
			play(this.emote, time, strength);
		}

		// Blick zur Maus und Bewegung zusammen dürfen den Kopf nicht überdrehen.
		float[] head = this.rotation[Limb.HEAD.ordinal()];
		head[0] = clamp(head[0], 0.5F);
		head[1] = clamp(head[1], MAX_HEAD_TURN);
	}

	private void walk(Walker walker, float now) {
		// Dieselbe Schrittfolge, mit der Minecraft Spieler gehen lässt.
		float step = (float) (walker.distance() * 4D * 0.6662D);
		float amount = 0.62F * walker.stride();
		float swing = (float) Math.cos(step);
		add(Limb.RIGHT_LEG, 1.4F * swing * amount, 0F, 0F);
		add(Limb.LEFT_LEG, -1.4F * swing * amount, 0F, 0F);
		add(Limb.RIGHT_ARM, -swing * amount, 0F, 0F);
		add(Limb.LEFT_ARM, swing * amount, 0F, 0F);
		// Im Stehen schaut sie sich ruhig um.
		add(Limb.HEAD, 0.04F * sin(now * 0.9F), 0.3F * (1F - walker.stride()) * sin(now * 0.6F), 0F);

		if (!walker.resting()) {
			// Beim Laufen keine Gesten, die nächste kommt kurz nach dem Stehenbleiben.
			this.emoteStart = Math.max(this.emoteStart, now + 0.6F);
		}
	}

	private void look(AbstractWidget widget, float delta) {
		Minecraft client = Minecraft.getInstance();
		float reach = Math.max(1F, client.getWindow().getGuiScaledWidth() * 0.35F);
		float x = clamp((float) (Compat.mouseX(client) - widget.getX() - widget.getWidth() / 2D) / reach, 1F);
		float y = clamp((float) (Compat.mouseY(client) - widget.getY() - widget.getHeight() * 0.14D) / reach, 1F);
		float step = Math.min(1F, delta * 7F);
		this.lookX += (x - this.lookX) * step;
		this.lookY += (y - this.lookY) * step;
	}

	private void play(Emote current, float time, float k) {
		switch (current) {
			case WAVE -> {
				add(Limb.RIGHT_ARM, -0.25F * k, 0F, (2.45F + 0.32F * sin(time * 9F)) * k);
				add(Limb.HEAD, 0F, 0F, -0.08F * k);
			}
			case STRETCH -> {
				float reach = 2.75F + 0.06F * sin(time * 5F);
				add(Limb.RIGHT_ARM, -0.2F * k, 0F, reach * k);
				add(Limb.LEFT_ARM, -0.2F * k, 0F, -reach * k);
				add(Limb.HEAD, -0.35F * k, 0F, 0F);
			}
			case LOOK_AROUND -> {
				add(Limb.HEAD, 0.05F * k, 0.75F * sin(time * (float) Math.PI * 2F / current.seconds) * k, 0F);
				add(Limb.RIGHT_ARM, 0F, 0F, 0.1F * k);
			}
			case SNEAK -> {
				// Zweimal kurz ducken, der übliche Gruß unter Spielern.
				float crouch = Math.max(0F, sin(time * (float) Math.PI * 4F / current.seconds)) * k;
				add(Limb.BODY, 0.5F * crouch, 0F, 0F);
				add(Limb.RIGHT_ARM, 0.4F * crouch, 0F, 0F);
				add(Limb.LEFT_ARM, 0.4F * crouch, 0F, 0F);
				move(Limb.HEAD, 0F, 4.2F * crouch, 0F);
				move(Limb.BODY, 0F, 3.2F * crouch, 0F);
				move(Limb.RIGHT_ARM, 0F, 3.2F * crouch, 0F);
				move(Limb.LEFT_ARM, 0F, 3.2F * crouch, 0F);
				move(Limb.RIGHT_LEG, 0F, 0.2F * crouch, 4F * crouch);
				move(Limb.LEFT_LEG, 0F, 0.2F * crouch, 4F * crouch);
			}
			case DANCE -> {
				float beat = sin(time * 7F);
				add(Limb.RIGHT_ARM, (-1.1F + 0.6F * beat) * k, 0F, 0.35F * k);
				add(Limb.LEFT_ARM, (-1.1F - 0.6F * beat) * k, 0F, -0.35F * k);
				add(Limb.RIGHT_LEG, 0.28F * beat * k, 0F, 0.05F * k);
				add(Limb.LEFT_LEG, -0.28F * beat * k, 0F, -0.05F * k);
				add(Limb.HEAD, 0.08F * sin(time * 14F) * k, 0F, 0.1F * beat * k);
			}
		}
	}

	private void add(Limb limb, float x, float y, float z) {
		float[] angles = this.rotation[limb.ordinal()];
		angles[0] += x;
		angles[1] += y;
		angles[2] += z;
	}

	private void move(Limb limb, float x, float y, float z) {
		float[] distance = this.offset[limb.ordinal()];
		distance[0] += x;
		distance[1] += y;
		distance[2] += z;
	}

	/** Setzt die Haltung auch als Grundhaltung, weil neuere Versionen das Modell vor dem Zeichnen zurücksetzen. */
	public void apply(Limb limb, ModelPart... parts) {
		float[] angles = this.rotation[limb.ordinal()];
		float[] distance = this.offset[limb.ordinal()];

		for (ModelPart part : parts) {
			float[] base = this.bases.computeIfAbsent(part, unknown -> new float[] { part.x, part.y, part.z });
			PartPose pose = PartPose.offsetAndRotation(base[0] + distance[0], base[1] + distance[1], base[2] + distance[2], angles[0], angles[1], angles[2]);
			part.setInitialPose(pose);
			part.loadPose(pose);
		}
	}

	private static float sin(float value) {
		return (float) Math.sin(value);
	}

	private static float smooth(float value) {
		float t = Math.max(0F, Math.min(1F, value));
		return t * t * (3F - 2F * t);
	}

	private static float clamp(float value, float limit) {
		return Math.max(-limit, Math.min(limit, value));
	}
}
