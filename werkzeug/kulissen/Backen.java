import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageWriteParam;
import javax.imageio.ImageWriter;
import javax.imageio.stream.FileImageOutputStream;

import eu.codeflash.naviramenus.stage.Camera;
import eu.codeflash.naviramenus.stage.Daylight;

/**
 * Berechnet eine Kulisse für die Mod: den Laufweg der Figur und ein Bild je Tageszeit.
 *
 * <p>Aufruf: Backen Name OBJ Textur Ziel x y z Drehung Neigung Bildwinkel Dunst Meer [nurWeg]
 */
public final class Backen {
	private static final int WIDTH = 1920;
	private static final int HEIGHT = 1080;
	private static final int REACH = 15;
	private static final double NEAREST = 6.4D;
	private static final double FARTHEST = 14D;
	/** Halbe Breite, die um die Figur herum frei bleibt. */
	private static final double BODY = 0.36D;

	private final Model model;
	private final Camera camera;
	private final Maler maler;
	private final int size = 2 * REACH + 1;
	private final int startX;
	private final int startZ;
	private final double[] floors = new double[this.size * this.size];
	private final boolean[] free = new boolean[this.size * this.size];

	private Backen(Model model, Camera camera, Maler maler) {
		this.model = model;
		this.camera = camera;
		this.maler = maler;
		this.startX = (int) Math.floor(camera.x + camera.forward[0] * 11D) - REACH;
		this.startZ = (int) Math.floor(camera.z + camera.forward[2] * 11D) - REACH;
	}

	public static void main(String[] a) throws Exception {
		File target = new File(a[3]);
		target.mkdirs();
		Model model = new Model(new File(a[1]), new File(a[2]));
		double[] n = new double[8];

		for (int i = 0; i < 8; i++) {
			n[i] = Double.parseDouble(a[4 + i]);
		}

		Camera camera = new Camera(n[0], n[1], n[2], n[3], n[4], n[5]);
		Maler maler = new Maler(model, camera, n[6], n[7]);
		Backen bake = new Backen(model, camera, maler);
		bake.mow();
		bake.survey();
		List<double[]> way = bake.tour();
		bake.write(new File(target, "stage.txt"), way, n);
		bake.sheet(new File("/tmp/kt/weg-" + a[0] + ".png"), way);

		if (a.length > 12) {
			return;
		}

		long start = System.nanoTime();
		double[] direction = new double[3];

		for (int f = 0; f < Daylight.FRAMES.length; f++) {
			BufferedImage land = maler.render(WIDTH, HEIGHT, 8, Daylight.FRAMES[f]);
			Daylight light = new Daylight(Daylight.FRAMES[f]);
			BufferedImage picture = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_INT_RGB);
			BufferedImage mask = new BufferedImage(WIDTH, HEIGHT, BufferedImage.TYPE_BYTE_GRAY);

			for (int y = 0; y < HEIGHT; y++) {
				camera.direction(0.5D, (y + 0.5D) / HEIGHT, direction);
				int sky = light.sky(direction[1]);

				for (int x = 0; x < WIDTH; x++) {
					int pixel = land.getRGB(x, y);
					mask.getRaster().setSample(x, y, 0, pixel >>> 24);
					// Hinter dem Himmel steht dessen Farbe, das lässt sich gut packen.
					picture.setRGB(x, y, pixel >>> 24 == 0 ? sky : pixel);
				}
			}

			jpeg(picture, new File(target, f + ".jpg"), 0.84F);

			if (f == 0) {
				ImageIO.write(mask, "png", new File(target, "mask.png"));
			}
		}

		System.out.println("Bilder in " + (System.nanoTime() - start) / 1000000000L + " s, " + Arrays.stream(target.listFiles()).mapToLong(File::length).sum() / 1024 + " KB");
	}

	private static void jpeg(BufferedImage image, File file, float quality) throws Exception {
		ImageWriter writer = ImageIO.getImageWritersByFormatName("jpg").next();
		ImageWriteParam param = writer.getDefaultWriteParam();
		param.setCompressionMode(ImageWriteParam.MODE_EXPLICIT);
		param.setCompressionQuality(quality);
		param.setProgressiveMode(ImageWriteParam.MODE_DEFAULT);
		file.delete();

		try (FileImageOutputStream out = new FileImageOutputStream(file)) {
			writer.setOutput(out);
			writer.write(null, new IIOImage(image, null, null), param);
		}

		writer.dispose();
	}

	// ---- Laufweg ----

	private double floor(int cell) {
		return this.floors[cell];
	}

	/** Mäht das Gras dort, wo die Figur laufen soll. Sonst stünde sie überall davor statt darin. */
	private void mow() {
		double[] p = new double[3];
		int ground = (int) Math.floor(this.camera.y);

		for (int cell = 0; cell < this.floors.length; cell++) {
			int x = this.startX + cell % this.size;
			int z = this.startZ + cell / this.size;
			int y = (int) Math.floor(Suche.floor(this.model, x, z, ground));

			if (y > 0) {
				this.camera.project(x + 0.5D, y, z + 0.5D, p);

				if (p[2] > 2.5D && p[2] < FARTHEST && p[0] > 0.60D && p[0] < 0.96D) {
					this.model.mow(x, y, z);
					this.model.mow(x, y + 1, z);
				}
			}
		}
	}

	/** Stellt für jedes Feld fest, wie hoch der Boden ist und ob die Figur dort ganz zu sehen ist. */
	private void survey() {
		int ground = (int) Math.floor(this.camera.y);

		for (int cell = 0; cell < this.floors.length; cell++) {
			int x = this.startX + cell % this.size;
			int z = this.startZ + cell / this.size;
			this.floors[cell] = Suche.floor(this.model, x, z, ground);
			this.free[cell] = this.floors[cell] > 0D && this.model.skyLight[this.model.index(x, (int) Math.floor(this.floors[cell]), z)] > 4
					&& clear(x + 0.5D, this.floors[cell], z + 0.5D) && clear(x + 0.3D, this.floors[cell], z + 0.3D) && clear(x + 0.7D, this.floors[cell], z + 0.7D);
		}
	}

	/** Ob die Figur mit den Füßen an dieser Stelle im Bild und durch nichts verdeckt ist. */
	private boolean clear(double x, double y, double z) {
		double[] p = new double[3];
		this.camera.project(x, y, z, p);

		// Rechts im Bild und neben den Karten der Welten.
		if (p[2] < NEAREST || p[2] > FARTHEST || p[0] < 0.53D || p[0] > 0.93D || p[1] > 0.93D || p[0] < 0.66D && p[1] > 0.70D) {
			return false;
		}

		this.camera.project(x, y + 2.3D, z, p);

		if (p[1] < 0.13D) {
			return false;
		}

		for (double height : new double[] { 0.08D, 0.4D, 0.8D, 1.2D, 1.6D, 1.85D }) {
			for (int side = -1; side <= 1; side++) {
				if (!this.maler.sees(x + this.camera.right[0] * BODY * side, y + height, z + this.camera.right[2] * BODY * side)) {
					return false;
				}
			}
		}

		return true;
	}

	private int cell(double x, double z) {
		int cx = (int) Math.floor(x) - this.startX;
		int cz = (int) Math.floor(z) - this.startZ;
		return cx < 0 || cz < 0 || cx >= this.size || cz >= this.size ? -1 : cz * this.size + cx;
	}

	private List<Integer> next(int cell) {
		List<Integer> next = new ArrayList<>();
		int x = cell % this.size;
		int z = cell / this.size;

		for (int[] step : new int[][] { { 1, 0 }, { -1, 0 }, { 0, 1 }, { 0, -1 } }) {
			int nx = x + step[0];
			int nz = z + step[1];

			if (nx >= 0 && nz >= 0 && nx < this.size && nz < this.size) {
				int other = nz * this.size + nx;

				if (this.free[other] && Math.abs(this.floors[other] - this.floors[cell]) < 1.05D) {
					next.add(other);
				}
			}
		}

		return next;
	}

	private int[] search(int from, int[] before) {
		int[] length = new int[this.free.length];
		Arrays.fill(length, -1);
		length[from] = 0;
		before[from] = from;
		ArrayDeque<Integer> open = new ArrayDeque<>(List.of(from));

		while (!open.isEmpty()) {
			int cell = open.poll();

			for (int other : next(cell)) {
				if (length[other] < 0) {
					length[other] = length[cell] + 1;
					before[other] = cell;
					open.add(other);
				}
			}
		}

		return length;
	}

	/** Eine Runde über möglichst weit auseinanderliegende Haltepunkte. Einträge: x, z und 1 für einen Halt. */
	private List<double[]> tour() {
		int best = -1;
		int most = 0;

		for (int cell = 0; cell < this.free.length; cell++) {
			if (this.free[cell]) {
				int[] length = search(cell, new int[this.free.length]);
				int count = (int) Arrays.stream(length).filter(value -> value >= 0).count();

				if (count > most) {
					most = count;
					best = cell;
				}
			}
		}

		if (best < 0) {
			throw new IllegalStateException("Kein Platz zum Laufen");
		}

		int[] area = search(best, new int[this.free.length]);

		for (int cell = 0; cell < this.free.length; cell++) {
			this.free[cell] &= area[cell] >= 0;
		}

		List<Integer> stops = new ArrayList<>(List.of(farthest(List.of(best))));

		while (stops.size() < 6) {
			int stop = farthest(stops);
			int away = stops.stream().mapToInt(other -> search(other, new int[this.free.length])[stop]).min().orElse(0);

			if (away < 2) {
				break;
			}

			stops.add(stop);
		}

		// Reihenfolge mit dem kürzesten Rundweg.
		List<Integer> order = shortest(stops);
		List<double[]> way = new ArrayList<>();

		for (int i = 0; i < order.size(); i++) {
			int from = order.get(i);
			int to = order.get((i + 1) % order.size());
			way.add(new double[] { x(from), z(from), 1D });
			int[] before = new int[this.free.length];
			search(from, before);
			List<Integer> cells = new ArrayList<>();

			for (int cell = to; cell != from; cell = before[cell]) {
				cells.add(cell);
			}

			cells.add(from);
			Collections.reverse(cells);

			// Geradeaus, wo es eben und frei ist.
			for (int at = 0; at < cells.size() - 1;) {
				int far = at + 1;

				while (far + 1 < cells.size() && straight(cells.get(at), cells.get(far + 1))) {
					far++;
				}

				at = far;

				if (at < cells.size() - 1) {
					way.add(new double[] { x(cells.get(at)), z(cells.get(at)), 0D });
				}
			}
		}

		System.out.println("Felder " + most + ", Halte " + order.size() + ", Wegpunkte " + way.size());
		check(way);
		return way;
	}

	private double x(int cell) {
		return this.startX + cell % this.size + 0.5D;
	}

	private double z(int cell) {
		return this.startZ + cell / this.size + 0.5D;
	}

	private int farthest(List<Integer> from) {
		int[] sum = new int[this.free.length];
		Arrays.fill(sum, Integer.MAX_VALUE);

		for (int start : from) {
			int[] length = search(start, new int[this.free.length]);

			for (int cell = 0; cell < sum.length; cell++) {
				sum[cell] = Math.min(sum[cell], length[cell]);
			}
		}

		int best = from.get(0);

		for (int cell = 0; cell < sum.length; cell++) {
			if (this.free[cell] && sum[cell] > sum[best]) {
				best = cell;
			}
		}

		return best;
	}

	private List<Integer> shortest(List<Integer> stops) {
		int[][] length = new int[stops.size()][];

		for (int i = 0; i < stops.size(); i++) {
			int[] all = search(stops.get(i), new int[this.free.length]);
			length[i] = stops.stream().mapToInt(stop -> all[stop]).toArray();
		}

		List<Integer> best = new ArrayList<>();
		int[] shortest = { Integer.MAX_VALUE };
		permute(new ArrayList<>(List.of(0)), length, 0, shortest, best);
		return best.stream().map(stops::get).toList();
	}

	private static void permute(List<Integer> order, int[][] length, int sum, int[] shortest, List<Integer> best) {
		if (order.size() == length.length) {
			int total = sum + length[order.get(order.size() - 1)][0];

			if (total < shortest[0]) {
				shortest[0] = total;
				best.clear();
				best.addAll(order);
			}

			return;
		}

		for (int i = 1; i < length.length; i++) {
			if (!order.contains(i)) {
				int step = length[order.get(order.size() - 1)][i];
				order.add(i);
				permute(order, length, sum + step, shortest, best);
				order.remove(order.size() - 1);
			}
		}
	}

	private boolean straight(int from, int to) {
		double dx = x(to) - x(from);
		double dz = z(to) - z(from);
		double length = Math.hypot(dx, dz);

		for (double way = 0D; way <= length; way += 0.1D) {
			for (int side = -1; side <= 1; side++) {
				int cell = cell(x(from) + dx * way / length - dz / length * BODY * side, z(from) + dz * way / length + dx / length * BODY * side);

				if (cell < 0 || !this.free[cell] || Math.abs(floor(cell) - floor(from)) > 0.01D) {
					return false;
				}
			}
		}

		return true;
	}

	/** Geht den fertigen Weg in kleinen Schritten ab und prüft, dass die Figur überall ganz zu sehen ist. */
	private void check(List<double[]> way) {
		int hidden = 0;
		int steps = 0;
		double length = 0D;
		int climbs = 0;

		for (int i = 0; i < way.size(); i++) {
			double[] a = way.get(i);
			double[] b = way.get((i + 1) % way.size());
			double leg = Math.hypot(b[0] - a[0], b[1] - a[1]);
			length += leg;
			double before = floor(cell(a[0], a[1]));

			for (double t = 0D; t < leg; t += 0.1D) {
				double x = a[0] + (b[0] - a[0]) * t / leg;
				double z = a[1] + (b[1] - a[1]) * t / leg;
				double height = floor(cell(x, z));
				climbs += Math.abs(height - before) > 0.3D ? 1 : 0;
				before = height;
				steps++;
				hidden += clear(x, height, z) ? 0 : 1;
			}
		}

		System.out.printf(Locale.ROOT, "Weg %.1f Blöcke, %d Stufen, %d von %d Schritten verdeckt%n", length, climbs, hidden, steps);
	}

	private void write(File file, List<double[]> way, double[] n) throws Exception {
		try (PrintWriter out = new PrintWriter(file, StandardCharsets.UTF_8)) {
			out.printf(Locale.ROOT, "camera %s %s %s %s %s %s%n", n[0], n[1], n[2], n[3], n[4], n[5]);

			for (int cell = 0; cell < this.free.length; cell++) {
				if (this.free[cell]) {
					out.printf(Locale.ROOT, "floor %d %d %s%n", this.startX + cell % this.size, this.startZ + cell / this.size, this.floors[cell]);
				}
			}

			for (double[] point : way) {
				out.printf(Locale.ROOT, "%s %s %s%n", point[2] > 0D ? "stop" : "walk", point[0], point[1]);
			}
		}
	}

	/** Übersicht zum Prüfen: Laufweg als gelbe Linie, Haltepunkte blau. */
	private void sheet(File file, List<double[]> way) throws Exception {
		BufferedImage image = Suche.sky(this.maler, 1280, 720, 4, 0.36D);
		Graphics2D g = image.createGraphics();
		double[] p = new double[3];
		int[] last = null;

		for (int i = 0; i <= way.size(); i++) {
			double[] a = way.get(i % way.size());
			this.camera.project(a[0], floor(cell(a[0], a[1])), a[1], p);
			int[] now = { (int) (p[0] * 1280), (int) (p[1] * 720) };
			g.setColor(Color.YELLOW);
			g.setStroke(new java.awt.BasicStroke(3));

			if (last != null) {
				g.drawLine(last[0], last[1], now[0], now[1]);
			}

			last = now;

			if (a[2] > 0D) {
				g.setColor(new Color(0x2F6FED));
				g.fillOval(now[0] - 8, now[1] - 8, 16, 16);
				double tall = this.camera.block(p[2]) * 720 * 1.88D;
				g.drawRect((int) (now[0] - tall * 0.16D), (int) (now[1] - tall), (int) (tall * 0.32D), (int) tall);
			}
		}

		ImageIO.write(image, "png", file);
	}
}
