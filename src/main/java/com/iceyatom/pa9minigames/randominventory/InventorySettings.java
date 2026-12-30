package com.iceyatom.pa9minigames.randominventory;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.FriendlyByteBuf;

/**
 * The per-world settings of Random Inventory. Immutable; every change produces a new instance.
 *
 * @param intervalSeconds   time between two fills
 * @param minAmount         smallest amount in a slot (lowered to the item's stack limit when that is smaller)
 * @param maxAmount         largest amount in a slot (likewise)
 * @param survivalItemsOnly only choose items a survival player can obtain
 */
public record InventorySettings(
		boolean enabled,
		int intervalSeconds,
		int minAmount,
		int maxAmount,
		boolean affectSurvival,
		boolean affectCreative,
		boolean affectAdventure,
		boolean survivalItemsOnly
) {
	public static final int INTERVAL_MIN = 10;
	public static final int INTERVAL_MAX = 3600;
	public static final int AMOUNT_MIN = 1;
	public static final int AMOUNT_MAX = 64;

	/** For a world that has not used the minigame yet. OFF, because a fill destroys what players carry. */
	public static final InventorySettings DEFAULT = new InventorySettings(false, 60, AMOUNT_MIN, AMOUNT_MAX, true, true, true, true);

	public static final Codec<InventorySettings> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.BOOL.fieldOf("enabled").forGetter(InventorySettings::enabled),
			Codec.intRange(INTERVAL_MIN, INTERVAL_MAX).fieldOf("interval_seconds").forGetter(InventorySettings::intervalSeconds),
			Codec.intRange(AMOUNT_MIN, AMOUNT_MAX).fieldOf("min_amount").forGetter(InventorySettings::minAmount),
			Codec.intRange(AMOUNT_MIN, AMOUNT_MAX).fieldOf("max_amount").forGetter(InventorySettings::maxAmount),
			Codec.BOOL.fieldOf("affect_survival").forGetter(InventorySettings::affectSurvival),
			Codec.BOOL.fieldOf("affect_creative").forGetter(InventorySettings::affectCreative),
			Codec.BOOL.fieldOf("affect_adventure").forGetter(InventorySettings::affectAdventure),
			Codec.BOOL.fieldOf("survival_items_only").forGetter(InventorySettings::survivalItemsOnly)
	).apply(i, InventorySettings::new));

	public static boolean isValidInterval(int seconds) {
		return seconds >= INTERVAL_MIN && seconds <= INTERVAL_MAX;
	}

	public static boolean isValidAmount(int amount) {
		return amount >= AMOUNT_MIN && amount <= AMOUNT_MAX;
	}

	public boolean isValid() {
		return isValidInterval(intervalSeconds) && isValidAmount(minAmount) && isValidAmount(maxAmount) && minAmount <= maxAmount;
	}

	/** The smallest amount for an item with this stack limit. */
	public int minFor(int stackLimit) {
		return Math.min(minAmount, stackLimit);
	}

	/** The largest amount for an item with this stack limit. */
	public int maxFor(int stackLimit) {
		return Math.min(maxAmount, stackLimit);
	}

	public void write(FriendlyByteBuf buf) {
		buf.writeBoolean(enabled);
		buf.writeVarInt(intervalSeconds);
		buf.writeVarInt(minAmount);
		buf.writeVarInt(maxAmount);
		buf.writeBoolean(affectSurvival);
		buf.writeBoolean(affectCreative);
		buf.writeBoolean(affectAdventure);
		buf.writeBoolean(survivalItemsOnly);
	}

	public static InventorySettings read(FriendlyByteBuf buf) {
		return new InventorySettings(buf.readBoolean(), buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
				buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
	}
}
