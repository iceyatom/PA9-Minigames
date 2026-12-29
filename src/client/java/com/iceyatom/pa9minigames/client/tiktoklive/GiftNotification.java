package com.iceyatom.pa9minigames.client.tiktoklive;

import com.iceyatom.pa9minigames.tiktoklive.GiftQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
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
		int alpha = (int) Math.clamp(255 * left / FADE_MS, 8, 255) << 24;
		line(graphics, name, base - 62, 2.0F, alpha | COLOR_NAME);
		line(graphics, gift, base - 40, 1.25F, alpha | COLOR_GIFT);
		line(graphics, description, base - 24, 1.0F, alpha | COLOR_DESCRIPTION);
	}

	/** Centered text, scaled down if it would not fit the screen. */
	private static void line(GuiGraphicsExtractor graphics, Component text, int y, float scale, int color) {
		Font font = Minecraft.getInstance().font;
		float fitted = Math.min(scale, (graphics.guiWidth() - 20) / (float) Math.max(1, font.width(text)));
		graphics.pose().pushMatrix();
		graphics.pose().translate(graphics.guiWidth() / 2.0F, y);
		graphics.pose().scale(fitted, fitted);
		graphics.centeredText(font, text, 0, 0, color);
		graphics.pose().popMatrix();
	}
}
