package eu.codeflash.naviramenus;

import java.util.HashMap;
import java.util.Map;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.textures.FilterMode;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.ExternalTextureProvider;
import net.minecraft.client.renderer.texture.TextureResources;

/** Übergibt ein Bild an die Grafikkarte, unter dem Pfad für {@link Gfx#part}. */
final class Textures {
	private static final Map<String, TextureResources> LOADED = new HashMap<>();

	private Textures() {
	}

	static void upload(String path, NativeImage image) {
		try (image) {
			TextureResources texture = TextureResources.from2dImage(() -> path, image, RenderSystem.getSamplerCache().getRepeat(FilterMode.NEAREST));
			Minecraft.getInstance().getTextureManager().registerProvider(Compat.id(path), new ExternalTextureProvider(texture));
			TextureResources old = LOADED.put(path, texture);

			if (old != null) {
				old.close();
			}
		}
	}
}
