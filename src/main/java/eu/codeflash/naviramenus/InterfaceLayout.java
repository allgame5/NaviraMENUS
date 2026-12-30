package eu.codeflash.naviramenus;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;

/** Die Einstellungen dieser Mod: oben die Designs als Bildkarten, darunter die Schalter. */
final class InterfaceLayout extends MenuLayout {
	private static final int THEMES = 52;
	private static final int ROW = 20;

	private final List<AbstractWidget> themes = new ArrayList<>();
	private final List<AbstractWidget> toggles = new ArrayList<>();
	private final AbstractWidget done;

	InterfaceLayout(Screen screen) {
		super(screen);

		for (Theme theme : Theme.values()) {
			this.themes.add(add(Ui.button(Component.translatable("naviramenus.theme." + theme.key), button -> Theme.select(theme), (gfx, widget, highlighted) -> {
				gfx.sprite("theme_" + theme.key, widget.getX(), widget.getY(), widget.getWidth(), widget.getHeight());
				Ui.picture(gfx, widget, Ui.Type.SMALL, widget.getMessage(), Theme.current() == theme, highlighted);
			})));
		}

		for (Settings setting : Settings.values()) {
			Component name = Component.translatable(setting.title);
			this.toggles.add(add(Ui.button(CommonComponents.optionStatus(name, setting.on()), button -> {
				setting.set(!setting.on());
				button.setMessage(CommonComponents.optionStatus(name, setting.on()));
			}, (gfx, widget, highlighted) -> Ui.toggle(gfx, widget, name, setting.on(), highlighted))));
		}

		this.done = add(Ui.button(CommonComponents.GUI_DONE, button -> screen.onClose(), Ui.primary(null, Ui.Type.NORMAL, null)));
	}

	@Override
	public void frame(Gfx gfx) {
		int rows = (this.toggles.size() + 1) / 2;
		// Auf niedrigen Bildschirmen rücken die Schalter enger zusammen.
		int gap = Math.max(1, Math.min(6, (Panel.room(this.screen) - THEMES - Panel.SPACE - rows * ROW) / Math.max(1, rows - 1)));
		Panel panel = Panel.of(this.screen, THEMES + Panel.SPACE + rows * (ROW + gap) - gap);
		panel.paint(gfx, Component.translatable("naviramenus.design"));
		place(this.done, panel.right() - 68, panel.y() + Panel.PAD, 68, Panel.HEAD);
		grid(this.themes, this.themes.size(), panel.left(), panel.top(), panel.inner(), THEMES, 0);
		grid(this.toggles, 2, panel.left(), panel.top() + THEMES + Panel.SPACE, panel.inner(), ROW, gap);

		if (this.toggles.size() % 2 == 1) {
			this.toggles.get(this.toggles.size() - 1).setWidth(panel.inner());
		}
	}

	/** Beim Verlassen: Schalter speichern und geänderte Teile der Oberfläche neu laden. */
	@Override
	void close() {
		Settings.save();
		// Die glatte Schrift wird erst jetzt umgestellt, weil Minecraft dafür alle Texturen neu lädt.
		this.client.execute(Pack::apply);
	}
}
