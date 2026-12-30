package com.iceyatom.pa9minigames.client.tiktoklive;

import com.iceyatom.pa9minigames.client.HudText;
import com.iceyatom.pa9minigames.tiktoklive.GiftQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;

/** "Name / sent Rose x5! / to spawn a creeper" above the crosshair for a few seconds, with a note block bell. */
final class GiftNotification {
	private static final long SHOW_MS = 3_000;
	private static final long FADE_MS = 500;
	private static final int COLOR_NAME = 0xFFD54A;
	private static final int COLOR_GIFT = 0xFFFFFF;
	private static final int COLOR_DESCRIPTION = 0xFFF0B0;

	private static Component name;
	private static Component gift;
	private static Component description;
	private static long shownAt;

	private GiftNotification() {
	}

	static void show(GiftQueue.Run run) {
		name = Component.literal(run.name());
		gift = run.count() > 1
				? Component.translatable("tiktoklive.notification.many", run.gift(), run.count())
				: Component.translatable("tiktoklive.notification.one", run.gift());
		description = Component.literal(run.description());
		shownAt = System.currentTimeMillis();
		Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.NOTE_BLOCK_BELL, 1.0F, 0.6F));
	}

	static void clear() {
		name = null;
	}

	static boolean isVisible() {
		return name != null && System.currentTimeMillis() - shownAt < SHOW_MS;
	}

	/** Above the crosshair. */
	static void extract(GuiGraphicsExtractor graphics) {
		extract(graphics, graphics.guiHeight() / 2);
	}

	/** @param base the message is drawn just above this height */
	static void extract(GuiGraphicsExtractor graphics, int base) {
		if (name == null) {
			return;
		}
		long left = SHOW_MS - (System.currentTimeMillis() - shownAt);
		if (left <= 0) {
			name = null;
			return;
		}
		int alpha = HudText.fade(left, FADE_MS);
		HudText.centered(graphics, name, base - 62, 2.0F, alpha | COLOR_NAME);
		HudText.centered(graphics, gift, base - 40, 1.25F, alpha | COLOR_GIFT);
		HudText.centered(graphics, description, base - 24, 1.0F, alpha | COLOR_DESCRIPTION);
	}
}
