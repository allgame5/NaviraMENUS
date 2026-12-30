package eu.codeflash.naviramenus.map;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import javax.imageio.ImageIO;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Lädt Blockmodelle und Texturen so, wie das Spiel sie gerade hat, also auch aus Ressourcenpaketen. */
final class BlockModels {
	/** Ein Bild aus Farbwerten. Bei animierten Texturen das erste Bild. */
	static final class Texture {
		final int width;
		final int height;
		final int[] pixels;
		/** Durchschnitt aller sichtbaren Bildpunkte, für weit entfernte Blöcke. */
		final int average;
		/** Anteil der sichtbaren Bildpunkte. */
		final double cover;

		Texture(int width, int height, int[] pixels) {
			this.width = width;
			this.height = height;
			this.pixels = pixels;
			long red = 0;
			long green = 0;
			long blue = 0;
			int count = 0;

			for (int pixel : pixels) {
				if (pixel >>> 24 > 127) {
					red += pixel >> 16 & 255;
					green += pixel >> 8 & 255;
					blue += pixel & 255;
					count++;
				}
			}

			this.average = count == 0 ? 0 : (int) (red / count) << 16 | (int) (green / count) << 8 | (int) (blue / count);
			this.cover = count / (double) Math.max(1, pixels.length);
		}

		int at(double u, double v) {
			int x = Math.max(0, Math.min(this.width - 1, (int) (u * this.width)));
			int y = Math.max(0, Math.min(this.height - 1, (int) (v * this.height)));
			return this.pixels[y * this.width + x];
		}
	}

	/** Viereck im Block: Ecke, zwei Kanten und die Texturkoordinaten der Ecken. */
	static final class Quad {
		double ox, oy, oz;
		double ax, ay, az;
		double bx, by, bz;
		double nx, ny, nz;
		/** u = u0 + s * us + t * ut, ebenso v. */
		double u0, us, ut, v0, vs, vt;
		Texture texture;
		int tint = 0xFFFFFF;
		boolean shade = true;
		boolean fluid;
		/** Achse der Fläche, wenn sie genau am Blockrand liegt: 0 bis 5, sonst -1. */
		int side = -1;
	}

	static final class Shape {
		final List<Quad> quads = new ArrayList<>();
		boolean full;
		boolean glows;
		boolean water;
		/** Hält eine Figur auf, auch wenn man nicht darauf stehen kann, etwa Zäune. */
		boolean blocks;
		/** Höhe, auf der man stehen kann, oder -1. */
		double top = -1D;
		String name = "";
	}

	private static final double[][] NORMALS = { { 0, -1, 0 }, { 0, 1, 0 }, { 0, 0, -1 }, { 0, 0, 1 }, { -1, 0, 0 }, { 1, 0, 0 } };
	private static final String[] SIDES = { "down", "up", "north", "south", "west", "east" };
	/** So hoch steht Wasser, über dem kein weiteres ist. */
	static final double SURFACE = 14.2D / 16D;
	private static final Texture MISSING = new Texture(1, 1, new int[] { 0 });

	private final Function<String, InputStream> assets;
	private final Map<String, JsonObject> json = new HashMap<>();
	private final Map<String, Texture> textures = new HashMap<>();

	/** {@code assets} öffnet eine Datei unter assets/minecraft oder gibt {@code null} zurück. */
	BlockModels(Function<String, InputStream> assets) {
		this.assets = assets;
	}

	Shape shape(Terrain.Block block) {
		Shape shape = new Shape();
		shape.name = block.name();

		if (block.name().equals("air")) {
			return shape;
		}

		if (block.name().equals("water") || block.name().equals("lava")) {
			fluid(shape, block.name());
			return shape;
		}

		for (JsonObject model : models(block)) {
			add(shape, block, model);
		}

		if (shape.quads.isEmpty()) {
			substitute(shape, block);
		}

		if (block.property("waterlogged").equals("true") || block.name().contains("seagrass") || block.name().startsWith("kelp") || block.name().equals("bubble_column")) {
			fluid(shape, "water");
		}

		boolean[] covered = new boolean[6];

		for (Quad quad : shape.quads) {
			if (!quad.fluid && quad.ny > 0.99D && quad.ax * quad.ax + quad.az * quad.az > 0.7D && quad.bx * quad.bx + quad.bz * quad.bz > 0.7D) {
				shape.top = Math.max(shape.top, quad.oy);
			}

			shape.blocks |= !quad.fluid && axis(quad) >= 0 && quad.oy + Math.max(0D, quad.by) > 0.3D;

			if (quad.side >= 0 && opaque(quad.texture) && Math.abs(quad.ax + quad.ay + quad.az) > 0.99D && Math.abs(quad.bx + quad.by + quad.bz) > 0.99D) {
				covered[quad.side] = true;
			}
		}

		shape.full = covered[0] && covered[1] && covered[2] && covered[3] && covered[4] && covered[5];
		shape.glows = glows(block);
		return shape;
	}

	private static boolean glows(Terrain.Block block) {
		String name = block.name();
		return !block.property("lit").equals("false") && (name.contains("torch") || name.contains("lantern") && !name.equals("jack_o_lantern") || name.contains("glowstone")
				|| name.contains("froglight") || name.contains("campfire") || name.equals("fire") || name.equals("beacon") || name.equals("shroomlight")
				|| name.equals("end_rod") || name.equals("jack_o_lantern") || name.contains("lamp") && block.property("lit").equals("true"));
	}

	private static boolean opaque(Texture texture) {
		for (int pixel : texture.pixels) {
			if (pixel >>> 24 < 250) {
				return false;
			}
		}

		return true;
	}

	// ---- Auswahl des Modells ----

	private List<JsonObject> models(Terrain.Block block) {
		List<JsonObject> found = new ArrayList<>();
		JsonObject states = json("blockstates/" + block.name() + ".json");

		if (states == null) {
			return found;
		}

		if (states.has("variants")) {
			for (Map.Entry<String, JsonElement> variant : states.getAsJsonObject("variants").entrySet()) {
				if (matches(block, variant.getKey())) {
					found.add(first(variant.getValue()));
					break;
				}
			}
		} else if (states.has("multipart")) {
			for (JsonElement part : states.getAsJsonArray("multipart")) {
				JsonObject rule = part.getAsJsonObject();

				if (!rule.has("when") || matches(block, rule.getAsJsonObject("when"))) {
					found.add(first(rule.get("apply")));
				}
			}
		}

		return found;
	}

	private static JsonObject first(JsonElement element) {
		return (element.isJsonArray() ? element.getAsJsonArray().get(0) : element).getAsJsonObject();
	}

	private static boolean matches(Terrain.Block block, String variant) {
		if (variant.isEmpty() || variant.equals("normal")) {
			return true;
		}

		for (String pair : variant.split(",")) {
			String[] parts = pair.split("=", 2);

			if (parts.length != 2 || !block.property(parts[0]).equals(parts[1])) {
				return false;
			}
		}

		return true;
	}

	private static boolean matches(Terrain.Block block, JsonObject when) {
		for (Map.Entry<String, JsonElement> rule : when.entrySet()) {
			if (rule.getKey().equals("OR") || rule.getKey().equals("AND")) {
				boolean any = false;
				boolean all = true;

				for (JsonElement part : rule.getValue().getAsJsonArray()) {
					boolean match = matches(block, part.getAsJsonObject());
					any |= match;
					all &= match;
				}

				if (!(rule.getKey().equals("OR") ? any : all)) {
					return false;
				}
			} else if (!List.of(rule.getValue().getAsString().split("\\|")).contains(block.property(rule.getKey()))) {
				return false;
			}
		}

		return true;
	}

	// ---- Aufbau aus Quadern ----

	private void add(Shape shape, Terrain.Block block, JsonObject variant) {
		Map<String, String> textures = new HashMap<>();
		JsonArray elements = null;
		String name = path(variant.get("model").getAsString());

		for (int depth = 0; depth < 20 && name != null; depth++) {
			JsonObject model = json("models/" + name + ".json");

			if (model == null) {
				break;
			}

			if (model.has("textures")) {
				model.getAsJsonObject("textures").entrySet().forEach(entry -> textures.putIfAbsent(entry.getKey(), sprite(entry.getValue())));
			}

			if (elements == null && model.has("elements")) {
				elements = model.getAsJsonArray("elements");
			}

			name = model.has("parent") ? path(model.get("parent").getAsString()) : null;
		}

		if (elements == null) {
			return;
		}

		double[][] turn = multiply(axis(1, -number(variant, "y", 0D)), axis(0, -number(variant, "x", 0D)));
		boolean lock = variant.has("uvlock") && variant.get("uvlock").getAsBoolean();

		for (JsonElement element : elements) {
			add(shape, block, element.getAsJsonObject(), textures, turn, lock);
		}
	}

	private static String sprite(JsonElement texture) {
		return texture.isJsonObject() && texture.getAsJsonObject().has("sprite") ? texture.getAsJsonObject().get("sprite").getAsString() : texture.isJsonPrimitive() ? texture.getAsString() : "";
	}

	private void add(Shape shape, Terrain.Block block, JsonObject element, Map<String, String> textures, double[][] turn, boolean lock) {
		double[] from = vector(element.getAsJsonArray("from"));
		double[] to = vector(element.getAsJsonArray("to"));
		double[][] own = null;
		double[] origin = { 0.5D, 0.5D, 0.5D };

		if (element.has("rotation")) {
			JsonObject rotation = element.getAsJsonObject("rotation");
			origin = rotation.has("origin") ? vector(rotation.getAsJsonArray("origin")) : origin;
			own = rotation(rotation);
		}

		for (Map.Entry<String, JsonElement> entry : element.getAsJsonObject("faces").entrySet()) {
			int side = List.of(SIDES).indexOf(entry.getKey());
			JsonObject face = entry.getValue().getAsJsonObject();

			if (side < 0) {
				continue;
			}

			Quad quad = side(side, from, to);
			quad.texture = texture(resolve(textures, face.has("texture") ? face.get("texture").getAsString() : ""));

			if (quad.texture == MISSING) {
				continue;
			}

			double[] uv = face.has("uv") ? vector(face.getAsJsonArray("uv")) : defaultUv(side, from, to);
			map(quad, uv, (int) number(face, "rotation", 0D));
			quad.tint = face.has("tintindex") ? Colors.tint(block) : 0xFFFFFF;
			quad.shade = !element.has("shade") || element.get("shade").getAsBoolean();

			if (own != null) {
				transform(quad, own, origin);
			}

			transform(quad, turn, new double[] { 0.5D, 0.5D, 0.5D });
			quad.side = border(quad);

			if (lock && axis(quad) >= 0) {
				lock(quad);
			}

			shape.quads.add(quad);
		}
	}

	private static String resolve(Map<String, String> textures, String name) {
		for (int i = 0; i < 20 && name != null && (name.startsWith("#") || textures.containsKey(name)); i++) {
			name = textures.get(name.startsWith("#") ? name.substring(1) : name);
		}

		return name == null ? "" : name;
	}

	private static Quad side(int side, double[] from, double[] to) {
		double width = to[0] - from[0];
		double height = to[1] - from[1];
		double depth = to[2] - from[2];
		return switch (side) {
			case 0 -> quad(from[0], from[1], to[2], width, 0, 0, 0, 0, -depth, side);
			case 1 -> quad(from[0], to[1], from[2], width, 0, 0, 0, 0, depth, side);
			case 2 -> quad(to[0], to[1], from[2], -width, 0, 0, 0, -height, 0, side);
			case 3 -> quad(from[0], to[1], to[2], width, 0, 0, 0, -height, 0, side);
			case 4 -> quad(from[0], to[1], from[2], 0, 0, depth, 0, -height, 0, side);
			default -> quad(to[0], to[1], to[2], 0, 0, -depth, 0, -height, 0, side);
		};
	}

	private static Quad quad(double ox, double oy, double oz, double ax, double ay, double az, double bx, double by, double bz, int side) {
		Quad quad = new Quad();
		quad.ox = ox;
		quad.oy = oy;
		quad.oz = oz;
		quad.ax = ax;
		quad.ay = ay;
		quad.az = az;
		quad.bx = bx;
		quad.by = by;
		quad.bz = bz;
		quad.nx = NORMALS[side][0];
		quad.ny = NORMALS[side][1];
		quad.nz = NORMALS[side][2];
		return quad;
	}

	private static double[] defaultUv(int side, double[] from, double[] to) {
		return switch (side) {
			case 0 -> new double[] { from[0], 1 - to[2], to[0], 1 - from[2] };
			case 1 -> new double[] { from[0], from[2], to[0], to[2] };
			case 2 -> new double[] { 1 - to[0], 1 - to[1], 1 - from[0], 1 - from[1] };
			case 3 -> new double[] { from[0], 1 - to[1], to[0], 1 - from[1] };
			case 4 -> new double[] { from[2], 1 - to[1], to[2], 1 - from[1] };
			default -> new double[] { 1 - to[2], 1 - to[1], 1 - from[2], 1 - from[1] };
		};
	}

	private static void map(Quad quad, double[] uv, int rotation) {
		double width = uv[2] - uv[0];
		double height = uv[3] - uv[1];

		switch (Math.floorMod(rotation, 360)) {
			case 90 -> uv(quad, uv[0], 0, width, uv[3], -height, 0);
			case 180 -> uv(quad, uv[2], -width, 0, uv[3], 0, -height);
			case 270 -> uv(quad, uv[2], 0, -width, uv[1], height, 0);
			default -> uv(quad, uv[0], width, 0, uv[1], 0, height);
		}
	}

	private static void uv(Quad quad, double u0, double us, double ut, double v0, double vs, double vt) {
		quad.u0 = u0;
		quad.us = us;
		quad.ut = ut;
		quad.v0 = v0;
		quad.vs = vs;
		quad.vt = vt;
	}

	/** Richtet die Textur an der Welt statt am gedrehten Modell aus, etwa bei Treppen und Zäunen. */
	private static void lock(Quad quad) {
		int side = axis(quad);
		double[] start = uv(side, quad.ox, quad.oy, quad.oz);
		double[] right = uv(side, quad.ox + quad.ax, quad.oy + quad.ay, quad.oz + quad.az);
		double[] down = uv(side, quad.ox + quad.bx, quad.oy + quad.by, quad.oz + quad.bz);
		uv(quad, start[0], right[0] - start[0], down[0] - start[0], start[1], right[1] - start[1], down[1] - start[1]);
	}

	private static double[] uv(int side, double x, double y, double z) {
		return switch (side) {
			case 0 -> new double[] { x, 1 - z };
			case 1 -> new double[] { x, z };
			case 2 -> new double[] { 1 - x, 1 - y };
			case 3 -> new double[] { x, 1 - y };
			case 4 -> new double[] { z, 1 - y };
			default -> new double[] { 1 - z, 1 - y };
		};
	}

	/** Richtung, in die eine Fläche zeigt, oder -1 bei schrägen. */
	static int axis(Quad quad) {
		for (int side = 0; side < 6; side++) {
			if (quad.nx * NORMALS[side][0] + quad.ny * NORMALS[side][1] + quad.nz * NORMALS[side][2] > 0.999D) {
				return side;
			}
		}

		return -1;
	}

	private static int border(Quad quad) {
		int side = axis(quad);
		double place = switch (side) {
			case 0 -> quad.oy;
			case 1 -> 1 - quad.oy;
			case 2 -> quad.oz;
			case 3 -> 1 - quad.oz;
			case 4 -> quad.ox;
			case 5 -> 1 - quad.ox;
			default -> 1;
		};
		return Math.abs(place) < 1.0E-4D ? side : -1;
	}

	private static double[][] rotation(JsonObject rotation) {
		if (!rotation.has("axis")) {
			return multiply(axis(2, number(rotation, "z", 0D)), multiply(axis(1, number(rotation, "y", 0D)), axis(0, number(rotation, "x", 0D))));
		}

		int axis = "xyz".indexOf(rotation.get("axis").getAsString());
		double angle = number(rotation, "angle", 0D);
		double[][] matrix = axis(axis, angle);

		if (rotation.has("rescale") && rotation.get("rescale").getAsBoolean()) {
			double scale = 1D / Math.cos(Math.toRadians(Math.abs(angle)));

			for (int row = 0; row < 3; row++) {
				for (int column = 0; column < 3; column++) {
					matrix[row][column] *= column == axis ? 1D : scale;
				}
			}
		}

		return matrix;
	}

	private static double[][] axis(int axis, double degrees) {
		double sin = Math.sin(Math.toRadians(degrees));
		double cos = Math.cos(Math.toRadians(degrees));
		return switch (axis) {
			case 0 -> new double[][] { { 1, 0, 0 }, { 0, cos, -sin }, { 0, sin, cos } };
			case 1 -> new double[][] { { cos, 0, sin }, { 0, 1, 0 }, { -sin, 0, cos } };
			default -> new double[][] { { cos, -sin, 0 }, { sin, cos, 0 }, { 0, 0, 1 } };
		};
	}

	private static double[][] multiply(double[][] a, double[][] b) {
		double[][] result = new double[3][3];

		for (int row = 0; row < 3; row++) {
			for (int column = 0; column < 3; column++) {
				for (int i = 0; i < 3; i++) {
					result[row][column] += a[row][i] * b[i][column];
				}
			}
		}

		return result;
	}

	private static void transform(Quad quad, double[][] matrix, double[] origin) {
		double[] corner = apply(matrix, quad.ox - origin[0], quad.oy - origin[1], quad.oz - origin[2]);
		quad.ox = corner[0] + origin[0];
		quad.oy = corner[1] + origin[1];
		quad.oz = corner[2] + origin[2];
		double[] a = apply(matrix, quad.ax, quad.ay, quad.az);
		quad.ax = a[0];
		quad.ay = a[1];
		quad.az = a[2];
		double[] b = apply(matrix, quad.bx, quad.by, quad.bz);
		quad.bx = b[0];
		quad.by = b[1];
		quad.bz = b[2];
		double[] n = apply(matrix, quad.nx, quad.ny, quad.nz);
		double length = Math.sqrt(n[0] * n[0] + n[1] * n[1] + n[2] * n[2]);
		quad.nx = n[0] / length;
		quad.ny = n[1] / length;
		quad.nz = n[2] / length;
	}

	private static double[] apply(double[][] m, double x, double y, double z) {
		return new double[] { m[0][0] * x + m[0][1] * y + m[0][2] * z, m[1][0] * x + m[1][1] * y + m[1][2] * z, m[2][0] * x + m[2][1] * y + m[2][2] * z };
	}

	// ---- Blöcke ohne Modell ----

	private void fluid(Shape shape, String name) {
		boolean water = name.equals("water");
		shape.water |= water;
		shape.glows |= !water;
		box(shape, 0, 0, 0, 16, 16, 16, name + "_still", water ? Colors.WATER : 0xFFFFFF, true);

		for (Quad quad : shape.quads) {
			if (quad.fluid && quad.ny > 0.5D) {
				quad.oy = SURFACE;
			}
		}
	}

	/** Truhen, Betten und Ähnliches zeichnet Minecraft mit eigenem Code. Hier genügt ein Quader in passender Farbe. */
	private void substitute(Shape shape, Terrain.Block block) {
		String name = block.name();

		if (name.endsWith("chest")) {
			String texture = name.equals("ender_chest") ? "obsidian" : "spruce_planks";
			box(shape, 1, 0, 1, 15, 10, 15, texture, 0xFFFFFF, false);
			box(shape, 1, 10, 1, 15, 14, 15, name.equals("ender_chest") ? "crying_obsidian" : "oak_planks", 0xFFFFFF, false);
		} else if (name.endsWith("_bed")) {
			box(shape, 0, 0, 0, 16, 5, 16, "oak_planks", 0xFFFFFF, false);
			box(shape, 0, 5, 0, 16, 9, 16, (block.property("part").equals("head") ? "white" : name.substring(0, name.length() - 4)) + "_wool", 0xFFFFFF, false);
		} else if (name.endsWith("shulker_box")) {
			box(shape, 0, 0, 0, 16, 16, 16, name, 0xFFFFFF, false);
		} else if (name.equals("decorated_pot")) {
			box(shape, 1, 0, 1, 15, 16, 15, "terracotta", 0xFFFFFF, false);
		}
	}

	private void box(Shape shape, double x0, double y0, double z0, double x1, double y1, double z1, String texture, int tint, boolean fluid) {
		double[] from = { x0 / 16, y0 / 16, z0 / 16 };
		double[] to = { x1 / 16, y1 / 16, z1 / 16 };

		for (int side = 0; side < 6; side++) {
			Quad quad = side(side, from, to);
			quad.texture = texture("block/" + texture);

			if (quad.texture == MISSING) {
				return;
			}

			map(quad, defaultUv(side, from, to), 0);
			quad.tint = tint;
			quad.fluid = fluid;
			quad.side = border(quad);
			shape.quads.add(quad);
		}
	}

	// ---- Dateien ----

	private static String path(String id) {
		return id.startsWith("minecraft:") ? id.substring(10) : id;
	}

	private static double[] vector(JsonArray array) {
		double[] vector = new double[array.size()];

		for (int i = 0; i < vector.length; i++) {
			vector[i] = array.get(i).getAsDouble() / 16D;
		}

		return vector;
	}

	private static double number(JsonObject object, String key, double fallback) {
		return object.has(key) ? object.get(key).getAsDouble() : fallback;
	}

	private JsonObject json(String file) {
		if (!this.json.containsKey(file)) {
			JsonObject object = null;

			try (InputStream in = this.assets.apply(file)) {
				if (in != null) {
					object = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
				}
			} catch (IOException | RuntimeException e) {
				// Ein kaputtes Ressourcenpaket kostet nur diesen einen Block.
			}

			this.json.put(file, object);
		}

		return this.json.get(file);
	}

	private Texture texture(String name) {
		return this.textures.computeIfAbsent(path(name), key -> {
			try (InputStream in = key.isEmpty() ? null : this.assets.apply("textures/" + key + ".png")) {
				BufferedImage image = in == null ? null : ImageIO.read(in);

				if (image == null) {
					return MISSING;
				}

				int width = image.getWidth();
				int height = image.getHeight() > width ? width : image.getHeight();
				return new Texture(width, height, image.getRGB(0, 0, width, height, null, 0, width));
			} catch (IOException | RuntimeException e) {
				return MISSING;
			}
		});
	}
}
