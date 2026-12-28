package com.iceyatom.pa9minigames.client.surprisedrops;

import com.iceyatom.pa9minigames.surprisedrops.SurpriseDrops;
import com.iceyatom.pa9minigames.surprisedrops.SurpriseDropsConfig;
import com.iceyatom.pa9minigames.surprisedrops.network.SurpriseDropsPayloads;
import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;

/**
 * Client side of Surprise Drops: the settings keybind (FR-03) and the client side of
 * settings synchronisation (PKT-04). Contains no drop logic.
 */
public final class SurpriseDropsClient {
	private static KeyMapping openConfigKey;

	private SurpriseDropsClient() {
	}

	/** Called once by the client entrypoint, with the mod's section of the Controls screen. */
	public static void init(KeyMapping.Category category) {
		// FR-03: keybind, default unbound (configurable in surprisedrops.toml and the Controls screen).
		InputConstants.Key defaultKey = defaultKey(SurpriseDropsConfig.get().openConfigKeybind);
		openConfigKey = KeyMappingHelper.registerKeyMapping(new KeyMapping("key.surprisedrops.open_config",
				defaultKey.getType(), defaultKey.getValue(), category));

		ClientTickEvents.END_CLIENT_TICK.register(client -> {
			while (openConfigKey.consumeClick()) {
				if (client.player != null && client.gui.screen() == null) {
					client.gui.setScreen(new SurpriseDropsConfigScreen(null));
				}
			}
		});

		ClientPlayNetworking.registerGlobalReceiver(SurpriseDropsPayloads.Sync.TYPE, (payload, context) -> {
			ClientState.update(payload.settings(), payload.canEdit());
			if (context.client().gui.screen() instanceof SurpriseDropsConfigScreen screen) {
				screen.onServerSync(payload.settings());
			} else if (context.client().gui.screen() instanceof LootTableScreen screen) {
				screen.requestTables(); // seed or pool may have changed
			}
		});
		ClientPlayNetworking.registerGlobalReceiver(SurpriseDropsPayloads.TableList.TYPE, (payload, context) -> {
			if (context.client().gui.screen() instanceof LootTableScreen screen) {
				screen.setData(payload);
			}
		});
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ClientState.clear());
	}

	private static InputConstants.Key defaultKey(String name) {
		if (name == null || name.isBlank() || name.equalsIgnoreCase("unbound")) {
			return InputConstants.UNKNOWN;
		}
		try {
			return InputConstants.getKey(name.trim());
		} catch (RuntimeException e) {
			SurpriseDrops.LOGGER.warn("Unknown open_config_keybind '{}', leaving it unbound", name);
			return InputConstants.UNKNOWN;
		}
	}
}
