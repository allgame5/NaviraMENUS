package eu.codeflash.naviramenus;

import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Die mittige Fläche der eigenen Seiten mit Titel oben links. */
record Panel(int x, int y, int width, int height) {
	static final int PAD = 14;
	static final int HEAD = 18;

	static Panel of(Screen screen) {
		int width = Math.min(560, screen.width - 32);
		int height = Math.min(300, screen.height - 24);
		return new Panel((screen.width - width) / 2, (screen.height - height) / 2, width, height);
	}

	int left() {
		return this.x + PAD;
	}

	int right() {
		return this.x + this.width - PAD;
	}

	int inner() {
		return this.width - 2 * PAD;
	}

	/** Oberkante des Inhalts unter dem Titel. */
	int top() {
		return this.y + PAD + HEAD + 10;
	}

	int bottom() {
		return this.y + this.height - PAD;
	}

	void paint(Gfx gfx, Component title) {
		gfx.sprite("panel", this.x, this.y, this.width, this.height);
		Ui.left(gfx, title, Ui.Type.TITLE, left(), this.y + PAD + HEAD / 2F, inner() - 160, Ui.INK);
	}
}
