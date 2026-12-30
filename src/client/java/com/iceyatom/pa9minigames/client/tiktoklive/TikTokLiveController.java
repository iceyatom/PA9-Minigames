package com.iceyatom.pa9minigames.client.tiktoklive;

import com.iceyatom.pa9minigames.PA9Minigames;
import com.iceyatom.pa9minigames.tiktoklive.ActionType;
import com.iceyatom.pa9minigames.tiktoklive.EffectTimers;
import com.iceyatom.pa9minigames.tiktoklive.GiftAction;
import com.iceyatom.pa9minigames.tiktoklive.GiftQueue;
import com.iceyatom.pa9minigames.tiktoklive.GiftText;
import com.iceyatom.pa9minigames.tiktoklive.GiftTracker;
import com.iceyatom.pa9minigames.tiktoklive.TikTokLiveSettings;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.LevelBasedPermissionSet;

import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

/**
 * TikTok Live: gifts on a live stream run commands or change the picture in a world this player
 * hosts. Everything runs in the host's client; the commands run on its built-in server. Client thread only.
 */
public final class TikTokLiveController {
	public static final String ID = "tiktoklive";

	private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve(TikTokLiveSettings.FILE_NAME);
	private static final GiftTracker TRACKER = new GiftTracker();
	private static final GiftQueue QUEUE = new GiftQueue();
	private static final EffectTimers EFFECTS = new EffectTimers();
	private static TikTokLiveSettings settings = new TikTokLiveSettings();
	private static TikTokConnection connection;
	private static Component lastGift;
	private static int testCount;

	private TikTokLiveController() {
	}

	/** Called once by the client entrypoint. */
	public static void init() {
		settings = TikTokLiveSettings.load(CONFIG);
		connection = new TikTokConnection(Minecraft.getInstance(), TikTokLiveController::onGift);
		NukeBlast.init();
		ClientTickEvents.START_CLIENT_TICK.register(client -> NukeCutscene.beforeTick());
		ClientTickEvents.END_CLIENT_TICK.register(TikTokLiveController::tick);
		ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> client.execute(TikTokLiveController::leaveWorld));
		HudElementRegistry.attachElementAfter(VanillaHudElements.TITLE_AND_SUBTITLE,
				Identifier.fromNamespaceAndPath(PA9Minigames.MOD_ID, "tiktok_gift"), GiftNotification::extract);
	}

	static TikTokLiveSettings settings() {
		return settings;
	}

	static void save() {
		settings.save(CONFIG);
	}

	static TikTokConnection connection() {
		return connection;
	}

	static GiftQueue queue() {
		return QUEUE;
	}

	static boolean hasWork() {
		return QUEUE.size() > 0 || !EFFECTS.active().isEmpty() || NukeCutscene.isRunning();
	}

	/** Drops everything that is waiting, ends the screen effects and calls off a falling nuke. */
	static void clearWork() {
		NukeCutscene.stop();
		QUEUE.clear();
		EFFECTS.clear();
	}

	/** Called every frame with the list of screen effects to draw. */
	public static void addScreenEffects(List<Identifier> effects) {
		for (ActionType effect : EFFECTS.active()) {
			effects.add(Identifier.fromNamespaceAndPath(PA9Minigames.MOD_ID, effect.id()));
		}
	}

	/** Whether a gift message is on screen, so that other text can keep out of its way. */
	public static boolean isGiftMessageVisible() {
		return GiftNotification.isVisible();
	}

	/** The latest gift on the stream, listed or not, or null. Helps with finding a gift's exact name. */
	static Component lastGift() {
		return lastGift;
	}

	/** Gift commands only run in worlds this player hosts: single-player, or opened to LAN. */
	static boolean isHosting() {
		Minecraft minecraft = Minecraft.getInstance();
		return minecraft.player != null && minecraft.getSingleplayerServer() != null;
	}

	/** For the minigame list: ON while connected, or null when not in a world this player hosts. */
	public static Boolean enabled() {
		return isHosting() ? connection.state() == TikTokConnection.State.CONNECTED : null;
	}

	/** Queues one line as if somebody had sent its gift once. */
	static void test(GiftAction action) {
		GiftTracker.Update update = new GiftTracker.Update("test:" + testCount++, "test_user", "Test User", action.gift.trim(), 1, 1, true);
		QUEUE.add(update, List.of(action));
	}

	private static void onGift(GiftTracker.Message message) {
		lastGift = Component.translatable("tiktoklive.screen.last_gift", GiftText.displaySafe(message.gift()), Math.max(1, message.total()));
		GiftTracker.Update update = TRACKER.accept(message, System.currentTimeMillis());
		if (update != null) {
			QUEUE.add(update, settings.gifts);
		}
	}

	private static void tick(Minecraft minecraft) {
		long now = System.currentTimeMillis();
		connection.tick(now);
		for (GiftTracker.Update update : TRACKER.expire(now)) {
			QUEUE.add(update, settings.gifts);
		}
		// While the game is paused the server doesn't tick, so gifts wait in the queue and effects keep their time.
		if (isHosting() && !minecraft.isPaused()) {
			EFFECTS.tick();
			NukeCutscene.tick();
			// Gifts also wait for a nuke to finish and for the host to respawn.
			boolean ready = !NukeCutscene.isRunning() && minecraft.player.isAlive();
			GiftQueue.Run run = ready ? QUEUE.poll(now, settings.cooldownMs()) : null;
			if (run != null) {
				run(minecraft, run);
			}
		}
	}

	private static void run(Minecraft minecraft, GiftQueue.Run run) {
		switch (run.type()) {
			case COMMAND -> runCommand(minecraft, run.command());
			case NUKE -> NukeCutscene.start(minecraft, run.killEveryone());
			default -> EFFECTS.add(run.type(), run.effectSeconds());
		}
		if (run.announce()) {
			GiftNotification.show(run);
		}
	}

	private static void runCommand(Minecraft minecraft, String command) {
		IntegratedServer server = minecraft.getSingleplayerServer();
		UUID host = minecraft.player.getUUID();
		server.execute(() -> {
			ServerPlayer player = server.getPlayerList().getPlayer(host);
			if (player != null) {
				server.getCommands().performPrefixedCommand(
						player.createCommandSourceStack().withPermission(LevelBasedPermissionSet.OWNER), command);
			}
		});
	}

	private static void leaveWorld() {
		connection.close();
		clearWork();
		TRACKER.clear();
		lastGift = null;
		GiftNotification.clear();
	}
}
