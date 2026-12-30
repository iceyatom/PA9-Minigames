package com.iceyatom.pa9minigames.client.randominventory;

import com.iceyatom.pa9minigames.client.HudText;
import com.iceyatom.pa9minigames.client.tiktoklive.TikTokLiveController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/**
 * "Random Inventory in / 5" in the style of the TikTok Live gift message, then "Inventory randomized!".
 * It sits above the crosshair, clear of the chat, and moves up while a gift message uses that space.
 */
final class InventoryCountdown {
	/** A little over a second, so a number stays until the next one replaces it. */
	private static final long NUMBER_MS = 1_250;
	private static final long FILLED_MS = 2_000;
	private static final long FADE_MS = 250;
	private static final int COLOR_LABEL = 0xFFFFFF;
	private static final int COLOR_NUMBER = 0xFFD54A;

	private static int seconds;
	private static long hideAt;

	private InventoryCountdown() {
	}

	/** @param newSeconds seconds until the fill, or 0 when it has just happened */
	static void show(int newSeconds) {
		seconds = newSeconds;
		boolean filled = seconds <= 0;
		hideAt = System.currentTimeMillis() + (filled ? FILLED_MS : NUMBER_MS);
		Minecraft.getInstance().getSoundManager().play(filled
				? SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 1.5F, 0.6F)
				: SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_HAT, 1.0F, 0.6F));
	}

	static void clear() {
		hideAt = 0;
	}

	static void extract(GuiGraphicsExtractor graphics) {
		long left = hideAt - System.currentTimeMillis();
		if (left <= 0) {
			return;
		}
		int alpha = HudText.fade(left, FADE_MS);
		int y = graphics.guiHeight() / 2 - (TikTokLiveController.isGiftMessageVisible() ? 106 : 62);
		if (seconds <= 0) {
			HudText.centered(graphics, Component.translatable("randominventory.countdown.filled"), y, 1.25F, alpha | COLOR_NUMBER);
			return;
		}
		HudText.centered(graphics, Component.translatable("randominventory.countdown.label"), y, 1.25F, alpha | COLOR_LABEL);
		HudText.centered(graphics, Component.literal(Integer.toString(seconds)), y + 15, 2.5F, alpha | COLOR_NUMBER);
	}
}
