package com.iceyatom.pa9minigames.client;

import com.iceyatom.pa9minigames.client.randominventory.RandomInventoryClient;
import com.iceyatom.pa9minigames.client.randominventory.RandomInventoryScreen;
import com.iceyatom.pa9minigames.client.surprisedrops.ClientState;
import com.iceyatom.pa9minigames.client.surprisedrops.SurpriseDropsConfigScreen;
import com.iceyatom.pa9minigames.client.tiktoklive.TikTokLiveController;
import com.iceyatom.pa9minigames.client.tiktoklive.TikTokLiveScreen;
import com.iceyatom.pa9minigames.randominventory.RandomInventory;
import com.iceyatom.pa9minigames.surprisedrops.DropSettings;
import com.iceyatom.pa9minigames.surprisedrops.SurpriseDrops;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

/**
 * One row of the {@link MinigamesScreen}. To add a minigame, add an entry to {@link #ALL} and the
 * {@code pa9minigames.minigame.<id>.name} and {@code .description} language keys.
 *
 * @param id       the minigame's own ID, used for its language keys
 * @param icon     item drawn at the left of the row
 * @param enabled  whether it is on in the current world, or {@code null} when that is unknown
 *                 (not in a world, or the server does not have the mod)
 * @param settings creates its settings screen, given the screen to return to
 */
public record Minigame(String id, Item icon, Supplier<Boolean> enabled, UnaryOperator<Screen> settings) {
	/** Every available minigame, in the order the list shows them. */
	public static final List<Minigame> ALL = List.of(
			new Minigame(SurpriseDrops.ID, Items.CHEST, Minigame::surpriseDropsEnabled, SurpriseDropsConfigScreen::new),
			new Minigame(RandomInventory.ID, Items.ENDER_CHEST, RandomInventoryClient::enabled, RandomInventoryScreen::new),
			new Minigame(TikTokLiveController.ID, Items.NOTE_BLOCK, TikTokLiveController::enabled, TikTokLiveScreen::new)
	);

	public Component name() {
		return Component.translatable("pa9minigames.minigame." + id + ".name");
	}

	public Component description() {
		return Component.translatable("pa9minigames.minigame." + id + ".description");
	}

	private static Boolean surpriseDropsEnabled() {
		DropSettings live = ClientState.settings();
		return live == null ? null : live.enabled();
	}
}
