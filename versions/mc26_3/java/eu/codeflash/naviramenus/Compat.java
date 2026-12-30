package eu.codeflash.naviramenus;

import java.util.HashMap;
import java.util.Map;

import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Alles, was in Minecraft 26.3 anders heißt als in anderen Versionen. */
public final class Compat {
	private static final Map<String, Identifier> TEXTURES = new HashMap<>();

	private Compat() {
	}

	/** Der gerade offene Bildschirm oder {@code null}. */
	public static Screen screen(Minecraft client) {
		return client.gui.screen();
	}

	public static void open(java.util.function.UnaryOperator<Screen> next) {
		Minecraft client = Minecraft.getInstance();
		client.gui.setScreen(next.apply(screen(client)));
	}

	public static Identifier id(String path) {
		return Identifier.fromNamespaceAndPath("naviramenus", path);
	}

	private static Identifier texture(String path) {
		return TEXTURES.computeIfAbsent(path, Compat::id);
	}

	public static SoundEvent sound(String name) {
		return SoundEvent.createVariableRangeEvent(id(name));
	}

	public static Style font(Style style, String name) {
		return style.withFont(new FontDescription.Resource(id(name)));
	}

	/** Verlässt Welt oder Server wie der Knopf im Pausemenü. */
	static void leave(Minecraft client) {
		client.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
	}

	static KeyMapping key(String name, int code) {
		return KeyMappingHelper.registerKeyMapping(new KeyMapping(name, code, KeyMapping.Category.register(id("main"))));
	}

	/** Vanillas eigene, mit der Maus drehbare Skin-Vorschau. */
	public static AbstractWidget playerWidget(Minecraft client, int width, int height) {
		return new PlayerSkinWidget(width, height, client.getEntityModels(),
				client.getSkinManager().createLookup(client.getGameProfile(), false));
	}

	public static double mouseX(Minecraft client) {
		return client.mouseHandler.getScaledXPos(client.getWindow());
	}

	public static double mouseY(Minecraft client) {
		return client.mouseHandler.getScaledYPos(client.getWindow());
	}

	public static Gfx gfx(GuiGraphicsExtractor graphics) {
		return new Gfx() {
			@Override
			public void fill(int x1, int y1, int x2, int y2, int argb) {
				graphics.fill(x1, y1, x2, y2, argb);
			}

			@Override
			public void part(String path, int x, int y, int width, int height, float u, float v, int partWidth, int partHeight, int textureWidth, int textureHeight, int argb) {
				graphics.blit(RenderPipelines.GUI_TEXTURED, texture(path), x, y, u, v, width, height, partWidth, partHeight, textureWidth, textureHeight, argb);
			}

			@Override
			public void widget(AbstractWidget widget) {
				Minecraft client = Minecraft.getInstance();
				widget.extractRenderState(graphics, (int) mouseX(client), (int) mouseY(client), 0F);
			}

			@Override
			public void at(float x, float y, float scale, Runnable content) {
				graphics.pose().pushMatrix();
				graphics.pose().translate(x, y);
				graphics.pose().scale(scale, scale);
				content.run();
				graphics.pose().popMatrix();
			}

			@Override
			public void text(Component text, float x, float y, float scale, int argb) {
				graphics.pose().pushMatrix();
				graphics.pose().translate(x, y);
				graphics.pose().scale(scale, scale);
				graphics.text(Minecraft.getInstance().font, text, 0, 0, argb, false);
				graphics.pose().popMatrix();
			}
		};
	}
}
