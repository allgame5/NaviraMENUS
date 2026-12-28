package eu.codeflash.naviramenus;

import java.util.Locale;

import net.minecraft.client.Minecraft;
import net.minecraft.server.packs.repository.PackRepository;

/** Teile der Oberfläche, die nur aus Texturen bestehen und als eingebaute Ressourcenpakete einzeln abschaltbar sind. */
public enum Pack {
	HUD, WINDOWS, FONT;

	private static final long CHECK_MILLIS = 500;

	public final String path = name().toLowerCase(Locale.ROOT);
	public final String id = "naviramenus:" + this.path;
	public final String title = "naviramenus.pack." + this.path;

	private boolean active = true;
	private long checked = Long.MIN_VALUE;

	/** Wird beim Zeichnen sehr oft gefragt, deshalb zwischengespeichert. */
	public boolean active() {
		long now = System.nanoTime() / 1_000_000L;

		if (this.checked == Long.MIN_VALUE || now - this.checked > CHECK_MILLIS) {
			this.checked = now;
			this.active = selected();
		}

		return this.active;
	}

	public boolean selected() {
		Minecraft client = Minecraft.getInstance();
		PackRepository repository = client == null ? null : client.getResourcePackRepository();
		// Ganz am Anfang des Starts gibt es die Liste noch nicht.
		return repository == null || repository.getSelectedIds().contains(this.id);
	}
}
