package eu.codeflash.naviramenus;

import java.util.IdentityHashMap;
import java.util.Map;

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

	enum Emote {
		WAVE(2.8F), STRETCH(3.2F), JUMP(1.3F), LOOK_AROUND(3.6F), SNEAK(1.6F), CHEER(2.6F), BOW(2.4F), DANCE(4F);

		private final float seconds;

		Emote(float seconds) {
			this.seconds = seconds;
		}
	}

	private static final float FIRST_EMOTE = 1.0F;
	private static final float PAUSE = 5F;
	/** Beim Rennen ist die Figur schräg von vorne zu sehen, unterwegs nach rechts. */
	private static final float RUN_YAW = -52F;
	private static final float BLEND = 0.35F;
	private static final float MAX_HEAD_TURN = 0.85F;

	/** Drehung des ganzen Körpers beim Öffnen, in Grad. Positiv: zur linken Bildseite. */
	private final float startYaw;
	private final long start = System.nanoTime();
	private final Map<ModelPart, float[]> bases = new IdentityHashMap<>();
	private final float[][] rotation = new float[Limb.values().length][3];
	private final float[][] offset = new float[Limb.values().length][3];

	private Runnable action;
	private Emote emote = Emote.WAVE;
	private float emoteStart = FIRST_EMOTE;
	private float last;
	private float lookX;
	private float lookY;
	private float yaw;
	private boolean running;
	private int direction = 1;
	/** 0 steht, 1 rennt. */
	private float pace;
	private float stepping;
	/** Sprunghöhe in Modellpunkten, 16 je Block. Die ganze Figur wird verschoben, sonst wäre ihr Kopf abgeschnitten. */
	private float lift;
	private float shiftX;
	private float shiftY;
	private float shiftZ;

	public PlayerMotion(float startYaw) {
		this.startYaw = startYaw;
		this.yaw = startYaw;
	}

	/** Lässt die Figur auf der Stelle rennen oder wieder stehen bleiben. {@code direction}: 1 nach rechts, -1 nach links. */
	public void run(boolean running, int direction) {
		this.running = running;

		if (running) {
			this.direction = direction;
		}
	}

	/** Beginnt sofort mit einer bestimmten Geste. */
	public void greet() {
		this.emote = Emote.WAVE;
		this.emoteStart = seconds();
	}

	public void cheer() {
		this.emote = Emote.CHEER;
		this.emoteStart = seconds();
	}

	/** Beim Rennen gibt die Mod die Drehung vor, sonst lässt sich die Figur mit der Maus drehen. */
	public boolean steers() {
		return this.pace > 0.01F;
	}

	public float yaw() {
		return Ease.mix(this.startYaw, this.direction * RUN_YAW, Ease.smooth(this.pace));
	}

	/** Aufrecht, damit die Füße genau auf ihrem Platz stehen. */
	public float tilt() {
		return 0F;
	}

	/** Höhe über dem Boden in Blöcken. */
	public float lift() {
		return this.lift / 16F;
	}

	/** Verschiebt die Figur um Bruchteile eines Pixels nach rechts und unten, damit sie gleichmäßig gleitet. */
	public void shift(double right, double down, double block) {
		double turn = Math.toRadians(this.yaw);
		double pixels = 16D / block;
		this.shiftX = (float) (right * pixels * Math.cos(turn));
		this.shiftY = (float) (down * pixels);
		this.shiftZ = (float) (right * pixels * Math.sin(turn));
	}

	public float startYaw() {
		return this.startYaw;
	}

	/** Was ein Klick auf die Figur tut. Ohne Angabe macht sie die nächste Bewegung. */
	void onClick(Runnable action) {
		this.action = action;
	}

	void perform(Emote emote) {
		this.emote = emote;
		this.emoteStart = seconds();
	}

	/** Klick auf die Figur: nächste Bewegung, sofern gerade keine läuft. */
	public void next() {
		if (this.action != null) {
			Tone.PAGE.play();
			this.action.run();
			return;
		}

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

		this.yaw = yaw;
		this.lift = 0F;

		for (Limb limb : Limb.values()) {
			move(limb, this.shiftX, this.shiftY, this.shiftZ);
		}

		if (!Settings.MOTION.on()) {
			return;
		}

		this.pace += Math.max(-delta * 4F, Math.min(delta * 4F, (this.running ? 1F : 0F) - this.pace));
		float calm = 1F - Ease.smooth(this.pace);
		look(widget, delta);
		float body = (float) Math.toRadians(yaw);
		add(Limb.HEAD, clamp(this.lookY * 0.32F, 0.35F) * calm, clamp(-this.lookX * 0.7F - body, MAX_HEAD_TURN) * calm, 0F);

		if (this.pace > 0.01F) {
			sprint(delta);
		}

		float breath = sin(now * 1.9F);
		add(Limb.RIGHT_ARM, 0.05F * sin(now * 1.1F), 0F, 0.07F + 0.035F * breath);
		add(Limb.LEFT_ARM, -0.05F * sin(now * 1.1F), 0F, -0.07F - 0.035F * breath);
		move(Limb.HEAD, 0F, -0.12F * breath, 0F);
		move(Limb.RIGHT_ARM, 0F, -0.12F * breath, 0F);
		move(Limb.LEFT_ARM, 0F, -0.12F * breath, 0F);

		if (this.pace > 0.01F) {
			// Beim Rennen keine Gesten, die nächste kommt kurz nach dem Stehenbleiben.
			this.emoteStart = now + 0.25F;
			return;
		}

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

	/** Dieselbe Schrittfolge, mit der Minecraft Spieler sprinten lässt, dazu etwas Vorlage. */
	private void sprint(float delta) {
		float amount = Ease.smooth(this.pace);
		this.stepping += delta * 15.5F * this.pace;
		float swing = (float) Math.cos(this.stepping);
		add(Limb.RIGHT_LEG, 1.25F * swing * amount, 0F, 0F);
		add(Limb.LEFT_LEG, -1.25F * swing * amount, 0F, 0F);
		add(Limb.RIGHT_ARM, -1.15F * swing * amount, 0F, 0.04F * amount);
		add(Limb.LEFT_ARM, 1.15F * swing * amount, 0F, -0.04F * amount);
		add(Limb.HEAD, 0.04F * swing * amount, 0F, 0F);
		this.lift += 1.1F * Math.abs(swing) * amount;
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
				crouch(Math.max(0F, sin(time * (float) Math.PI * 4F / current.seconds)) * k);
			}
			case JUMP -> {
				// Kurz in die Hocke, dann hoch.
				float t = time / current.seconds;
				float crouch = t < 0.25F ? sin(t / 0.25F * (float) Math.PI) : t > 0.8F ? 0.5F * sin((t - 0.8F) / 0.2F * (float) Math.PI) : 0F;
				float air = t > 0.2F && t < 0.82F ? sin((t - 0.2F) / 0.62F * (float) Math.PI) : 0F;
				crouch(crouch * 0.8F);

				this.lift += 7F * air;
				add(Limb.RIGHT_ARM, 0F, 0F, 1.5F * air);
				add(Limb.LEFT_ARM, 0F, 0F, -1.5F * air);
				add(Limb.RIGHT_LEG, -0.25F * air, 0F, 0F);
				add(Limb.LEFT_LEG, 0.35F * air, 0F, 0F);
			}
			case CHEER -> {
				float hop = Math.abs(sin(time * 7F)) * k;

				this.lift += 3F * hop;
				add(Limb.RIGHT_ARM, -0.15F * k, 0F, (2.6F + 0.25F * sin(time * 14F)) * k);
				add(Limb.LEFT_ARM, -0.15F * k, 0F, (-2.6F - 0.25F * sin(time * 14F)) * k);
				add(Limb.HEAD, -0.2F * k, 0F, 0F);
			}
			case BOW -> {
				float bend = smooth(sin(time / current.seconds * (float) Math.PI) * 1.3F);
				add(Limb.BODY, 0.75F * bend, 0F, 0F);
				add(Limb.HEAD, 0.65F * bend, 0F, 0F);
				move(Limb.HEAD, 0F, 3.2F * bend, -7.6F * bend);
				move(Limb.BODY, 0F, 3.2F * bend, -7.6F * bend);
				add(Limb.RIGHT_ARM, -0.9F * bend, -0.5F * bend, 0F);
				add(Limb.LEFT_ARM, 0.7F * bend, 0F, 0F);
				move(Limb.RIGHT_ARM, 0F, 3.6F * bend, -7.2F * bend);
				move(Limb.LEFT_ARM, 0F, 3.6F * bend, -7.2F * bend);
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

	/** Haltung beim Schleichen, 0 aufrecht bis 1 ganz geduckt. */
	private void crouch(float crouch) {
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
