package com.iceyatom.pa9minigames.client.randominventory;

import com.iceyatom.pa9minigames.randominventory.InventorySettings;
import com.iceyatom.pa9minigames.randominventory.RandomInventoryPayloads;
import com.iceyatom.pa9minigames.surprisedrops.SurpriseDropsHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.CycleButton;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;

/**
 * The settings screen, laid out like the Surprise Drops one. Edits a local copy and sends it to the
 * server on Done. Read-only for players who may not edit.
 */
public class RandomInventoryScreen extends Screen {
	private static final int COLOR_TEXT = 0xFFFFFFFF;
	private static final int COLOR_LABEL = 0xFFA0A0A0;
	private static final int COLOR_ERROR = 0xFFFF5555;
	private static final int COLOR_WARNING = 0xFFFFAA00;
	private static final int COLOR_FIELD = 0xFFE0E0E0;
	/** Three widgets side by side in the 310-wide column. */
	private static final int THIRD = 100;
	private static final int THIRD_STEP = 105;

	private final Screen parent;

	// Working copy; survives re-init (resize).
	private boolean enabled;
	private boolean affectSurvival;
	private boolean affectCreative;
	private boolean affectAdventure;
	private boolean survivalItemsOnly;
	private String intervalText;
	private String minText;
	private String maxText;

	private EditBox intervalBox;
	private EditBox minBox;
	private EditBox maxBox;
	private Button doneButton;
	private Component error;

	public RandomInventoryScreen(Screen parent) {
		super(Component.translatable("randominventory.screen.title"));
		this.parent = parent;
		InventorySettings live = RandomInventoryClient.settings();
		if (live == null) {
			live = InventorySettings.DEFAULT; // not in a world with the mod: shown read-only
		}
		enabled = live.enabled();
		affectSurvival = live.affectSurvival();
		affectCreative = live.affectCreative();
		affectAdventure = live.affectAdventure();
		survivalItemsOnly = live.survivalItemsOnly();
		intervalText = Integer.toString(live.intervalSeconds());
		minText = Integer.toString(live.minAmount());
		maxText = Integer.toString(live.maxAmount());
	}

	@Override
	protected void init() {
		int left = width / 2 - 155;

		addToggle(left, 24, 310, "randominventory.screen.master", null, enabled, v -> enabled = v);

		intervalBox = addNumber(left, "randominventory.screen.interval", intervalText, s -> intervalText = s);
		minBox = addNumber(left + THIRD_STEP, "randominventory.screen.min", minText, s -> minText = s);
		maxBox = addNumber(left + 2 * THIRD_STEP, "randominventory.screen.max", maxText, s -> maxText = s);

		String modeTooltip = "randominventory.screen.modes_tooltip";
		addToggle(left, 97, THIRD, "randominventory.screen.survival", modeTooltip, affectSurvival, v -> affectSurvival = v);
		addToggle(left + THIRD_STEP, 97, THIRD, "randominventory.screen.creative", modeTooltip, affectCreative, v -> affectCreative = v);
		addToggle(left + 2 * THIRD_STEP, 97, THIRD, "randominventory.screen.adventure", modeTooltip, affectAdventure, v -> affectAdventure = v);

		addToggle(left, 123, 310, "randominventory.screen.survival_items", "randominventory.screen.survival_items_tooltip",
				survivalItemsOnly, v -> survivalItemsOnly = v);

		doneButton = addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> done())
				.bounds(left, height - 28, 150, 20).build());
		addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
				.bounds(left + 160, height - 28, 150, 20).build());
		validate();
	}

	private void addToggle(int x, int y, int width, String name, String tooltip, boolean value, Consumer<Boolean> setter) {
		CycleButton<Boolean> button = addRenderableWidget(CycleButton.onOffBuilder(value)
				.create(x, y, width, 20, Component.translatable(name), (b, v) -> setter.accept(v)));
		if (tooltip != null) {
			button.setTooltip(Tooltip.create(Component.translatable(tooltip)));
		}
		button.active = RandomInventoryClient.canEdit();
	}

	private EditBox addNumber(int x, String name, String value, Consumer<String> setter) {
		EditBox box = addRenderableWidget(new EditBox(font, x, 60, THIRD, 20, Component.translatable(name)));
		box.setMaxLength(4);
		box.setTooltip(Tooltip.create(Component.translatable(name + "_tooltip")));
		box.setEditable(RandomInventoryClient.canEdit());
		box.setValue(value);
		box.setResponder(s -> {
			setter.accept(s);
			validate();
		});
		return box;
	}

	/** The edited settings, or null while a number is missing or out of range. */
	private InventorySettings edited() {
		Integer interval = SurpriseDropsHelper.parseWholeNumber(intervalText);
		Integer min = SurpriseDropsHelper.parseWholeNumber(minText);
		Integer max = SurpriseDropsHelper.parseWholeNumber(maxText);
		if (interval == null || min == null || max == null) {
			return null;
		}
		InventorySettings settings = new InventorySettings(enabled, interval, min, max,
				affectSurvival, affectCreative, affectAdventure, survivalItemsOnly);
		return settings.isValid() ? settings : null;
	}

	/** Marks wrong numbers in red, explains the first problem and disables Done. */
	private void validate() {
		Integer interval = SurpriseDropsHelper.parseWholeNumber(intervalText);
		Integer min = SurpriseDropsHelper.parseWholeNumber(minText);
		Integer max = SurpriseDropsHelper.parseWholeNumber(maxText);
		boolean intervalOk = interval != null && InventorySettings.isValidInterval(interval);
		boolean minOk = min != null && InventorySettings.isValidAmount(min);
		boolean maxOk = max != null && InventorySettings.isValidAmount(max);
		boolean orderOk = !minOk || !maxOk || min <= max;
		intervalBox.setTextColor(intervalOk ? COLOR_FIELD : COLOR_ERROR);
		minBox.setTextColor(minOk && orderOk ? COLOR_FIELD : COLOR_ERROR);
		maxBox.setTextColor(maxOk && orderOk ? COLOR_FIELD : COLOR_ERROR);

		if (!intervalOk) {
			error = Component.translatable("randominventory.screen.error_interval", InventorySettings.INTERVAL_MIN, InventorySettings.INTERVAL_MAX);
		} else if (!minOk || !maxOk) {
			error = Component.translatable("randominventory.screen.error_amount", InventorySettings.AMOUNT_MIN, InventorySettings.AMOUNT_MAX);
		} else if (!orderOk) {
			error = Component.translatable("randominventory.screen.error_order");
		} else {
			error = null;
		}
		if (doneButton != null) {
			doneButton.active = !RandomInventoryClient.canEdit() || error == null;
		}
	}

	private void done() {
		if (RandomInventoryClient.canEdit()) {
			InventorySettings settings = edited();
			if (settings == null) {
				return;
			}
			ClientPlayNetworking.send(new RandomInventoryPayloads.Apply(settings));
		}
		onClose();
	}

	@Override
	public void onClose() {
		minecraft.gui.setScreen(parent);
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics) {
		super.extractRenderState(graphics);
		int cx = width / 2;
		int left = cx - 155;
		graphics.centeredText(font, title, cx, 10, COLOR_TEXT);
		graphics.text(font, Component.translatable("randominventory.screen.interval"), left, 50, COLOR_LABEL);
		graphics.text(font, Component.translatable("randominventory.screen.min"), left + THIRD_STEP, 50, COLOR_LABEL);
		graphics.text(font, Component.translatable("randominventory.screen.max"), left + 2 * THIRD_STEP, 50, COLOR_LABEL);
		graphics.text(font, Component.translatable("randominventory.screen.modes"), left, 86, COLOR_LABEL);
		if (error != null) {
			graphics.centeredText(font, error, cx, 152, COLOR_ERROR);
		}
		Component notice = null;
		if (RandomInventoryClient.settings() == null) {
			notice = Component.translatable("randominventory.screen.no_server");
		} else if (!RandomInventoryClient.canEdit()) {
			notice = Component.translatable("randominventory.screen.read_only");
		} else if (!affectSurvival && !affectCreative && !affectAdventure) {
			notice = Component.translatable("randominventory.screen.no_modes");
		}
		if (notice != null) {
			graphics.centeredText(font, notice, cx, 166, COLOR_WARNING);
		}
	}
}
