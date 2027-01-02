package eu.codeflash.naviramenus;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.client.Options;
import net.minecraft.client.OptionInstance;
import java.util.function.Supplier;
import java.util.List;

import com.mojang.blaze3d.systems.RenderSystem;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.GenericMessageScreen;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Alles, was in Minecraft 1.21 – 1.21.1 anders heißt als in anderen Versionen. */
public final class Compat {
	private static final Map<String, ResourceLocation> TEXTURES = new HashMap<>();

	private static final Map<String, PlayerSkin> SKINS = new HashMap<>();

	private Compat() {
	}

	/** Der gerade offene Bildschirm oder {@code null}. */
	public static Screen screen(Minecraft client) {
		return client.screen;
	}

	public static void open(java.util.function.UnaryOperator<Screen> next) {
		Minecraft client = Minecraft.getInstance();
		client.setScreen(next.apply(screen(client)));
	}

	public static ResourceLocation id(String path) {
		return ResourceLocation.fromNamespaceAndPath("naviramenus", path);
	}

	private static ResourceLocation texture(String path) {
		return TEXTURES.computeIfAbsent(path, Compat::id);
	}

	public static SoundEvent sound(String name) {
		return SoundEvent.createVariableRangeEvent(id(name));
	}

	public static Style font(Style style, String name) {
		return style.withFont(id(name));
	}

	/** Verlässt Welt oder Server wie der Knopf im Pausemenü. */
	static void leave(Minecraft client) {
		client.level.disconnect();
		client.disconnect(new GenericMessageScreen(Component.translatable("menu.savingLevel")));
	}

	static KeyMapping key(String name, int code) {
		return KeyBindingHelper.registerKeyBinding(new KeyMapping(name, code, "key.categories.naviramenus"));
	}

	/** Vanillas eigene, mit der Maus drehbare Skin-Vorschau. {@code look} ergibt {@code null}, solange der Skin des Kontos gilt. */
	public static AbstractWidget playerWidget(Minecraft client, int width, int height, Supplier<Wardrobe.Look> look) {
		Supplier<PlayerSkin> own = client.getSkinManager().lookupInsecure(client.getGameProfile());
		return new PlayerSkinWidget(width, height, client.getEntityModels(), () -> {
			Wardrobe.Look wanted = look.get();
			return wanted == null ? own.get() : SKINS.computeIfAbsent(wanted.texture() + wanted.slim(), key -> skin(wanted));
		});
	}

	private static PlayerSkin skin(Wardrobe.Look look) {
		return new PlayerSkin(id(look.texture()), null, null, null, look.slim() ? PlayerSkin.Model.SLIM : PlayerSkin.Model.WIDE, true);
	}

	/** Einstellungen, die es nur in manchen Versionen gibt. */
	static List<OptionInstance<?>> more(String section, Options options) {
		return switch (section) {
			case "quality" -> List.of(options.graphicsMode());
			case "controls" -> List.of(options.rawMouseInput(), options.invertYMouse(), options.touchscreen());
			default -> List.of();
		};
	}

	static Component category(KeyMapping mapping) {
		return Component.translatable(mapping.getCategory());
	}

	/** Nach einer neuen GUI-Größe alles neu anordnen. */
	static void resize(Minecraft client) {
		client.resizeDisplay();
	}

	/** Öffnet die Welt im lokalen Netz. Spielmodus und Rechte der Gäste kommen aus der Welt. */
	static boolean publish(IntegratedServer server, int port) {
		return server.publishServer(null, false, port);
	}

	/** {@code false}: Diese Version kann das lokale Netz nicht wieder schließen, das geht erst ab 26.2. */
	static boolean unpublish(IntegratedServer server) {
		return false;
	}

	static void browse(String url) {
		Util.getPlatform().openUri(url);
	}

	public static double mouseX(Minecraft client) {
		return client.mouseHandler.xpos() * client.getWindow().getGuiScaledWidth() / client.getWindow().getScreenWidth();
	}

	public static double mouseY(Minecraft client) {
		return client.mouseHandler.ypos() * client.getWindow().getGuiScaledHeight() / client.getWindow().getScreenHeight();
	}

	public static Gfx gfx(GuiGraphics graphics) {
		return new Gfx() {
			@Override
			public void fill(int x1, int y1, int x2, int y2, int argb) {
				graphics.fill(x1, y1, x2, y2, argb);
			}

			@Override
			public void part(String path, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight, int textureWidth, int textureHeight, int argb) {
				RenderSystem.enableBlend();
				graphics.setColor((argb >> 16 & 255) / 255F, (argb >> 8 & 255) / 255F, (argb & 255) / 255F, (argb >>> 24) / 255F);
				graphics.blit(texture(path), x, y, width, height, u, v, partWidth, partHeight, textureWidth, textureHeight);
				graphics.setColor(1F, 1F, 1F, 1F);
				RenderSystem.disableBlend();
			}

			@Override
			public void widget(AbstractWidget widget) {
				Minecraft client = Minecraft.getInstance();
				widget.render(graphics, (int) mouseX(client), (int) mouseY(client), 0F);
			}

			@Override
			public void at(float x, float y, float scale, Runnable content) {
				graphics.pose().pushPose();
				graphics.pose().translate(x, y, 0F);
				graphics.pose().scale(scale, scale, 1F);
				content.run();
				graphics.pose().popPose();
			}

			@Override
			public void clip(int x, int y, int width, int height, Runnable content) {
				graphics.enableScissor(x, y, x + width, y + height);

				try {
					content.run();
				} finally {
					graphics.disableScissor();
				}
			}

			@Override
			public void text(Component text, float x, float y, float scale, int argb) {
				graphics.pose().pushPose();
				graphics.pose().translate(x, y, 0F);
				graphics.pose().scale(scale, scale, 1F);
				graphics.drawString(Minecraft.getInstance().font, text, 0, 0, argb, false);
				graphics.pose().popPose();
			}

			@Override
			public void finish() {
				graphics.flush();
			}
		};
	}
}
