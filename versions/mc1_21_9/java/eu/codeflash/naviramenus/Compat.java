package eu.codeflash.naviramenus;

import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Alles, was in Minecraft 1.21.9 – 1.21.10 anders heißt als in anderen Versionen. */
public final class Compat {
	private static final ResourceLocation[] IDS = Arrays.stream(Gfx.Image.values())
			.map(image -> ResourceLocation.fromNamespaceAndPath("naviramenus", image.path))
			.toArray(ResourceLocation[]::new);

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

	/** Datei unter assets/minecraft, auch aus Ressourcenpaketen, oder {@code null}. */
	public static java.io.InputStream vanilla(String path) {
		try {
			var resource = Minecraft.getInstance().getResourceManager().getResource(ResourceLocation.fromNamespaceAndPath("minecraft", path));
			return resource.isPresent() ? resource.get().open() : null;
		} catch (java.io.IOException | RuntimeException e) {
			return null;
		}
	}

	/** Macht ein im Spiel entstandenes Bild unter dem Namen von {@code image} verfügbar. Nur im Hauptthread. */
	public static void register(Gfx.Image image, com.mojang.blaze3d.platform.NativeImage pixels) {
		Minecraft.getInstance().getTextureManager().register(IDS[image.ordinal()], new net.minecraft.client.renderer.texture.DynamicTexture(() -> image.path, pixels));
	}

	public static SoundEvent sound(String name) {
		return SoundEvent.createVariableRangeEvent(id(name));
	}

	public static Style font(Style style, String name) {
		return style.withFont(new FontDescription.Resource(id(name)));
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

	public static Gfx gfx(GuiGraphics graphics) {
		ResourceLocation[] ids = IDS;
		return new Gfx() {
			@Override
			public void fill(int x1, int y1, int x2, int y2, int argb) {
				graphics.fill(x1, y1, x2, y2, argb);
			}

			@Override
			public void image(Image image, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
				graphics.blit(RenderPipelines.GUI_TEXTURED, ids[image.ordinal()], x, y, u, v, width, height, textureWidth, textureHeight);
			}

			@Override
			public void sprite(String name, int x, int y, int width, int height) {
				graphics.blitSprite(RenderPipelines.GUI_TEXTURED, id(name), x, y, width, height);
			}

			@Override
			public void text(Component text, float x, float y, float scale, int argb) {
				graphics.pose().pushMatrix();
				graphics.pose().translate(x, y);
				graphics.pose().scale(scale, scale);
				graphics.drawString(Minecraft.getInstance().font, text, 0, 0, argb, false);
				graphics.pose().popMatrix();
			}
		};
	}
}
