package com.iceyatom.pa9minigames.client;

import com.iceyatom.pa9minigames.PA9Minigames;
import com.iceyatom.pa9minigames.client.randominventory.RandomInventoryClient;
import com.iceyatom.pa9minigames.client.surprisedrops.SurpriseDropsClient;
import com.iceyatom.pa9minigames.client.tiktoklive.TikTokLiveController;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.Screens;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/** Client entrypoint: the pause menu button, and the client side of every minigame. */
public class PA9MinigamesClient implements ClientModInitializer {
	@Override
	public void onInitializeClient() {
		KeyMapping.Category keys = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(PA9Minigames.MOD_ID, "main"));
		SurpriseDropsClient.init(keys);
		RandomInventoryClient.init();
		TikTokLiveController.init();

		// Uses Fabric's screen event instead of a PauseScreen mixin; the button is added after the
		// vanilla widgets are laid out.
		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof PauseScreen pause && pause.showsPauseMenu()) {
				Screens.getWidgets(screen).add(Button.builder(Component.translatable("pa9minigames.button.pause"),
								b -> client.gui.setScreen(new MinigamesScreen(screen)))
						.bounds(4, scaledHeight - 24, 100, 20)
						.build());
			}
		});
	}
}
