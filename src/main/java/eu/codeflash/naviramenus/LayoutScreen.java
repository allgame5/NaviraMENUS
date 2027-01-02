package eu.codeflash.naviramenus;

import java.util.function.Function;

import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Ein Bildschirm, der ganz aus einer eigenen Anordnung besteht. */
public final class LayoutScreen extends Screen implements MenuView {
	private final Screen parent;
	private final Function<Screen, MenuLayout> factory;
	private MenuLayout layout;

	private LayoutScreen(Component title, Screen parent, Function<Screen, MenuLayout> factory) {
		super(title);
		this.parent = parent;
		this.factory = factory;
	}

	/** Design und Schalter dieser Mod. */
	public static void design() {
		Compat.open(parent -> new LayoutScreen(Component.translatable("naviramenus.design"), parent, InterfaceLayout::new));
	}

	/** Direkt zu einem anderen Server oder in eine andere Welt. */
	public static void change() {
		Compat.open(parent -> new LayoutScreen(Component.translatable("naviramenus.switch"), parent, SwitchLayout::new));
	}

	/** Skins ansehen, sammeln und anziehen. */
	public static void wardrobe() {
		Compat.open(parent -> new LayoutScreen(Component.translatable("naviramenus.wardrobe"), parent, WardrobeLayout::new));
	}

	public static void news() {
		Compat.open(parent -> new LayoutScreen(Component.translatable("naviramenus.news"), parent, NewsLayout::new));
	}

	/** Die eigene Welt für Freunde öffnen. */
	public static void host() {
		Compat.open(parent -> new LayoutScreen(Component.translatable("naviramenus.host"), parent, HostLayout::new));
	}

	@Override
	public boolean mouseScrolled(double x, double y, double sideways, double amount) {
		return this.layout.scroll(x, y, amount) || super.mouseScrolled(x, y, sideways, amount);
	}

	@Override
	protected void init() {
		this.layout = this.factory.apply(this);
		this.layout.widgets().forEach(this::addRenderableWidget);
		this.layout.inner().forEach(this::addWidget);
	}

	@Override
	public void onClose() {
		this.layout.close();
		Compat.open(current -> this.parent);
	}

	@Override
	public void naviramenus$adopt(AbstractWidget widget) {
		addWidget(widget);
	}

	@Override
	public MenuLayout naviramenus$layout() {
		return this.layout;
	}
}
