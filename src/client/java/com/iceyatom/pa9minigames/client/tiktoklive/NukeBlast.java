package com.iceyatom.pa9minigames.client.tiktoklive;

import com.iceyatom.pa9minigames.surprisedrops.SurpriseDrops;
import com.iceyatom.pa9minigames.tiktoklive.NukeTimeline;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The nuke's effect on the world, on the host's built-in server. The players it will kill can't be
 * hurt during the cutscene, so that they die at its end and not in the middle. Server thread only.
 */
final class NukeBlast {
	private static final Set<UUID> SHIELDED = ConcurrentHashMap.newKeySet();

	private static final ExplosionDamageCalculator CALCULATOR = new ExplosionDamageCalculator() {
		@Override
		public float getKnockbackMultiplier(Entity entity) {
			return SHIELDED.contains(entity.getUUID()) ? 0 : super.getKnockbackMultiplier(entity);
		}
	};

	private NukeBlast() {
	}

	static void init() {
		ServerLivingEntityEvents.ALLOW_DAMAGE.register((entity, source, amount) -> !SHIELDED.contains(entity.getUUID()));
	}

	private static List<ServerPlayer> victims(MinecraftServer server, UUID host, boolean everyone) {
		return server.getPlayerList().getPlayers().stream()
				.filter(player -> player.getUUID().equals(host) || everyone && !player.isSpectator())
				.toList();
	}

	static void shield(MinecraftServer server, UUID host, boolean everyone) {
		victims(server, host, everyone).forEach(player -> SHIELDED.add(player.getUUID()));
	}

	static void unshield() {
		SHIELDED.clear();
	}

	static void explode(MinecraftServer server, UUID host, Vec3 impact) {
		ServerPlayer player = server.getPlayerList().getPlayer(host);
		if (player == null) {
			return;
		}
		ServerLevel level = player.level();
		SurpriseDrops.withoutMapSearches(() -> {
			for (int i = 0; i < NukeTimeline.TNT_COUNT; i++) {
				double[] offset = NukeTimeline.explosionOffset(i);
				level.explode(null, null, CALCULATOR, impact.add(offset[0], offset[1], offset[2]), 4.0F, false, Level.ExplosionInteraction.TNT);
			}
		});
	}

	static void kill(MinecraftServer server, UUID host, boolean everyone) {
		unshield();
		for (ServerPlayer player : victims(server, host, everyone)) {
			ServerLevel level = player.level();
			DamageSource explosion = level.damageSources().explosion(null, null);
			player.hurtServer(level, explosion, Float.MAX_VALUE);
			if (player.isAlive()) { // creative mode, or a totem
				player.kill(level);
			}
		}
	}
}
