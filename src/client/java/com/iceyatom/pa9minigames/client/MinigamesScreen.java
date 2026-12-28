package com.iceyatom.pa9minigames.client;

import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ObjectSelectionList;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** The mod's main menu: a scrolling list of every {@link Minigame}. Clicking one opens its settings. */
public class MinigamesScreen extends Screen {
	private static final int COLOR_TEXT = 0xFFFFFFFF;
	private static final int COLOR_LABEL = 0xFFA0A0A0;
	private static final int COLOR_HOVER = 0x30FFFFFF;
	private static final int LIST_TOP = 40;
	private static final int LIST_BOTTOM_MARGIN = 36;
	private static final int ROW_HEIGHT = 28;
	private static final int ROW_WIDTH = 310;

	private final Screen parent;

	public MinigamesScreen(Screen parent) {
		super(Component.translatable("pa9minigames.screen.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		MinigameList list = addRenderableWidget(new MinigameList(minecraft, width, height - LIST_TOP - LIST_BOTTOM_MARGIN, LIST_TOP));
		list.replaceEntries(Minigame.ALL.stream().map(Row::new).toList());

		addRenderableWidget(Button.builder(Component.translatable("gui.back"), b -> onClose())
				.bounds(width / 2 - 75, height - 28, 150, 20).build());
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partialTick) {
		super.extractRenderState(graphics, mouseX, mouseY, partialTick);
		graphics.centeredText(font, title, width / 2, 10, COLOR_TEXT);
		graphics.centeredText(font, Component.translatable("pa9minigames.screen.subtitle"), width / 2, 24, COLOR_LABEL);
	}

	private static class MinigameList extends ObjectSelectionList<Row> {
		MinigameList(Minecraft minecraft, int width, int height, int y) {
			super(minecraft, width, height, y, ROW_HEIGHT);
		}

		@Override
		public int getRowWidth() {
			return ROW_WIDTH;
		}
	}

	private class Row extends ObjectSelectionList.Entry<Row> {
		private final Minigame minigame;

		Row(Minigame minigame) {
			this.minigame = minigame;
		}

		private void open() {
			AbstractWidget.playButtonClickSound(minecraft.getSoundManager());
			minecraft.gui.setScreen(minigame.settings().apply(MinigamesScreen.this));
		}

		@Override
		public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
			if (event.button() != InputConstants.MOUSE_BUTTON_LEFT) {
				return false;
			}
			open();
			return true;
		}

		@Override
		public boolean keyPressed(KeyEvent event) {
			if (event.isSelection()) {
				open();
				return true;
			}
			return super.keyPressed(event);
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, int mouseX, int mouseY, boolean hovered, float partialTick) {
			int x = getContentX();
			int y = getContentY();
			if (hovered) {
				graphics.fill(getX(), getY(), getX() + getWidth(), getY() + getHeight(), COLOR_HOVER);
			}
			// Item components only exist once a world is loaded; Mod Menu can open this screen before that.
			if (minigame.icon().builtInRegistryHolder().areComponentsBound()) {
				graphics.item(new ItemStack(minigame.icon()), x + 4, y + 4);
			}
			graphics.text(font, minigame.name(), x + 28, y + 3, COLOR_TEXT);
			graphics.text(font, minigame.description(), x + 28, y + 14, COLOR_LABEL);

			Boolean enabled = minigame.enabled().get();
			if (enabled != null) {
				Component status = Component.translatable(enabled ? "options.on" : "options.off")
						.withStyle(enabled ? ChatFormatting.GREEN : ChatFormatting.RED);
				graphics.text(font, status, getContentRight() - font.width(status) - 4, y + 3, COLOR_TEXT);
			}
		}

		@Override
		public Component getNarration() {
			return Component.translatable("pa9minigames.screen.narration", minigame.name(), minigame.description());
		}
	}
}
