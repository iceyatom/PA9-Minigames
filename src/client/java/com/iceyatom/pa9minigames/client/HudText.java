package com.iceyatom.pa9minigames.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;

/** Large message text in the middle of the screen, shared by the minigames. */
public final class HudText {
	private HudText() {
	}

	/** Centered text, scaled down if it would not fit the screen. */
	public static void centered(GuiGraphicsExtractor graphics, Component text, int y, float scale, int color) {
		Font font = Minecraft.getInstance().font;
		float fitted = Math.min(scale, (graphics.guiWidth() - 20) / (float) Math.max(1, font.width(text)));
		graphics.pose().pushMatrix();
		graphics.pose().translate(graphics.guiWidth() / 2.0F, y);
		graphics.pose().scale(fitted, fitted);
		graphics.centeredText(font, text, 0, 0, color);
		graphics.pose().popMatrix();
	}

	/** The alpha bits for a message with this much time left, so that it fades out at the end. */
	public static int fade(long msLeft, long fadeMs) {
		return (int) Math.clamp(255 * msLeft / fadeMs, 8, 255) << 24;
	}
}
