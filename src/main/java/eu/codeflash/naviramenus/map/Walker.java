package eu.codeflash.naviramenus.map;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/** Lässt die Spielfigur auf der Karte herumlaufen, immer nur dort, wo sie auch zu sehen ist. */
public final class Walker {
	private static final double SPEED = 2.1D;
	private static final int FARTHEST = 14;
	private static final int[][] STEPS = { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } };

	private final int size;
	private final double[] floor;
	/** Zusammenhängende Fläche, auf der die Figur bleibt. */
	private final List<Integer> area;
	private final Random random = new Random();
	private final List<Integer> path = new ArrayList<>();

	private int from;
	private double progress;
	private double rest = 1.2D;
	private long last = System.nanoTime();
	private float yaw = 20F;
	private float target = 20F;
	private float stride;
	private double distance;

	Walker(MapModel model) {
		this.size = model.size();
		this.floor = new double[this.size * this.size];

		for (int i = 0; i < this.floor.length; i++) {
			// Am äußersten Rand sähe die Figur aus, als fiele sie herunter.
			int x = i % this.size;
			int z = i / this.size;
			this.floor[i] = x == 0 || z == 0 || x == this.size - 1 || z == this.size - 1 ? -1D : model.floor(x, z);
		}

		this.area = largest();
		this.from = this.area.isEmpty() ? 0 : this.area.get(this.random.nextInt(this.area.size()));
	}

	private List<Integer> largest() {
		boolean[] seen = new boolean[this.floor.length];
		List<Integer> best = List.of();

		for (int start = 0; start < this.floor.length; start++) {
			if (seen[start] || this.floor[start] < 0D) {
				continue;
			}

			List<Integer> found = new ArrayList<>(List.of(start));
			seen[start] = true;

			for (int i = 0; i < found.size(); i++) {
				for (int next : next(found.get(i))) {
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

	private List<Integer> next(int cell) {
		List<Integer> next = new ArrayList<>();

		for (int[] step : STEPS) {
			int x = cell % this.size + step[0];
			int z = cell / this.size + step[1];

			if (x >= 0 && z >= 0 && x < this.size && z < this.size && this.floor[z * this.size + x] >= 0D
					&& Math.abs(this.floor[z * this.size + x] - this.floor[cell]) <= 1.01D) {
				next.add(z * this.size + x);
			}
		}

		return next;
	}

	/** {@code false}, wenn es hier keinen Platz zum Laufen gibt. */
	public boolean possible() {
		return this.area.size() >= 6;
	}

	/** Einmal je Bild aufrufen. */
	public void move() {
		long now = System.nanoTime();
		double delta = Math.min(0.1D, (now - this.last) / 1.0E9D);
		this.last = now;

		if (this.path.isEmpty()) {
			this.stride = approach(this.stride, 0F, (float) delta * 6F);
			this.rest -= delta;

			if (this.rest <= 0D && possible()) {
				plan();
			}
		} else {
			int to = this.path.get(0);
			double rise = this.floor[to] - this.floor[this.from];
			this.target = (float) -MapModel.turn(to % this.size - this.from % this.size, to / this.size - this.from / this.size);
			this.stride = approach(this.stride, 1F, (float) delta * 6F);
			double step = delta * SPEED * (rise > 0.6D ? 0.75D : 1D);
			this.progress += step;
			this.distance += step;

			if (this.progress >= 1D) {
				this.progress -= 1D;
				this.from = to;
				this.path.remove(0);

				if (this.path.isEmpty()) {
					this.progress = 0D;
					this.rest = 1.5D + this.random.nextDouble() * 5D;
					// Beim Ausruhen dreht sich die Figur zum Betrachter.
					this.target = this.random.nextFloat() * 70F - 35F;
				}
			}
		}

		float turn = this.target - this.yaw;
		turn -= 360F * Math.round(turn / 360F);
		this.yaw += turn * Math.min(1F, (float) delta * 9F);
	}

	private static float approach(float value, float target, float step) {
		return value < target ? Math.min(target, value + step) : Math.max(target, value - step);
	}

	/** Kürzester Weg zu einem zufälligen Ziel in der Nähe. */
	private void plan() {
		int[] before = new int[this.floor.length];
		int[] length = new int[this.floor.length];
		Arrays.fill(before, -1);
		before[this.from] = this.from;
		ArrayDeque<Integer> open = new ArrayDeque<>(List.of(this.from));
		List<Integer> goals = new ArrayList<>();

		while (!open.isEmpty()) {
			int cell = open.poll();

			if (length[cell] >= 4) {
				goals.add(cell);
			}

			for (int next : next(cell)) {
				if (before[next] < 0 && length[cell] < FARTHEST) {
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

		for (int cell = goals.get(this.random.nextInt(goals.size())); cell != this.from; cell = before[cell]) {
			this.path.add(cell);
		}

		Collections.reverse(this.path);
	}

	private double between(double a, double b) {
		return a + (b - a) * this.progress;
	}

	private int to() {
		return this.path.isEmpty() ? this.from : this.path.get(0);
	}

	double x() {
		return between(this.from % this.size, to() % this.size) + 0.5D;
	}

	double z() {
		return between(this.from / this.size, to() / this.size) + 0.5D;
	}

	/** Auf Stufen springt die Figur hoch oder fällt herunter. */
	double y() {
		double start = this.floor[this.from];
		double rise = this.floor[to()] - start;

		if (Math.abs(rise) < 0.6D) {
			return start + rise * this.progress;
		}

		double t = rise > 0D ? Math.min(1D, this.progress * 1.8D) : Math.max(0D, this.progress * 2D - 1D);
		return start + rise * (rise > 0D ? 1D - (1D - t) * (1D - t) : t * t) + (rise > 0D ? 0.25D * Math.sin(Math.PI * Math.min(1D, this.progress * 1.2D)) : 0D);
	}

	/** Höhe des Bodens unter der Figur, für ihren Schatten. */
	double ground() {
		return this.floor[this.progress < 0.5D ? this.from : to()];
	}

	public float yaw() {
		return this.yaw;
	}

	/** Wie kräftig die Beine schwingen, 0 im Stehen. */
	public float stride() {
		return this.stride;
	}

	public double distance() {
		return this.distance;
	}

	public boolean resting() {
		return this.path.isEmpty();
	}
}
