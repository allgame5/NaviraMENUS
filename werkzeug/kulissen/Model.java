import java.awt.image.BufferedImage;
import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import javax.imageio.ImageIO;

/** Ein mit Mineways exportiertes Minecraft-Modell (OBJ), nach Blöcken sortiert, damit Strahlen es schnell durchlaufen. */
final class Model {
	static final int SOLID = 1;
	static final int GLOWS = 2;
	static final int WATER = 4;
	static final int PLANT = 8;
	static final int LEAVES = 16;
	/** Dünne Schneedecke. Der Boden darunter fehlt im Modell, weil man ihn nie sieht. */
	static final int SNOW = 32;

	final List<String> names = new ArrayList<>();
	private int count;
	/** Je Viereck: Ecke, zwei Kanten, Normale. */
	private float[] shape = new float[9 << 20];
	/** Je Viereck: u0, us, ut, v0, vs, vt. */
	private float[] uv = new float[6 << 20];
	private byte[] material = new byte[1 << 20];

	int sx, sy, sz;
	/** Vierecke je Block: von start[b] bis start[b + 1] in order. */
	int[] start;
	int[] order;
	byte[] flags;
	byte[] blockLight;
	byte[] skyLight;
	int[] atlas;
	int atlasWidth;
	int atlasHeight;

	Model(File obj, File texture) throws IOException {
		BufferedImage image = ImageIO.read(texture);
		this.atlasWidth = image.getWidth();
		this.atlasHeight = image.getHeight();
		this.atlas = image.getRGB(0, 0, this.atlasWidth, this.atlasHeight, null, 0, this.atlasWidth);
		read(obj);
		sort();
		light();
	}

	private static int kind(String name) {
		if (name.contains("Leaves")) {
			return LEAVES;
		}

		if (name.equals("Snow")) {
			return SNOW;
		}

		if (name.contains("Water")) {
			return WATER;
		}

		if (name.contains("Torch") && !name.contains("Redstone") || name.contains("Lantern") || name.contains("Lava") || name.contains("Lamp_(active)") || name.contains("Glowstone") || name.contains("Magma")) {
			return GLOWS;
		}

		if (List.of("Grass", "Sunflower", "Poppy", "Dandelion", "Dead_Bush", "Vines", "Kelp", "Seagrass", "Tall_Seagrass", "Sugar_Cane", "Brown_Mushroom", "Red_Mushroom", "Lily_Pad", "Cobweb",
				"Sweet_Berry_Bush", "Sapling", "Carpet", "Rail", "Powered_Rail", "Stone_Button", "Ladder", "Wall_Sign", "Redstone_Torch_(active)", "Stone_Pressure_Plate").contains(name)) {
			return PLANT;
		}

		return 0;
	}

	private void read(File obj) throws IOException {
		float[] v = new float[3 << 20];
		float[] t = new float[8192];
		int vs = 0;
		int ts = 0;
		byte[] line = new byte[400];
		int[] numbers = new int[12];
		int current = 0;

		try (InputStream in = new BufferedInputStream(new FileInputStream(obj), 1 << 20)) {
			int length = 0;

			for (int c = in.read(); c >= 0; c = in.read()) {
				if (c != '\n') {
					if (length < line.length && c != '\r') {
						line[length++] = (byte) c;
					}

					continue;
				}

				if (length > 2 && line[0] == 'v' && line[1] == ' ') {
					if (vs * 3 + 3 > v.length) {
						v = Arrays.copyOf(v, v.length * 2);
					}

					String[] parts = new String(line, 2, length - 2, StandardCharsets.US_ASCII).trim().split(" +");
					v[vs * 3] = Float.parseFloat(parts[0]);
					v[vs * 3 + 1] = Float.parseFloat(parts[1]);
					v[vs * 3 + 2] = Float.parseFloat(parts[2]);
					vs++;
				} else if (length > 3 && line[0] == 'v' && line[1] == 't') {
					String[] parts = new String(line, 3, length - 3, StandardCharsets.US_ASCII).trim().split(" +");

					if (ts * 2 + 2 > t.length) {
						t = Arrays.copyOf(t, t.length * 2);
					}

					t[ts * 2] = Float.parseFloat(parts[0]);
					t[ts * 2 + 1] = Float.parseFloat(parts[1]);
					ts++;
				} else if (length > 2 && line[0] == 'f') {
					int n = 0;
					int value = 0;
					boolean negative = false;
					boolean open = false;

					for (int i = 2; i <= length; i++) {
						int d = i < length ? line[i] : ' ';

						if (d == '-') {
							negative = true;
						} else if (d >= '0' && d <= '9') {
							value = value * 10 + d - '0';
							open = true;
						} else if (open) {
							numbers[n++] = negative ? -value : value;
							value = 0;
							negative = false;
							open = false;
						}
					}

					if (n == 12) {
						add(v, vs, t, ts, numbers, current);
					}
				} else if (length > 7 && line[0] == 'u' && line[1] == 's') {
					String name = new String(line, 7, length - 7, StandardCharsets.US_ASCII).trim();
					current = this.names.indexOf(name);

					if (current < 0) {
						current = this.names.size();
						this.names.add(name);
					}
				}

				length = 0;
			}
		}

		fit();
	}

	/** Bringt das Modell auf das Raster der Blöcke: Ein Block ist genau 1 groß und beginnt bei einer ganzen Zahl. */
	private void fit() {
		boolean[] solid = new boolean[this.names.size()];

		for (int i = 0; i < solid.length; i++) {
			solid[i] = List.of("Stone", "Dirt", "Grass_Block", "Sandstone", "Terracotta", "Colored_Terracotta", "Bedrock", "Snow_Block", "Oak_Planks").contains(this.names.get(i));
		}

		// Kantenlänge eines vollen Blocks: der häufigste Wert.
		java.util.Map<Integer, double[]> lengths = new java.util.HashMap<>();
		double[] min = { 1.0E9D, 1.0E9D, 1.0E9D };
		double[] max = { -1.0E9D, -1.0E9D, -1.0E9D };

		for (int q = 0; q < this.count; q++) {
			if (!solid[this.material[q] & 255]) {
				continue;
			}

			double edge = 0D;

			for (int i = 0; i < 3; i++) {
				edge += Math.abs(this.shape[q * 9 + 3 + i]);
				double far = this.shape[q * 9 + i] + (double) this.shape[q * 9 + 3 + i] + this.shape[q * 9 + 6 + i];
				min[i] = Math.min(min[i], Math.min(far, this.shape[q * 9 + i]));
				max[i] = Math.max(max[i], Math.max(far, this.shape[q * 9 + i]));
			}

			double[] sum = lengths.computeIfAbsent((int) Math.round(edge * 20000D), key -> new double[2]);
			sum[0] += edge;
			sum[1]++;
		}

		double[] best = lengths.values().stream().max(java.util.Comparator.comparingDouble(sum -> sum[1])).orElseThrow();
		double block = best[0] / best[1];
		int longest = max[0] - min[0] > max[2] - min[2] ? 0 : 2;
		double scale = Math.round((max[longest] - min[longest]) / block) / (max[longest] - min[longest]);
		int[] size = new int[3];
		// Ringsum Platz für Laub und Pflanzen, die über den Rand ragen.
		int border = 6;

		for (int i = 0; i < 3; i++) {
			size[i] = (int) Math.round((max[i] - min[i]) * scale) + 2 * border;
		}

		float top = 0F;

		for (int q = 0; q < this.count; q++) {
			for (int i = 0; i < 3; i++) {
				this.shape[q * 9 + i] = snap((this.shape[q * 9 + i] - min[i]) * scale + (i == 1 ? 0 : border));
				this.shape[q * 9 + 3 + i] = snap(this.shape[q * 9 + 3 + i] * scale);
				this.shape[q * 9 + 6 + i] = snap(this.shape[q * 9 + 6 + i] * scale);
			}

			top = Math.max(top, this.shape[q * 9 + 1]);
		}

		this.sx = size[0];
		this.sy = (int) Math.ceil(top) + 2;
		this.sz = size[2];
		System.out.println("Block " + block + ", Maßstab " + scale);
	}

	/** Koordinaten liegen auf Sechzehnteln, der Rest ist Rundung aus der Datei. */
	private static float snap(double value) {
		double fine = Math.round(value * 16D) / 16D;
		return (float) (Math.abs(fine - value) < 0.012D ? fine : value);
	}

	private void add(float[] v, int vs, float[] t, int ts, int[] n, int current) {
		if ((this.count + 1) * 9 > this.shape.length) {
			this.shape = Arrays.copyOf(this.shape, this.shape.length * 2);
			this.uv = Arrays.copyOf(this.uv, this.uv.length * 2);
			this.material = Arrays.copyOf(this.material, this.material.length * 2);
		}

		int a = (n[0] < 0 ? vs + n[0] : n[0] - 1) * 3;
		int b = (n[3] < 0 ? vs + n[3] : n[3] - 1) * 3;
		int d = (n[9] < 0 ? vs + n[9] : n[9] - 1) * 3;
		int ta = (n[1] < 0 ? ts + n[1] : n[1] - 1) * 2;
		int tb = (n[4] < 0 ? ts + n[4] : n[4] - 1) * 2;
		int td = (n[10] < 0 ? ts + n[10] : n[10] - 1) * 2;
		int s = this.count * 9;

		for (int i = 0; i < 3; i++) {
			this.shape[s + i] = v[a + i];
			this.shape[s + 3 + i] = v[b + i] - v[a + i];
			this.shape[s + 6 + i] = v[d + i] - v[a + i];
		}

		int u = this.count * 6;
		this.uv[u] = t[ta];
		this.uv[u + 1] = t[tb] - t[ta];
		this.uv[u + 2] = t[td] - t[ta];
		this.uv[u + 3] = t[ta + 1];
		this.uv[u + 4] = t[tb + 1] - t[ta + 1];
		this.uv[u + 5] = t[td + 1] - t[ta + 1];
		this.material[this.count++] = (byte) current;
	}

	int index(int x, int y, int z) {
		return (y * this.sz + z) * this.sx + x;
	}

	/** Entfernt Gras und Blumen aus einem Block. */
	void mow(int x, int y, int z) {
		for (int i = this.start[index(x, y, z)]; i < this.start[index(x, y, z) + 1]; i++) {
			if ((kind(this.order[i]) & PLANT) != 0) {
				Arrays.fill(this.shape, this.order[i] * 9 + 3, this.order[i] * 9 + 9, 0F);
			}
		}
	}

	boolean inside(int x, int y, int z) {
		return x >= 0 && y >= 0 && z >= 0 && x < this.sx && y < this.sy && z < this.sz;
	}

	int flag(int x, int y, int z) {
		return inside(x, y, z) ? this.flags[index(x, y, z)] : 0;
	}

	double nx(int q) {
		return (double) this.shape[q * 9 + 4] * this.shape[q * 9 + 8] - (double) this.shape[q * 9 + 5] * this.shape[q * 9 + 7];
	}

	double ny(int q) {
		return (double) this.shape[q * 9 + 5] * this.shape[q * 9 + 6] - (double) this.shape[q * 9 + 3] * this.shape[q * 9 + 8];
	}

	double nz(int q) {
		return (double) this.shape[q * 9 + 3] * this.shape[q * 9 + 7] - (double) this.shape[q * 9 + 4] * this.shape[q * 9 + 6];
	}

	float shape(int q, int i) {
		return this.shape[q * 9 + i];
	}

	String name(int q) {
		return this.names.get(this.material[q] & 255);
	}

	int kind(int q) {
		return this.kinds[this.material[q] & 255];
	}

	int texel(int q, double s, double t) {
		int u = q * 6;
		double x = this.uv[u] + s * this.uv[u + 1] + t * this.uv[u + 2];
		double y = 1D - (this.uv[u + 3] + s * this.uv[u + 4] + t * this.uv[u + 5]);
		// Etwas nach innen, damit an den Rändern nicht die Nachbartextur durchscheint.
		int px = (int) Math.floor(x * this.atlasWidth);
		int py = (int) Math.floor(y * this.atlasHeight);
		return this.atlas[Math.max(0, Math.min(this.atlasHeight - 1, py)) * this.atlasWidth + Math.max(0, Math.min(this.atlasWidth - 1, px))];
	}

	/** Durchschnittsfarbe eines Vierecks, für weit entfernte Flächen. */
	int average(int q) {
		int cached = this.averages[q];

		if (cached != 0) {
			return cached;
		}

		int red = 0;
		int green = 0;
		int blue = 0;
		int seen = 0;

		for (int i = 0; i < 64; i++) {
			int pixel = texel(q, ((i & 7) + 0.5D) / 8D, ((i >> 3) + 0.5D) / 8D);

			if (pixel >>> 24 > 127) {
				red += pixel >> 16 & 255;
				green += pixel >> 8 & 255;
				blue += pixel & 255;
				seen++;
			}
		}

		int result = seen == 0 ? 1 << 24 : Math.max(2, seen * 4 - 1) << 24 | red / seen << 16 | green / seen << 8 | blue / seen;
		this.averages[q] = result;
		return result;
	}

	private int[] averages;
	private int[] kinds;

	private void sort() {
		this.averages = new int[this.count];
		this.kinds = this.names.stream().mapToInt(Model::kind).toArray();
		int cells = this.sx * this.sy * this.sz;
		this.start = new int[cells + 1];
		this.flags = new byte[cells];
		int[] cell = new int[this.count];

		for (int q = 0; q < this.count; q++) {
			int s = q * 9;
			double length = Math.max(1.0E-9D, Math.sqrt(nx(q) * nx(q) + ny(q) * ny(q) + nz(q) * nz(q)));
			double x = this.shape[s] + (this.shape[s + 3] + this.shape[s + 6]) / 2D - nx(q) / length * 0.02D;
			double y = this.shape[s + 1] + (this.shape[s + 4] + this.shape[s + 7]) / 2D - ny(q) / length * 0.02D;
			double z = this.shape[s + 2] + (this.shape[s + 5] + this.shape[s + 8]) / 2D - nz(q) / length * 0.02D;
			int index = index(clamp(x, this.sx), clamp(y, this.sy), clamp(z, this.sz));
			cell[q] = index;
			this.start[index + 1]++;
			int kind = this.kinds[this.material[q] & 255];
			this.flags[index] |= (byte) (kind & ~SOLID);

			// Voll ist ein Block, wenn er mindestens eine ganze Seite hat, die nicht durchsichtig ist.
			if (kind == 0 && length > 0.98D && border(s) && average(q) >>> 24 > 250) {
				this.flags[index] |= SOLID;
			}
		}

		for (int i = 0; i < cells; i++) {
			this.start[i + 1] += this.start[i];
		}

		int[] next = Arrays.copyOf(this.start, cells);
		this.order = new int[this.count];

		for (int q = 0; q < this.count; q++) {
			this.order[next[cell[q]]++] = q;
		}
	}

	/** Ob die Fläche genau auf dem Raster der Blöcke liegt. */
	private boolean border(int s) {
		for (int i = 0; i < 3; i++) {
			if (Math.abs(this.shape[s + i] - Math.round(this.shape[s + i])) > 0.01F) {
				return false;
			}
		}

		return true;
	}

	private static int clamp(double value, int size) {
		return Math.max(0, Math.min(size - 1, (int) Math.floor(value)));
	}

	/** Verteilt Licht von Fackeln und vom Himmel wie im Spiel: Jeder Block Abstand kostet eine Stufe. */
	private void light() {
		int cells = this.flags.length;
		this.blockLight = new byte[cells];
		this.skyLight = new byte[cells];
		int[] queue = new int[cells];
		int end = 0;

		for (int i = 0; i < cells; i++) {
			if ((this.flags[i] & GLOWS) != 0) {
				this.blockLight[i] = 14;
				queue[end++] = i;
			}
		}

		spread(this.blockLight, queue, end);
		end = 0;

		for (int z = 0; z < this.sz; z++) {
			for (int x = 0; x < this.sx; x++) {
				for (int y = this.sy - 1; y >= 0 && (this.flags[index(x, y, z)] & (SOLID | LEAVES)) == 0; y--) {
					int i = index(x, y, z);
					this.skyLight[i] = 15;
					queue[end++] = i;

					if ((this.flags[i] & SNOW) != 0) {
						break;
					}
				}
			}
		}

		spread(this.skyLight, queue, end);
	}

	private void spread(byte[] light, int[] queue, int end) {
		int capacity = queue.length;
		int[] ring = queue;
		int head = 0;

		while (head < end) {
			int i = ring[head++ % capacity];
			int x = i % this.sx;
			int z = i / this.sx % this.sz;
			int y = i / this.sx / this.sz;
			int level = light[i] - 1;

			if (level <= 0) {
				continue;
			}

			for (int side = 0; side < 6; side++) {
				int nx = x + (side == 0 ? 1 : side == 1 ? -1 : 0);
				int ny = y + (side == 2 ? 1 : side == 3 ? -1 : 0);
				int nz = z + (side == 4 ? 1 : side == 5 ? -1 : 0);

				if (!inside(nx, ny, nz)) {
					continue;
				}

				int other = index(nx, ny, nz);
				int next = (this.flags[other] & LEAVES) != 0 ? level - 1 : level;

				// Durch Schnee fällt kein Licht in den hohlen Boden.
				if (side == 3 && (this.flags[i] & SNOW) != 0) {
					continue;
				}

				if ((this.flags[other] & SOLID) == 0 && light[other] < next && end - head < capacity - 1) {
					light[other] = (byte) next;
					ring[end++ % capacity] = other;
				}
			}
		}
	}

	/** Karte von oben mit Höhenschattierung und Gitter alle 50 Blöcke. */
	BufferedImage top(int scale) {
		BufferedImage image = new BufferedImage(this.sx * scale, this.sz * scale, BufferedImage.TYPE_INT_RGB);
		IntStream.range(0, this.sz).forEach(z -> {
			for (int x = 0; x < this.sx; x++) {
				int color = 0x101018;

				search:
				for (int y = this.sy - 1; y >= 0; y--) {
					int i = index(x, y, z);

					for (int k = this.start[i]; k < this.start[i + 1]; k++) {
						int q = this.order[k];

						if (ny(q) > 0.3D) {
							double bright = 0.45D + 0.75D * y / this.sy;
							int c = average(q);
							color = (int) Math.min(255, (c >> 16 & 255) * bright) << 16 | (int) Math.min(255, (c >> 8 & 255) * bright) << 8 | (int) Math.min(255, (c & 255) * bright);
							break search;
						}
					}
				}

				if (x % 50 == 0 || z % 50 == 0) {
					color = 0xFFFF00;
				}

				for (int a = 0; a < scale * scale; a++) {
					image.setRGB(x * scale + a % scale, z * scale + a / scale, color);
				}
			}
		});
		return image;
	}
}
