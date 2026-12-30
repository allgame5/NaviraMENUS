package eu.codeflash.naviramenus;

import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;

/** Alles, was in Minecraft 1.21.2 – 1.21.5 anders heißt als in anderen Versionen. */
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
		Minecraft.getInstance().getTextureManager().register(IDS[image.ordinal()], texture(pixels));
	}

	/** Ab 1.21.5 möchte der Konstruktor zusätzlich einen Namen. */
	private static net.minecraft.client.renderer.texture.DynamicTexture texture(com.mojang.blaze3d.platform.NativeImage pixels) {
		try {
			for (var constructor : net.minecraft.client.renderer.texture.DynamicTexture.class.getConstructors()) {
				Class<?>[] types = constructor.getParameterTypes();

				if (types.length == 1 && types[0] == com.mojang.blaze3d.platform.NativeImage.class) {
					return (net.minecraft.client.renderer.texture.DynamicTexture) constructor.newInstance(pixels);
				}

				if (types.length == 2 && types[0] == java.util.function.Supplier.class && types[1] == com.mojang.blaze3d.platform.NativeImage.class) {
					return (net.minecraft.client.renderer.texture.DynamicTexture) constructor.newInstance((java.util.function.Supplier<String>) () -> "Navira", pixels);
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}

		throw new IllegalStateException("DynamicTexture ist unbekannt");
	}

	public static SoundEvent sound(String name) {
		return SoundEvent.createVariableRangeEvent(id(name));
	}

	public static Style font(Style style, String name) {
		return style.withFont(id(name));
	}

	/** Vanillas eigene, mit der Maus drehbare Skin-Vorschau. */
	public static AbstractWidget playerWidget(Minecraft client, int width, int height) {
		return new PlayerSkinWidget(width, height, client.getEntityModels(),
				client.getSkinManager().lookupInsecure(client.getGameProfile()));
	}

	public static double mouseX(Minecraft client) {
		return client.mouseHandler.xpos() * client.getWindow().getGuiScaledWidth() / client.getWindow().getScreenWidth();
	}

	public static double mouseY(Minecraft client) {
		return client.mouseHandler.ypos() * client.getWindow().getGuiScaledHeight() / client.getWindow().getScreenHeight();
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
				graphics.blit(RenderType::guiTextured, ids[image.ordinal()], x, y, u, v, width, height, textureWidth, textureHeight);
			}

			@Override
			public void sprite(String name, int x, int y, int width, int height) {
				graphics.blitSprite(RenderType::guiTextured, id(name), x, y, width, height);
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
