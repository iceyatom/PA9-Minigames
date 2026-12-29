package com.iceyatom.pa9minigames.client.tiktoklive;

import com.iceyatom.pa9minigames.tiktoklive.ActionType;
import com.iceyatom.pa9minigames.tiktoklive.GiftAction;
import com.iceyatom.pa9minigames.tiktoklive.GiftText;
import com.iceyatom.pa9minigames.tiktoklive.TikTokLiveSettings;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.ContainerObjectSelectionList;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.narration.NarratableEntry;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.time.Duration;
import java.util.List;

/**
 * TikTok Live settings: the username and connection, the cooldown and queue, and the list of gifts.
 * Changes apply as they are typed and are saved when the screen closes.
 */
public class TikTokLiveScreen extends Screen {
	private static final int COLOR_TEXT = 0xFFFFFFFF;
	private static final int COLOR_LABEL = 0xFFA0A0A0;
	private static final int COLOR_ERROR = 0xFFFF5555;
	private static final int COLOR_WARNING = 0xFFFFAA00;
	private static final int COLOR_FIELD = 0xFFE0E0E0;
	private static final int LIST_TOP = 98;
	private static final int LIST_BOTTOM_MARGIN = 34;
	private static final int ROW_WIDTH = 310;
	private static final int ROW_HEIGHT = 75;

	private final Screen parent;
	private final TikTokLiveSettings settings = TikTokLiveController.settings();
	private String cooldownText;
	private Button connectButton;
	private Button clearButton;
	private GiftList list;

	public TikTokLiveScreen(Screen parent) {
		super(Component.translatable("tiktoklive.screen.title"));
		this.parent = parent;
		cooldownText = GiftText.formatSeconds(settings.cooldownSeconds);
	}

	@Override
	protected void init() {
		int left = width / 2 - ROW_WIDTH / 2;

		EditBox username = addRenderableWidget(new EditBox(font, left, 22, 200, 20, Component.translatable("tiktoklive.screen.username")));
		username.setMaxLength(200);
		username.setHint(Component.translatable("tiktoklive.screen.username_hint"));
		username.setValue(settings.username);
		username.setResponder(s -> settings.username = s.trim());
		connectButton = addRenderableWidget(Button.builder(Component.empty(), b -> toggleConnection())
				.bounds(left + 205, 22, 105, 20).build());

		EditBox cooldown = addRenderableWidget(new EditBox(font, left + 105, 70, 45, 20, Component.translatable("tiktoklive.screen.cooldown")));
		cooldown.setMaxLength(7);
		cooldown.setValue(cooldownText);
		cooldown.setTooltip(Tooltip.create(Component.translatable("tiktoklive.screen.cooldown_tooltip")));
		cooldown.setResponder(s -> {
			cooldownText = s;
			Double seconds = GiftText.parseSeconds(s, 0, TikTokLiveSettings.MAX_COOLDOWN_SECONDS);
			cooldown.setTextColor(seconds != null ? COLOR_FIELD : COLOR_ERROR);
			if (seconds != null) {
				settings.cooldownSeconds = seconds;
			}
		});
		clearButton = addRenderableWidget(Button.builder(Component.translatable("tiktoklive.screen.clear_queue"), b -> TikTokLiveController.clearWork())
				.bounds(left + 230, 70, 80, 20)
				.tooltip(Tooltip.create(Component.translatable("tiktoklive.screen.clear_queue_tooltip"))).build());

		list = addRenderableWidget(new GiftList(minecraft, width, height - LIST_TOP - LIST_BOTTOM_MARGIN, LIST_TOP));
		for (GiftAction action : settings.gifts) {
			list.add(new Row(action));
		}

		addRenderableWidget(Button.builder(Component.translatable("tiktoklive.screen.add"), b -> addGift())
				.bounds(left, height - 27, 150, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
				.bounds(left + 160, height - 27, 150, 20).build());
		updateButtons();
	}

	private void toggleConnection() {
		if (TikTokLiveController.connection().state() != TikTokConnection.State.DISCONNECTED) {
			TikTokLiveController.connection().disconnect();
		} else {
			String user = GiftText.parseUsername(settings.username);
			if (user != null) {
				TikTokLiveController.save();
				TikTokLiveController.connection().connect(user);
			}
		}
		updateButtons();
	}

	private void addGift() {
		GiftAction action = new GiftAction();
		settings.gifts.add(action);
		Row row = new Row(action);
		list.add(row);
		list.show(row);
		list.setFocused(row);
		row.setFocused(row.gift);
		setFocused(list);
	}

	private void updateButtons() {
		boolean disconnected = TikTokLiveController.connection().state() == TikTokConnection.State.DISCONNECTED;
		connectButton.setMessage(Component.translatable(disconnected ? "tiktoklive.screen.connect" : "tiktoklive.screen.disconnect"));
		connectButton.active = !disconnected || TikTokLiveController.isHosting() && GiftText.parseUsername(settings.username) != null;
		clearButton.active = TikTokLiveController.hasWork();
	}

	@Override
	public void tick() {
		super.tick();
		updateButtons();
		list.children().forEach(Row::updateButtons);
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void removed() {
		TikTokLiveController.save();
		super.removed();
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int cx = width / 2;
		int left = cx - ROW_WIDTH / 2;
		graphics.centeredText(font, title, cx, 8, COLOR_TEXT);

		if (TikTokLiveController.isHosting()) {
			graphics.centeredText(font, TikTokLiveController.connection().status(), cx, 46, COLOR_LABEL);
		} else {
			graphics.centeredText(font, Component.translatable("tiktoklive.screen.not_hosting"), cx, 46, COLOR_WARNING);
		}
		if (TikTokLiveController.lastGift() != null) {
			graphics.centeredText(font, TikTokLiveController.lastGift(), cx, 57, COLOR_LABEL);
		}
		graphics.text(font, Component.translatable("tiktoklive.screen.cooldown"), left, 76, COLOR_LABEL);
		graphics.text(font, Component.translatable("tiktoklive.screen.queue", TikTokLiveController.queue().size()), left + 158, 76, COLOR_LABEL);
		if (settings.gifts.isEmpty()) {
			graphics.centeredText(font, Component.translatable("tiktoklive.screen.empty"), cx, LIST_TOP + 14, COLOR_LABEL);
		}
	}

	private static class GiftList extends ContainerObjectSelectionList<Row> {
		GiftList(Minecraft minecraft, int width, int height, int y) {
			super(minecraft, width, height, y, ROW_HEIGHT);
		}

		void add(Row row) {
			addEntry(row);
		}

		void remove(Row row) {
			removeEntry(row);
		}

		void show(Row row) {
			scrollToEntry(row);
		}

		@Override
		public int getRowWidth() {
			return ROW_WIDTH + 4;
		}
	}

	/** Three lines: gift name and command (or what the action needs instead), the description, and the options. */
	private class Row extends ContainerObjectSelectionList.Entry<Row> {
		private final GiftAction action;
		private final EditBox gift;
		private final EditBox command;
		private final EditBox duration;
		private final CycleButton<Boolean> victims;
		private final EditBox description;
		private final CycleButton<ActionType> type;
		private final CycleButton<Boolean> notify;
		private final CycleButton<Boolean> perGift;
		private final Button test;
		private final Button remove;
		private final List<AbstractWidget> widgets;

		Row(GiftAction action) {
			this.action = action;
			gift = new EditBox(font, 0, 0, 100, 20, Component.translatable("tiktoklive.screen.gift"));
			gift.setMaxLength(100);
			gift.setHint(Component.translatable("tiktoklive.screen.gift"));
			gift.setValue(action.gift);
			gift.setResponder(s -> action.gift = s);

			command = new EditBox(font, 0, 0, 205, 20, Component.translatable("tiktoklive.screen.command"));
			command.setMaxLength(2000);
			command.setHint(Component.translatable("tiktoklive.screen.command_hint"));
			command.setValue(action.command);
			command.moveCursorToStart(false);
			command.setResponder(s -> action.command = s);
			command.setTooltip(Tooltip.create(Component.translatable("tiktoklive.screen.command_tooltip")));
			command.setTooltipDelay(Duration.ofSeconds(1)); // it would cover the row while typing

			duration = new EditBox(font, 0, 0, 50, 20, Component.translatable("tiktoklive.screen.duration"));
			duration.setMaxLength(7);
			duration.setValue(GiftText.formatSeconds(action.effectSeconds));
			duration.setTooltip(Tooltip.create(Component.translatable("tiktoklive.screen.duration_tooltip")));
			duration.setTooltipDelay(Duration.ofSeconds(1));
			duration.setResponder(s -> {
				Double seconds = GiftText.parseSeconds(s, TikTokLiveSettings.MIN_EFFECT_SECONDS, TikTokLiveSettings.MAX_EFFECT_SECONDS);
				duration.setTextColor(seconds != null ? COLOR_FIELD : COLOR_ERROR);
				if (seconds != null) {
					action.effectSeconds = seconds;
				}
			});

			victims = CycleButton.booleanBuilder(Component.translatable("tiktoklive.screen.kill_everyone"),
							Component.translatable("tiktoklive.screen.kill_me"), action.killEveryone)
					.create(0, 0, 205, 20, Component.translatable("tiktoklive.screen.kills"), (b, v) -> action.killEveryone = v);
			victims.setTooltip(Tooltip.create(Component.translatable("tiktoklive.screen.kills_tooltip")));

			description = new EditBox(font, 0, 0, ROW_WIDTH, 20, Component.translatable("tiktoklive.screen.description"));
			description.setMaxLength(80);
			description.setHint(Component.translatable("tiktoklive.screen.description_hint"));
			description.setValue(action.description);
			description.moveCursorToStart(false);
			description.setResponder(s -> action.description = s);
			description.setTooltip(Tooltip.create(Component.translatable("tiktoklive.screen.description_tooltip")));
			description.setTooltipDelay(Duration.ofSeconds(1));

			type = CycleButton.<ActionType>builder(t -> Component.translatable("tiktoklive.action." + t.id()), action.type)
					.withValues(ActionType.values())
					.displayOnlyValue()
					.create(0, 0, 88, 20, Component.translatable("tiktoklive.screen.action"), (b, v) -> {
						action.type = v;
						updateType();
					});
			type.setTooltip(Tooltip.create(Component.translatable("tiktoklive.screen.action_tooltip")));
			notify = CycleButton.onOffBuilder(action.notify)
					.create(0, 0, 66, 20, Component.translatable("tiktoklive.screen.notify"), (b, v) -> action.notify = v);
			notify.setTooltip(Tooltip.create(Component.translatable("tiktoklive.screen.notify_tooltip")));
			perGift = CycleButton.booleanBuilder(Component.translatable("tiktoklive.screen.per_gift"),
							Component.translatable("tiktoklive.screen.per_combo"), action.perGift)
					.displayOnlyValue()
					.create(0, 0, 62, 20, Component.translatable("tiktoklive.screen.run"), (b, v) -> action.perGift = v);
			perGift.setTooltip(Tooltip.create(Component.translatable("tiktoklive.screen.run_tooltip")));
			test = Button.builder(Component.translatable("tiktoklive.screen.test"), b -> TikTokLiveController.test(action))
					.bounds(0, 0, 34, 20).tooltip(Tooltip.create(Component.translatable("tiktoklive.screen.test_tooltip"))).build();
			remove = Button.builder(Component.translatable("tiktoklive.screen.remove"), b -> {
				settings.gifts.remove(action);
				list.remove(this);
			}).bounds(0, 0, 48, 20).build();
			widgets = List.of(gift, command, duration, victims, description, type, notify, perGift, test, remove);
			updateType();
			updateButtons();
		}

		private void updateType() {
			command.setVisible(action.type == ActionType.COMMAND);
			duration.setVisible(action.type.isEffect());
			victims.setVisible(action.type == ActionType.NUKE);
		}

		void updateButtons() {
			test.active = TikTokLiveController.isHosting() && action.isComplete();
		}

		@Override
		public void extractContent(GuiGraphicsExtractor graphics, boolean hovered) {
			int x = getContentX();
			int y = getContentY();
			gift.setPosition(x, y);
			command.setPosition(x + 105, y);
			duration.setPosition(x + 205, y);
			victims.setPosition(x + 105, y);
			if (action.type.isEffect()) {
				graphics.text(font, Component.translatable("tiktoklive.screen.duration"), x + 108, y + 6, COLOR_LABEL);
			}
			description.setPosition(x, y + 23);
			type.setPosition(x, y + 46);
			notify.setPosition(x + 91, y + 46);
			perGift.setPosition(x + 160, y + 46);
			test.setPosition(x + 225, y + 46);
			remove.setPosition(x + 262, y + 46);
			for (AbstractWidget widget : widgets) {
				widget.extractRenderState(graphics);
			}
		}

		@Override
		public List<? extends GuiEventListener> children() {
			return widgets;
		}

		@Override
		public List<? extends NarratableEntry> narratables() {
			return widgets;
		}
	}
}
