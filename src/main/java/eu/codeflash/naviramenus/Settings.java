package eu.codeflash.naviramenus;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import eu.codeflash.naviracore.NaviraCore;
import eu.codeflash.naviracore.SettingsFile;
import net.fabricmc.loader.api.FabricLoader;

/** Schalter, die sofort wirken; anfangs ist alles an. Über NaviraCORE gelten sie in jeder Instanz. */
public enum Settings {
	PARTICLES, PLAYER, ANIMATIONS, MOTION, SOUNDS, HOVER, FONT, MUSIC, NEWS,
	/** Feinheiten zum Musik-Player. Sie stehen nur in den Optionen unter Musik und Geräusche. */
	MUSIC_TITLE, MUSIC_PAUSE, MUSIC_COVER, MUSIC_PROGRESS;

	public final String key = name().toLowerCase(Locale.ROOT);
	public final String title = "naviramenus.setting." + this.key;

	static final SettingsFile SHARED = NaviraCore.settings("naviramenus");

	private boolean on = true;

	boolean detail() {
		return ordinal() > NEWS.ordinal();
	}

	public boolean on() {
		return this.on;
	}

	public void set(boolean on) {
		this.on = on;
	}

	/** Aus dem gemeinsamen Stand. Beim ersten Mal gelten die bisherigen Einstellungen dieser Instanz für alle. */
	public static void load() {
		boolean first = SHARED.isEmpty();
		Properties before = first ? before() : new Properties();
		Theme.load(before);

		for (Settings setting : values()) {
			setting.on = SHARED.flag(setting.key, !"false".equals(before.getProperty(setting.key)));
		}

		if (first && !before.isEmpty()) {
			save();
			Theme.save();
		}
	}

	/** Bis 5.0 lagen die Einstellungen in jeder Instanz in config/naviramenus.properties. */
	private static Properties before() {
		Properties properties = new Properties();
		Path file = FabricLoader.getInstance().getConfigDir().resolve("naviramenus.properties");

		if (Files.isRegularFile(file)) {
			try (Reader reader = Files.newBufferedReader(file)) {
				properties.load(reader);
			} catch (IOException | IllegalArgumentException e) {
				System.err.println("[Navira Menus] Frühere Einstellungen nicht lesbar: " + e);
			}
		}

		return properties;
	}

	public static void save() {
		Map<String, Boolean> values = new HashMap<>();

		for (Settings setting : values()) {
			values.put(setting.key, setting.on);
		}

		SHARED.put(values);
	}
}
