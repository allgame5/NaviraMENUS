package eu.codeflash.wintercamp;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.options.SkinCustomizationScreen;
import net.minecraft.network.chat.Component;

/** Schiebt das Hauptmenü nach links und stellt die Spielfigur rechts ans Lagerfeuer. */
public final class TitleLayout {
	/** Unter dieser Breite bleibt alles mittig wie in Vanilla. */
	private static final int MIN_WIDTH = 400;
	/** Halbe Breite der Vanilla-Spalte samt der kleinen Knöpfe daneben. */
	private static final int COLUMN = 160;
	private static final int BUTTON_WIDTH = 96;
	private static final int BUTTON_HEIGHT = 16;

	private final Screen screen;
	private final List<AbstractWidget> own = new ArrayList<>();
	private final Map<AbstractWidget, Integer> placed = new IdentityHashMap<>();
	private AbstractWidget player;
	private AbstractWidget name;
	private AbstractWidget appearance;

	public TitleLayout(Screen screen) {
		this.screen = screen;
		SceneView view = SceneView.cover(screen.width, screen.height);
		int height = Math.round(view.height() * SceneData.PLAYER_HEIGHT * 1.07F);
		int width = Math.round(height * 0.62F);

		if (screen.width < MIN_WIDTH || playerX(view) - BUTTON_WIDTH / 2 < centerX(screen.width) + 128) {
			return;
		}

		Minecraft client = Minecraft.getInstance();
		this.player = Compat.playerWidget(client, width, height);
		this.name = new StringWidget(Component.literal(client.getUser().getName()), client.font);
		this.appearance = Button.builder(Component.translatable("wintercamp.change_appearance"),
						button -> Compat.open(client, new SkinCustomizationScreen(screen, client.options)))
				.bounds(0, 0, BUTTON_WIDTH, BUTTON_HEIGHT)
				.build();
		this.own.add(this.player);
		this.own.add(this.name);
		this.own.add(this.appearance);
		apply();
	}

	/** Mitte der Menüspalte bei gegebener Bildschirmbreite. */
	public static int centerX(int screenWidth) {
		return screenWidth < MIN_WIDTH ? screenWidth / 2 : Math.max(136, Math.round(screenWidth * 0.265F));
	}

	/** Eigene Elemente, die der Bildschirm noch aufnehmen muss. */
	public List<AbstractWidget> widgets() {
		return this.own;
	}

	/**
	 * Läuft vor jedem Bild, damit auch Knöpfe mitwandern, die andere Mods
	 * (z. B. Mod Menu) erst nachträglich einfügen oder verschieben.
	 */
	public void apply() {
		int middle = this.screen.width / 2;
		int shift = centerX(this.screen.width) - middle;

		if (shift != 0) {
			for (GuiEventListener child : this.screen.children()) {
				if (child instanceof AbstractWidget widget && !this.own.contains(widget)) {
					shift(widget, middle, shift);
				}
			}
		}

		if (this.player != null) {
			SceneView view = SceneView.cover(this.screen.width, this.screen.height);
			int x = playerX(view);
			int feet = view.y(SceneData.PLAYER_FEET_Y);
			center(this.player, x, feet - this.player.getHeight());
			center(this.name, x, feet - this.player.getHeight() - 12);
			center(this.appearance, x, Math.min(feet + 6, this.screen.height - BUTTON_HEIGHT - 14));
		}
	}

	private void shift(AbstractWidget widget, int middle, int shift) {
		Integer last = this.placed.get(widget);
		int x = widget.getX();

		if (last != null && last == x) {
			return;
		}

		boolean inColumn = x >= middle - COLUMN && x + widget.getWidth() <= middle + COLUMN;
		boolean footer = widget.getY() >= this.screen.height - 12;

		if (inColumn && !footer) {
			widget.setX(x + shift);
			this.placed.put(widget, x + shift);
		}
	}

	private int playerX(SceneView view) {
		return Math.min(view.x(SceneData.PLAYER_X), this.screen.width - BUTTON_WIDTH / 2 - 6);
	}

	private static void center(AbstractWidget widget, int x, int y) {
		widget.setX(x - widget.getWidth() / 2);
		widget.setY(y);
	}
}
