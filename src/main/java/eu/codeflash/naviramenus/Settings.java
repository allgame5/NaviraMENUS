package eu.codeflash.naviramenus;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;

import net.fabricmc.loader.api.FabricLoader;

/** Schalter, die sofort wirken. Gespeichert in config/naviramenus.properties; anfangs ist alles an. */
public enum Settings {
	PARTICLES, PLAYER, ANIMATIONS, MOTION, SOUNDS, HOVER, FONT;

	public final String key = name().toLowerCase(Locale.ROOT);
	public final String title = "naviramenus.setting." + this.key;

	private boolean on = true;

	public boolean on() {
		return this.on;
	}

	public void set(boolean on) {
		this.on = on;
	}

	private static Path file() {
		return FabricLoader.getInstance().getConfigDir().resolve("naviramenus.properties");
	}

	public static void load() {
		if (!Files.isRegularFile(file())) {
			return;
		}

		Properties properties = new Properties();

		try (Reader reader = Files.newBufferedReader(file())) {
			properties.load(reader);
		} catch (IOException | IllegalArgumentException e) {
			System.err.println("[Navira Menus] Einstellungen nicht lesbar, alles bleibt an: " + e);
			return;
		}

		Theme.load(properties.getProperty("theme"), properties.getProperty("theme_before"));

		for (Settings setting : values()) {
			setting.on = !"false".equals(properties.getProperty(setting.key));
		}
	}

	public static void save() {
		Properties properties = new Properties();
		properties.setProperty("theme", Theme.current().key);
		properties.setProperty("theme_before", Theme.colored().key);

		for (Settings setting : values()) {
			properties.setProperty(setting.key, Boolean.toString(setting.on));
		}

		try {
			Files.createDirectories(file().getParent());

			try (Writer writer = Files.newBufferedWriter(file())) {
				properties.store(writer, "Navira Menus");
			}
		} catch (IOException e) {
			System.err.println("[Navira Menus] Einstellungen nicht gespeichert: " + e);
		}
	}
}
