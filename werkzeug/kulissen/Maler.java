import java.awt.image.BufferedImage;
import java.util.stream.IntStream;

import eu.codeflash.naviramenus.stage.Camera;
import eu.codeflash.naviramenus.stage.Daylight;

/** Zeichnet ein Modell Strahl für Strahl, zu jeder Tageszeit. Der Himmel bleibt durchsichtig, den zeichnet das Menü selbst. */
final class Maler {
	private static final double FAR = 1.0E9D;
	private static final double EPSILON = 1.0E-4D;

	final Model model;
	final Camera camera;
	/** Entfernung, ab der alles im Dunst verschwindet. */
	private final double haze;
	/** Höhe des Meeres rund um die Kulisse oder -1. */
	private final double sea;

	Maler(Model model, Camera camera, double haze, double sea) {
		this.model = model;
		this.camera = camera;
		this.haze = haze;
		this.sea = sea;
	}

	BufferedImage render(int width, int height, int samples, double time) {
		Daylight light = new Daylight(time);
		double[] sun = new double[3];
		this.camera.sun(time, sun);
		boolean day = light.sun[0] > 0.01D;
		boolean moon = light.moon[0] > 0.004D;
		double[] shine = day ? sun : new double[] { -sun[0], -sun[1], -sun[2] };
		double[] power = day ? light.sun : light.moon;
		boolean any = day || moon;
		double texel = 2D * this.camera.zoom / height * 16D;
		int[] pixels = new int[width * height];
		IntStream.range(0, height).parallel().forEach(row -> {
			Ray ray = new Ray();
			Ray shadow = new Ray();
			double[] way = new double[3];
			double[] color = new double[4];

			for (int column = 0; column < width; column++) {
				double red = 0;
				double green = 0;
				double blue = 0;
				double alpha = 0;

				for (int sample = 0; sample < samples; sample++) {
					double ox = samples == 1 ? 0.5D : ((sample * 5 + 2) % samples + 0.5D) / samples;
					double oy = (sample + 0.5D) / samples;
					this.camera.direction((column + ox) / width, (row + oy) / height, way);
					ray.start(this.camera.x, this.camera.y, this.camera.z, way[0], way[1], way[2]);
					trace(ray, shadow, texel, light, any ? shine : null, power, color);
					red += color[0];
					green += color[1];
					blue += color[2];
					alpha += color[3];
				}

				if (alpha > 0D) {
					pixels[row * width + column] = (int) Math.round(alpha / samples * 255D) << 24 | Daylight.tone(red / alpha) << 16 | Daylight.tone(green / alpha) << 8 | Daylight.tone(blue / alpha);
				}
			}
		});
		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, width, height, pixels, 0, width);
		return image;
	}

	/** Tiefe des ersten sichtbaren Punkts. */
	double depth(double imageX, double imageY) {
		Ray ray = new Ray();
		double[] way = new double[3];
		this.camera.direction(imageX, imageY, way);
		ray.start(this.camera.x, this.camera.y, this.camera.z, way[0], way[1], way[2]);
		return ray.enter(this.model) ? first(ray, true) : FAR;
	}

	/** Ob ein Punkt von der Kamera aus frei zu sehen ist, auch ohne Gras davor. */
	boolean sees(double x, double y, double z) {
		double dx = x - this.camera.x;
		double dy = y - this.camera.y;
		double dz = z - this.camera.z;
		double length = Math.sqrt(dx * dx + dy * dy + dz * dz);
		Ray ray = new Ray();
		ray.start(this.camera.x, this.camera.y, this.camera.z, dx / length, dy / length, dz / length);
		return !ray.enter(this.model) || first(ray, true) > length - 0.35D;
	}

	private double first(Ray ray, boolean cut) {
		while (ray.inside(this.model)) {
			int cell = this.model.index(ray.x, ray.y, ray.z);
			double nearest = FAR;

			for (int i = this.model.start[cell]; i < this.model.start[cell + 1]; i++) {
				int q = this.model.order[i];
				double t = ray.meet(this.model, q, true);

				if (t > EPSILON && t < nearest && (!cut || this.model.texel(q, ray.s, ray.t) >>> 24 > 100)) {
					nearest = t;
				}
			}

			if (nearest < FAR) {
				return nearest;
			}

			ray.step();
		}

		return FAR;
	}

	private void trace(Ray ray, Ray shadow, double texel, Daylight light, double[] shine, double[] power, double[] color) {
		double red = 0;
		double green = 0;
		double blue = 0;
		double left = 1D;
		double[] part = ray.part;
		boolean wet = false;

		if (ray.enter(this.model)) {
			while (left > 0.02D && ray.inside(this.model) && ray.travelled < this.haze) {
				int cell = this.model.index(ray.x, ray.y, ray.z);

				if (this.model.start[cell] != this.model.start[cell + 1]) {
					double after = 0D;

					while (left > 0.02D) {
						after = hit(ray, shadow, cell, after, texel, light, shine, power, part, wet);

						if (after == FAR) {
							break;
						}

						wet |= part[4] > 0D;
						fog(ray, after, light, part);
						red += left * part[3] * part[0];
						green += left * part[3] * part[1];
						blue += left * part[3] * part[2];
						left *= 1D - part[3];
					}
				}

				ray.step();
			}
		}

		// Ringsum geht das Meer bis zum Horizont weiter.
		if (left > 0.02D && this.sea > 0D && ray.dy < -0.0005D) {
			double way = (this.sea - ray.oy) / ray.dy;

			if (way > 0D) {
				water(ray, way, light, shine, power, part);
				double keep = left;
				fog(ray, way, light, part);
				red += keep * part[0];
				green += keep * part[1];
				blue += keep * part[2];
				left = 0D;
			}
		}

		// Was unter dem Horizont fehlt, ist Dunst.
		if (left > 0.02D && ray.dy < 0D) {
			light.sky(0.015D, part);
			red += left * part[0];
			green += left * part[1];
			blue += left * part[2];
			left = 0D;
		}

		color[0] = red;
		color[1] = green;
		color[2] = blue;
		color[3] = 1D - left;
	}

	private void fog(Ray ray, double way, Daylight light, double[] part) {
		double fog = Math.max(0D, Math.min(1D, (way - this.haze * 0.22D) / (this.haze * 0.74D)));
		fog = Math.pow(fog, 1.35D);

		if (fog > 0D) {
			double[] sky = ray.sky;
			light.sky(0.015D, sky);

			for (int i = 0; i < 3; i++) {
				part[i] += (sky[i] - part[i]) * fog;
			}
		}
	}

	private void water(Ray ray, double way, Daylight light, double[] shine, double[] power, double[] part) {
		double x = ray.ox + way * ray.dx;
		double z = ray.oz + way * ray.dz;
		double calm = 1D / (1D + way * 0.05D);
		double wave = (Math.sin(x * 1.3D + z * 0.7D) + Math.sin(z * 1.7D - x * 0.4D)) * 0.035D * calm;
		double mirror = Math.min(0.92D, 0.10D + 0.85D * Math.pow(1D - Math.abs(ray.dy), 4D));
		double[] sky = ray.sky;
		light.sky(Math.abs(ray.dy) + wave + 0.05D, sky);
		double lit = shine == null ? 0D : Math.max(0D, shine[1]);
		double glitter = 0D;

		if (shine != null) {
			double toward = ray.dx * shine[0] - ray.dy * shine[1] + ray.dz * shine[2] + wave * 0.4D;
			glitter = Math.pow(Math.max(0D, toward), 90D) * 1.4D;
		}

		double[] deep = { 0.07D, 0.22D, 0.38D };

		for (int i = 0; i < 3; i++) {
			double body = deep[i] * (light.ambient[i] * 1.2D + power[i] * lit * 0.9D);
			part[i] = body + (sky[i] - body) * mirror + power[i] * glitter;
		}

		part[3] = 1D;
	}

	private double hit(Ray ray, Ray shadow, int cell, double after, double texel, Daylight light, double[] shine, double[] power, double[] part, boolean wet) {
		int nearest = -1;
		double distance = FAR;
		int found = 0;

		for (int i = this.model.start[cell]; i < this.model.start[cell + 1]; i++) {
			int q = this.model.order[i];
			boolean thin = (this.model.kind(q) & (Model.PLANT | Model.LEAVES)) != 0;
			double t = ray.meet(this.model, q, thin);

			if (t <= after + EPSILON || t > distance + EPSILON || t == FAR) {
				continue;
			}

			int pixel = this.model.texel(q, ray.s, ray.t);
			double blur = Math.max(0D, Math.min(1D, (t * texel - 0.8D) / 2.2D));

			if (blur > 0D) {
				int average = this.model.average(q);

				if (blur > 0.5D && average >>> 24 > 95) {
					pixel |= 0xFF000000;
				}

				pixel = mix(pixel, average, blur);
			}

			if (pixel >>> 24 < 100 || wet && (this.model.kind(q) & Model.WATER) != 0) {
				continue;
			}

			nearest = q;
			distance = t;
			found = pixel;
		}

		if (nearest < 0) {
			return FAR;
		}

		int kind = this.model.kind(nearest);
		double nx = this.model.nx(nearest);
		double ny = this.model.ny(nearest);
		double nz = this.model.nz(nearest);
		double length = Math.sqrt(nx * nx + ny * ny + nz * nz);
		nx /= length;
		ny /= length;
		nz /= length;

		if (nx * ray.dx + ny * ray.dy + nz * ray.dz > 0D) {
			nx = -nx;
			ny = -ny;
			nz = -nz;
		}

		part[4] = 0D;

		if ((kind & Model.WATER) != 0 && ny > 0.5D) {
			water(ray, distance, light, shine, power, part);
			// In Ufernähe sieht man noch etwas vom Grund.
			part[3] = 0.60D + 0.38D * Math.pow(1D - Math.abs(ray.dy), 3D);
			part[4] = 1D;
			return distance;
		}

		double px = ray.ox + distance * ray.dx;
		double py = ray.oy + distance * ray.dy;
		double pz = ray.oz + distance * ray.dz;
		boolean plant = (kind & Model.PLANT) != 0;
		double gx = plant ? 0D : nx;
		double gy = plant ? 1D : ny;
		double gz = plant ? 0D : nz;
		double sky = Math.pow(level(this.model.skyLight, px + gx * 0.5D, py + gy * 0.5D, pz + gz * 0.5D) / 15D, 1.4D);
		double lamp = level(this.model.blockLight, px + gx * 0.5D, py + gy * 0.5D, pz + gz * 0.5D) / 14D;
		lamp = lamp * lamp * light.lamps();
		double corner = plant ? 0.95D : distance < 90D ? corners(px, py, pz, nx, ny, nz) : 0.93D;
		double open = (0.26D + 0.74D * sky) * (plant ? 0.96D : 0.86D + 0.16D * ny + 0.04D * nx) * corner;
		double facing = 0D;

		if (shine != null) {
			facing = plant ? 0.55D : nx * shine[0] + ny * shine[1] + nz * shine[2];

			if (facing > 0.01D && distance < 260D && dark(shadow, px + gx * 0.012D, py + gy * 0.012D + (plant ? 0.1D : 0D), pz + gz * 0.012D, shine)) {
				facing = 0D;
			}
		}

		facing = Math.max(0D, facing) * (0.55D + 0.45D * corner) * 0.82D;
		boolean glows = (kind & Model.GLOWS) != 0;
		double self = glows ? 0.35D + 0.75D * light.lamps() : 0D;
		double[] warm = { 1.18D, 0.80D, 0.46D };

		for (int i = 0; i < 3; i++) {
			double tone = (found >> 16 - 8 * i & 255) / 255D;
			part[i] = tone * (light.ambient[i] * open + power[i] * facing + warm[i] * lamp * corner + self);
		}

		part[3] = found >>> 24 > 200 ? 1D : (found >>> 24) / 255D;
		return distance;
	}

	private static int mix(int a, int b, double t) {
		int red = (int) ((a >> 16 & 255) * (1D - t) + (b >> 16 & 255) * t);
		int green = (int) ((a >> 8 & 255) * (1D - t) + (b >> 8 & 255) * t);
		int blue = (int) ((a & 255) * (1D - t) + (b & 255) * t);
		return a & 0xFF000000 | red << 16 | green << 8 | blue;
	}

	/** Lichtstufe an einer Stelle, weich zwischen den Blöcken. Volle Blöcke zählen nicht mit. */
	private double level(byte[] light, double x, double y, double z) {
		double ax = x - 0.5D;
		double ay = y - 0.5D;
		double az = z - 0.5D;
		int bx = (int) Math.floor(ax);
		int by = (int) Math.floor(ay);
		int bz = (int) Math.floor(az);
		double sum = 0D;
		double weights = 0D;

		for (int i = 0; i < 8; i++) {
			int cx = bx + (i & 1);
			int cy = by + (i >> 1 & 1);
			int cz = bz + (i >> 2);

			if (!this.model.inside(cx, cy, cz)) {
				if (light == this.model.skyLight) {
					double weight = 0.125D;
					sum += 15D * weight;
					weights += weight;
				}

				continue;
			}

			int cell = this.model.index(cx, cy, cz);

			if ((this.model.flags[cell] & Model.SOLID) != 0) {
				continue;
			}

			double weight = ((i & 1) == 0 ? 1D - ax + bx : ax - bx) * ((i >> 1 & 1) == 0 ? 1D - ay + by : ay - by) * ((i >> 2) == 0 ? 1D - az + bz : az - bz) + 1.0E-6D;
			sum += light[cell] * weight;
			weights += weight;
		}

		return weights <= 0D ? 0D : sum / weights;
	}

	private double corners(double px, double py, double pz, double nx, double ny, double nz) {
		int ix = (int) Math.round(nx);
		int iy = (int) Math.round(ny);
		int iz = (int) Math.round(nz);

		if (Math.abs(ix) + Math.abs(iy) + Math.abs(iz) != 1) {
			return 1D;
		}

		int x = (int) Math.floor(px + nx * 0.5D);
		int y = (int) Math.floor(py + ny * 0.5D);
		int z = (int) Math.floor(pz + nz * 0.5D);
		int ax = ix != 0 ? 0 : 1;
		int ay = ix != 0 ? 1 : 0;
		int by = iz != 0 ? 1 : 0;
		int bz = iz != 0 ? 0 : 1;
		double a = ix != 0 ? py - Math.floor(py) : px - Math.floor(px);
		double b = iz != 0 ? py - Math.floor(py) : pz - Math.floor(pz);
		double shade = 0D;

		for (int i = -1; i <= 1; i += 2) {
			double nearA = Math.max(0D, i < 0 ? 1D - 2D * a : 2D * a - 1D);
			boolean blockA = solid(x + ax * i, y + ay * i, z);
			shade += blockA ? nearA * nearA * 0.32D : 0D;

			for (int j = -1; j <= 1; j += 2) {
				double nearB = Math.max(0D, j < 0 ? 1D - 2D * b : 2D * b - 1D);
				boolean blockB = solid(x, y + by * j, z + bz * j);

				if (i < 0) {
					shade += blockB ? nearB * nearB * 0.32D : 0D;
				}

				if (!blockA && !blockB && solid(x + ax * i, y + ay * i + by * j, z + bz * j)) {
					shade += nearA * nearB * 0.25D;
				}
			}
		}

		return 1D - Math.min(0.5D, shade);
	}

	boolean solid(int x, int y, int z) {
		return (this.model.flag(x, y, z) & Model.SOLID) != 0;
	}

	private boolean dark(Ray ray, double x, double y, double z, double[] shine) {
		ray.start(x, y, z, shine[0], shine[1], shine[2]);

		for (int step = 0; step < 220 && ray.inside(this.model); step++) {
			int cell = this.model.index(ray.x, ray.y, ray.z);

			if (step > 0 && (this.model.flags[cell] & Model.SOLID) != 0) {
				return true;
			}

			for (int i = this.model.start[cell]; i < this.model.start[cell + 1]; i++) {
				int q = this.model.order[i];

				if ((this.model.kind(q) & (Model.WATER | Model.GLOWS)) != 0) {
					continue;
				}

				double t = ray.meet(this.model, q, true);

				if (t > 0.002D && t < FAR && this.model.texel(q, ray.s, ray.t) >>> 24 > 100) {
					return true;
				}
			}

			ray.step();
		}

		return false;
	}

	/** Strahl, der Block für Block durch das Modell läuft. */
	static final class Ray {
		double ox, oy, oz, dx, dy, dz;
		int x, y, z;
		private int stepX, stepY, stepZ;
		private double nextX, nextY, nextZ;
		double s, t;
		double travelled;
		final double[] part = new double[5];
		final double[] sky = new double[3];

		void start(double ox, double oy, double oz, double dx, double dy, double dz) {
			this.ox = ox;
			this.oy = oy;
			this.oz = oz;
			this.dx = Math.abs(dx) < 1.0E-9D ? 1.0E-9D : dx;
			this.dy = Math.abs(dy) < 1.0E-9D ? 1.0E-9D : dy;
			this.dz = Math.abs(dz) < 1.0E-9D ? 1.0E-9D : dz;
			this.travelled = 0D;
			locate(0D);
		}

		private void locate(double way) {
			this.x = (int) Math.floor(this.ox + way * this.dx);
			this.y = (int) Math.floor(this.oy + way * this.dy);
			this.z = (int) Math.floor(this.oz + way * this.dz);
			this.stepX = this.dx > 0 ? 1 : -1;
			this.stepY = this.dy > 0 ? 1 : -1;
			this.stepZ = this.dz > 0 ? 1 : -1;
			this.nextX = (this.x + (this.stepX > 0 ? 1 : 0) - this.ox) / this.dx;
			this.nextY = (this.y + (this.stepY > 0 ? 1 : 0) - this.oy) / this.dy;
			this.nextZ = (this.z + (this.stepZ > 0 ? 1 : 0) - this.oz) / this.dz;
		}

		boolean enter(Model model) {
			if (inside(model)) {
				return true;
			}

			double[] from = { this.ox, this.oy, this.oz };
			double[] way = { this.dx, this.dy, this.dz };
			double[] end = { model.sx, model.sy, model.sz };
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

		boolean inside(Model model) {
			return model.inside(this.x, this.y, this.z);
		}

		void step() {
			if (this.nextX < this.nextY && this.nextX < this.nextZ) {
				this.travelled = this.nextX;
				this.x += this.stepX;
				this.nextX += Math.abs(1D / this.dx);
			} else if (this.nextY < this.nextZ) {
				this.travelled = this.nextY;
				this.y += this.stepY;
				this.nextY += Math.abs(1D / this.dy);
			} else {
				this.travelled = this.nextZ;
				this.z += this.stepZ;
				this.nextZ += Math.abs(1D / this.dz);
			}
		}

		double meet(Model model, int q, boolean both) {
			double nx = model.nx(q);
			double ny = model.ny(q);
			double nz = model.nz(q);
			double slope = nx * this.dx + ny * this.dy + nz * this.dz;

			if (Math.abs(slope) < 1.0E-7D || !both && slope > 0D) {
				return FAR;
			}

			double qx = model.shape(q, 0) - this.ox;
			double qy = model.shape(q, 1) - this.oy;
			double qz = model.shape(q, 2) - this.oz;
			double distance = (nx * qx + ny * qy + nz * qz) / slope;
			double hx = distance * this.dx - qx;
			double hy = distance * this.dy - qy;
			double hz = distance * this.dz - qz;
			double ax = model.shape(q, 3);
			double ay = model.shape(q, 4);
			double az = model.shape(q, 5);
			double bx = model.shape(q, 6);
			double by = model.shape(q, 7);
			double bz = model.shape(q, 8);
			this.s = (hx * ax + hy * ay + hz * az) / (ax * ax + ay * ay + az * az);
			this.t = (hx * bx + hy * by + hz * bz) / (bx * bx + by * by + bz * bz);

			if (this.s < -EPSILON || this.s > 1D + EPSILON || this.t < -EPSILON || this.t > 1D + EPSILON) {
				return FAR;
			}

			this.s = Math.max(0.001D, Math.min(0.999D, this.s));
			this.t = Math.max(0.001D, Math.min(0.999D, this.t));
			return distance;
		}
	}
}
