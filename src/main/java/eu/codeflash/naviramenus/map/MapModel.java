package eu.codeflash.naviramenus.map;

import java.awt.image.BufferedImage;
import java.util.stream.IntStream;

import eu.codeflash.naviramenus.map.BlockModels.Quad;
import eu.codeflash.naviramenus.map.BlockModels.Shape;

/**
 * Zeichnet einen Ausschnitt der Welt als schräg von oben gesehenes Modell, Strahl für Strahl und ohne Grafikkarte.
 * So sieht es in jeder Minecraft-Version gleich aus und kann im Hintergrund entstehen.
 */
final class MapModel {
	private static final double YAW = Math.toRadians(45D);
	private static final double PITCH = Math.toRadians(32D);
	/** Blickrichtung, dazu „rechts“ und „oben“ im Bild. */
	private static final double DX = -Math.cos(PITCH) * Math.sin(YAW);
	private static final double DY = -Math.sin(PITCH);
	private static final double DZ = -Math.cos(PITCH) * Math.cos(YAW);
	private static final double RX = Math.cos(YAW);
	private static final double RZ = -Math.sin(YAW);
	private static final double UX = -Math.sin(PITCH) * Math.sin(YAW);
	private static final double UY = Math.cos(PITCH);
	private static final double UZ = -Math.sin(PITCH) * Math.cos(YAW);
	/** Richtung zur Sonne: links oben, etwas von vorne. */
	private static final double[] SUN = unit(-0.30D, 1D, 0.62D);
	private static final double SHADOW = 0.60D;
	private static final double FAR = 1.0E9D;
	private static final double EPSILON = 1.0E-4D;

	private final Terrain terrain;
	private final Shape[] shapes;
	/** Nur Flächen, die zum Betrachter zeigen. */
	private final Quad[][] front;
	private final Quad[][] toSun;
	private final double left;
	private final double right;
	private final double top;
	private final double bottom;

	MapModel(Terrain terrain, BlockModels models) {
		this.terrain = terrain;
		int count = terrain.palette.size();
		this.shapes = new Shape[count];
		this.front = new Quad[count][];
		this.toSun = new Quad[count][];

		for (int i = 0; i < count; i++) {
			Shape shape = models.shape(terrain.palette.get(i));
			this.shapes[i] = shape;
			this.front[i] = shape.quads.stream().filter(quad -> quad.nx * DX + quad.ny * DY + quad.nz * DZ < -EPSILON).toArray(Quad[]::new);
			this.toSun[i] = shape.quads.stream().filter(quad -> !quad.fluid && quad.nx * SUN[0] + quad.ny * SUN[1] + quad.nz * SUN[2] > EPSILON).toArray(Quad[]::new);
		}

		double minX = FAR;
		double maxX = -FAR;
		double minY = FAR;
		double maxY = -FAR;

		// Nur so groß, wie wirklich etwas steht: Über den höchsten Blöcken jeder Säule ist nichts.
		for (int z = 0; z < terrain.size; z++) {
			for (int x = 0; x < terrain.size; x++) {
				int y = terrain.height;

				while (y > 0 && terrain.get(x, y - 1, z) == 0) {
					y--;
				}

				for (int corner = 0; corner < 8; corner++) {
					double px = x + (corner & 1);
					double py = (corner & 2) == 0 ? 0 : y;
					double pz = z + (corner >> 2);
					minX = Math.min(minX, screenX(px, pz));
					maxX = Math.max(maxX, screenX(px, pz));
					minY = Math.min(minY, screenY(px, py, pz));
					maxY = Math.max(maxY, screenY(px, py, pz));
				}
			}
		}

		this.left = minX;
		this.right = maxX;
		this.top = maxY;
		this.bottom = minY;
	}

	private static double[] unit(double x, double y, double z) {
		double length = Math.sqrt(x * x + y * y + z * z);
		return new double[] { x / length, y / length, z / length };
	}

	private static double screenX(double x, double z) {
		return x * RX + z * RZ;
	}

	private static double screenY(double x, double y, double z) {
		return x * UX + y * UY + z * UZ;
	}

	/** Breite und Höhe des Modells im Bild, gemessen in Blöcken. */
	double width() {
		return this.right - this.left;
	}

	double height() {
		return this.top - this.bottom;
	}

	/** Lage eines Punkts im Bild, 0 bis 1 von links und von oben. */
	double imageX(double x, double z) {
		return (screenX(x, z) - this.left) / width();
	}

	double imageY(double x, double y, double z) {
		return (this.top - screenY(x, y, z)) / height();
	}

	/** Wie weit ein Schritt nach rechts und nach vorne zeigt, für die Drehung der Figur. */
	static double turn(double stepX, double stepZ) {
		return Math.toDegrees(Math.atan2(stepX * RX + stepZ * RZ, stepX * Math.sin(YAW) + stepZ * Math.cos(YAW)));
	}

	static double pitch() {
		return Math.toDegrees(PITCH);
	}

	/** Das ganze Modell auf durchsichtigem Grund. */
	BufferedImage render(int width, int height) {
		return image(width, height, render(width, height, this.left, this.top, width() / width, height() / height));
	}

	/** Vorschaubild für eine Karte: etwas näher dran, mit Hintergrund, dunklem Verlauf für den Namen und runden Ecken. */
	BufferedImage card(int width, int height, double radius) {
		double step = width() / (width * 1.18D);
		int[] pixels = render(width, height, (this.left + this.right - width * step) / 2D, this.top - Math.max(-0.12D * height * step, (height() - height * step) * 0.30D), step, step);

		for (int y = 0; y < height; y++) {
			double down = y / (double) height;
			double dark = 0.72D * Math.max(0D, Math.min(1D, (down - 0.50D) / 0.40D));

			for (int x = 0; x < width; x++) {
				int pixel = pixels[y * width + x];
				double alpha = (pixel >>> 24) / 255D;
				double red = (pixel >> 16 & 255) * alpha + (44 - 24 * down) * (1D - alpha);
				double green = (pixel >> 8 & 255) * alpha + (58 - 30 * down) * (1D - alpha);
				double blue = (pixel & 255) * alpha + (88 - 42 * down) * (1D - alpha);
				double cornerX = Math.max(0D, Math.max(radius - x - 0.5D, x + 0.5D - width + radius));
				double cornerY = Math.max(0D, Math.max(radius - y - 0.5D, y + 0.5D - height + radius));
				double edge = Math.max(0D, Math.min(1D, radius + 0.5D - Math.sqrt(cornerX * cornerX + cornerY * cornerY)));
				pixels[y * width + x] = (int) Math.round(255D * edge) << 24 | channel((red * (1D - dark) + 10 * dark) / 255D) << 16
						| channel((green * (1D - dark) + 13 * dark) / 255D) << 8 | channel((blue * (1D - dark) + 20 * dark) / 255D);
			}
		}

		return image(width, height, pixels);
	}

	private static BufferedImage image(int width, int height, int[] pixels) {
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, width, height, pixels, 0, width);
		return image;
	}

	private int[] render(int width, int height, double startX, double startY, double stepX, double stepY) {
		int[] pixels = new int[width * height];
		IntStream.range(0, height).parallel().forEach(row -> {
			Ray ray = new Ray();
			double[] color = new double[4];

			for (int column = 0; column < width; column++) {
				double red = 0;
				double green = 0;
				double blue = 0;
				double alpha = 0;

				for (int sample = 0; sample < 4; sample++) {
					// Vier Strahlen je Bildpunkt, leicht gedreht verteilt, glätten die Kanten.
					double sx = startX + (column + (sample * 2 + sample / 2 & 3) / 4D + 0.125D) * stepX;
					double sy = startY - (row + sample / 4D + 0.125D) * stepY;
					trace(ray, sx, sy, color);
					red += color[0];
					green += color[1];
					blue += color[2];
					alpha += color[3];
				}

				if (alpha > 0) {
					pixels[row * width + column] = (int) Math.round(alpha * 255D / 4D) << 24 | channel(red / alpha) << 16 | channel(green / alpha) << 8 | channel(blue / alpha);
				}
			}
		});

		return pixels;
	}

	private static int channel(double value) {
		return (int) Math.max(0, Math.min(255, Math.round(value * 255D)));
	}

	/** Verfolgt einen Strahl und sammelt die Farbe, mit Alpha multipliziert. */
	private void trace(Ray ray, double sx, double sy, double[] color) {
		color[0] = color[1] = color[2] = color[3] = 0;
		double far = 4D * (this.terrain.size + this.terrain.height);
		ray.start(sx * RX + sy * UX - far * DX, sy * UY - far * DY, sx * RZ + sy * UZ - far * DZ, DX, DY, DZ);

		if (!ray.enter(this.terrain)) {
			return;
		}

		int before = 0;

		while (ray.inside(this.terrain)) {
			int block = this.terrain.get(ray.x, ray.y, ray.z);

			if (block != 0 && hit(ray, block, before, color)) {
				return;
			}

			before = block;
			ray.step();
		}
	}

	/** {@code true}, wenn der Strahl hier endet. */
	private boolean hit(Ray ray, int block, int before, double[] color) {
		Quad[] quads = this.front[block];
		double after = -FAR;

		while (true) {
			Quad nearest = null;
			double distance = FAR;
			int texel = 0;

			for (Quad quad : quads) {
				double t = ray.meet(quad);

				if (t <= after + EPSILON || t > distance + EPSILON || t == FAR) {
					continue;
				}

				int pixel = quad.texture.at(quad.u0 + ray.s * quad.us + ray.t * quad.ut, quad.v0 + ray.s * quad.vs + ray.t * quad.vt);

				if (pixel >>> 24 < 20 || hidden(ray, quad, block, before, ray.oy + t * ray.dy)) {
					continue;
				}

				nearest = quad;
				distance = t;
				texel = pixel;
			}

			if (nearest == null) {
				return false;
			}

			double alpha = nearest.fluid && this.shapes[block].water ? 0.72D : (texel >>> 24) / 255D;
			double weight = (1D - color[3]) * (alpha > 0.9D ? 1D : alpha);
			double px = ray.ox + distance * ray.dx;
			double py = ray.oy + distance * ray.dy;
			double pz = ray.oz + distance * ray.dz;
			double light = this.shapes[block].glows && !this.shapes[block].water ? 1.12D : light(ray, nearest, px, py, pz);
			// Schatten sind leicht bläulich, Licht ist leicht warm.
			double warm = Math.max(0D, Math.min(1D, (light - 0.45D) / 0.55D));
			color[0] += weight * (texel >> 16 & 255) / 255D * (nearest.tint >> 16 & 255) / 255D * light * (0.93D + 0.10D * warm);
			color[1] += weight * (texel >> 8 & 255) / 255D * (nearest.tint >> 8 & 255) / 255D * light * (0.97D + 0.04D * warm);
			color[2] += weight * (texel & 255) / 255D * (nearest.tint & 255) / 255D * light * (1.10D - 0.12D * warm);
			color[3] += weight;

			if (color[3] > 0.985D) {
				return true;
			}

			after = distance;
		}
	}

	/** Flächen zwischen zwei gleichen durchsichtigen Blöcken, etwa mitten im Wasser, sind nicht zu sehen. */
	private boolean hidden(Ray ray, Quad quad, int block, int before, double height) {
		if (quad.fluid) {
			boolean deep = this.shapes[this.terrain.get(ray.x, ray.y + 1, ray.z)].water;
			return quad.ny > 0.5D ? deep : this.shapes[before].water || !deep && height - ray.y > BlockModels.SURFACE;
		}

		return quad.side >= 0 && before == block && this.shapes[block].name.contains("glass");
	}

	private double light(Ray ray, Quad quad, double px, double py, double pz) {
		if (!quad.shade) {
			return shadow(px, py + 0.3D, pz) ? 0.98D * SHADOW + 0.12D : 1D;
		}

		double facing = quad.nx * SUN[0] + quad.ny * SUN[1] + quad.nz * SUN[2];
		double sky = 0.52D + 0.10D * quad.ny + 0.03D * quad.nz;
		double sun = 0D;

		if (facing > 0.02D && !shadow(px + quad.nx * 0.01D, py + quad.ny * 0.01D, pz + quad.nz * 0.01D)) {
			sun = 0.56D * facing;
		}

		return (sky + sun) * corners(ray, quad, px, py, pz);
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
		double fx = px - ray.x;
		double fy = py - ray.y;
		double fz = pz - ray.z;
		int ax = nx != 0 ? 0 : 1;
		int ay = nx != 0 ? 1 : 0;
		int by = nz != 0 ? 1 : 0;
		int bz = nz != 0 ? 0 : 1;
		double a = nx != 0 ? fy : fx;
		double b = nz != 0 ? fy : fz;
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

	private boolean shadow(double px, double py, double pz) {
		return blocked(px, py, pz, SUN[0], SUN[1], SUN[2], this.toSun);
	}

	/** Ob ein Punkt vom Betrachter aus verdeckt ist. */
	boolean covered(double px, double py, double pz) {
		return blocked(px, py, pz, -DX, -DY, -DZ, null);
	}

	private boolean blocked(double px, double py, double pz, double dx, double dy, double dz, Quad[][] quads) {
		Ray ray = new Ray();
		ray.start(px, py, pz, dx, dy, dz);
		ray.locate();

		while (ray.inside(this.terrain)) {
			int block = this.terrain.get(ray.x, ray.y, ray.z);

			if (block != 0) {
				Shape shape = this.shapes[block];

				if (quads == null) {
					// Hohe Gräser und Blumen stören nicht, Wände und Laub schon.
					if (shape.full || shape.top > 0D || shape.name.contains("leaves")) {
						return true;
					}
				} else if (!shape.glows) {
					for (Quad quad : quads[block]) {
						double t = ray.meet(quad);

						if (t > 0.001D && t < FAR && quad.texture.at(quad.u0 + ray.s * quad.us + ray.t * quad.ut, quad.v0 + ray.s * quad.vs + ray.t * quad.vt) >>> 24 > 127) {
							return true;
						}
					}
				}
			}

			ray.step();
		}

		return false;
	}

	/** Höhe, auf der eine Figur in dieser Säule sichtbar stehen kann, oder -1. */
	double floor(int x, int z) {
		for (int y = this.terrain.height - 1; y >= 0; y--) {
			Shape shape = this.shapes[this.terrain.get(x, y, z)];

			if (shape.water || shape.name.contains("leaves") || shape.name.equals("lava") || shape.name.contains("campfire") || shape.name.equals("fire") || shape.name.equals("cactus")) {
				return -1D;
			}

			if (shape.top > 0D) {
				double top = y + shape.top;
				boolean visible = !covered(x + 0.5D, top + 0.25D, z + 0.5D) && !covered(x + 0.5D, top + 1.0D, z + 0.5D) && !covered(x + 0.5D, top + 1.7D, z + 0.5D);
				return visible ? top : -1D;
			}
		}

		return -1D;
	}

	int size() {
		return this.terrain.size;
	}

	/** Strahl, der Block für Block durch den Ausschnitt läuft. */
	private static final class Ray {
		private double ox, oy, oz, dx, dy, dz;
		private int x, y, z;
		private int stepX, stepY, stepZ;
		private double nextX, nextY, nextZ;
		private double s, t;

		void start(double ox, double oy, double oz, double dx, double dy, double dz) {
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.dx = dx;
			this.dy = dy;
			this.dz = dz;
		}

		/** Springt an den Rand des Ausschnitts. */
		boolean enter(Terrain terrain) {
			double near = 0D;
			double far = FAR;
			double[] from = { this.ox, this.oy, this.oz };
			double[] way = { this.dx, this.dy, this.dz };
			double[] end = { terrain.size, terrain.height, terrain.size };

			for (int axis = 0; axis < 3; axis++) {
				double a = (0D - from[axis]) / way[axis];
				double b = (end[axis] - from[axis]) / way[axis];
				near = Math.max(near, Math.min(a, b));
				far = Math.min(far, Math.max(a, b));
			}

			if (near >= far) {
				return false;
			}

			near += 1.0E-7D;
			this.ox += near * this.dx;
			this.oy += near * this.dy;
			this.oz += near * this.dz;
			locate();
			return true;
		}

		void locate() {
			this.x = (int) Math.floor(this.ox);
			this.y = (int) Math.floor(this.oy);
			this.z = (int) Math.floor(this.oz);
			this.stepX = this.dx > 0 ? 1 : -1;
			this.stepY = this.dy > 0 ? 1 : -1;
			this.stepZ = this.dz > 0 ? 1 : -1;
			this.nextX = (this.x + (this.stepX > 0 ? 1 : 0) - this.ox) / this.dx;
			this.nextY = (this.y + (this.stepY > 0 ? 1 : 0) - this.oy) / this.dy;
			this.nextZ = (this.z + (this.stepZ > 0 ? 1 : 0) - this.oz) / this.dz;
		}

		boolean inside(Terrain terrain) {
			return terrain.inside(this.x, this.y, this.z);
		}

		void step() {
			if (this.nextX < this.nextY && this.nextX < this.nextZ) {
				this.x += this.stepX;
				this.nextX += Math.abs(1D / this.dx);
			} else if (this.nextY < this.nextZ) {
				this.y += this.stepY;
				this.nextY += Math.abs(1D / this.dy);
			} else {
				this.z += this.stepZ;
				this.nextZ += Math.abs(1D / this.dz);
			}
		}

		/** Entfernung bis zum Viereck im aktuellen Block oder {@link #FAR}. Merkt sich die Stelle in {@link #s} und {@link #t}. */
		double meet(Quad quad) {
			double slope = quad.nx * this.dx + quad.ny * this.dy + quad.nz * this.dz;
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
