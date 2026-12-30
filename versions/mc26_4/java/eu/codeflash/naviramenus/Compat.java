package eu.codeflash.naviramenus;

import java.util.Arrays;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.PlayerSkinWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FontDescription;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Alles, was in Minecraft 26.4 – 26.4.1 anders heißt als in anderen Versionen. */
public final class Compat {
	private static final Identifier[] IDS = Arrays.stream(Gfx.Image.values())
			.map(image -> Identifier.fromNamespaceAndPath("naviramenus", image.path))
			.toArray(Identifier[]::new);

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

	/** Datei unter assets/minecraft, auch aus Ressourcenpaketen, oder {@code null}. */
	public static java.io.InputStream vanilla(String path) {
		try {
			var resource = Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("minecraft", path));
			return resource.isPresent() ? resource.get().open() : null;
		} catch (java.io.IOException | RuntimeException e) {
			return null;
		}
	}

	private static final java.util.Map<Gfx.Image, net.minecraft.client.renderer.texture.TextureResources> TEXTURES = new java.util.EnumMap<>(Gfx.Image.class);

	/** Macht ein im Spiel entstandenes Bild unter dem Namen von {@code image} verfügbar. Nur im Hauptthread. */
	public static void register(Gfx.Image image, com.mojang.blaze3d.platform.NativeImage pixels) {
		var texture = net.minecraft.client.renderer.texture.TextureResources.from2dImage(() -> image.path, pixels);
		pixels.close();
		Minecraft.getInstance().getTextureManager().registerProvider(IDS[image.ordinal()], new net.minecraft.client.renderer.texture.ExternalTextureProvider(texture));
		var before = TEXTURES.put(image, texture);

		if (before != null) {
			before.close();
		}
	}

	public static Holder<SoundEvent> sound(String name) {
		return Holder.direct(SoundEvent.createVariableRangeEvent(id(name)));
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

	public static Gfx gfx(GuiGraphicsExtractor graphics) {
		Identifier[] ids = IDS;
		return new Gfx() {
			@Override
			public void fill(int x1, int y1, int x2, int y2, int argb) {
				graphics.fill(x1, y1, x2, y2, argb);
			}

			@Override
			public void image(Image image, int x, int y, float u, float v, int width, int height, int textureWidth, int textureHeight) {
				graphics.blit(GuiPipeline.TEXTURED, ids[image.ordinal()], x, y, u, v, width, height, textureWidth, textureHeight);
			}

			@Override
			public void sprite(String name, int x, int y, int width, int height) {
				graphics.blitSprite(GuiPipeline.TEXTURED, id(name), x, y, width, height);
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
