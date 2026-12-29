package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelSummary;

/** Die zuletzt gespielten Welten und der erste Server der Liste, für den Schnellstart auf der Startseite. */
final class Recent {
	static final int MAX = 3;

	private static final String[] PICTURES = { "autumn", "bridge", "coral", "dropper", "camp", "bamboo" };
	private static volatile List<LevelSummary> worlds = List.of();
	private static ServerData server;

	/** Eine Welt oder ein Server. Das jeweils andere ist {@code null}. */
	record Entry(LevelSummary world, ServerData server, String picture) {
		Component name() {
			return Component.literal(this.world != null ? this.world.getLevelName() : this.server.name);
		}

		String id() {
			return this.world != null ? this.world.getLevelId() : this.server.ip;
		}
	}

	private Recent() {
	}

	static List<Entry> entries() {
		List<Entry> entries = new ArrayList<>();
		ServerData friend = server;

		for (LevelSummary world : worlds) {
			if (entries.size() < (friend == null ? MAX : MAX - 1)) {
				entries.add(new Entry(world, null, picture(world.getLevelId(), entries)));
			}
		}

		if (friend != null) {
			entries.add(new Entry(null, friend, picture(friend.ip, entries)));
		}

		return entries;
	}

	/** Jede Welt behält möglichst ihr Bild, nebeneinander kommt keines doppelt vor. */
	private static String picture(String id, List<Entry> before) {
		int index = Math.floorMod(id.hashCode(), PICTURES.length);

		while (true) {
			String picture = PICTURES[index];

			if (before.stream().noneMatch(entry -> entry.picture().equals(picture))) {
				return picture;
			}

			index = (index + 1) % PICTURES.length;
		}
	}

	/** Welten liest Minecraft im Hintergrund ein. Bis dahin gilt die Liste vom letzten Mal. */
	static void refresh(Minecraft client) {
		try {
			client.getLevelSource().loadLevelSummaries(client.getLevelSource().findLevelCandidates())
					.thenAccept(Recent::pick)
					.exceptionally(error -> {
						failed("Welten", error);
						return null;
					});
		} catch (Exception e) {
			failed("Welten", e);
		}

		try {
			ServerList servers = new ServerList(client);
			servers.load();
			server = servers.size() > 0 ? servers.get(0) : null;
		} catch (Exception e) {
			failed("Server", e);
			server = null;
		}
	}

	private static void pick(List<LevelSummary> all) {
		worlds = all.stream()
				.filter(summary -> summary.primaryActionActive() && summary.isCompatible() && !summary.isLocked())
				.sorted(Comparator.comparingLong(LevelSummary::getLastPlayed).reversed())
				.limit(MAX)
				.toList();
	}

	private static void failed(String what, Throwable error) {
		System.err.println("[Navira Menus] " + what + " nicht lesbar, der Schnellstart bleibt leer: " + error);
	}
}
