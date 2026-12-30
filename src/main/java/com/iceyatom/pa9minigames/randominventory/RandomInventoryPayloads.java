package com.iceyatom.pa9minigames.randominventory;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Packets for the settings screen and the countdown text. Filling inventories needs none. */
public final class RandomInventoryPayloads {
	private RandomInventoryPayloads() {
	}

	private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> payloadType(String path) {
		return new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath(RandomInventory.ID, path));
	}

	/** Client → server: Done in the settings screen. */
	public record Apply(InventorySettings settings) implements CustomPacketPayload {
		public static final Type<Apply> TYPE = payloadType("apply_settings");
		public static final StreamCodec<RegistryFriendlyByteBuf, Apply> CODEC = StreamCodec.of(
				(buf, p) -> p.settings.write(buf), buf -> new Apply(InventorySettings.read(buf)));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: the live settings and whether this player may change them. */
	public record Sync(InventorySettings settings, boolean canEdit) implements CustomPacketPayload {
		public static final Type<Sync> TYPE = payloadType("sync");
		public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.of(
				(buf, p) -> {
					p.settings.write(buf);
					buf.writeBoolean(p.canEdit);
				},
				buf -> new Sync(InventorySettings.read(buf), buf.readBoolean()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}

	/** Server → client: seconds until this player's inventory is filled, or 0 when it has just been filled. */
	public record Countdown(int seconds) implements CustomPacketPayload {
		public static final Type<Countdown> TYPE = payloadType("countdown");
		public static final StreamCodec<RegistryFriendlyByteBuf, Countdown> CODEC = StreamCodec.of(
				(buf, p) -> buf.writeVarInt(p.seconds), buf -> new Countdown(buf.readVarInt()));

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}
