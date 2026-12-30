package com.iceyatom.pa9minigames.randominventory;

import com.iceyatom.pa9minigames.PA9Minigames;
import com.iceyatom.pa9minigames.surprisedrops.LootReplacer;
import com.iceyatom.pa9minigames.surprisedrops.SurpriseDrops;
import com.iceyatom.pa9minigames.surprisedrops.SurpriseDropsServer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * The Random Inventory minigame: at a fixed interval, every affected player's hotbar and main
 * inventory are overwritten with random items in random amounts. Armor and offhand are left alone.
 * Runs on the logical server, on the server thread.
 */
public final class RandomInventory {
	public static final String ID = "randominventory";
	private static final Logger LOGGER = LoggerFactory.getLogger(PA9Minigames.NAME + "/Random Inventory");

	/** One world runs at a time, so one timer is enough. It restarts when a world loads. */
	private static final FillTimer TIMER = new FillTimer();

	private RandomInventory() {
	}

	/** Called once by {@link PA9Minigames}. */
	public static void init() {
		PayloadTypeRegistry.serverboundPlay().register(RandomInventoryPayloads.Apply.TYPE, RandomInventoryPayloads.Apply.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RandomInventoryPayloads.Sync.TYPE, RandomInventoryPayloads.Sync.CODEC);
		PayloadTypeRegistry.clientboundPlay().register(RandomInventoryPayloads.Countdown.TYPE, RandomInventoryPayloads.Countdown.CODEC);
		ServerPlayNetworking.registerGlobalReceiver(RandomInventoryPayloads.Apply.TYPE, RandomInventory::onApply);

		ServerLifecycleEvents.SERVER_STARTED.register(server ->
				TIMER.restart(InventoryWorldState.get(server).settings().intervalSeconds()));
		ServerTickEvents.END_SERVER_TICK.register(RandomInventory::tick);
		ServerPlayConnectionEvents.JOIN.register((handler, sender, server) ->
				sync(handler.getPlayer(), InventoryWorldState.get(server).settings()));
	}

	private static void tick(MinecraftServer server) {
		InventorySettings settings = InventoryWorldState.get(server).settings();
		// The timer waits while nobody is online.
		if (!settings.enabled() || server.getPlayerList().getPlayers().isEmpty()) {
			return;
		}
		int due = TIMER.tick(settings.intervalSeconds());
		if (due == FillTimer.NOTHING) {
			return;
		}
		for (ServerPlayer player : server.getPlayerList().getPlayers()) {
			// A dead player has already dropped their items and has no inventory to fill until they respawn.
			if (!player.isAlive() || !affects(settings, player)) {
				continue;
			}
			if (due != FillTimer.FILL || fill(player, settings)) {
				announce(player, due);
			}
		}
	}

	private static boolean affects(InventorySettings settings, ServerPlayer player) {
		return switch (player.gameMode()) {
			case SURVIVAL -> settings.affectSurvival();
			case CREATIVE -> settings.affectCreative();
			case ADVENTURE -> settings.affectAdventure();
			case SPECTATOR -> false;
		};
	}

	/** @return whether the inventory was filled. It is only touched once every new item is ready. */
	private static boolean fill(ServerPlayer player, InventorySettings settings) {
		List<ItemStack> stacks = new ArrayList<>(Inventory.INVENTORY_SIZE);
		try {
			LootContext context = new LootContext.Builder(new LootParams.Builder(player.level())
					.withParameter(LootContextParams.ORIGIN, player.position())
					.create(LootContextParamSets.CHEST)).create(Optional.empty());
			// Finding a structure for an explorer map can take seconds, which would freeze the game at every fill.
			SurpriseDrops.withoutMapSearches(() -> {
				for (int slot = 0; slot < Inventory.INVENTORY_SIZE; slot++) {
					stacks.add(randomStack(settings, context));
				}
			});
		} catch (RuntimeException e) {
			LOGGER.warn("Could not make random items for {}; their inventory was left as it was", player.getName().getString(), e);
			return false;
		}
		// Slots 0-8 are the hotbar and 9-35 the main inventory; armor and offhand come after them.
		for (int slot = 0; slot < stacks.size(); slot++) {
			player.getInventory().setItem(slot, stacks.get(slot));
		}
		return true;
	}

	private static ItemStack randomStack(InventorySettings settings, LootContext context) {
		ItemStack stack = LootReplacer.randomItem(settings.survivalItemsOnly(), context);
		if (stack.isEmpty()) {
			return stack; // every item is excluded
		}
		int limit = stack.getMaxStackSize();
		stack.setCount(context.getRandom().nextIntBetweenInclusive(settings.minFor(limit), settings.maxFor(limit)));
		return stack;
	}

	/** Shows the countdown. Players without the mod get the same text as a vanilla title. */
	private static void announce(ServerPlayer player, int seconds) {
		if (ServerPlayNetworking.canSend(player, RandomInventoryPayloads.Countdown.TYPE)) {
			ServerPlayNetworking.send(player, new RandomInventoryPayloads.Countdown(seconds));
			return;
		}
		boolean filled = seconds == FillTimer.FILL;
		player.connection.send(new ClientboundSetTitlesAnimationPacket(0, 25, 5));
		player.connection.send(new ClientboundSetSubtitleTextPacket(
				Component.literal(filled ? "Inventory randomized!" : "Random Inventory in")));
		player.connection.send(new ClientboundSetTitleTextPacket(filled
				? Component.empty()
				: Component.literal(Integer.toString(seconds)).withStyle(ChatFormatting.GOLD)));
	}

	private static void sync(ServerPlayer player, InventorySettings settings) {
		if (ServerPlayNetworking.canSend(player, RandomInventoryPayloads.Sync.TYPE)) {
			ServerPlayNetworking.send(player, new RandomInventoryPayloads.Sync(settings, SurpriseDropsServer.canEdit(player)));
		}
	}

	/** Checks permission and ranges again: a client can send anything. */
	private static void onApply(RandomInventoryPayloads.Apply payload, ServerPlayNetworking.Context context) {
		ServerPlayer player = context.player();
		MinecraftServer server = context.server();
		InventoryWorldState state = InventoryWorldState.get(server);
		InventorySettings old = state.settings();
		InventorySettings settings = payload.settings();
		if (!SurpriseDropsServer.canEdit(player) || !settings.isValid()) {
			LOGGER.warn("Ignored Random Inventory settings from {}: no permission, or a value out of range", player.getName().getString());
			sync(player, old);
			return;
		}
		state.setSettings(settings);
		boolean turnedOn = settings.enabled() && !old.enabled();
		if (turnedOn || settings.intervalSeconds() != old.intervalSeconds()) {
			TIMER.restart(settings.intervalSeconds());
		}
		for (ServerPlayer online : server.getPlayerList().getPlayers()) {
			sync(online, settings);
		}
		String message = settings.enabled() == old.enabled() ? "saved" : settings.enabled() ? "on" : "off";
		player.sendSystemMessage(Component.translatable("randominventory.message." + message, settings.intervalSeconds()), true);
	}
}
