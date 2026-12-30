package eu.codeflash.naviramenus.map;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.imageio.ImageIO;

import com.mojang.blaze3d.platform.NativeImage;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.Gfx;
import net.minecraft.client.Minecraft;

/** Die gewählte Welt als Hintergrund des Menüs. Gelesen und gezeichnet wird im Hintergrund, damit das Menü nie stockt. */
public final class WorldMap {
	/** Kantenlänge des Ausschnitts in Blöcken. */
	private static final int SIZE = 160;
	private static final int MAX_PIXELS = 2_400_000;
	private static final double FADE_SECONDS = 0.6D;
	private static final ExecutorService WORK = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Navira Karte");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY + 1);
		return thread;
	});

	/** Was gezeigt werden soll. {@code folder} ist der Speicherstand oder {@code null} für die Beispiellandschaft. */
	public record Place(String id, long version, Path folder) {
	}

	/** Größe in Bildpunkten und in Einheiten der Oberfläche. */
	private record Job(Place place, int width, int height, int gridX, int gridY) {
	}

	private record Shown(Place place, Scene scene, Walker walker, long since) {
	}

	/** Bilder von dem, was vor der Figur steht, samt ihrer Lage in Anteilen des Bildschirms. */
	private record Foreground(Scene scene, double left, double top, double right, double bottom) {
	}

	/** Nur vom Hintergrund-Thread benutzt. */
	private static final Map<Place, Scene> SCENES = new LinkedHashMap<>(8, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Place, Scene> eldest) {
			return size() > 4;
		}
	};
	private static final Map<Gfx.Image, Job> CARDS = new ConcurrentHashMap<>();
	private static final Map<Gfx.Image, Place> READY = new ConcurrentHashMap<>();
	private static volatile Job wanted;
	private static Shown shown;
	private static Foreground foreground;

	private WorldMap() {
	}

	/** Bestellt das Hintergrundbild, falls es noch fehlt. */
	public static void request(Place place) {
		var window = Minecraft.getInstance().getWindow();
		int width = Math.max(16, window.getWidth());
		int height = Math.max(16, window.getHeight());
		double shrink = Math.min(1D, Math.sqrt(MAX_PIXELS / ((double) width * height)));
		Job job = new Job(place, (int) (width * shrink), (int) (height * shrink), window.getGuiScaledWidth(), window.getGuiScaledHeight());

		if (!job.equals(wanted)) {
			wanted = job;
			WORK.execute(() -> draw(job));
		}
	}

	/** Füllt den Bildschirm mit der Welt. {@code false}: Es gibt noch kein Bild. */
	public static boolean paint(Gfx gfx, int width, int height) {
		Shown now = shown;

		if (now == null) {
			return false;
		}

		gfx.image(Gfx.Image.MAP, 0, 0, width, height);
		double dark = 1D - Math.min(1D, (System.nanoTime() - now.since) / 1.0E9D / FADE_SECONDS);

		if (dark > 0D) {
			gfx.fill(0, 0, width, height, (int) Math.round(255D * dark * dark) << 24 | 0x0B0E14);
		}

		return true;
	}

	/** Zeichnet das Vorschaubild einer Welt. {@code false}, solange es noch nicht fertig ist. */
	public static boolean card(Gfx gfx, Gfx.Image image, Place place, int left, int top, int width, int height) {
		int scale = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
		Job job = new Job(place, width * scale, height * scale, width, height);

		if (!job.equals(CARDS.get(image))) {
			CARDS.put(image, job);
			WORK.execute(() -> {
				if (job.equals(CARDS.get(image))) {
					guard(() -> publish(image, round(scene(place).render(job.width, job.height, 4, () -> false), 5D * scale), () -> READY.put(image, place)));
				}
			});
		}

		if (!place.equals(READY.get(image))) {
			return false;
		}

		gfx.image(image, left, top, width, height);
		return true;
	}

	/** Runde Ecken und unten ein dunkler Verlauf für den Namen. */
	private static BufferedImage round(BufferedImage picture, double radius) {
		int width = picture.getWidth();
		int height = picture.getHeight();
		BufferedImage card = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);

		for (int y = 0; y < height; y++) {
			double dark = 0.78D * Math.max(0D, Math.min(1D, (y / (double) height - 0.35D) / 0.55D));

			for (int x = 0; x < width; x++) {
				int pixel = picture.getRGB(x, y);
				double cornerX = Math.max(0D, Math.max(radius - x - 0.5D, x + 0.5D - width + radius));
				double cornerY = Math.max(0D, Math.max(radius - y - 0.5D, y + 0.5D - height + radius));
				double edge = Math.max(0D, Math.min(1D, radius + 0.5D - Math.sqrt(cornerX * cornerX + cornerY * cornerY)));
				int red = (int) ((pixel >> 16 & 255) * (1D - dark) + 9D * dark);
				int green = (int) ((pixel >> 8 & 255) * (1D - dark) + 12D * dark);
				int blue = (int) ((pixel & 255) * (1D - dark) + 19D * dark);
				card.setRGB(x, y, (int) Math.round(255D * edge) << 24 | red << 16 | green << 8 | blue);
			}
		}

		return card;
	}

	private static void draw(Job job) {
		guard(() -> {
			if (!job.equals(wanted)) {
				return;
			}

			Scene scene = scene(job.place);
			Walker walker = new Walker(scene);
			long[] since = { 0L };

			// Erst ein grobes Bild, damit sofort etwas zu sehen ist, dann das feine.
			for (int step = 0; step < 2; step++) {
				boolean fine = step == 1;
				BufferedImage image = scene.render(fine ? job.width : job.width / 3, fine ? job.height : job.height / 3, fine ? 4 : 1, () -> !job.equals(wanted));

				if (image == null) {
					return;
				}

				publish(Gfx.Image.MAP, image, () -> {
					if (since[0] == 0L) {
						// Bei gleicher Welt, etwa nach einer neuen Fenstergröße, läuft die Figur einfach weiter.
						boolean same = shown != null && shown.scene == scene;
						since[0] = same ? shown.since : System.nanoTime();
						shown = new Shown(job.place, scene, same ? shown.walker : walker, since[0]);
					}
				});
			}

			if (walker.possible()) {
				foreground(job, scene);
			}
		});
	}

	private static int snap(double part, int pixels, int grid, int extra) {
		return (int) Math.round(Math.min(grid, Math.floor(part * grid) + extra) * pixels / grid);
	}

	private static void foreground(Job job, Scene scene) throws IOException {
		double[] stage = scene.stage();
		// Auf dem Raster der Oberfläche, damit die Ebenen genau über dem Bild liegen.
		int left = snap(stage[0], job.width, job.gridX, 0);
		int top = snap(stage[1], job.height, job.gridY, 0);
		int right = snap(stage[2], job.width, job.gridX, 1);
		int bottom = snap(stage[3], job.height, job.gridY, 1);
		BufferedImage[] images = scene.foreground(job.width, job.height, left, top, right, bottom, () -> !job.equals(wanted));

		if (images == null) {
			return;
		}

		Foreground next = new Foreground(scene, left / (double) job.width, top / (double) job.height, right / (double) job.width, bottom / (double) job.height);

		for (int layer = 0; layer < images.length; layer++) {
			boolean last = layer == images.length - 1;
			publish(Gfx.Image.values()[Gfx.Image.FRONT_0.ordinal() + layer], images[layer], () -> foreground = last ? next : null);
		}
	}

	/** Zeichnet Gras, Zäune und anderes, was näher an der Kamera steht als die Figur, über sie. */
	public static void paintFront(Gfx gfx, int width, int height) {
		Foreground now = foreground;

		if (now == null || shown == null || now.scene != shown.scene) {
			return;
		}

		double[] point = new double[3];
		now.scene.project(shown.walker.x(), shown.walker.y(), shown.walker.z(), point);
		int layer = Scene.layer(point[2]);

		if (layer >= 0) {
			int left = (int) Math.round(now.left * width);
			int top = (int) Math.round(now.top * height);
			gfx.image(Gfx.Image.values()[Gfx.Image.FRONT_0.ordinal() + layer], left, top, (int) Math.round(now.right * width) - left, (int) Math.round(now.bottom * height) - top);
		}
	}

	private static Scene scene(Place place) {
		Scene known = SCENES.get(place);

		if (known != null) {
			return known;
		}

		Terrain terrain = null;

		if (place.folder != null) {
			try {
				terrain = WorldReader.read(place.folder, SIZE);
			} catch (IOException | RuntimeException e) {
				System.err.println("[Navira Menus] Welt " + place.id + " nicht lesbar: " + e);
			}
		}

		if (terrain == null) {
			terrain = Scenery.create(SIZE, place.id.hashCode());
		}

		Scene scene = new Scene(terrain, new BlockModels(Compat::vanilla));
		SCENES.put(place, scene);
		return scene;
	}

	private interface Task {
		void run() throws IOException;
	}

	/** Geht etwas schief, bleibt einfach der normale Hintergrund. Das Menü selbst darf daran nie scheitern. */
	private static void guard(Task task) {
		try {
			task.run();
		} catch (IOException | RuntimeException | OutOfMemoryError | LinkageError e) {
			System.err.println("[Navira Menus] Hintergrund nicht gezeichnet: " + e);
		}
	}

	/** Übergibt ein Bild an die Grafikkarte. Das geht nur im Hauptthread von Minecraft. */
	private static void publish(Gfx.Image target, BufferedImage image, Runnable done) throws IOException {
		ByteArrayOutputStream out = new ByteArrayOutputStream();
		ImageIO.write(image, "png", out);
		// Als Datenstrom, weil ältere Versionen sonst nur sehr kleine Bilder annehmen.
		NativeImage pixels = NativeImage.read(new ByteArrayInputStream(out.toByteArray()));
		Minecraft.getInstance().execute(() -> {
			Compat.register(target, pixels);
			done.run();
		});
	}

	// ---- Spielfigur ----

	/** Lage der Figur auf dem Bildschirm: Füße waagerecht und senkrecht, dazu die Größe eines Blocks. */
	public record Spot(double x, double y, double ground, double block) {
	}

	/** {@code null}, wenn es noch kein Bild oder hier keinen Platz zum Laufen gibt. */
	public static Walker walker() {
		return shown != null && shown.walker.possible() ? shown.walker : null;
	}

	public static Spot spot(int width, int height) {
		Scene scene = shown.scene;
		Walker walker = shown.walker;
		double[] point = new double[3];
		scene.project(walker.x(), walker.ground(), walker.z(), point);
		double ground = point[1];
		scene.project(walker.x(), walker.y(), walker.z(), point);
		// Das Bild füllt jede Form. Bei anderen Seitenverhältnissen fällt an zwei Rändern etwas weg.
		double wide = Math.min(1D, width / (double) height / (16D / 9D));
		double high = Math.min(1D, 16D / 9D * height / width);
		return new Spot(((point[0] - 0.5D) / wide + 0.5D) * width, ((point[1] - 0.5D) / high + 0.5D) * height, ((ground - 0.5D) / high + 0.5D) * height,
				Scene.block(point[2]) / high * height);
	}
}
