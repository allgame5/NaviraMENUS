package eu.codeflash.naviramenus.map;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

import eu.codeflash.naviramenus.map.BlockModels.Quad;
import eu.codeflash.naviramenus.map.BlockModels.Shape;

/**
 * Zeichnet eine Welt aus Spielersicht, Strahl für Strahl und ohne Grafikkarte.
 * So sieht es in jeder Minecraft-Version gleich aus und kann im Hintergrund entstehen.
 */
final class Scene {
	private static final double FAR = 1.0E9D;
	private static final double EPSILON = 1.0E-4D;
	private static final double ASPECT = 16D / 9D;
	/** Halbe Bildhöhe in einem Block Entfernung. */
	private static final double ZOOM = Math.tan(Math.toRadians(29D));
	private static final double PITCH = Math.toRadians(-7D);
	private static final int SHADOW_STEPS = 110;
	private static final int REACH = 13;
	private static final double CLOUDS = 62D;
	/** Entfernung der Figur von der Kamera. */
	private static final double NEAREST = 3.9D;
	private static final double FARTHEST = 8.8D;
	/** Abstand der Ebenen, mit denen Gras und Ähnliches vor der Figur erscheint. */
	private static final double LAYER = 0.6D;
	static final int LAYERS = (int) Math.ceil((FARTHEST - NEAREST) / LAYER) + 1;

	final Terrain terrain;
	private final Shape[] shapes;
	/** Bei vollen Blöcken genügt die Seite, durch die der Strahl kommt. */
	private final Quad[][][] sides;
	private final Quad[][] all;
	private Quad[][] toSun;
	private final double fogEnd;

	private double cx, cy, cz;
	private double fx, fy, fz;
	private double rx, rz;
	private double ux, uy, uz;
	private double sunX, sunY, sunZ;
	private double yaw;

	/** Höhe des Bodens unter der Figur, Säule für Säule. -1: kein Platz zum Stehen. */
	private final double[] floors;
	/** Wo die Figur laufen darf, ohne verdeckt zu sein oder aus dem Bild zu geraten. */
	boolean[] walkable;

	Scene(Terrain terrain, BlockModels models) {
		this.terrain = terrain;
		this.fogEnd = terrain.size * 0.5D;
		int count = terrain.palette.size();
		this.shapes = new Shape[count];
		this.sides = new Quad[count][][];
		this.all = new Quad[count][];

		for (int i = 0; i < count; i++) {
			Shape shape = models.shape(terrain.palette.get(i));
			this.shapes[i] = shape;
			this.all[i] = shape.quads.toArray(Quad[]::new);

			if (shape.full && !shape.water) {
				this.sides[i] = new Quad[6][];

				for (int side = 0; side < 6; side++) {
					int wanted = side;
					this.sides[i][side] = shape.quads.stream().filter(quad -> quad.side == wanted).toArray(Quad[]::new);
				}
			}
		}

		this.floors = new double[terrain.size * terrain.size];
		Arrays.fill(this.floors, -1D);
		int middle = terrain.size / 2;

		for (int z = middle - REACH - 3; z <= middle + REACH + 3; z++) {
			for (int x = middle - REACH - 3; x <= middle + REACH + 3; x++) {
				this.floors[z * terrain.size + x] = findFloor(x, z);
			}
		}

		place();
	}

	// ---- Standort der Kamera ----

	/** Probiert rundherum Standorte und nimmt den mit der besten Aussicht und genug Platz für die Figur. */
	private void place() {
		int middle = this.terrain.size / 2;
		double ground = ground(middle, middle);
		double best = -FAR;
		double[] chosen = null;

		for (int direction = 0; direction < 24; direction++) {
			double angle = Math.toRadians(direction * 15D);

			for (double away : new double[] { 5.5D, 7D }) {
				for (double lift : new double[] { 1.9D, 2.8D, 4.5D }) {
					double x = middle + 0.5D - Math.sin(angle) * away;
					double z = middle + 0.5D - Math.cos(angle) * away;
					double y = Math.max(ground + lift, ground((int) x, (int) z) + 1.7D);

					if (y - ground > 9D || !free(x, y, z)) {
						continue;
					}

					// Nach links gedreht, damit die Mitte der Gegend rechts im Bild liegt.
					aim(x, y, z, angle + Math.toRadians(17D));
					double score = view() - Math.abs(lift - 1.9D) * 1.5D;
					this.walkable = visibleFloor();
					int cells = 0;

					for (boolean cell : this.walkable) {
						cells += cell ? 1 : 0;
					}

					score += Math.min(cells, 30) * 2.2D;

					if (score > best) {
						best = score;
						chosen = new double[] { x, y, z, angle + Math.toRadians(17D) };
					}
				}
			}
		}

		if (chosen == null) {
			aim(middle + 0.5D, Math.min(this.terrain.height + 8D, ground + 14D), middle + 0.5D, 0.6D);
		} else {
			aim(chosen[0], chosen[1], chosen[2], chosen[3]);
		}

		this.walkable = visibleFloor();
	}

	private void aim(double x, double y, double z, double direction) {
		this.cx = x;
		this.cy = y;
		this.cz = z;
		this.yaw = direction;
		this.fx = Math.sin(direction) * Math.cos(PITCH);
		this.fy = Math.sin(PITCH);
		this.fz = Math.cos(direction) * Math.cos(PITCH);
		this.rx = -Math.cos(direction);
		this.rz = Math.sin(direction);
		this.ux = -Math.sin(direction) * Math.sin(PITCH);
		this.uy = Math.cos(PITCH);
		this.uz = -Math.cos(direction) * Math.sin(PITCH);
		// Tief stehende Sonne schräg hinter der Kamera: lange Schatten, warmes Licht.
		double sx = -this.rx * 0.80D - Math.sin(direction) * 0.42D;
		double sz = -this.rz * 0.80D - Math.cos(direction) * 0.42D;
		double length = Math.sqrt(sx * sx + sz * sz + 0.62D * 0.62D);
		this.sunX = sx / length;
		this.sunY = 0.62D / length;
		this.sunZ = sz / length;
		this.toSun = null;
	}

	private boolean free(double x, double y, double z) {
		for (int i = 0; i < 27; i++) {
			int block = this.terrain.get((int) Math.floor(x + (i % 3 - 1) * 0.6D), (int) Math.floor(y + (i / 3 % 3 - 1) * 0.6D), (int) Math.floor(z + (i / 9 - 1) * 0.6D));

			if (block != 0) {
				return false;
			}
		}

		return true;
	}

	/** Bewertet die Aussicht: viel Weite, etwas Himmel, nichts direkt vor der Kamera. */
	private double view() {
		double score = 0D;
		int sky = 0;
		int count = 0;
		java.util.Set<String> names = new java.util.HashSet<>();
		Ray ray = new Ray();

		for (int row = 0; row < 9; row++) {
			for (int column = 0; column < 16; column++) {
				shoot(ray, (column + 0.5D) / 8D - 1D, 1D - (row + 0.5D) / 4.5D);
				double distance = this.fogEnd;
				boolean hit = false;

				while (ray.inside(this.terrain)) {
					int block = this.terrain.get(ray.x, ray.y, ray.z);

					if (block != 0 && (this.shapes[block].blocks || this.shapes[block].water || this.shapes[block].name.contains("leaves"))) {
						distance = ray.travelled;
						names.add(this.shapes[block].name);
						hit = true;
						break;
					}

					ray.step();
				}

				count++;
				sky += hit ? 0 : 1;
				score += Math.min(distance, 45D) / 45D;
				// Unterhalb des Horizonts ins Leere zu schauen, sieht unfertig aus.
				score -= !hit && row >= 5 ? 1.4D : 0D;
				score -= distance < 2.5D ? 3D : distance < 5D && row < 6 ? 1.1D : 0D;
			}
		}

		double open = sky / (double) count;
		return score * 0.45D - Math.abs(open - 0.32D) * 70D + Math.min(names.size(), 14) * 2D;
	}

	private double ground(int x, int z) {
		int y = this.terrain.height - 1;

		while (y > 0) {
			Shape shape = this.shapes[this.terrain.get(x, y, z)];

			if ((shape.blocks || shape.water) && !shape.name.contains("leaves") && !shape.name.contains("log")) {
				break;
			}

			y--;
		}

		return y + 1D;
	}

	// ---- Boden für die Figur ----

	private double findFloor(int x, int z) {
		int air = 0;

		for (int y = this.terrain.height + 1; y >= 0; y--) {
			Shape shape = this.shapes[this.terrain.get(x, y, z)];

			if (shape.water || shape.name.equals("lava") || shape.name.contains("fire") || shape.name.equals("cactus") || shape.name.equals("sweet_berry_bush")) {
				return -1D;
			}

			if (shape.name.contains("leaves") || shape.name.contains("log") || shape.name.contains("wood")) {
				air = 0;
			} else if (shape.blocks || shape.top > 0.05D) {
				return air >= 2 && shape.top > 0D ? y + shape.top : -1D;
			} else {
				air++;
			}
		}

		return -1D;
	}

	double floor(int x, int z) {
		return x < 0 || z < 0 || x >= this.terrain.size || z >= this.terrain.size ? -1D : this.floors[z * this.terrain.size + x];
	}

	private boolean[] visibleFloor() {
		boolean[] visible = new boolean[this.floors.length];
		int size = this.terrain.size;
		int middle = size / 2;
		double[] point = new double[3];

		for (int z = middle - REACH; z <= middle + REACH; z++) {
			for (int x = middle - REACH; x <= middle + REACH; x++) {
				double floor = this.floors[z * size + x];

				if (floor < 0D) {
					continue;
				}

				project(x + 0.5D, floor, z + 0.5D, point);

				// Rechts im Bild und neben den Karten der Welten, nicht zu nah und nicht zu klein.
				if (point[2] < NEAREST || point[2] > FARTHEST || point[0] < 0.52D || point[0] > 0.93D || point[1] > 0.94D || point[0] < 0.65D && point[1] > 0.70D) {
					continue;
				}

				project(x + 0.5D, floor + 1.9D, z + 0.5D, point);
				visible[z * size + x] = point[1] > 0.17D && sees(x + 0.5D, floor + 0.15D, z + 0.5D) && sees(x + 0.5D, floor + 1D, z + 0.5D)
						&& sees(x + 0.5D + 0.4D * this.rx, floor + 1D, z + 0.5D + 0.4D * this.rz) && sees(x + 0.5D - 0.4D * this.rx, floor + 1D, z + 0.5D - 0.4D * this.rz)
						&& sees(x + 0.5D, floor + 1.8D, z + 0.5D);
			}
		}

		return visible;
	}

	/** Ob ein Punkt von der Kamera aus zu sehen ist. Gras und Blumen stören nicht. */
	private boolean sees(double x, double y, double z) {
		Ray ray = new Ray();
		double dx = this.cx - x;
		double dy = this.cy - y;
		double dz = this.cz - z;
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		ray.start(x, y, z, dx / length, dy / length, dz / length);

		while (ray.inside(this.terrain) && ray.travelled < length) {
			Shape shape = this.shapes[this.terrain.get(ray.x, ray.y, ray.z)];

			if (shape.full || shape.blocks && shape.top != 0.0625D && ray.travelled > 0.6D || shape.name.contains("leaves")) {
				return false;
			}

			ray.step();
		}

		return true;
	}

	// ---- Abbildung ----

	/** Lage im Bild, 0 bis 1 von links und oben, dazu die Tiefe in Blöcken. */
	void project(double x, double y, double z, double[] result) {
		double dx = x - this.cx;
		double dy = y - this.cy;
		double dz = z - this.cz;
		double depth = Math.max(0.1D, dx * this.fx + dy * this.fy + dz * this.fz);
		result[0] = 0.5D + (dx * this.rx + dz * this.rz) / (depth * ZOOM * ASPECT) / 2D;
		result[1] = 0.5D - (dx * this.ux + dy * this.uy + dz * this.uz) / (depth * ZOOM) / 2D;
		result[2] = depth;
	}

	/** Größe eines Blocks in dieser Tiefe, gemessen an der Bildhöhe. */
	static double block(double depth) {
		return 1D / (2D * ZOOM * depth);
	}

	/** Blickrichtung zur Kamera in Grad, für die Drehung der Figur. */
	double toCamera(double x, double z) {
		return Math.toDegrees(Math.atan2(this.cx - x, this.cz - z));
	}

	double tilt(double x, double y, double z) {
		return Math.toDegrees(Math.atan2(this.cy - y, Math.hypot(this.cx - x, this.cz - z)));
	}

	private void shoot(Ray ray, double nx, double ny) {
		double dx = this.fx + this.rx * nx * ZOOM * ASPECT + this.ux * ny * ZOOM;
		double dy = this.fy + this.uy * ny * ZOOM;
		double dz = this.fz + this.rz * nx * ZOOM * ASPECT + this.uz * ny * ZOOM;
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		ray.start(this.cx, this.cy, this.cz, dx / length, dy / length, dz / length);
	}

	/** {@code null}, wenn unterwegs abgebrochen wurde. {@code samples} Strahlen je Bildpunkt glätten die Kanten. */
	BufferedImage render(int width, int height, int samples, BooleanSupplier stop) {
		if (this.toSun == null) {
			this.toSun = new Quad[this.all.length][];

			for (int i = 0; i < this.all.length; i++) {
				this.toSun[i] = this.shapes[i].quads.stream().filter(quad -> !quad.fluid && quad.nx * this.sunX + quad.ny * this.sunY + quad.nz * this.sunZ > EPSILON).toArray(Quad[]::new);
			}
		}

		int[] pixels = new int[width * height];
		double texel = 2D * ZOOM / height * 16D;
		// Füllt jede Bildform: Bei anderen Seitenverhältnissen fällt an zwei Rändern etwas weg.
		double wide = Math.min(1D, width / (double) height / ASPECT);
		double high = Math.min(1D, ASPECT * height / width);
		IntStream.range(0, height).parallel().forEach(row -> {
			if (stop.getAsBoolean()) {
				return;
			}

			Ray ray = new Ray();
			double[] color = new double[4];

			for (int column = 0; column < width; column++) {
				double red = 0;
				double green = 0;
				double blue = 0;

				for (int sample = 0; sample < samples; sample++) {
					double ox = samples == 1 ? 0.5D : ((sample * 2 + sample / 2 & 3) + 0.5D) / 4D;
					double oy = samples == 1 ? 0.5D : (sample + 0.5D) / samples;
					shoot(ray, ((column + ox) / width * 2D - 1D) * wide, (1D - (row + oy) / height * 2D) * high);
					trace(ray, texel, color);
					red += color[0];
					green += color[1];
					blue += color[2];
				}

				pixels[row * width + column] = 0xFF000000 | tone(red / samples) << 16 | tone(green / samples) << 8 | tone(blue / samples);
			}
		});

		if (stop.getAsBoolean()) {
			return null;
		}

		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_RGB);
		image.setRGB(0, 0, width, height, pixels, 0, width);
		return image;
	}

	/** Erste Ebene, die vor einer Figur in dieser Tiefe liegt, oder -1. */
	static int layer(double depth) {
		return Math.min(LAYERS - 1, (int) Math.floor((depth - 0.25D - NEAREST) / LAYER));
	}

	/** Bereich des Bildes, in dem die Figur auftauchen kann: links, oben, rechts, unten, von 0 bis 1. */
	double[] stage() {
		double[] stage = { 1D, 1D, 0D, 0D };
		double[] point = new double[3];

		for (int cell = 0; cell < this.walkable.length; cell++) {
			if (!this.walkable[cell]) {
				continue;
			}

			double x = cell % this.terrain.size + 0.5D;
			double z = cell / this.terrain.size + 0.5D;
			project(x, this.floors[cell], z, point);
			double side = block(point[2]) / ASPECT * 1.1D;
			stage[0] = Math.min(stage[0], point[0] - side);
			stage[2] = Math.max(stage[2], point[0] + side);
			stage[3] = Math.max(stage[3], point[1] + 0.05D);
			project(x, this.floors[cell] + 3.4D, z, point);
			stage[1] = Math.min(stage[1], point[1]);
		}

		for (int i = 0; i < 4; i++) {
			stage[i] = Math.max(0D, Math.min(1D, stage[i]));
		}

		return stage;
	}

	/** Was näher an der Kamera liegt als die Figur, je Ebene ein Bild mit durchsichtigem Rest. {@code null} bei Abbruch. */
	BufferedImage[] foreground(int width, int height, int left, int top, int right, int bottom, BooleanSupplier stop) {
		int columns = right - left;
		int rows = bottom - top;
		int[][] pixels = new int[LAYERS][columns * rows];
		double texel = 2D * ZOOM / height * 16D;
		double wide = Math.min(1D, width / (double) height / ASPECT);
		double high = Math.min(1D, ASPECT * height / width);
		IntStream.range(0, rows).parallel().forEach(row -> {
			if (stop.getAsBoolean()) {
				return;
			}

			Ray ray = new Ray();
			double[] color = new double[4];
			double[][] sum = new double[LAYERS][4];

			for (int column = 0; column < columns; column++) {
				for (double[] layer : sum) {
					Arrays.fill(layer, 0D);
				}

				for (int sample = 0; sample < 4; sample++) {
					double ox = ((sample * 2 + sample / 2 & 3) + 0.5D) / 4D;
					double oy = (sample + 0.5D) / 4D;
					shoot(ray, ((left + column + ox) / width * 2D - 1D) * wide, (1D - (top + row + oy) / height * 2D) * high);
					ray.limit = FARTHEST + 2D;
					trace(ray, texel, color);
					double depth = ray.first * (ray.dx * this.fx + ray.dy * this.fy + ray.dz * this.fz);

					for (int layer = 0; layer < LAYERS; layer++) {
						if (depth < NEAREST + layer * LAYER) {
							sum[layer][0] += color[0];
							sum[layer][1] += color[1];
							sum[layer][2] += color[2];
							sum[layer][3]++;
						}
					}
				}

				for (int layer = 0; layer < LAYERS; layer++) {
					double count = sum[layer][3];

					if (count > 0D) {
						pixels[layer][row * columns + column] = (int) Math.round(count * 255D / 4D) << 24 | tone(sum[layer][0] / count) << 16 | tone(sum[layer][1] / count) << 8 | tone(sum[layer][2] / count);
					}
				}
			}
		});

		if (stop.getAsBoolean()) {
			return null;
		}

		BufferedImage[] images = new BufferedImage[LAYERS];

		for (int layer = 0; layer < LAYERS; layer++) {
			images[layer] = new BufferedImage(columns, rows, BufferedImage.TYPE_INT_ARGB);
			images[layer].setRGB(0, 0, columns, rows, pixels[layer], 0, columns);
		}

		return images;
	}

	/** Helle Stellen laufen weich aus, statt auszubrennen. */
	private static int tone(double value) {
		double soft = value < 0.75D ? value : 0.75D + 0.25D * Math.tanh((value - 0.75D) / 0.25D);
		return (int) Math.max(0, Math.min(255, Math.round(soft * 255D)));
	}

	// ---- Licht und Farbe ----

	private void sky(double dx, double dy, double dz, double[] color, boolean clouds) {
		double up = Math.max(0D, dy);
		double low = Math.exp(-up * 9D);
		double middle = Math.exp(-up * 2.6D);
		color[0] = 0.30D + 0.36D * middle + 0.30D * low;
		color[1] = 0.45D + 0.23D * middle + 0.10D * low;
		color[2] = 0.79D + 0.10D * middle - 0.15D * low;

		if (!clouds || dy < 0.02D) {
			return;
		}

		double distance = CLOUDS / dy;
		int x = (int) Math.floor((this.cx + dx * distance) / 12D);
		int z = (int) Math.floor((this.cz + dz * distance) / 12D);
		double cover = (noise(x * 0.23D, z * 0.31D) * 0.7D + noise(x * 0.61D + 40D, z * 0.67D) * 0.3D) > 0.58D ? 0.62D * Math.exp(-distance / 620D) : 0D;
		color[0] += (1.00D - color[0]) * cover;
		color[1] += (0.93D - color[1]) * cover;
		color[2] += (0.90D - color[2]) * cover;
	}

	/** Weiches Zufallsmuster zwischen 0 und 1. */
	static double noise(double x, double z) {
		int ix = (int) Math.floor(x);
		int iz = (int) Math.floor(z);
		double tx = x - ix;
		double tz = z - iz;
		tx = tx * tx * (3D - 2D * tx);
		tz = tz * tz * (3D - 2D * tz);
		double a = random(ix, iz) + (random(ix + 1, iz) - random(ix, iz)) * tx;
		double b = random(ix, iz + 1) + (random(ix + 1, iz + 1) - random(ix, iz + 1)) * tx;
		return a + (b - a) * tz;
	}

	private static double random(int x, int z) {
		int hash = x * 374761393 + z * 668265263;
		hash = (hash ^ hash >>> 13) * 1274126177;
		return ((hash ^ hash >>> 16) & 0xFFFF) / 65535D;
	}

	private void trace(Ray ray, double texel, double[] color) {
		double red = 0;
		double green = 0;
		double blue = 0;
		double left = 1D;
		ray.first = FAR;
		int before = this.terrain.get(ray.x, ray.y, ray.z);
		double[] part = ray.part;

		if (ray.enter(this.terrain)) {
			while (ray.inside(this.terrain) && ray.travelled < Math.min(ray.limit, this.fogEnd)) {
				int block = this.terrain.get(ray.x, ray.y, ray.z);

				if (block != 0) {
					double after = -FAR;

					while (left > 0.02D) {
						after = hit(ray, block, before, after, texel, part);

						if (after == FAR) {
							break;
						}

						ray.first = Math.min(ray.first, after);

						double fog = Math.max(0D, Math.min(1D, (after - this.fogEnd * 0.35D) / (this.fogEnd * 0.63D)));
						fog = fog * fog * (3D - 2D * fog);

						if (fog > 0D) {
							sky(ray.dx, 0.03D, ray.dz, color, false);
							part[0] += (color[0] - part[0]) * fog;
							part[1] += (color[1] - part[1]) * fog;
							part[2] += (color[2] - part[2]) * fog;
						}

						red += left * part[3] * part[0];
						green += left * part[3] * part[1];
						blue += left * part[3] * part[2];
						left *= 1D - part[3];
					}

					if (left <= 0.02D) {
						color[0] = red;
						color[1] = green;
						color[2] = blue;
						return;
					}
				}

				before = block;
				ray.step();
			}
		}

		sky(ray.dx, ray.dy, ray.dz, color, true);
		color[0] = red + left * color[0];
		color[1] = green + left * color[1];
		color[2] = blue + left * color[2];
	}

	/** Nächste getroffene Fläche hinter {@code after}. Schreibt Farbe und Deckkraft nach {@code color}, gibt die Entfernung zurück oder {@link #FAR}. */
	private double hit(Ray ray, int block, int before, double after, double texel, double[] color) {
		Quad[] quads = this.sides[block] != null && ray.side >= 0 ? this.sides[block][ray.side] : this.all[block];
		Quad nearest = null;
		double distance = FAR;
		int found = 0;

		for (Quad quad : quads) {
			double t = ray.meet(quad);

			if (t <= after + EPSILON || t <= 0D || t > distance + EPSILON || t == FAR) {
				continue;
			}

			int pixel = quad.texture.at(quad.u0 + ray.s * quad.us + ray.t * quad.ut, quad.v0 + ray.s * quad.vs + ray.t * quad.vt);
			// Weit weg verschwimmen Texturen zu ihrer Durchschnittsfarbe, sonst flimmert das Bild.
			double blur = Math.max(0D, Math.min(1D, (t * texel - 0.8D) / 2.2D));

			if (blur > 0.5D && quad.texture.cover > 0.4D) {
				pixel |= 0xFF000000;
			}

			if (pixel >>> 24 < 20 || hidden(ray, quad, block, before, ray.oy + t * ray.dy)) {
				continue;
			}

			nearest = quad;
			distance = t;
			found = blur <= 0D ? pixel : mix(pixel, quad.texture.average, blur);
		}

		if (nearest == null) {
			return FAR;
		}

		double px = ray.ox + distance * ray.dx;
		double py = ray.oy + distance * ray.dy;
		double pz = ray.oz + distance * ray.dz;
		int tint = nearest.tint < 0 ? this.terrain.colors(ray.x, ray.z).resolve(nearest.tint) : nearest.tint;
		double r = (found >> 16 & 255) / 255D * (tint >> 16 & 255) / 255D;
		double g = (found >> 8 & 255) / 255D * (tint >> 8 & 255) / 255D;
		double b = (found & 255) / 255D * (tint & 255) / 255D;
		boolean water = nearest.fluid && this.shapes[block].water;

		if (this.shapes[block].glows && !this.shapes[block].water) {
			color[0] = r * 1.25D;
			color[1] = g * 1.15D;
			color[2] = b;
		} else {
			light(ray, nearest, px, py, pz, distance, color);
			color[0] *= r;
			color[1] *= g;
			color[2] *= b;
		}

		color[3] = water ? 0.74D : found >>> 24 > 230 ? 1D : (found >>> 24) / 255D;

		if (water && nearest.ny > 0.5D) {
			// Flach betrachtet spiegelt Wasser den Himmel.
			double mirror = Math.pow(1D - Math.abs(ray.dy), 3D) * 0.75D;
			double[] sky = ray.mirror;
			sky(ray.dx, -ray.dy, ray.dz, sky, true);
			color[0] += (sky[0] - color[0]) * mirror;
			color[1] += (sky[1] - color[1]) * mirror;
			color[2] += (sky[2] - color[2]) * mirror;
			color[3] += (1D - color[3]) * mirror;
		}

		return distance;
	}

	private static int mix(int a, int b, double t) {
		int red = (int) ((a >> 16 & 255) * (1D - t) + (b >> 16 & 255) * t);
		int green = (int) ((a >> 8 & 255) * (1D - t) + (b >> 8 & 255) * t);
		int blue = (int) ((a & 255) * (1D - t) + (b & 255) * t);
		return a & 0xFF000000 | red << 16 | green << 8 | blue;
	}

	/** Flächen zwischen zwei gleichen durchsichtigen Blöcken, etwa mitten im Wasser, sind nicht zu sehen. */
	private boolean hidden(Ray ray, Quad quad, int block, int before, double height) {
		if (quad.fluid) {
			boolean deep = this.shapes[this.terrain.get(ray.x, ray.y + 1, ray.z)].water;
			return quad.ny > 0.5D ? deep : this.shapes[before].water || !deep && height - ray.y > BlockModels.SURFACE;
		}

		return quad.side >= 0 && before == block && this.shapes[block].name.contains("glass");
	}

	private void light(Ray ray, Quad quad, double px, double py, double pz, double distance, double[] color) {
		double facing = quad.shade ? quad.nx * this.sunX + quad.ny * this.sunY + quad.nz * this.sunZ : 0.62D;
		double sky = quad.shade ? 0.50D + 0.10D * quad.ny : 0.56D;
		double sun = 0D;

		if (facing > 0.02D && !shadow(ray.shadow, px + quad.nx * 0.01D, py + quad.ny * 0.01D + (quad.shade ? 0D : 0.2D), pz + quad.nz * 0.01D)) {
			sun = 0.80D * facing;
		}

		double corner = distance < 45D && quad.shade ? corners(ray, quad, px, py, pz) : 0.94D;
		color[0] = (sky * 0.92D + sun * 1.12D) * corner;
		color[1] = (sky * 0.98D + sun * 0.98D) * corner;
		color[2] = (sky * 1.16D + sun * 0.76D) * corner;
	}

	/** Weiche Dunkelheit in Ecken und Nischen. */
	private double corners(Ray ray, Quad quad, double px, double py, double pz) {
		if (quad.side < 0) {
			return 1D;
		}

		int nx = (int) Math.round(quad.nx);
		int ny = (int) Math.round(quad.ny);
		int nz = (int) Math.round(quad.nz);
		int x = ray.x + nx;
		int y = ray.y + ny;
		int z = ray.z + nz;
		int ax = nx != 0 ? 0 : 1;
		int ay = nx != 0 ? 1 : 0;
		int by = nz != 0 ? 1 : 0;
		int bz = nz != 0 ? 0 : 1;
		double a = nx != 0 ? py - ray.y : px - ray.x;
		double b = nz != 0 ? py - ray.y : pz - ray.z;
		double dark = 0D;

		for (int i = -1; i <= 1; i += 2) {
			double nearA = Math.max(0D, i < 0 ? 1D - 2D * a : 2D * a - 1D);
			boolean blockA = full(x + ax * i, y + ay * i, z);
			dark += blockA ? nearA * nearA * 0.30D : 0D;

			for (int j = -1; j <= 1; j += 2) {
				double nearB = Math.max(0D, j < 0 ? 1D - 2D * b : 2D * b - 1D);
				boolean blockB = full(x, y + by * j, z + bz * j);

				if (i < 0) {
					dark += blockB ? nearB * nearB * 0.30D : 0D;
				}

				if (!blockA && !blockB && full(x + ax * i, y + ay * i + by * j, z + bz * j)) {
					dark += nearA * nearB * 0.25D;
				}
			}
		}

		return 1D - Math.min(0.5D, dark);
	}

	private boolean full(int x, int y, int z) {
		return this.shapes[this.terrain.get(x, y, z)].full;
	}

	private boolean shadow(Ray ray, double px, double py, double pz) {
		ray.start(px, py, pz, this.sunX, this.sunY, this.sunZ);

		for (int step = 0; step < SHADOW_STEPS && ray.inside(this.terrain); step++) {
			int block = this.terrain.get(ray.x, ray.y, ray.z);

			if (block != 0 && !this.shapes[block].glows) {
				if (this.shapes[block].full && step > 0) {
					return true;
				}

				for (Quad quad : this.toSun[block]) {
					double t = ray.meet(quad);

					if (t > 0.001D && t < FAR && quad.texture.at(quad.u0 + ray.s * quad.us + ray.t * quad.ut, quad.v0 + ray.s * quad.vs + ray.t * quad.vt) >>> 24 > 127) {
						return true;
					}
				}
			}

			ray.step();
		}

		return false;
	}

	/** Strahl, der Block für Block durch die Welt läuft. */
	private static final class Ray {
		private double ox, oy, oz, dx, dy, dz;
		private int x, y, z;
		private int stepX, stepY, stepZ;
		private double nextX, nextY, nextZ;
		private double perX, perY, perZ;
		private double s, t;
		/** Bis zum Rand des aktuellen Blocks zurückgelegt. */
		private double travelled;
		/** Weiter wird nicht gesucht. */
		private double limit = FAR;
		/** Entfernung der ersten getroffenen Fläche. */
		private double first;
		/** Seite, durch die der Strahl in den Block kam, oder -1. */
		private int side;
		/** Zwischenspeicher, damit beim Zeichnen nichts neu angelegt wird. */
		private final double[] part = new double[4];
		private final double[] mirror = new double[4];
		private Ray shadow;

		void start(double ox, double oy, double oz, double dx, double dy, double dz) {
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.dx = Math.abs(dx) < 1.0E-9D ? 1.0E-9D : dx;
			this.dy = Math.abs(dy) < 1.0E-9D ? 1.0E-9D : dy;
			this.dz = Math.abs(dz) < 1.0E-9D ? 1.0E-9D : dz;
			this.travelled = 0D;
			this.side = -1;
			locate(0D);
		}

		private void locate(double way) {
			this.x = (int) Math.floor(this.ox + way * this.dx);
			this.y = (int) Math.floor(this.oy + way * this.dy);
			this.z = (int) Math.floor(this.oz + way * this.dz);
			this.stepX = this.dx > 0 ? 1 : -1;
			this.stepY = this.dy > 0 ? 1 : -1;
			this.stepZ = this.dz > 0 ? 1 : -1;
			this.perX = Math.abs(1D / this.dx);
			this.perY = Math.abs(1D / this.dy);
			this.perZ = Math.abs(1D / this.dz);
			this.nextX = (this.x + (this.stepX > 0 ? 1 : 0) - this.ox) / this.dx;
			this.nextY = (this.y + (this.stepY > 0 ? 1 : 0) - this.oy) / this.dy;
			this.nextZ = (this.z + (this.stepZ > 0 ? 1 : 0) - this.oz) / this.dz;
		}

		/** Liegt die Kamera außerhalb, springt der Strahl an den Rand der Welt. */
		boolean enter(Terrain terrain) {
			if (this.shadow == null) {
				this.shadow = new Ray();
			}

			if (inside(terrain)) {
				return true;
			}

			double[] from = { this.ox, this.oy, this.oz };
			double[] way = { this.dx, this.dy, this.dz };
			double[] end = { terrain.size, terrain.height, terrain.size };
			double near = 0D;
			double far = FAR;

			for (int axis = 0; axis < 3; axis++) {
				double a = (0D - from[axis]) / way[axis];
				double b = (end[axis] - from[axis]) / way[axis];
				near = Math.max(near, Math.min(a, b));
				far = Math.min(far, Math.max(a, b));
			}

			if (near >= far) {
				return false;
			}

			this.travelled = near + 1.0E-6D;
			locate(this.travelled);
			return true;
		}

		boolean inside(Terrain terrain) {
			return terrain.inside(this.x, this.y, this.z);
		}

		void step() {
			if (this.nextX < this.nextY && this.nextX < this.nextZ) {
				this.travelled = this.nextX;
				this.x += this.stepX;
				this.nextX += this.perX;
				this.side = this.stepX > 0 ? 4 : 5;
			} else if (this.nextY < this.nextZ) {
				this.travelled = this.nextY;
				this.y += this.stepY;
				this.nextY += this.perY;
				this.side = this.stepY > 0 ? 0 : 1;
			} else {
				this.travelled = this.nextZ;
				this.z += this.stepZ;
				this.nextZ += this.perZ;
				this.side = this.stepZ > 0 ? 2 : 3;
			}
		}

		/** Entfernung bis zum Viereck im aktuellen Block oder {@link #FAR}. Merkt sich die Stelle in {@link #s} und {@link #t}. */
		double meet(Quad quad) {
			double slope = quad.nx * this.dx + quad.ny * this.dy + quad.nz * this.dz;

			// Rückseiten sind nicht zu sehen. Pflanzen haben für jede Seite eine eigene Fläche.
			if (slope > -EPSILON && !(slope > EPSILON && this.shadow == null)) {
				return FAR;
			}

			double qx = this.x + quad.ox - this.ox;
			double qy = this.y + quad.oy - this.oy;
			double qz = this.z + quad.oz - this.oz;
			double distance = (quad.nx * qx + quad.ny * qy + quad.nz * qz) / slope;
			double hx = distance * this.dx - qx;
			double hy = distance * this.dy - qy;
			double hz = distance * this.dz - qz;
			this.s = (hx * quad.ax + hy * quad.ay + hz * quad.az) / (quad.ax * quad.ax + quad.ay * quad.ay + quad.az * quad.az);
			this.t = (hx * quad.bx + hy * quad.by + hz * quad.bz) / (quad.bx * quad.bx + quad.by * quad.by + quad.bz * quad.bz);
			return this.s < -EPSILON || this.s > 1D + EPSILON || this.t < -EPSILON || this.t > 1D + EPSILON ? FAR : distance;
		}
	}
}
