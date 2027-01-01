package eu.codeflash.naviramenus;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

/** Der Ordner, den sich Launcher und Mods teilen, und Anfragen ins Internet. */
final class Shared {
	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NORMAL).build();

	private Shared() {
	}

	static Path file(String name) {
		String custom = System.getenv("NAVIRA_SHARED_DIR");
		return (custom == null || custom.isBlank() ? Path.of(System.getProperty("user.home"), ".navira") : Path.of(custom)).resolve(name);
	}

	/** Leer, wenn die Datei fehlt oder gerade geschrieben wird. */
	static JsonObject json(String name) {
		try {
			JsonElement parsed = JsonParser.parseString(Files.readString(file(name)));
			return parsed.isJsonObject() ? parsed.getAsJsonObject() : new JsonObject();
		} catch (IOException | RuntimeException e) {
			return new JsonObject();
		}
	}

	/** In einem Schritt ersetzen, damit der Launcher nie eine halbe Datei liest. */
	static void write(String name, byte[] data) throws IOException {
		Path target = file(name);
		Files.createDirectories(target.getParent());
		Path temp = Files.createTempFile(target.getParent(), "navira", ".tmp");

		try {
			Files.write(temp, data);

			try {
				Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
			}
		} finally {
			Files.deleteIfExists(temp);
		}
	}

	static String text(JsonObject object, String key) {
		JsonElement value = object.get(key);
		return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
	}

	static boolean flag(JsonObject object, String key) {
		JsonElement value = object.get(key);
		return value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean() && value.getAsBoolean();
	}

	static HttpRequest.Builder request(String url) {
		return HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(20)).header("User-Agent", "NaviraMENUS");
	}

	static <T> HttpResponse<T> send(HttpRequest request, HttpResponse.BodyHandler<T> handler) throws IOException {
		try {
			return HTTP.send(request, handler);
		} catch (InterruptedException e) {
			Thread.currentThread().interrupt();
			throw new IOException(e);
		}
	}

	static JsonElement fetch(String url) throws IOException {
		HttpResponse<String> answer = send(request(url).build(), HttpResponse.BodyHandlers.ofString());

		if (answer.statusCode() != 200) {
			throw new IOException("HTTP " + answer.statusCode());
		}

		try {
			return JsonParser.parseString(answer.body());
		} catch (RuntimeException e) {
			throw new IOException(e);
		}
	}
}
