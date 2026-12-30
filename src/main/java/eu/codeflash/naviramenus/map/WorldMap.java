package eu.codeflash.naviramenus.map;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Supplier;

import javax.imageio.ImageIO;

import com.mojang.blaze3d.platform.NativeImage;

import eu.codeflash.naviramenus.Compat;
import eu.codeflash.naviramenus.Gfx;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;

/** Die 3D-Karten der Startseite. Gelesen und gezeichnet wird im Hintergrund, damit das Menü nie stockt. */
public final class WorldMap {
	/** Kantenlänge des Ausschnitts in Blöcken. */
	private static final int SIZE = 22;
	private static final int MAX_PIXELS = 1500;
	private static final double RISE_SECONDS = 0.45D;
	private static final ExecutorService WORK = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Navira Karte");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY + 1);
		return thread;
	});

	/** Was gezeigt werden soll. {@code folder} ist der Speicherstand oder {@code null} für die Beispiellandschaft. */
	public record Place(String id, long version, Path folder) {
	}

	/** Eine fertige Karte samt ihrer Lage auf dem Bildschirm. */
	private record Shown(MapModel model, Walker walker, int width, int height, long since) {
	}

	private record Job(Place place, int width, int height, int scale) {
	}

	/** Nur vom Hintergrund-Thread benutzt. */
	private static final Map<Place, MapModel> MODELS = new LinkedHashMap<>(16, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Place, MapModel> eldest) {
			return size() > 6;
		}
	};
	private static final Map<Gfx.Image, Job> CARDS = new ConcurrentHashMap<>();
	private static final Map<Gfx.Image, Place> READY = new HashMap<>();
	private static volatile Job wanted;
	private static Shown shown;
	private static int x;
	private static int y;

	private WorldMap() {
	}

	/** Zeichnet die Karte mittig in den Bereich und bestellt sie, falls sie noch fehlt. {@code false}: Es gibt noch keine. */
	public static boolean paint(Gfx gfx, Place place, int left, int top, int width, int height) {
		int scale = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
		Job job = new Job(place, width, height, scale);

		if (!job.equals(wanted)) {
			wanted = job;
			WORK.execute(() -> draw(job));
		}

		if (shown == null) {
			return false;
		}

		// Neue Karten gleiten kurz nach oben an ihren Platz.
		double time = Math.min(1D, (System.nanoTime() - shown.since) / 1.0E9D / RISE_SECONDS);
		int rise = (int) Math.round(10D * Math.pow(1D - time, 3D));
		x = left + (width - shown.width) / 2;
		y = top + (height - shown.height) / 2 + rise;
		gfx.image(Gfx.Image.SHADOW, x - shown.width / 16, y + shown.height * 9 / 16, shown.width * 9 / 8, shown.height * 5 / 8);
		gfx.image(Gfx.Image.MAP, x, y, shown.width, shown.height);
		return true;
	}

	/** Zeichnet das Vorschaubild einer Karte. {@code false}, solange es noch nicht fertig ist. */
	public static boolean card(Gfx gfx, Gfx.Image image, Place place, int left, int top, int width, int height) {
		int scale = Math.max(1, (int) Math.round(Minecraft.getInstance().getWindow().getGuiScale()));
		Job job = new Job(place, width, height, scale);

		if (!job.equals(CARDS.get(image))) {
			CARDS.put(image, job);
			WORK.execute(() -> {
				if (job.equals(CARDS.get(image))) {
					publish(image, model(place).card(width * scale, height * scale, 5D * scale), () -> READY.put(image, place));
				}
			});
		}

		if (!place.equals(READY.get(image))) {
			return false;
		}

		gfx.image(image, left, top, width, height);
		return true;
	}

	private static void draw(Job job) {
		if (!job.equals(wanted)) {
			return;
		}

		MapModel model = model(job.place);
		double block = Math.min(job.width / model.width(), job.height / model.height());
		int width = Math.max(1, (int) Math.round(model.width() * block));
		int height = Math.max(1, (int) Math.round(model.height() * block));
		int scale = Math.max(1, Math.min(job.scale, MAX_PIXELS / width));
		BufferedImage image = model.render(width * scale, height * scale);
		Walker walker = new Walker(model);
		publish(Gfx.Image.MAP, image, () -> shown = new Shown(model, walker, width, height, System.nanoTime()));
	}

	private static MapModel model(Place place) {
		MapModel known = MODELS.get(place);

		if (known != null) {
			return known;
		}

		Terrain terrain = null;

		if (place.folder != null) {
			try {
				terrain = WorldReader.read(place.folder, SIZE);
			} catch (IOException | RuntimeException e) {
				System.err.println("[Navira Menus] Karte von " + place.id + " nicht lesbar: " + e);
			}
		}

		if (terrain == null) {
			terrain = Scenery.create(SIZE, place.id.hashCode());
		}

		MapModel model = new MapModel(terrain, new BlockModels(Compat::vanilla, terrain.biome));
		MODELS.put(place, model);
		return model;
	}

	/** Übergibt ein Bild an die Grafikkarte. Das geht nur im Hauptthread von Minecraft. */
	private static void publish(Gfx.Image target, BufferedImage image, Runnable done) {
		try {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			ImageIO.write(image, "png", out);
			NativeImage pixels = NativeImage.read(out.toByteArray());
			Minecraft.getInstance().execute(() -> {
				Compat.register(target, texture(pixels));
				done.run();
			});
		} catch (IOException | RuntimeException e) {
			System.err.println("[Navira Menus] Karte nicht gezeichnet: " + e);
		}
	}

	/** Ab 1.21.5 möchte der Konstruktor zusätzlich einen Namen. */
	private static DynamicTexture texture(NativeImage pixels) {
		try {
			for (Constructor<?> constructor : DynamicTexture.class.getConstructors()) {
				Class<?>[] types = constructor.getParameterTypes();

				if (types.length == 1 && types[0] == NativeImage.class) {
					return (DynamicTexture) constructor.newInstance(pixels);
				}

				if (types.length == 2 && types[0] == Supplier.class && types[1] == NativeImage.class) {
					return (DynamicTexture) constructor.newInstance((Supplier<String>) () -> "Navira Karte", pixels);
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}

		throw new IllegalStateException("DynamicTexture ist unbekannt");
	}

	// ---- Spielfigur auf der Karte ----

	/** {@code null}, wenn es keine Karte oder keinen Weg gibt. */
	public static Walker walker() {
		return shown != null && shown.walker.possible() ? shown.walker : null;
	}

	/** Größe eines Blocks auf dem Bildschirm. */
	public static double block() {
		return shown.width / shown.model.width();
	}

	/** Stelle der Füße auf dem Bildschirm. */
	public static double feetX() {
		return x + shown.width * shown.model.imageX(shown.walker.x(), shown.walker.z());
	}

	public static double feetY() {
		return y + shown.height * shown.model.imageY(shown.walker.x(), shown.walker.y(), shown.walker.z());
	}

	public static double groundY() {
		return y + shown.height * shown.model.imageY(shown.walker.x(), shown.walker.ground(), shown.walker.z());
	}

	public static float pitch() {
		return (float) MapModel.pitch();
	}
}
