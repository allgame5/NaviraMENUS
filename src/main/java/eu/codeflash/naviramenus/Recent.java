package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.storage.LevelSummary;

/** Die zuletzt gespielten Welten und der erste Server der Liste, für den Schnellstart auf der Startseite. */
final class Recent {
	static final int MAX = 3;

	private static volatile List<LevelSummary> worlds = List.of();
	private static ServerData server;

	/** Eine Welt oder ein Server. Das jeweils andere ist {@code null}. */
	record Entry(LevelSummary world, ServerData server) {
		Component name() {
			return Component.literal(this.world != null ? this.world.getLevelName() : this.server.name);
		}

		String id() {
			return this.world != null ? this.world.getLevelId() : this.server.ip;
		}

		/** Betritt die Welt oder den Server. {@code from} erscheint, wenn das nicht klappt. */
		void open(Minecraft client, Screen from) {
			if (this.world != null) {
				client.createWorldOpenFlows().openWorld(this.world.getLevelId(), () -> Compat.open(current -> new TitleScreen()));
			} else {
				ConnectScreen.startConnecting(from, client, ServerAddress.parseString(this.server.ip), this.server, false, null);
			}
		}
	}

	private Recent() {
	}

	static List<Entry> entries() {
		List<Entry> entries = new ArrayList<>();
		ServerData friend = server;

		for (LevelSummary world : worlds) {
			if (entries.size() < (friend == null ? MAX : MAX - 1)) {
				entries.add(new Entry(world, null));
			}
		}

		if (friend != null) {
			entries.add(new Entry(null, friend));
		}

		return entries;
	}

	/** Alle Server der Liste, danach die zuletzt gespielten Welten. */
	static List<Entry> all(Minecraft client) {
		List<Entry> entries = new ArrayList<>();
		servers(client).forEach(entry -> entries.add(new Entry(null, entry)));
		worlds.forEach(world -> entries.add(new Entry(world, null)));
		return entries;
	}

	private static List<ServerData> servers(Minecraft client) {
		List<ServerData> found = new ArrayList<>();

		try {
			ServerList list = new ServerList(client);
			list.load();

			for (int i = 0; i < list.size(); i++) {
				found.add(list.get(i));
			}
		} catch (Exception e) {
			failed("Server", e);
		}

		return found;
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

		List<ServerData> servers = servers(client);
		server = servers.isEmpty() ? null : servers.get(0);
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
