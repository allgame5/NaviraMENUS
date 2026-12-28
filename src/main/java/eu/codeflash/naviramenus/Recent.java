package eu.codeflash.naviramenus;

import java.util.Comparator;
import java.util.List;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.ServerList;
import net.minecraft.world.level.storage.LevelSummary;

/** Die zuletzt gespielte Welt und der erste Server der Liste, für den Schnellstart auf der Startseite. */
final class Recent {
	private static volatile LevelSummary world;
	private static ServerData server;

	private Recent() {
	}

	static LevelSummary world() {
		return world;
	}

	static ServerData server() {
		return server;
	}

	/** Welten liest Minecraft im Hintergrund ein. Bis dahin gilt die Welt vom letzten Mal. */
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

	private static void pick(List<LevelSummary> worlds) {
		world = worlds.stream()
				.filter(summary -> summary.primaryActionActive() && summary.isCompatible() && !summary.isLocked())
				.max(Comparator.comparingLong(LevelSummary::getLastPlayed))
				.orElse(null);
	}

	private static void failed(String what, Throwable error) {
		System.err.println("[Navira Menus] " + what + " nicht lesbar, der Schnellstart bleibt leer: " + error);
	}
}
