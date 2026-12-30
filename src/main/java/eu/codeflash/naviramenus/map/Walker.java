package eu.codeflash.naviramenus.map;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Lässt die Spielfigur durch die Welt laufen, mit Tempo, Sprung und Schwerkraft wie im Spiel und immer so, dass sie zu sehen ist. */
public final class Walker {
	/** Etwas gemütlicher als normales Gehen (4,3 Blöcke je Sekunde). */
	private static final double SPEED = 2.6D;
	private static final double JUMP = 8.4D;
	private static final double GRAVITY = 30D;
	/** Halbe Breite des Körpers. */
	private static final double BODY = 0.3D;
	private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

	private final Scene scene;
	private final int size;
	private final boolean[] allowed;
	private final Random random = new Random();
	private final List<Integer> path = new ArrayList<>();
	private final boolean possible;

	private double x;
	private double y;
	private double z;
	private double fall;
	private double speed;
	private double rest = 1.5D;
	private double distance;
	private double facing;
	private double heading;
	private double stride;
	private long last = System.nanoTime();

	Walker(Scene scene) {
		this.scene = scene;
		this.size = scene.terrain.size;
		this.allowed = new boolean[this.size * this.size];
		List<Integer> area = largest(scene.walkable);
		this.possible = area.size() >= 5;

		for (int cell : area) {
			this.allowed[cell] = true;
		}

		if (this.possible) {
			int start = area.get(this.random.nextInt(area.size()));
			this.x = start % this.size + 0.5D;
			this.z = start / this.size + 0.5D;
			this.y = floor(start);
			this.facing = scene.toCamera(this.x, this.z) + 18D;
			this.heading = this.facing;
		}
	}

	private double floor(int cell) {
		return this.scene.floor(cell % this.size, cell / this.size);
	}

	private List<Integer> largest(boolean[] cells) {
		boolean[] seen = new boolean[cells.length];
		List<Integer> best = List.of();

		for (int start = 0; start < cells.length; start++) {
			if (seen[start] || !cells[start]) {
				continue;
			}

			List<Integer> found = new ArrayList<>(List.of(start));
			seen[start] = true;

			for (int i = 0; i < found.size(); i++) {
				for (int next : next(found.get(i), cells)) {
					if (!seen[next]) {
						seen[next] = true;
						found.add(next);
					}
				}
			}

			if (found.size() > best.size()) {
				best = found;
			}
		}

		return best;
	}

	private List<Integer> next(int cell, boolean[] cells) {
		List<Integer> next = new ArrayList<>();

		for (int[] step : STEPS) {
			int nextX = cell % this.size + step[0];
			int nextZ = cell / this.size + step[1];
			int other = nextZ * this.size + nextX;

			if (nextX >= 0 && nextZ >= 0 && nextX < this.size && nextZ < this.size && cells[other] && Math.abs(floor(other) - floor(cell)) <= 1.05D) {
				next.add(other);
			}
		}

		return next;
	}

	/** {@code false}, wenn es hier keinen Platz zum Laufen gibt, etwa mitten im Meer. */
	public boolean possible() {
		return this.possible;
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

	private int cell(double px, double pz) {
		return (int) Math.floor(pz) * this.size + (int) Math.floor(px);
	}

	private void step(double time) {
		boolean standing = this.path.isEmpty();
		double goal = standing ? 0D : SPEED;
		this.speed += Math.max(-9D * time, Math.min(9D * time, goal - this.speed));

		if (standing) {
			this.rest -= time;

			if (this.rest <= 0D) {
				plan();
			}
		} else {
			shorten();
			int next = this.path.get(0);
			double dx = next % this.size + 0.5D - this.x;
			double dz = next / this.size + 0.5D - this.z;
			double left = Math.hypot(dx, dz);

			if (left < 0.06D) {
				this.path.remove(0);

				if (this.path.isEmpty()) {
					arrive();
				}
			} else {
				this.heading = Math.toDegrees(Math.atan2(dx, dz));
				// Erst drehen, dann loslaufen: Seitwärts gleiten sähe unnatürlich aus.
				double turned = Math.max(0D, Math.cos(Math.toRadians(turn(this.heading, this.facing))));
				double way = Math.min(left, this.speed * turned * turned * time);
				walk(dx / left * way, dz / left * way);
			}
		}

		double floor = Math.max(0D, floor(cell(this.x, this.z)));
		this.fall -= GRAVITY * time;
		this.y += this.fall * time;

		if (this.y <= floor) {
			this.y = floor;
			this.fall = 0D;
		}

		this.facing += turn(this.heading, this.facing) * Math.min(1D, time * 8D);
		this.stride += (Math.min(1D, this.speed / SPEED) - this.stride) * Math.min(1D, time * 10D);
	}

	private void walk(double dx, double dz) {
		double length = Math.hypot(dx, dz);

		if (length < 1.0E-7D) {
			return;
		}

		double ahead = floor(cell(this.x + dx / length * (BODY + 0.12D), this.z + dz / length * (BODY + 0.12D)));
		double rise = ahead - this.y;

		if (ahead >= 0D && rise > 0.05D) {
			if (rise <= 0.6D) {
				// Stufen und Platten geht man einfach hoch.
				this.y = Math.min(ahead, this.y + 6D * length);
				this.fall = Math.max(0D, this.fall);
			} else if (this.fall == 0D) {
				this.fall = JUMP;
			}

			double wall = floor(cell(this.x + dx / length * BODY, this.z + dz / length * BODY));

			if (wall > this.y + 0.6D) {
				return;
			}
		}

		this.x += dx;
		this.z += dz;
		this.distance += length;
	}

	/** Kürzester Winkel von {@code from} nach {@code to}. */
	private static double turn(double to, double from) {
		double turn = to - from;
		return turn - 360D * Math.round(turn / 360D);
	}

	private void arrive() {
		this.rest = 1.2D + this.random.nextDouble() * 3.2D;

		// Meistens dreht sich die Figur dann um, damit man sie von vorne sieht.
		if (this.random.nextInt(4) > 0) {
			this.heading = this.scene.toCamera(this.x, this.z) + this.random.nextDouble() * 60D - 30D;
		}
	}

	/** Läuft geradeaus, wo der Weg frei und eben ist, statt jedem Feld einzeln zu folgen. */
	private void shorten() {
		while (this.path.size() > 1 && clear(this.path.get(1))) {
			this.path.remove(0);
		}
	}

	private boolean clear(int target) {
		double height = floor(target);
		double dx = target % this.size + 0.5D - this.x;
		double dz = target / this.size + 0.5D - this.z;
		double length = Math.hypot(dx, dz);
		double sideX = -dz / length * (BODY + 0.05D);
		double sideZ = dx / length * (BODY + 0.05D);

		if (Math.abs(this.y - height) > 0.01D) {
			return false;
		}

		for (double way = 0D; way <= length; way += 0.2D) {
			for (int side = -1; side <= 1; side++) {
				int cell = cell(this.x + dx / length * way + sideX * side, this.z + dz / length * way + sideZ * side);

				if (!this.allowed[cell] || Math.abs(floor(cell) - height) > 0.01D) {
					return false;
				}
			}
		}

		return true;
	}

	/** Kürzester Weg zu einem zufälligen Ziel. */
	private void plan() {
		int start = cell(this.x, this.z);
		int[] before = new int[this.allowed.length];
		int[] length = new int[this.allowed.length];
		Arrays.fill(before, -1);
		before[start] = start;
		ArrayDeque<Integer> open = new ArrayDeque<>(List.of(start));
		List<Integer> goals = new ArrayList<>();

		while (!open.isEmpty()) {
			int cell = open.poll();

			if (length[cell] >= 3) {
				goals.add(cell);
			}

			for (int next : next(cell, this.allowed)) {
				if (before[next] < 0) {
					before[next] = cell;
					length[next] = length[cell] + 1;
					open.add(next);
				}
			}
		}

		if (goals.isEmpty()) {
			this.rest = 5D;
			return;
		}

		// Eher weite Wege, sonst trippelt die Figur nur auf der Stelle.
		int goal = goals.get(Math.max(this.random.nextInt(goals.size()), this.random.nextInt(goals.size())));

		for (int cell = goal; cell != start; cell = before[cell]) {
			this.path.add(cell);
		}

		Collections.reverse(this.path);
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
		return Math.max(0D, floor(cell(this.x, this.z)));
	}

	/** Drehung gegenüber der Kamera in Grad: 0 schaut sie an, positiv zur linken Bildseite. */
	public float yaw() {
		return (float) turn(this.scene.toCamera(this.x, this.z), this.facing);
	}

	/** Wie stark die Kamera von oben auf die Figur schaut, in Grad. */
	public float tilt() {
		return (float) this.scene.tilt(this.x, this.y + 1D, this.z);
	}

	/** Wie kräftig Arme und Beine schwingen, 0 im Stehen. */
	public float stride() {
		return (float) this.stride;
	}

	public double distance() {
		return this.distance;
	}

	public boolean resting() {
		return this.path.isEmpty();
	}

	public boolean jumping() {
		return this.y > ground() + 0.05D;
	}
}
