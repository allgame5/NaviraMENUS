package eu.codeflash.naviramenus.stage;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Eine der mitgelieferten 3D-Welten: Kamera, begehbarer Boden und die feste Runde der Figur. Berechnet mit werkzeug/kulissen. */
public final class Stage {
	public static final List<String> NAMES = List.of("insel", "koth", "mesa", "kitmap");

	/** Wegpunkt. An manchen bleibt die Figur stehen. */
	record Point(double x, double z, boolean stop) {
	}

	final String name;
	final Camera camera;
	final List<Point> way = new ArrayList<>();
	private final Map<Long, Double> floors = new HashMap<>();

	Stage(String name) throws IOException {
		this.name = name;
		Camera found = null;

		try (BufferedReader in = new BufferedReader(new InputStreamReader(open("stage.txt"), StandardCharsets.UTF_8))) {
			for (String line = in.readLine(); line != null; line = in.readLine()) {
				String[] parts = line.split(" ");
				double[] n = new double[parts.length - 1];

				for (int i = 0; i < n.length; i++) {
					n[i] = Double.parseDouble(parts[i + 1]);
				}

				switch (parts[0]) {
					case "camera" -> found = new Camera(n[0], n[1], n[2], n[3], n[4], n[5]);
					case "floor" -> this.floors.put(key((int) n[0], (int) n[1]), n[2]);
					case "stop" -> this.way.add(new Point(n[0], n[1], true));
					case "walk" -> this.way.add(new Point(n[0], n[1], false));
					default -> { }
				}
			}
		}

		this.camera = found;
	}

	private static long key(int x, int z) {
		return (long) x << 32 | z & 0xFFFFFFFFL;
	}

	InputStream open(String file) throws IOException {
		InputStream in = Stage.class.getResourceAsStream("/assets/naviramenus/stages/" + this.name + "/" + file);

		if (in == null) {
			throw new IOException(this.name + "/" + file + " fehlt");
		}

		return in;
	}

	/** Höhe des Bodens oder {@code fallback}, wo die Figur nichts zu suchen hat. */
	double floor(double x, double z, double fallback) {
		return this.floors.getOrDefault(key((int) Math.floor(x), (int) Math.floor(z)), fallback);
	}
}
