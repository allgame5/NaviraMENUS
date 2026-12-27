package eu.codeflash.naviramenus;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.network.chat.Component;

/** Meldet die abschaltbaren Teile (HUD, Fenster, Schrift) als eingebaute Ressourcenpakete an. */
public final class NaviraMenus implements ClientModInitializer {
	@Override
	@SuppressWarnings("deprecation")
	public void onInitializeClient() {
		Settings.load();
		// Texturen liegen in der äußeren Jar, die in allen Versionen „naviramenus“ heißt.
		ModContainer container = FabricLoader.getInstance().getModContainer("naviramenus").orElseThrow();

		for (Pack pack : Pack.values()) {
			ResourceManagerHelper.registerBuiltinResourcePack(Compat.id(pack.path), container,
					Component.translatable(pack.title), ResourcePackActivationType.DEFAULT_ENABLED);
		}
	}
}
