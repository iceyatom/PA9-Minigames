package com.iceyatom.pa9minigames.client.randominventory;

import com.iceyatom.pa9minigames.PA9Minigames;
import com.iceyatom.pa9minigames.randominventory.InventorySettings;
import com.iceyatom.pa9minigames.randominventory.RandomInventoryPayloads;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.resources.Identifier;

/** Client side of Random Inventory: the last settings the server sent, and the countdown text. */
public final class RandomInventoryClient {
	private static volatile RandomInventoryPayloads.Sync live;

	private RandomInventoryClient() {
	}

	/** Called once by the client entrypoint. */
	public static void init() {
		ClientPlayNetworking.registerGlobalReceiver(RandomInventoryPayloads.Sync.TYPE, (payload, context) -> live = payload);
		ClientPlayNetworking.registerGlobalReceiver(RandomInventoryPayloads.Countdown.TYPE,
				(payload, context) -> InventoryCountdown.show(payload.seconds()));
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
			live = null;
			InventoryCountdown.clear();
		});
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE,
				Identifier.fromNamespaceAndPath(PA9Minigames.MOD_ID, "random_inventory_countdown"), InventoryCountdown::extract);
	}

	/** The live settings, or null when not in a world whose server has the minigame. */
	static InventorySettings settings() {
		RandomInventoryPayloads.Sync sync = live;
		return sync == null ? null : sync.settings();
	}

	/** Only operators and the single-player host may change the settings. */
	static boolean canEdit() {
		RandomInventoryPayloads.Sync sync = live;
		return sync != null && sync.canEdit() && ClientPlayNetworking.canSend(RandomInventoryPayloads.Apply.TYPE);
	}

	/** For the minigame list: whether it is on, or null when unknown. */
	public static Boolean enabled() {
		InventorySettings settings = settings();
		return settings == null ? null : settings.enabled();
	}
}
