package eu.codeflash.naviramenus;

import java.lang.reflect.Constructor;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;

/** Übergibt ein Bild an die Grafikkarte, unter dem Pfad für {@link Gfx#part}. */
final class Textures {
	private Textures() {
	}

	/** Mit 1.21.5 kam ein Name für die Fehlersuche dazu, diese Klasse gilt aber auch für 1.21.3. */
	static void upload(String path, NativeImage image) {
		Minecraft.getInstance().getTextureManager().register(Compat.id(path), texture(path, image));
	}

	private static DynamicTexture texture(String path, NativeImage image) {
		try {
			for (Constructor<?> constructor : DynamicTexture.class.getConstructors()) {
				Class<?>[] types = constructor.getParameterTypes();

				if (types.length == 1 && types[0] == NativeImage.class) {
					return (DynamicTexture) constructor.newInstance(image);
				}

				if (types.length == 2 && types[0] == Supplier.class && types[1] == NativeImage.class) {
					return (DynamicTexture) constructor.newInstance((Supplier<String>) () -> path, image);
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}

		throw new IllegalStateException("DynamicTexture");
	}
}
