package eu.codeflash.naviramenus.stage;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.imageio.ImageIO;

import com.mojang.blaze3d.platform.NativeImage;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.Gfx;
import eu.codeflash.naviramenus.SceneView;
import net.minecraft.client.Minecraft;

/**
 * Zeigt eine Welt im Lauf von Tag und Nacht.
 *
 * <p>Himmel, Sonne, Mond, Sterne und Wolken werden in jedem Bild neu gezeichnet. Die Landschaft davor gibt es fertig berechnet
 * zu zwölf Tageszeiten, zwischen denen weich übergeblendet wird. Geladen wird im Hintergrund, damit das Menü nie stockt.
 */
public final class Theater {
	/** So lange dauern ein Tag und eine Nacht zusammen. */
	private static final double CYCLE_SECONDS = 300D;
	/** Anteil des Tages daran. Beginn ist am Vormittag. */
	private static final double DAY = 0.62D;
	private static final double START = 0.16D;
	private static final double FADE_SECONDS = 0.7D;
	private static final int PREVIEW = 4;
	private static final int STARS = 150;
	private static final int CLOUD_GRID = 96;
	private static final double CLOUD_HEIGHT = 58D;
	private static final double CLOUD_CELL = 11D;

	private static final ExecutorService WORK = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Navira Kulisse");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY + 1);
		return thread;
	});

	/** Die beiden Bilder, zwischen denen gerade übergeblendet wird. Gerade Zeitpunkte liegen in LAND_1, ungerade in LAND_2. */
	private static final Gfx.Image[] LAND = { Gfx.Image.LAND_1, Gfx.Image.LAND_2 };

	private record Picture(String stage, int frame) {
	}

	private record Card(String stage, int width, int height) {
	}

	private static final Picture[] ordered = new Picture[2];
	private static final Picture[] ready = new Picture[2];
	private static final Map<Gfx.Image, Card> CARDS = new ConcurrentHashMap<>();
	private static final Map<Gfx.Image, Card> CARDS_READY = new ConcurrentHashMap<>();
	private static final boolean[] CLOUDS = clouds();
	private static final long BEGIN = System.nanoTime();

	private static volatile String wanted = Stage.NAMES.get(0);
	private static Stage stage;
	private static Walker walker;
	private static long since;
	/** Nur vom Hintergrund-Thread benutzt. */
	private static String maskOf;
	private static byte[] mask;

	private Theater() {
	}

	/** Wählt die Welt. Bis sie geladen ist, bleibt die bisherige stehen. */
	public static void show(String name) {
		wanted = name;
	}

	/** Uhrzeit von 0 bis 1, siehe {@link Daylight}. */
	private static double time() {
		double phase = ((System.nanoTime() - BEGIN) / 1.0E9D / CYCLE_SECONDS + START) % 1D;
		return phase < DAY ? phase / DAY * 0.5D : 0.5D + (phase - DAY) / (1D - DAY) * 0.5D;
	}

	/** Füllt den Bildschirm. {@code false}: Es ist noch nichts geladen. */
	public static boolean paint(Gfx gfx, int width, int height) {
		double time = time();
		int frames = Daylight.FRAMES.length;
		int now = frames - 1;

		for (int i = 0; i < frames; i++) {
			if (Daylight.FRAMES[i] <= time) {
				now = i;
			}
		}

		if (time < Daylight.FRAMES[0]) {
			now = frames - 1;
		}

		int next = (now + 1) % frames;
		order(new Picture(wanted, now));

		// Das nächste Bild erst, wenn das aktuelle da ist, sonst wartet man beim Wechsel der Welt doppelt so lange.
		if (new Picture(wanted, now).equals(ready[now % 2])) {
			order(new Picture(wanted, next));
		}

		if (stage == null) {
			return false;
		}

		Daylight light = new Daylight(time);
		SceneView view = SceneView.cover(width, height);
		sky(gfx, light, view, time, height);
		Picture first = ready[now % 2];
		Picture second = ready[next % 2];
		boolean hasFirst = first != null && first.stage.equals(stage.name);
		boolean hasSecond = second != null && second.stage.equals(stage.name);

		if (hasFirst) {
			land(gfx, LAND[now % 2], view, 1D);
		}

		if (hasSecond && (!hasFirst || second.frame == next)) {
			double from = Daylight.FRAMES[now];
			double span = Daylight.FRAMES[next] - from + (next < now ? 1D : 0D);
			double way = (time - from + (time < from ? 1D : 0D)) / span;
			land(gfx, LAND[next % 2], view, hasFirst ? way * way * (3D - 2D * way) : 1D);
		}

		double dark = 1D - Math.min(1D, (System.nanoTime() - since) / 1.0E9D / FADE_SECONDS);

		if (dark > 0D) {
			gfx.fill(0, 0, width, height, (int) Math.round(255D * dark * dark) << 24 | 0x0B0E14);
		}

		return true;
	}

	private static void land(Gfx gfx, Gfx.Image image, SceneView view, double alpha) {
		int visible = (int) Math.round(255D * alpha);

		if (visible > 0) {
			gfx.image(image, view.left(), view.top(), view.width(), view.height(), visible << 24 | 0xFFFFFF);
		}
	}

	// ---- Himmel ----

	private static void sky(Gfx gfx, Daylight light, SceneView view, double time, int height) {
		double[] way = new double[3];
		int horizon = 0;

		for (int row = Math.max(0, view.top()); row < height; row++) {
			stage.camera.direction(0.5D, (row + 0.5D - view.top()) / view.height(), way);
			gfx.fill(view.left(), row, view.left() + view.width(), row + 1, light.sky(way[1]));
			horizon = row;

			if (way[1] < -0.02D) {
				break;
			}
		}

		stars(gfx, light, view, time, horizon);
		double[] sun = new double[3];
		stage.camera.sun(time, sun);
		body(gfx, view, sun, 1D, Gfx.Image.SUN, light.height > -0.2D, 0.17D, glow(light));
		body(gfx, view, sun, -1D, Gfx.Image.MOON, light.height < 0.2D, 0.12D, 0x30A8C4FF);
		cloudRows(gfx, light, view, horizon);
	}

	/** Farbe des Scheins um die Sonne: tief rot, mittags fast weiß. */
	private static int glow(Daylight light) {
		double low = Math.max(0D, 1D - Math.max(0D, light.height) / 0.55D);
		int green = (int) (232D - 92D * low);
		int blue = (int) (200D - 130D * low);
		return (int) (90D + 110D * low) << 24 | 0xFF0000 | green << 8 | blue;
	}

	private static void body(Gfx gfx, SceneView view, double[] sun, double sign, Gfx.Image image, boolean up, double size, int glow) {
		double depth = 0D;

		for (int i = 0; i < 3; i++) {
			depth += sun[i] * sign * stage.camera.forward[i];
		}

		if (!up || depth < 0.12D) {
			return;
		}

		double[] point = new double[3];
		Camera camera = stage.camera;
		camera.project(camera.x + sun[0] * sign * 1000D, camera.y + sun[1] * sign * 1000D, camera.z + sun[2] * sign * 1000D, point);
		int x = view.left() + (int) Math.round(point[0] * view.width());
		int y = view.top() + (int) Math.round(point[1] * view.height());
		int halo = (int) Math.round(view.height() * size * 6D);
		int edge = (int) Math.round(view.height() * size);
		gfx.image(Gfx.Image.GLOW, x - halo / 2, y - halo / 2, halo, halo, glow);
		gfx.image(image, x - edge / 2, y - edge / 2, edge, edge, 0xFFFFFFFF);
	}

	private static void stars(Gfx gfx, Daylight light, SceneView view, double time, int horizon) {
		double visible = light.stars();

		if (visible < 0.02D) {
			return;
		}

		double seconds = System.nanoTime() / 1.0E9D % 10000D;

		for (int i = 0; i < STARS; i++) {
			double x = (random(i, 1) + time * 0.55D) % 1D;
			double y = Math.pow(random(i, 2), 1.25D);
			double twinkle = 0.72D + 0.28D * Math.sin(seconds * (0.8D + 1.6D * random(i, 3)) + i);
			int alpha = (int) (255D * visible * twinkle * (0.25D + 0.75D * random(i, 4)) * (1D - 0.75D * y));
			int px = view.left() + (int) (x * view.width());
			int py = view.top() + (int) (y * (horizon - view.top()));
			gfx.fill(px, py, px + 1, py + 1, alpha << 24 | (random(i, 5) > 0.7D ? 0xFFE9CF : 0xDCE6FF));
		}
	}

	/** Flache, eckige Wolken wie im Spiel, die langsam über den Himmel ziehen. */
	private static void cloudRows(Gfx gfx, Daylight light, SceneView view, int horizon) {
		double[] way = new double[3];
		int rgb = light.clouds();
		double drift = (System.nanoTime() - BEGIN) / 1.0E9D * 1.1D;
		int step = 2;

		for (int row = Math.max(0, view.top()); row < horizon; row++) {
			double imageY = (row + 0.5D - view.top()) / view.height();
			stage.camera.direction(0.5D, imageY, way);

			if (way[1] < 0.035D) {
				break;
			}

			int begin = -1;
			int alpha = (int) (150D * Math.exp(-CLOUD_HEIGHT / way[1] / 620D));

			for (int column = 0; column <= view.width(); column += step) {
				boolean cloud = false;

				if (column < view.width()) {
					stage.camera.direction((column + 0.5D) / view.width(), imageY, way);
					double far = CLOUD_HEIGHT / Math.max(0.01D, way[1]);
					int x = Math.floorMod((int) Math.floor((way[0] * far + drift) / CLOUD_CELL), CLOUD_GRID);
					int z = Math.floorMod((int) Math.floor(way[2] * far / CLOUD_CELL), CLOUD_GRID);
					cloud = CLOUDS[z * CLOUD_GRID + x];
				}

				if (cloud && begin < 0) {
					begin = column;
				} else if (!cloud && begin >= 0) {
					gfx.fill(view.left() + begin, row, view.left() + column, row + 1, alpha << 24 | rgb);
					begin = -1;
				}
			}
		}
	}

	private static boolean[] clouds() {
		boolean[] grid = new boolean[CLOUD_GRID * CLOUD_GRID];

		for (int z = 0; z < CLOUD_GRID; z++) {
			for (int x = 0; x < CLOUD_GRID; x++) {
				grid[z * CLOUD_GRID + x] = noise(x, z, 8) * 0.68D + noise(x, z, 3) * 0.32D > 0.56D;
			}
		}

		return grid;
	}

	/** Weiches Zufallsmuster, das sich am Rand nahtlos wiederholt. */
	private static double noise(int x, int z, int size) {
		int cells = CLOUD_GRID / size;
		int cx = x / size;
		int cz = z / size;
		double tx = x % size / (double) size;
		double tz = z % size / (double) size;
		double a = corner(cx, cz, cells, size) * (1D - tx) + corner(cx + 1, cz, cells, size) * tx;
		double b = corner(cx, cz + 1, cells, size) * (1D - tx) + corner(cx + 1, cz + 1, cells, size) * tx;
		return a * (1D - tz) + b * tz;
	}

	private static double corner(int x, int z, int cells, int salt) {
		return random(x % cells + z % cells * 131, salt + 20);
	}

	private static double random(int index, int salt) {
		int hash = index * 374761393 + salt * 668265263;
		hash = (hash ^ hash >>> 13) * 1274126177;
		return ((hash ^ hash >>> 16) & 0xFFFF) / 65536D;
	}

	// ---- Laden ----

	private static void order(Picture picture) {
		int slot = picture.frame % 2;

		if (picture.equals(ordered[slot])) {
			return;
		}

		ordered[slot] = picture;
		WORK.execute(() -> guard(() -> {
			if (!picture.stage.equals(wanted)) {
				return;
			}

			Stage loaded = new Stage(picture.stage);
			BufferedImage image = land(loaded, picture.frame);
			publish(LAND[slot], image, () -> {
				ready[slot] = picture;

				if (stage == null || !stage.name.equals(loaded.name)) {
					stage = loaded;
					walker = new Walker(loaded);
					since = System.nanoTime();
				}
			});
		}));
	}

	/** Landschaft mit durchsichtigem Himmel. */
	private static BufferedImage land(Stage from, int frame) throws IOException {
		BufferedImage picture = read(from, frame + ".jpg");
		int width = picture.getWidth();
		int height = picture.getHeight();

		if (!from.name.equals(maskOf)) {
			BufferedImage shape = read(from, "mask.png");
			int[] samples = shape.getRaster().getSamples(0, 0, width, height, 0, (int[]) null);
			mask = new byte[samples.length];

			for (int i = 0; i < samples.length; i++) {
				mask[i] = (byte) samples[i];
			}

			maskOf = from.name;
		}

		int[] pixels = picture.getRGB(0, 0, width, height, null, 0, width);

		for (int i = 0; i < pixels.length; i++) {
			pixels[i] = pixels[i] & 0xFFFFFF | mask[i] << 24;
		}

		BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		image.setRGB(0, 0, width, height, pixels, 0, width);
		return image;
	}

	private static BufferedImage read(Stage from, String file) throws IOException {
		try (InputStream in = from.open(file)) {
			return ImageIO.read(in);
		}
	}

	/** Zeichnet das Vorschaubild einer Welt. {@code false}, solange es noch nicht fertig ist. */
	public static boolean card(Gfx gfx, Gfx.Image image, String name, int left, int top, int width, int height) {
		int scale = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
		Card card = new Card(name, width * scale, height * scale);

		if (!card.equals(CARDS.get(image))) {
			CARDS.put(image, card);
			WORK.execute(() -> guard(() -> publish(image, shrink(read(new Stage(name), PREVIEW + ".jpg"), card.width, card.height, 5D * scale), () -> CARDS_READY.put(image, card))));
		}

		if (!card.equals(CARDS_READY.get(image))) {
			return false;
		}

		gfx.image(image, left, top, width, height);
		return true;
	}

	/** Verkleinert ein Bild, mit runden Ecken und unten einem dunklen Verlauf für den Namen. */
	private static BufferedImage shrink(BufferedImage picture, int width, int height, double radius) {
		BufferedImage card = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
		double scale = Math.min(picture.getWidth() / (double) width, picture.getHeight() / (double) height);
		double startX = (picture.getWidth() - width * scale) / 2D;
		double startY = (picture.getHeight() - height * scale) / 2D;

		for (int y = 0; y < height; y++) {
			double dark = 0.78D * Math.max(0D, Math.min(1D, (y / (double) height - 0.35D) / 0.55D));

			for (int x = 0; x < width; x++) {
				double red = 0D;
				double green = 0D;
				double blue = 0D;

				for (int i = 0; i < 16; i++) {
					int pixel = picture.getRGB((int) (startX + (x + (i % 4 + 0.5D) / 4D) * scale), (int) (startY + (y + (i / 4 + 0.5D) / 4D) * scale));
					red += pixel >> 16 & 255;
					green += pixel >> 8 & 255;
					blue += pixel & 255;
				}

				double cornerX = Math.max(0D, Math.max(radius - x - 0.5D, x + 0.5D - width + radius));
				double cornerY = Math.max(0D, Math.max(radius - y - 0.5D, y + 0.5D - height + radius));
				double edge = Math.max(0D, Math.min(1D, radius + 0.5D - Math.sqrt(cornerX * cornerX + cornerY * cornerY)));
				card.setRGB(x, y, (int) Math.round(255D * edge) << 24 | (int) (red / 16D * (1D - dark) + 9D * dark) << 16
						| (int) (green / 16D * (1D - dark) + 12D * dark) << 8 | (int) (blue / 16D * (1D - dark) + 19D * dark));
			}
		}

		return card;
	}

	private interface Task {
		void run() throws IOException;
	}

	/** Geht etwas schief, bleibt einfach der schlichte Hintergrund. Das Menü selbst darf daran nie scheitern. */
	private static void guard(Task task) {
		try {
			task.run();
		} catch (IOException | RuntimeException | OutOfMemoryError | LinkageError e) {
			System.err.println("[Navira Menus] Hintergrund nicht geladen: " + e);
		}
	}

	/** Übergibt ein Bild an die Grafikkarte. Das geht nur im Hauptthread von Minecraft. */
	private static void publish(Gfx.Image target, BufferedImage image, Runnable done) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream(1 << 20);
		ImageIO.write(image, "png", out);
		// Als Datenstrom, weil ältere Versionen sonst nur sehr kleine Bilder annehmen.
		NativeImage pixels = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
		Minecraft.getInstance().execute(() -> {
			Compat.register(target, pixels);
			done.run();
		});
	}

	// ---- Spielfigur ----

	/** Lage der Figur auf dem Bildschirm: Füße waagerecht und senkrecht, dazu die Größe eines Blocks und ihr Licht. */
	public record Spot(double x, double y, double ground, double block, int tint) {
	}

	/** {@code null}, solange nichts geladen ist. */
	public static Walker walker() {
		return walker;
	}

	public static Spot spot(int width, int height) {
		SceneView view = SceneView.cover(width, height);
		double[] point = new double[3];
		stage.camera.project(walker.x(), walker.ground(), walker.z(), point);
		double ground = point[1];
		stage.camera.project(walker.x(), walker.y(), walker.z(), point);
		return new Spot(view.left() + point[0] * view.width(), view.top() + point[1] * view.height(), view.top() + ground * view.height(),
				stage.camera.block(point[2]) * view.height(), new Daylight(time()).figure());
	}
}
