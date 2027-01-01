package eu.codeflash.naviramenus;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CompletableFuture;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;

/** Neuigkeiten von Navira und Minecraft, dieselben Quellen wie im Launcher. Lädt im Hintergrund, höchstens jede Stunde. */
final class News {
	record Item(boolean navira, String title, String text, Instant date, String url) {
	}

	private static final String SEEN = "news-seen.json";
	private static final long AGE = 3_600_000L;
	private static final String MOJANG = "https://launchercontent.mojang.com/v2/";
	private static final String[][] PROJECTS = { { "Navira", "Navira Launcher" }, { "Navira_Client", "Navira Client" }, { "NaviraMENUS", "Navira Menus" }, { "NaviraSOCIALS", "NaviraSocials" } };

	private static List<Item> items = List.of();
	private static long loaded;
	private static String seen;
	private static boolean loading;

	private News() {
	}

	static List<Item> items() {
		if (!loading && System.currentTimeMillis() - loaded > AGE) {
			loading = true;
			CompletableFuture.supplyAsync(News::load).thenAccept(list -> Minecraft.getInstance().execute(() -> {
				loading = false;
				loaded = System.currentTimeMillis();

				if (!list.isEmpty()) {
					items = list;
				}
			}));
		}

		return items;
	}

	/** Ob es etwas gibt, das neuer ist als beim letzten Blick auf die News. */
	static boolean unread() {
		if (items().isEmpty()) {
			return false;
		}

		if (seen == null) {
			seen = Shared.text(Shared.json(SEEN), "date");
		}

		return !items.get(0).date().toString().equals(seen);
	}

	static void read() {
		if (unread()) {
			seen = items.get(0).date().toString();
			JsonObject object = new JsonObject();
			object.addProperty("date", seen);

			try {
				Shared.write(SEEN, object.toString().getBytes(StandardCharsets.UTF_8));
			} catch (IOException e) {
				System.err.println("[Navira Menus] News-Stand nicht gespeichert: " + e);
			}
		}
	}

	static boolean loading() {
		return loading;
	}

	private interface Source {
		void read(List<Item> list) throws IOException;
	}

	private static List<Item> load() {
		List<Item> list = new ArrayList<>();
		from(list, found -> {
			for (JsonElement element : entries("news.json")) {
				JsonObject each = element.getAsJsonObject();

				if (Shared.text(each, "category").contains("Java")) {
					found.add(new Item(false, Shared.text(each, "title"), plain(Shared.text(each, "text")), LocalDate.parse(Shared.text(each, "date")).atStartOfDay().toInstant(ZoneOffset.UTC), Shared.text(each, "readMoreLink")));
				}
			}
		});
		from(list, found -> {
			for (JsonElement element : entries("javaPatchNotes.json")) {
				JsonObject each = element.getAsJsonObject();

				if (Shared.text(each, "type").equals("release") && found.size() < 6) {
					found.add(new Item(false, Shared.text(each, "title"), plain(Shared.text(each, "shortText")), Instant.parse(Shared.text(each, "date")), "https://www.minecraft.net/en-us/article"));
				}
			}
		});

		for (String[] project : PROJECTS) {
			from(list, found -> {
				for (JsonElement element : Shared.fetch("https://api.github.com/repos/allgame5/" + project[0] + "/releases?per_page=4").getAsJsonArray()) {
					JsonObject each = element.getAsJsonObject();

					if (!Shared.flag(each, "draft") && !Shared.flag(each, "prerelease")) {
						found.add(new Item(true, project[1] + " " + Shared.text(each, "tag_name").replaceFirst("^v", ""), plain(Shared.text(each, "body")), Instant.parse(Shared.text(each, "published_at")), Shared.text(each, "html_url")));
					}
				}
			});
		}

		list.sort(Comparator.comparing(Item::date).reversed());
		return List.copyOf(list.subList(0, Math.min(30, list.size())));
	}

	private static JsonArray entries(String file) throws IOException {
		return Shared.fetch(MOJANG + file).getAsJsonObject().getAsJsonArray("entries");
	}

	/** Eine Quelle, die gerade nicht antwortet, hält die anderen nicht auf. */
	private static void from(List<Item> list, Source source) {
		List<Item> found = new ArrayList<>();

		try {
			source.read(found);
			list.addAll(found);
		} catch (IOException | RuntimeException e) {
			System.err.println("[Navira Menus] News nicht geladen: " + e);
		}
	}

	private static String plain(String text) {
		return text.replaceAll("(?m)^#{1,6}\\s+.*$", " ").replaceAll("\\[([^\\]]*)]\\([^)]*\\)", "$1").replaceAll("[*_`]{1,3}", "").replaceAll("(?m)^\\s*-\\s+", "· ").replaceAll("\\s+", " ").strip();
	}
}
