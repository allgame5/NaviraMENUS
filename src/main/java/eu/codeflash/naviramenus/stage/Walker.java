package eu.codeflash.naviramenus.stage;

import java.util.Random;

/** Lässt die Spielfigur ihre feste Runde laufen, mit Tempo, Sprung und Schwerkraft wie im Spiel. */
public final class Walker {
	/** Etwas gemütlicher als normales Gehen (4,3 Blöcke je Sekunde). */
	private static final double SPEED = 2.7D;
	private static final double JUMP = 8.4D;
	private static final double GRAVITY = 30D;
	/** Halbe Breite des Körpers. */
	private static final double BODY = 0.3D;

	private final Stage stage;
	private final Random random = new Random();
	private int target;
	private int direction = 1;

	private double x;
	private double y;
	private double z;
	private double fall;
	private double speed;
	private double rest = 2.2D;
	private double distance;
	private double facing;
	private double heading;
	private double stride;
	private long last = System.nanoTime();

	Walker(Stage stage) {
		this.stage = stage;
		this.target = this.random.nextInt(stage.way.size());

		while (!stage.way.get(this.target).stop()) {
			this.target = (this.target + 1) % stage.way.size();
		}

		Stage.Point start = stage.way.get(this.target);
		this.x = start.x();
		this.z = start.z();
		this.y = stage.floor(this.x, this.z, 0D);
		this.facing = toCamera() + 18D;
		this.heading = this.facing;
	}

	/** Einmal je Bild aufrufen. */
	public void move() {
		long now = System.nanoTime();
		double time = Math.min(0.1D, (now - this.last) / 1.0E9D);
		this.last = now;

		// Kleine Schritte, damit die Figur auch bei wenigen Bildern je Sekunde sauber springt.
		for (double left = time; left > 0D; left -= 0.01D) {
			step(Math.min(0.01D, left));
		}
	}

	void step(double time) {
		boolean standing = this.rest > 0D;
		double goal = standing ? 0D : SPEED;
		this.speed += Math.max(-9D * time, Math.min(9D * time, goal - this.speed));

		if (standing) {
			this.rest -= time;

			if (this.rest <= 0D) {
				// Ab und zu läuft sie die Runde andersherum.
				this.direction = this.random.nextInt(5) == 0 ? -this.direction : this.direction;
				next();
			}
		} else {
			Stage.Point point = this.stage.way.get(this.target);
			double dx = point.x() - this.x;
			double dz = point.z() - this.z;
			double left = Math.hypot(dx, dz);

			if (left < 0.05D) {
				if (point.stop()) {
					arrive();
				} else {
					next();
				}
			} else {
				this.heading = Math.toDegrees(Math.atan2(dx, dz));
				// Erst drehen, dann loslaufen: Seitwärts gleiten sähe unnatürlich aus.
				double turned = Math.max(0D, Math.cos(Math.toRadians(turn(this.heading, this.facing))));
				double way = Math.min(left, this.speed * turned * turned * time);
				walk(dx / left * way, dz / left * way);
			}
		}

		double floor = ground();
		this.fall -= GRAVITY * time;
		this.y += this.fall * time;

		if (this.y <= floor) {
			this.y = floor;
			this.fall = 0D;
		}

		this.facing += turn(this.heading, this.facing) * Math.min(1D, time * 8D);
		this.stride += (Math.min(1D, this.speed / SPEED) - this.stride) * Math.min(1D, time * 10D);
	}

	private void next() {
		this.target = Math.floorMod(this.target + this.direction, this.stage.way.size());
	}

	private void arrive() {
		this.rest = 1D + this.random.nextDouble() * 2.2D;

		// Meistens dreht sich die Figur dann um, damit man sie von vorne sieht.
		if (this.random.nextInt(4) > 0) {
			this.heading = toCamera() + this.random.nextDouble() * 60D - 30D;
		}
	}

	private void walk(double dx, double dz) {
		double length = Math.hypot(dx, dz);

		if (length < 1.0E-7D) {
			return;
		}

		double rise = ahead(dx / length, dz / length, BODY + 0.12D) - this.y;

		if (rise > 0.05D) {
			if (rise <= 0.6D) {
				// Stufen und Platten geht man einfach hoch.
				this.y = Math.min(this.y + rise, this.y + 6D * length);
				this.fall = Math.max(0D, this.fall);
			} else if (this.fall == 0D) {
				this.fall = JUMP;
			}

			if (ahead(dx / length, dz / length, BODY) > this.y + 0.6D) {
				return;
			}
		}

		this.x += dx;
		this.z += dz;
		this.distance += length;
	}

	private double ahead(double dx, double dz, double way) {
		return this.stage.floor(this.x + dx * way, this.z + dz * way, this.y);
	}

	/** Kürzester Winkel von {@code from} nach {@code to}. */
	private static double turn(double to, double from) {
		double turn = to - from;
		return turn - 360D * Math.round(turn / 360D);
	}

	private double toCamera() {
		return Math.toDegrees(Math.atan2(this.stage.camera.x - this.x, this.stage.camera.z - this.z));
	}

	double x() {
		return this.x;
	}

	double y() {
		return this.y;
	}

	double z() {
		return this.z;
	}

	double ground() {
		return this.stage.floor(this.x, this.z, this.y);
	}

	/** Drehung gegenüber der Kamera in Grad: 0 schaut sie an, positiv zur linken Bildseite. */
	public float yaw() {
		return (float) turn(toCamera(), this.facing);
	}

	/** Wie stark die Kamera von oben auf die Figur schaut, in Grad. */
	public float tilt() {
		return (float) Math.toDegrees(Math.atan2(this.stage.camera.y - this.y - 1D, Math.hypot(this.stage.camera.x - this.x, this.stage.camera.z - this.z)));
	}

	/** Wie kräftig Arme und Beine schwingen, 0 im Stehen. */
	public float stride() {
		return (float) this.stride;
	}

	public double distance() {
		return this.distance;
	}

	public boolean resting() {
		return this.rest > 0D;
	}
}
