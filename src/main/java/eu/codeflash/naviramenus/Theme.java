package eu.codeflash.naviramenus;

import java.util.Locale;
import java.util.Map;
import java.util.Properties;

import eu.codeflash.naviracore.NaviraCore;
import eu.codeflash.naviracore.SettingsFile;
import net.minecraft.client.Minecraft;

/** Farbe, Hintergrundbild und Stimmung der Menüs. Mit VANILLA hält sich die Mod überall heraus. */
public enum Theme {
	WINTER(0xFF2F6FED, 0xFF3D7DFA, 0xFF5B93FF, Drift.SNOW, 0xEEF2FA),
	AUTUMN(0xFFD9502E, 0xFFE8623F, 0xFFFF9064, Drift.LEAVES, 0xE8763A),
	BAMBOO(0xFF2F9246, 0xFF3BA554, 0xFF6BD583, Drift.RISE, 0xD6F27A),
	CORAL(0xFF8A4FE0, 0xFF9A62EE, 0xFFBE94FF, Drift.RISE, 0xBFE6FF),
	CITY(0xFF128A9C, 0xFF1A9EB2, 0xFF4FD6E8, Drift.RISE, 0x58E0F0),
	VANILLA(0xFF8B8B8B, 0xFF8B8B8B, 0xFFFFFFFF, Drift.SNOW, 0xFFFFFF);

	/** Wie sich die Teilchen bewegen. */
	enum Drift {
		SNOW, LEAVES, RISE
	}

	private static final SettingsFile DESIGN = NaviraCore.design();
	private static final int CHECK_TICKS = 40;

	private static int ticks;
	private static Theme current = WINTER;
	/** Das letzte eigene Design, damit man aus Vanilla dorthin zurückkommt. */
	private static Theme colored = WINTER;

	final String key = name().toLowerCase(Locale.ROOT);
	final int accent;
	final int hover;
	final int bright;
	final Drift drift;
	final int particle;

	Theme(int accent, int hover, int bright, Drift drift, int particle) {
		this.accent = accent;
		this.hover = hover;
		this.bright = bright;
		this.drift = drift;
		this.particle = particle;
	}

	static Theme current() {
		return current;
	}

	static Theme colored() {
		return colored;
	}

	/** Ob alles aussehen soll wie ohne die Mod. */
	public static boolean vanilla() {
		return current == VANILLA;
	}

	/** Das Design teilen sich alle Navira-Mods und der Launcher, nur VANILLA gilt allein für die Menüs. */
	static void load(Properties before) {
		String name = "vanilla".equals(before.getProperty("theme")) ? before.getProperty("theme_before") : before.getProperty("theme");
		colored = find(DESIGN.text("theme", ""), find(name, WINTER));

		if (colored == VANILLA) {
			colored = WINTER;
		}

		current = Settings.SHARED.flag("vanilla", "vanilla".equals(before.getProperty("theme"))) ? VANILLA : colored;
	}

	static void save() {
		Settings.SHARED.put(Map.of("vanilla", vanilla()));

		if (!colored.key.equals(DESIGN.text("theme", WINTER.key))) {
			DESIGN.put(Map.of("theme", colored.key));
		}
	}

	/** Fragt alle zwei Sekunden, ob der Launcher, eine andere Mod oder Instanz etwas geändert hat. Mitten im Spiel nie. */
	static void tick(Minecraft client) {
		if (++ticks < CHECK_TICKS || client.level != null) {
			return;
		}

		ticks = 0;

		if (DESIGN.refresh() | Settings.SHARED.refresh()) {
			Settings.load();
			Pack.apply();
		}
	}

	private static Theme find(String name, Theme fallback) {
		for (Theme theme : values()) {
			if (theme.key.equals(name)) {
				return theme;
			}
		}

		return fallback;
	}

	/** Farben wechseln sofort. Von und zu Vanilla lädt Minecraft einmal die Texturen neu. */
	static void select(Theme theme) {
		boolean switched = (theme == VANILLA) != vanilla();
		current = theme;

		if (theme != VANILLA) {
			colored = theme;
		}

		save();

		if (switched) {
			Minecraft client = Minecraft.getInstance();
			client.execute(() -> {
				// Zurück zum Menü davor, das sich dabei neu aufbaut.
				if (Compat.screen(client) != null) {
					Compat.screen(client).onClose();
				}

				Pack.apply();
			});
		}
	}

	/** Für den Knopf, der in den Optionen von Minecraft zurückführt. */
	public static void restore() {
		select(colored);
	}

	/** Farbe, mit der eine weiß gezeichnete Fläche eingefärbt wird. */
	static int tint(String sprite) {
		return switch (sprite) {
			case "primary", "tag", "bar_fill", "track_fill", "switch_on" -> current.accent;
			case "primary_hover" -> current.hover;
			case "ring_on" -> current.bright;
			default -> 0xFFFFFFFF;
		};
	}

	String background() {
		return this == WINTER ? Gfx.Image.BACKGROUND.path : "textures/gui/background_" + this.key + ".png";
	}
}
