package eu.codeflash.naviramenus;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.regex.Pattern;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Die Garderobe: dieselben Skins wie im Navira Launcher, denn beide nutzen ~/.navira/wardrobe.
 * Anziehen lädt den Skin zu Mojang hoch, er gilt danach überall.
 */
public final class Wardrobe {
	/** Ein Outfit: Skin, Armbreite und die Kennung eines Capes oder {@code null}. */
	public record Look(String id, String name, String file, boolean slim, String cape) {
		/** Pfad der Textur. Lädt sie beim ersten Mal. */
		public String texture() {
			return skinTexture(this.file);
		}
	}

	record Cape(String id, String name, boolean active) {
		/** {@code null}, solange das Bild noch lädt. */
		String texture() {
			return CAPES.get(this.id);
		}
	}

	private static final String PROFILE = "https://api.minecraftservices.com/minecraft/profile";
	private static final Pattern FILE = Pattern.compile("[0-9a-f]{40}\\.png");
	private static final Pattern PLAYER = Pattern.compile("\\w{2,16}");
	private static final Pattern TEXTURE = Pattern.compile("https?://textures\\.minecraft\\.net/texture/[0-9a-f]{1,64}");
	private static final int MAX = 200;
	private static final String INDEX = "wardrobe/index.json";
	/** Leerer Platzhalter, falls eine Datei fehlt */
	private static final Map<String, String> SKINS = new HashMap<>();
	private static final Map<String, String> CAPES = new HashMap<>();

	private static List<Look> looks = List.of();
	private static List<Cape> capes = List.of();
	private static String worn;
	/** Seit dem Start im Spiel angezogen. Den Skin des Kontos kennt Minecraft erst nach einem Neustart neu. */
	private static Look dressed;
	private static boolean busy;
	private static Component note;
	private static boolean failed;

	private Wardrobe() {
	}

	static List<Look> looks() {
		return looks;
	}

	static List<Cape> capes() {
		return capes;
	}

	static boolean isWorn(Look look) {
		return look.id.equals(worn);
	}

	static boolean busy() {
		return busy;
	}

	/** Letzte Meldung oder {@code null}. */
	static Component note() {
		return note;
	}

	static boolean failed() {
		return failed;
	}

	/** Für die Figur auf Startseite und Pausemenü. {@code null}: der Skin des Kontos. */
	static Look worn() {
		return dressed;
	}

	private static String skinTexture(String file) {
		return SKINS.computeIfAbsent(file, name -> {
			String path = "dynamic/skin/" + name;

			try {
				if (Pictures.skin(path, Files.readAllBytes(Shared.file("wardrobe/" + name)))) {
					return path;
				}
			} catch (IOException e) {
				System.err.println("[Navira Menus] Skin fehlt: " + e);
			}

			return "textures/gui/mark.png";
		});
	}

	/** Liest den gemeinsamen Stand. */
	static void load() {
		JsonObject index = Shared.json(INDEX);
		List<Look> list = new ArrayList<>();

		if (index.get("looks") instanceof JsonArray array) {
			for (JsonElement element : array) {
				if (element instanceof JsonObject look && FILE.matcher(Shared.text(look, "file")).matches() && Files.isRegularFile(Shared.file("wardrobe/" + Shared.text(look, "file")))) {
					String cape = Shared.text(look, "cape");
					list.add(new Look(Shared.text(look, "id"), Shared.text(look, "name"), Shared.text(look, "file"), Shared.flag(look, "slim"), cape.isEmpty() ? null : cape));
				}
			}
		}

		looks = List.copyOf(list);
		worn = Shared.text(index, "worn");
	}

	private static void save(List<Look> next, String wearing) throws IOException {
		JsonArray array = new JsonArray();

		for (Look look : next) {
			JsonObject object = new JsonObject();
			object.addProperty("id", look.id);
			object.addProperty("name", look.name);
			object.addProperty("file", look.file);
			object.addProperty("slim", look.slim);
			object.addProperty("cape", look.cape);
			array.add(object);
		}

		JsonObject index = new JsonObject();
		index.addProperty("worn", wearing == null || wearing.isEmpty() ? null : wearing);
		index.add("looks", array);
		Shared.write(INDEX, new GsonBuilder().setPrettyPrinting().serializeNulls().create().toJson(index).getBytes(StandardCharsets.UTF_8));
		load();
	}

	private interface Work {
		/** Läuft im Hintergrund. Das Ergebnis läuft danach wieder im Spiel. */
		Runnable run() throws IOException;
	}

	private static final class Refused extends IOException {
		private static final long serialVersionUID = 1L;
		private final Component text;

		private Refused(Component text) {
			super(text.getString());
			this.text = text;
		}
	}

	private static void work(boolean loud, Work work) {
		if (busy) {
			return;
		}

		busy = true;

		if (loud) {
			note = null;
		}

		CompletableFuture.supplyAsync(() -> {
			try {
				return work.run();
			} catch (IOException | RuntimeException e) {
				return (Runnable) () -> {
					if (loud) {
						failed = true;
						note = e instanceof Refused refused ? refused.text : Component.translatable("naviramenus.wardrobe.offline");
					}
				};
			}
		}).thenAccept(result -> Minecraft.getInstance().execute(() -> {
			busy = false;
			result.run();
		}));
	}

	private static void done(String text, Object... args) {
		failed = false;
		note = Component.translatable(text, args);
	}

	/** Schreibt im Spiel-Thread und meldet, falls es nicht ging. */
	private static void store(List<Look> next, String wearing) {
		try {
			save(next, wearing);
		} catch (IOException e) {
			failed = true;
			note = Component.translatable("naviramenus.wardrobe.unsaved");
		}
	}

	private static JsonObject profile(HttpRequest.Builder request) throws IOException {
		HttpResponse<String> answer = Shared.send(request.header("Authorization", "Bearer " + Minecraft.getInstance().getUser().getAccessToken()).build(), HttpResponse.BodyHandlers.ofString());

		if (answer.statusCode() == 429) {
			throw new Refused(Component.translatable("naviramenus.wardrobe.slow"));
		}

		if (answer.statusCode() == 401) {
			throw new Refused(Component.translatable("naviramenus.wardrobe.signin"));
		}

		if (answer.statusCode() / 100 != 2) {
			throw new Refused(Component.translatable("naviramenus.wardrobe.refused", answer.statusCode()));
		}

		try {
			return JsonParser.parseString(answer.body()).getAsJsonObject();
		} catch (RuntimeException e) {
			return new JsonObject();
		}
	}

	private static byte[] texture(String url) throws IOException {
		if (!TEXTURE.matcher(url).matches()) {
			throw new IOException("Adresse");
		}

		HttpResponse<byte[]> answer = Shared.send(Shared.request(url.replaceFirst("^http:", "https:")).build(), HttpResponse.BodyHandlers.ofByteArray());

		if (answer.statusCode() != 200) {
			throw new IOException("HTTP " + answer.statusCode());
		}

		return answer.body();
	}

	private static JsonObject active(JsonObject profile, String list) {
		if (profile.get(list) instanceof JsonArray array) {
			for (JsonElement element : array) {
				if (element instanceof JsonObject each && Shared.text(each, "state").equals("ACTIVE")) {
					return each;
				}
			}
		}

		return null;
	}

	/** Liest die Capes aus der Antwort und lädt neue Bilder. Ergibt, was danach im Spiel zu tun ist. */
	private static Runnable capes(JsonObject profile) {
		List<Cape> list = new ArrayList<>();
		Map<String, byte[]> images = new HashMap<>();

		if (profile.get("capes") instanceof JsonArray array) {
			for (JsonElement element : array) {
				if (element instanceof JsonObject cape) {
					String id = Shared.text(cape, "id");
					list.add(new Cape(id, Shared.text(cape, "alias"), Shared.text(cape, "state").equals("ACTIVE")));

					try {
						images.put(id, texture(Shared.text(cape, "url")));
					} catch (IOException e) {
						// Ohne Bild steht nur der Name da.
					}
				}
			}
		}

		return () -> {
			images.forEach((id, png) -> {
				String path = "dynamic/cape/" + id.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_-]", "") + ".png";

				if (!CAPES.containsKey(id) && Pictures.load(path, png)) {
					CAPES.put(id, path);
				}
			});
			capes = List.copyOf(list);
		};
	}

	/** Holt Skin und Capes des Kontos. Ein unbekannter Skin kommt in die Garderobe. */
	static void refresh(boolean loud) {
		load();
		work(loud, () -> {
			JsonObject profile = profile(Shared.request(PROFILE));
			JsonObject skin = active(profile, "skins");
			JsonObject cape = active(profile, "capes");
			byte[] png = skin == null ? null : texture(Shared.text(skin, "url"));
			Runnable capes = capes(profile);
			return () -> {
				capes.run();

				if (png != null) {
					String wearing = cape == null ? null : Shared.text(cape, "id");
					take(Minecraft.getInstance().getUser().getName(), png, Shared.text(skin, "variant").equals("SLIM"), wearing, true);
				}

				if (loud) {
					done("naviramenus.wardrobe.loaded");
				}
			};
		});
	}

	/** Nimmt einen Skin auf, sofern es ihn nicht schon gibt. {@code current}: Das Konto trägt ihn gerade. */
	private static Look take(String name, byte[] png, boolean slim, String cape, boolean current) {
		String file = sha1(png) + ".png";
		load();

		for (Look look : looks) {
			if (look.file.equals(file) && look.slim == slim && (!current || look.id.equals(worn) || looks.stream().noneMatch(other -> other.id.equals(worn) && other.file.equals(file)))) {
				if (current && !look.id.equals(worn)) {
					store(looks, look.id);
				}

				return look;
			}
		}

		if (looks.size() >= MAX) {
			failed = true;
			note = Component.translatable("naviramenus.wardrobe.full");
			return null;
		}

		Look look = new Look(UUID.randomUUID().toString(), name, file, slim, cape);

		try {
			Shared.write("wardrobe/" + file, png);
		} catch (IOException e) {
			failed = true;
			note = Component.translatable("naviramenus.wardrobe.unsaved");
			return null;
		}

		List<Look> next = new ArrayList<>(looks);
		next.add(0, look);
		store(next, current ? look.id : worn);
		return look;
	}

	/** Holt den Skin eines anderen Spielers. */
	static void add(String player, java.util.function.Consumer<Look> added) {
		String name = player.strip();

		if (!PLAYER.matcher(name).matches()) {
			failed = true;
			note = Component.translatable("naviramenus.wardrobe.name");
			return;
		}

		work(true, () -> {
			HttpResponse<String> found = Shared.send(Shared.request("https://api.mojang.com/users/profiles/minecraft/" + name).build(), HttpResponse.BodyHandlers.ofString());

			if (found.statusCode() == 404 || found.statusCode() == 400) {
				throw new Refused(Component.translatable("naviramenus.wardrobe.unknown", name));
			}

			JsonObject player1 = JsonParser.parseString(found.body()).getAsJsonObject();
			JsonObject session = Shared.fetch("https://sessionserver.mojang.com/session/minecraft/profile/" + Shared.text(player1, "id")).getAsJsonObject();
			String value = Shared.text(session.getAsJsonArray("properties").get(0).getAsJsonObject(), "value");
			JsonObject textures = JsonParser.parseString(new String(Base64.getDecoder().decode(value), StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("textures");

			if (!(textures.get("SKIN") instanceof JsonObject skin)) {
				throw new Refused(Component.translatable("naviramenus.wardrobe.default", name));
			}

			byte[] png = texture(Shared.text(skin, "url"));
			boolean slim = skin.get("metadata") instanceof JsonObject metadata && Shared.text(metadata, "model").equals("slim");
			return () -> {
				Look look = take(Shared.text(player1, "name"), png, slim, null, false);

				if (look != null) {
					done("naviramenus.wardrobe.added", look.name);
					added.accept(look);
				}
			};
		});
	}

	static Look change(Look look, boolean slim, String cape) {
		Look next = new Look(look.id, look.name, look.file, slim, cape);
		load();
		store(looks.stream().map(each -> each.id.equals(look.id) ? next : each).toList(), worn);
		return next;
	}

	static void remove(Look look) {
		load();
		store(looks.stream().filter(each -> !each.id.equals(look.id)).toList(), look.id.equals(worn) ? null : worn);

		if (looks.stream().noneMatch(each -> each.file.equals(look.file))) {
			try {
				Files.deleteIfExists(Shared.file("wardrobe/" + look.file));
			} catch (IOException e) {
				// Bleibt liegen und stört nicht.
			}
		}
	}

	/** Zieht ein Outfit an: erst der Skin, dann das Cape. */
	static void wear(Look look, Runnable success) {
		work(true, () -> {
			byte[] png = Files.readAllBytes(Shared.file("wardrobe/" + look.file));
			String border = "navira" + UUID.randomUUID().toString().replace("-", "");
			ByteArrayOutputStream body = new ByteArrayOutputStream();
			body.write(("--" + border + "\r\nContent-Disposition: form-data; name=\"variant\"\r\n\r\n" + (look.slim ? "slim" : "classic")
					+ "\r\n--" + border + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"skin.png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8));
			body.write(png);
			body.write(("\r\n--" + border + "--\r\n").getBytes(StandardCharsets.UTF_8));
			JsonObject profile = profile(Shared.request(PROFILE + "/skins").header("Content-Type", "multipart/form-data; boundary=" + border)
					.POST(HttpRequest.BodyPublishers.ofByteArray(body.toByteArray())));
			JsonObject cape = active(profile, "capes");
			String now = cape == null ? null : Shared.text(cape, "id");
			boolean owned = look.cape != null && profile.get("capes") instanceof JsonArray array
					&& array.asList().stream().anyMatch(each -> each instanceof JsonObject object && Shared.text(object, "id").equals(look.cape));
			String wanted = owned ? look.cape : null;

			if (!java.util.Objects.equals(now, wanted)) {
				HttpRequest.Builder request = Shared.request(PROFILE + "/capes/active");
				JsonObject choice = new JsonObject();
				choice.addProperty("capeId", wanted);
				profile = profile(wanted == null ? request.DELETE() : request.header("Content-Type", "application/json").PUT(HttpRequest.BodyPublishers.ofString(choice.toString())));
			}

			Runnable capes = capes(profile);
			return () -> {
				capes.run();
				load();
				store(looks, look.id);
				dressed = look;
				done("naviramenus.wardrobe.wearing", look.name);
				success.run();
			};
		});
	}

	private static String sha1(byte[] data) {
		try {
			return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(data));
		} catch (NoSuchAlgorithmException e) {
			throw new IllegalStateException(e);
		}
	}
}
