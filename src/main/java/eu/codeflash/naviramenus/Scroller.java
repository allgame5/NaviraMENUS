package eu.codeflash.naviramenus;

import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;

/** Ein Rollbereich: gleitet weich, schneidet Überstehendes ab und zeigt rechts eine schmale Leiste. */
final class Scroller {
	private static final int STEP = 34;

	private int x;
	private int y;
	private int width;
	private int height;
	private int most;
	private float goal;
	private float now;
	private long last = System.nanoTime();

	void area(int x, int y, int width, int height, int content) {
		this.x = x;
		this.y = y;
		this.width = width;
		this.height = height;
		this.most = Math.max(0, content - height);
		this.goal = Math.max(0F, Math.min(this.most, this.goal));
		long time = System.nanoTime();
		float delta = Math.min(0.1F, (time - this.last) / 1_000_000_000F);
		this.last = time;
		this.now = Settings.ANIMATIONS.on() ? this.now + (this.goal - this.now) * (1F - (float) Math.exp(-delta * 18F)) : this.goal;

		if (Math.abs(this.goal - this.now) < 0.4F) {
			this.now = this.goal;
		}
	}

	void top() {
		this.goal = 0F;
		this.now = 0F;
	}

	/** Oberkante des Inhalts. */
	int start() {
		return this.y - Math.round(this.now);
	}

	boolean shows(int y, int height) {
		return y + height > this.y && y < this.y + this.height;
	}

	boolean scroll(double x, double y, double amount) {
		if (this.most == 0 || x < this.x || x >= this.x + this.width + 8 || y < this.y || y >= this.y + this.height) {
			return false;
		}

		this.goal = Math.max(0F, Math.min(this.most, this.goal - (float) amount * STEP));
		return true;
	}

	/** Zeichnet den Inhalt und danach die Elemente, die gerade zu sehen sind. */
	void paint(Gfx gfx, Runnable content, List<AbstractWidget> widgets) {
		gfx.clip(this.x, this.y, this.width, this.height, () -> {
			content.run();

			for (AbstractWidget widget : widgets) {
				if (widget.getX() >= 0 && shows(widget.getY(), widget.getHeight())) {
					gfx.widget(widget);
				}
			}
		});

		if (this.most > 0) {
			int size = Math.max(16, this.height * this.height / (this.height + this.most));
			gfx.fill(this.x + this.width + 4, this.y + Math.round((this.height - size) * this.now / this.most), this.x + this.width + 6, this.y + Math.round((this.height - size) * this.now / this.most) + size, 0x50FFFFFF);
		}
	}
}
