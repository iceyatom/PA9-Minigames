package com.iceyatom.pa9minigames.randominventory;

import com.mojang.serialization.Codec;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** The settings, saved with the world in the overworld's data storage. */
final class InventoryWorldState extends SavedData {
	private static final Codec<InventoryWorldState> CODEC =
			InventorySettings.CODEC.xmap(InventoryWorldState::new, InventoryWorldState::settings);

	private static final SavedDataType<InventoryWorldState> TYPE = new SavedDataType<>(
			Identifier.fromNamespaceAndPath(RandomInventory.ID, "world_state"),
			() -> new InventoryWorldState(InventorySettings.DEFAULT),
			CODEC,
			null
	);

	private InventorySettings settings;

	private InventoryWorldState(InventorySettings settings) {
		this.settings = settings;
	}

	static InventoryWorldState get(MinecraftServer server) {
		return server.overworld().getDataStorage().computeIfAbsent(TYPE);
	}

	InventorySettings settings() {
		return settings;
	}

	void setSettings(InventorySettings settings) {
		this.settings = settings;
		setDirty();
	}
}
