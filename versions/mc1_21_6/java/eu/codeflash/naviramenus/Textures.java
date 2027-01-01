package eu.codeflash.naviramenus;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;

/** Übergibt ein Bild an die Grafikkarte, unter dem Pfad für {@link Gfx#part}. */
final class Textures {
	private Textures() {
	}

	static void upload(String path, NativeImage image) {
		Minecraft.getInstance().getTextureManager().register(Compat.id(path), new DynamicTexture(() -> path, image));
	}
}
