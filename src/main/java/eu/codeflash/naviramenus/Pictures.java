package eu.codeflash.naviramenus;

import java.io.IOException;
import java.lang.reflect.Constructor;
import java.util.function.Supplier;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.renderer.texture.DynamicTexture;

/** Macht Bilder aus Dateien zu Texturen, etwa Skins und Cover. Nur im Zeichen-Thread aufrufen. */
final class Pictures {
	private Pictures() {
	}

	static boolean load(String path, byte[] png) {
		try {
			Compat.upload(path, texture(path, NativeImage.read(png)));
			return true;
		} catch (IOException | RuntimeException e) {
			System.err.println("[Navira Menus] Bild nicht lesbar: " + e);
			return false;
		}
	}

	static boolean skin(String path, byte[] png) {
		try {
			NativeImage image = NativeImage.read(png);

			if (image.getWidth() != 64 || image.getHeight() != 64 && image.getHeight() != 32) {
				image.close();
				return false;
			}

			Compat.upload(path, texture(path, image.getHeight() == 32 ? modern(image) : image));
			return true;
		} catch (IOException | RuntimeException e) {
			System.err.println("[Navira Menus] Skin nicht lesbar: " + e);
			return false;
		}
	}

	/** Alte Skins sind halb so hoch. Linker Arm und linkes Bein sind Spiegelbilder der rechten, wie in Minecraft. */
	private static NativeImage modern(NativeImage old) {
		NativeImage image = new NativeImage(64, 64, true);
		old.copyRect(image, 0, 0, 0, 0, 64, 32, false, false);
		old.close();
		int[][] parts = { { 4, 16, 16, 4 }, { 8, 16, 16, 4 }, { 0, 20, 24, 12 }, { 4, 20, 16, 12 }, { 8, 20, 8, 12 }, { 12, 20, 16, 12 },
				{ 44, 16, -8, 4 }, { 48, 16, -8, 4 }, { 40, 20, 0, 12 }, { 44, 20, -8, 12 }, { 48, 20, -16, 12 }, { 52, 20, -8, 12 } };

		for (int[] part : parts) {
			image.copyRect(part[0], part[1], part[2], 32, 4, part[3], true, false);
		}

		return image;
	}

	/** Ab 1.21.5 will Minecraft zusätzlich einen Namen für die Fehlersuche. */
	private static DynamicTexture texture(String name, NativeImage image) {
		try {
			for (Constructor<?> constructor : DynamicTexture.class.getConstructors()) {
				Class<?>[] types = constructor.getParameterTypes();

				if (types.length == 1 && types[0] == NativeImage.class) {
					return (DynamicTexture) constructor.newInstance(image);
				}

				if (types.length == 2 && types[0] == Supplier.class && types[1] == NativeImage.class) {
					return (DynamicTexture) constructor.newInstance((Supplier<String>) () -> name, image);
				}
			}
		} catch (ReflectiveOperationException e) {
			throw new IllegalStateException(e);
		}

		throw new IllegalStateException("DynamicTexture");
	}
}
