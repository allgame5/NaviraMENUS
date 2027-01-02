package eu.codeflash.naviramenus;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.SocketAddress;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

/**
 * Öffnet die Einzelspieler-Welt für Freunde: Minecraft macht sie im lokalen Netz auf, der {@link Tunnel} bringt sie über den
 * eigenen Relay nach draußen. Ob jemand herein darf, entscheidet dieser PC, nicht der Relay.
 */
public final class WorldLink {
	enum State {
		OFF, CONNECTING, ONLINE, WAITING, FAILED
	}

	record Person(UUID id, String name) {
	}

	record Guest(UUID id, String name, int ping, boolean host) {
	}

	/**
	 * Der öffentliche Relay als „host:port#fingerabdruck“. Den Fingerabdruck zeigt der Relay beim Start an
	 * (worldlink/README.md). Eine Adresse in ~/.navira/worldlink.json geht vor.
	 */
	private static final String RELAY = "worldlink.navira.codeflash.eu:6468#3PTD848lUQceaGcu82Nspmfas9YEMDzGewGQrmbzgf0";

	private static final String FILE = "worldlink.json";
	/** In diesem Bereich öffnet Minecraft die Welt auf dem eigenen PC. */
	private static final int FIRST_PORT = 6000;
	private static final int LAST_PORT = 7000;
	private static final int SNAPSHOT_TICKS = 10;
	private static final int MAX_REQUESTS = 20;
	private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm:ss");

	private static volatile State state = State.OFF;
	private static String address = "";
	private static String problem = "";
	private static Tunnel tunnel;
	private static volatile IntegratedServer server;
	/** Ob wir die Welt im lokalen Netz geöffnet haben oder schon vorher jemand. */
	private static boolean opened;
	private static int ticks;
	private static List<Guest> guests = List.of();
	private static Component saved;
	private static boolean saving;

	// Auch der Server-Thread liest und schreibt das hier.
	private static final Map<UUID, String> ALLOWED = new ConcurrentHashMap<>();
	private static final Map<UUID, String> BLOCKED = new ConcurrentHashMap<>();
	private static final List<Person> REQUESTS = new CopyOnWriteArrayList<>();
	/** Abgelehnt, bis die Welt zugeht. So kann niemand den Host mit Anfragen nerven. */
	private static final Set<UUID> DENIED = ConcurrentHashMap.newKeySet();
	private static volatile boolean ask = true;
	private static long generation;
	private static String relay = "";

	private WorldLink() {
	}

	/** Ob ein Relay eingetragen ist. Ohne ihn zeigt das Pausemenü keinen Knopf. */
	static boolean available() {
		return target() != null;
	}

	static State state() {
		return state;
	}

	static boolean on() {
		return state == State.CONNECTING || state == State.ONLINE || state == State.WAITING;
	}

	/** Zum Weitergeben, leer, solange die Welt nicht erreichbar ist. */
	static String address() {
		return address;
	}

	static Component problem() {
		return Component.translatable("naviramenus.host.problem." + problem);
	}

	static List<Guest> guests() {
		return guests;
	}

	static List<Person> requests() {
		return REQUESTS;
	}

	static List<Person> allowed() {
		return list(ALLOWED);
	}

	static List<Person> blocked() {
		return list(BLOCKED);
	}

	private static List<Person> list(Map<UUID, String> people) {
		return people.entrySet().stream().map(each -> new Person(each.getKey(), each.getValue())).sorted((a, b) -> a.name().compareToIgnoreCase(b.name())).toList();
	}

	static boolean ask() {
		return ask;
	}

	static Component saved() {
		return saved;
	}

	static boolean saving() {
		return saving;
	}

	// --- Öffnen und Beenden

	static void start() {
		Minecraft client = Minecraft.getInstance();
		IntegratedServer world = client.getSingleplayerServer();

		if (on() || world == null) {
			return;
		}

		load();
		Tunnel.Address target = target();

		if (target == null) {
			fail("setup");
			return;
		}

		if (!world.isPublished()) {
			int port = freePort();
			opened = port > 0 && Compat.publish(world, port);

			if (!opened) {
				fail("lan");
				return;
			}
		}

		// Nur für den Starttest mit einem Relay auf demselben PC: Dort gibt es keine echten Konten.
		if (target.local() && "1".equals(System.getenv("NAVIRA_WORLDLINK_TEST"))) {
			world.setUsesAuthentication(false);
		}

		server = world;
		connect(target);
	}

	/** Ein freier Port zwischen {@link #FIRST_PORT} und {@link #LAST_PORT} oder -1. */
	private static int freePort() {
		int count = LAST_PORT - FIRST_PORT + 1;
		int start = ThreadLocalRandom.current().nextInt(count);

		for (int i = 0; i < count; i++) {
			int port = FIRST_PORT + (start + i) % count;

			// Discord sucht sich auf jedem PC einen dieser Ports.
			if (port >= 6463 && port <= 6472) {
				continue;
			}

			try (ServerSocket free = new ServerSocket(port)) {
				return port;
			} catch (IOException e) {
				// Belegt, dann der nächste.
			}
		}

		return -1;
	}

	private static void connect(Tunnel.Address target) {
		Minecraft client = Minecraft.getInstance();
		address = "";
		state = State.CONNECTING;

		try {
			Tunnel[] self = new Tunnel[1];
			self[0] = new Tunnel(target, client.getUser().getName(), generation, server.getPort(), serverId -> {
				// Ein Relay auf dem eigenen PC ist nur zum Testen da und fragt Mojang nicht.
				if (!target.local()) {
					join(serverId);
				}
			}, new Tunnel.Listener() {
				private void later(Runnable work) {
					client.execute(() -> {
						if (tunnel == self[0]) {
							work.run();
						}
					});
				}

				@Override
				public void online(String found) {
					later(() -> {
						address = found;
						state = State.ONLINE;
					});
				}

				@Override
				public void waiting() {
					later(() -> state = State.WAITING);
				}

				@Override
				public void failed(Tunnel.Problem reason) {
					later(() -> {
						stop();
						fail(reason.name().toLowerCase(java.util.Locale.ROOT));
					});
				}
			});
			tunnel = self[0];
			tunnel.start();
		} catch (GeneralSecurityException e) {
			System.err.println("[Navira Menus] WorldLink: " + e);
			fail("login");
		}
	}

	private static void fail(String reason) {
		problem = reason;
		address = "";
		state = State.FAILED;
	}

	/** Beendet den Tunnel und verabschiedet alle Gäste. Die Welt selbst läuft weiter. */
	static void stop() {
		if (tunnel != null) {
			tunnel.stop();
			tunnel = null;
		}

		state = State.OFF;
		address = "";
		REQUESTS.clear();
		DENIED.clear();
		IntegratedServer world = server;

		if (world == null) {
			return;
		}

		boolean close = opened;

		if (!close) {
			// Das lokale Netz hat jemand selbst geöffnet, dort entscheidet wieder Minecraft.
			server = null;
			guests = List.of();
		}

		world.execute(() -> {
			for (ServerPlayer player : List.copyOf(world.getPlayerList().getPlayers())) {
				if (!isHost(player.getScoreboardName())) {
					player.connection.disconnect(Component.translatableWithFallback("naviramenus.host.ended", "The host has closed the world."));
				}
			}

			if (close) {
				// Kann die Version das lokale Netz nicht schließen, weist check() dort jeden ab.
				Minecraft.getInstance().execute(() -> {
					if (!on() && Compat.unpublish(world)) {
						opened = false;
					}
				});
			}
		});
	}

	/** Die alte Adresse gilt danach nicht mehr. Wer gerade spielt, muss mit der neuen zurückkommen. */
	static void renew() {
		generation = ThreadLocalRandom.current().nextLong(1L, 1L << 40);
		store();
		Tunnel.Address target = target();

		if (on() && target != null) {
			tunnel.stop();
			connect(target);
		}
	}

	static void tick(Minecraft client) {
		IntegratedServer world = server;

		if (world == null) {
			return;
		}

		if (client.getSingleplayerServer() != world) {
			if (tunnel != null) {
				tunnel.stop();
				tunnel = null;
			}

			server = null;
			opened = false;
			state = State.OFF;
			address = "";
			saved = null;
			saving = false;
			guests = List.of();
			REQUESTS.clear();
			DENIED.clear();
			return;
		}

		if (++ticks % SNAPSHOT_TICKS == 0) {
			world.execute(() -> {
				List<Guest> found = new ArrayList<>();

				for (ServerPlayer player : world.getPlayerList().getPlayers()) {
					String name = player.getScoreboardName();
					found.add(new Guest(player.getUUID(), name, player.connection.latency(), isHost(name)));
				}

				found.sort((a, b) -> Boolean.compare(b.host(), a.host()));
				client.execute(() -> guests = List.copyOf(found));
			});
		}
	}

	static void save() {
		Minecraft client = Minecraft.getInstance();
		IntegratedServer world = client.getSingleplayerServer();

		if (world == null || saving) {
			return;
		}

		saving = true;
		world.execute(() -> {
			boolean done = world.saveEverything(false, true, true);
			client.execute(() -> {
				saving = false;
				saved = done ? Component.translatable("naviramenus.host.saved", LocalTime.now().format(CLOCK)) : Component.translatable("naviramenus.host.save_failed");
			});
		});
	}

	// --- Spieler

	private static boolean isHost(String name) {
		return name.equalsIgnoreCase(Minecraft.getInstance().getUser().getName());
	}

	/**
	 * Fragt Minecraft vor jedem Beitritt, nachdem Mojang das Konto bestätigt hat.
	 *
	 * @return der Grund, warum dieser Spieler nicht herein darf, oder {@code null}
	 */
	public static Component check(SocketAddress from, UUID id, String name) {
		IntegratedServer world = server;

		// Der Host spielt im selben Programm und kommt nie über das Netz. Auf den Namen allein ist kein Verlass.
		// Ohne WorldLink gilt nur, was Minecraft selbst entscheidet.
		if (world == null || !(from instanceof InetSocketAddress)) {
			return null;
		}

		if (!on()) {
			return Component.translatableWithFallback("naviramenus.host.ended", "The host has closed the world.");
		}

		if (BLOCKED.containsKey(id)) {
			return Component.translatableWithFallback("naviramenus.host.not_allowed", "The host does not let you join this world.");
		}

		if (ask && !ALLOWED.containsKey(id)) {
			if (DENIED.contains(id)) {
				return Component.translatableWithFallback("naviramenus.host.not_allowed", "The host does not let you join this world.");
			}

			Person person = new Person(id, name);

			if (!REQUESTS.contains(person) && REQUESTS.size() < MAX_REQUESTS) {
				REQUESTS.add(person);
				tell(world, Component.translatable("naviramenus.host.wants", name));
			}

			return Component.translatableWithFallback("naviramenus.host.asked", "The host has been asked. Join again once they have let you in.");
		}

		return null;
	}

	private static void tell(IntegratedServer world, Component text) {
		for (ServerPlayer player : world.getPlayerList().getPlayers()) {
			if (isHost(player.getScoreboardName())) {
				player.sendSystemMessage(text);
			}
		}
	}

	static void setAsk(boolean on) {
		DENIED.clear();
		ask = on;
		store();
	}

	static void allow(Person person) {
		REQUESTS.remove(person);
		BLOCKED.remove(person.id());
		ALLOWED.put(person.id(), person.name());
		store();
	}

	static void deny(Person person) {
		DENIED.add(person.id());
		REQUESTS.remove(person);
	}

	static void forget(Person person) {
		ALLOWED.remove(person.id());
		store();
	}

	static void block(Person person) {
		REQUESTS.remove(person);
		ALLOWED.remove(person.id());
		BLOCKED.put(person.id(), person.name());
		store();
		kick(person);
	}

	static void unblock(Person person) {
		BLOCKED.remove(person.id());
		store();
	}

	static void kick(Person person) {
		IntegratedServer world = server;

		if (world != null) {
			world.execute(() -> {
				ServerPlayer player = world.getPlayerList().getPlayer(person.id());

				if (player != null && !isHost(player.getScoreboardName())) {
					player.connection.disconnect(Component.translatableWithFallback("naviramenus.host.kicked", "The host has removed you from the world."));
				}
			});
		}
	}

	// --- Einstellungen, gemeinsam für alle Instanzen

	static void load() {
		if (on()) {
			return;
		}

		JsonObject file = Shared.json(FILE);
		// Solange niemand es abschaltet, muss der Host jeden Beitritt bestätigen.
		ask = !file.has("ask") || Shared.flag(file, "ask");
		relay = Shared.text(file, "server");

		try {
			generation = Math.max(0L, Long.parseLong("0" + Shared.text(file, "generation")));
		} catch (NumberFormatException e) {
			generation = 0L;
		}

		read(file, "allowed", ALLOWED);
		read(file, "blocked", BLOCKED);
	}

	private static void read(JsonObject file, String key, Map<UUID, String> people) {
		people.clear();

		if (file.get(key) instanceof JsonArray array) {
			for (JsonElement element : array) {
				try {
					JsonObject each = element.getAsJsonObject();
					people.put(UUID.fromString(Shared.text(each, "id")), Shared.text(each, "name"));
				} catch (IllegalArgumentException | IllegalStateException e) {
					// Von Hand geänderter Eintrag, den niemand lesen kann.
				}
			}
		}
	}

	private static void store() {
		JsonObject file = Shared.json(FILE);
		file.addProperty("ask", ask);
		file.addProperty("generation", generation);
		file.add("allowed", write(ALLOWED));
		file.add("blocked", write(BLOCKED));

		try {
			Shared.write(FILE, file.toString().getBytes(StandardCharsets.UTF_8));
		} catch (IOException e) {
			System.err.println("[Navira Menus] WorldLink nicht gespeichert: " + e);
		}
	}

	private static JsonArray write(Map<UUID, String> people) {
		JsonArray array = new JsonArray();

		for (Person person : list(people)) {
			JsonObject each = new JsonObject();
			each.addProperty("id", person.id().toString());
			each.addProperty("name", person.name());
			array.add(each);
		}

		return array;
	}

	private static Tunnel.Address target() {
		Tunnel.Address own = Tunnel.Address.parse(relay);
		return own != null ? own : Tunnel.Address.parse(RELAY);
	}

	/** Bestätigt das Konto bei Mojang, so wie beim Beitreten eines Servers. */
	private static void join(String serverId) throws IOException {
		Minecraft client = Minecraft.getInstance();
		JsonObject body = new JsonObject();
		body.addProperty("accessToken", client.getUser().getAccessToken());
		body.addProperty("selectedProfile", client.getUser().getProfileId().toString().replace("-", ""));
		body.addProperty("serverId", serverId);
		HttpResponse<String> answer = Shared.send(Shared.request("https://sessionserver.mojang.com/session/minecraft/join").header("Content-Type", "application/json")
				.POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(), HttpResponse.BodyHandlers.ofString());

		if (answer.statusCode() != 204 && answer.statusCode() != 200) {
			throw new IOException("Mojang: " + answer.statusCode());
		}
	}
}
