package eu.codeflash.naviramenus;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import net.minecraft.client.Options;

/**
 * Stellt die Grafik von Minecraft mit einem Klick auf möglichst viele Bilder pro Sekunde und wieder zurück.
 * Gilt nur für diese Instanz; die Werte von vorher stehen in einer Datei, solange der Schub an ist.
 */
final class Boost {
	private static final int DISTANCE = 8;
	private static final int SIMULATION = 5;
	private static final int UNLIMITED = 260;

	/** Eine Einstellung von Minecraft, ihr sparsamer Wert und wie man sie aus Text zurückliest. */
	private record Entry<T>(String key, OptionInstance<T> option, UnaryOperator<T> fast, Function<String, T> read) {
		void on(Properties before) {
			T now = this.option.get();
			T next = this.fast.apply(now);

			if (!next.equals(now)) {
				before.setProperty(this.key, text(now));
				before.setProperty(this.key + ".fast", text(next));
				this.option.set(next);
			}
		}

		/** Was inzwischen von Hand geändert wurde, bleibt so. */
		void off(Properties before) {
			String old = before.getProperty(this.key);

			if (old != null && text(this.option.get()).equals(before.getProperty(this.key + ".fast"))) {
				this.option.set(this.read.apply(old));
			}
		}

		private static String text(Object value) {
			return value instanceof Enum<?> constant ? constant.name() : value.toString();
		}
	}

	/** {@code null}: noch nicht nachgesehen. */
	private static Boolean active;

	private Boost() {
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("naviramenus-fps.properties");
	}

	static boolean on() {
		if (active == null) {
			active = Files.isRegularFile(file());
		}

		return active;
	}

	static void set(boolean on) {
		Options options = Minecraft.getInstance().options;
		Properties before = new Properties();

		try {
			if (on) {
				for (Entry<?> entry : entries(options)) {
					entry.on(before);
				}

				Files.createDirectories(file().getParent());

				try (Writer writer = Files.newBufferedWriter(file())) {
					before.store(writer, null);
				}
			} else {
				try (Reader reader = Files.newBufferedReader(file())) {
					before.load(reader);
				}

				for (Entry<?> entry : entries(options)) {
					entry.off(before);
				}

				Files.delete(file());
			}
		} catch (IOException | IllegalArgumentException e) {
			System.err.println("[Navira Menus] FPS-Schub nicht umgestellt: " + e);
		}

		active = null;
		options.save();
	}

	private static List<Entry<?>> entries(Options options) {
		return List.of(
				new Entry<>("vsync", options.enableVsync(), value -> false, Boolean::valueOf),
				new Entry<>("limit", options.framerateLimit(), value -> UNLIMITED, Integer::valueOf),
				new Entry<>("distance", options.renderDistance(), value -> Math.min(value, DISTANCE), Integer::valueOf),
				new Entry<>("simulation", options.simulationDistance(), value -> Math.min(value, SIMULATION), Integer::valueOf),
				new Entry<>("biomes", options.biomeBlendRadius(), value -> Math.min(value, 1), Integer::valueOf),
				new Entry<>("shadows", options.entityShadows(), value -> false, Boolean::valueOf),
				new Entry<>("entities", options.entityDistanceScaling(), value -> Math.min(value, 0.75D), Double::valueOf),
				least("clouds", options.cloudStatus(), 0),
				least("particles", options.particles(), 1));
	}

	/** Auswahl, deren Werte Minecraft nach Aufwand sortiert. {@code step} ist die gewünschte Stufe. */
	private static <E extends Enum<E>> Entry<E> least(String key, OptionInstance<E> option, int step) {
		Class<E> type = option.get().getDeclaringClass();
		// Wolken steigen im Aufwand, Teilchen fallen; wer schon sparsamer ist, bleibt dabei.
		return new Entry<>(key, option, value -> type.getEnumConstants()[step == 0 ? 0 : Math.max(step, value.ordinal())], name -> Enum.valueOf(type, name));
	}
}
