package eu.codeflash.naviramenus;

import com.mojang.blaze3d.platform.InputConstants;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.resource.ResourceManagerHelper;
import net.fabricmc.fabric.api.resource.ResourcePackActivationType;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.client.KeyMapping;
import net.minecraft.network.chat.Component;

/** Meldet die abschaltbaren Teile (Knöpfe, Schrift) als eingebaute Ressourcenpakete an. */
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

		ClientLifecycleEvents.CLIENT_STARTED.register(client -> Pack.apply());
		ClientTickEvents.END_CLIENT_TICK.register(Theme::tick);
		ClientTickEvents.END_CLIENT_TICK.register(WorldLink::tick);
		KeyMapping change = Compat.key("key.naviramenus.switch", InputConstants.KEY_J);
		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (change.consumeClick()) {
				if (client.level != null && Compat.screen(client) == null) {
					LayoutScreen.change();
				}
			}
		});
	}
}
