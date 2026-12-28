package com.iceyatom.pa9minigames.surprisedrops;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import net.fabricmc.fabric.api.permission.v1.PermissionContext;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.BooleanArgument;
import net.minecraft.commands.arguments.IdentifierArgument;
import net.minecraft.commands.arguments.IntegerArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.loot.LootTable;

import java.util.Locale;
import java.util.Optional;

/** {@code /surprisedrops} (FR-02, FR-34). */
public final class SurpriseDropsCommands {
	private SurpriseDropsCommands() {
	}

	public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
		dispatcher.register(Commands.literal("surprisedrops")
				.requires(PermissionPredicates.custom(SurpriseDropsCommands::allowed, false))
				.then(Commands.literal("enable").executes(ctx -> setEnabled(ctx, true)))
				.then(Commands.literal("disable").executes(ctx -> setEnabled(ctx, false)))
				.then(Commands.literal("shuffle")
						.executes(ctx -> shuffle(ctx, null))
						.then(Commands.argument("seed", StringArgument.greedyString())
								.executes(ctx -> shuffle(ctx, StringArgument.getString(ctx, "seed")))))
				.then(Commands.literal("multiplier")
						.then(Commands.argument("min", IntegerArgument.integer(SurpriseDropsHelper.MULTIPLIER_MIN_LIMIT, SurpriseDropsHelper.MULTIPLIER_MAX_LIMIT))
								.then(Commands.argument("max", IntegerArgument.integer(SurpriseDropsHelper.MULTIPLIER_MIN_LIMIT, SurpriseDropsHelper.MULTIPLIER_MAX_LIMIT))
										.executes(SurpriseDropsCommands::multiplier))))
				.then(Commands.literal("survivalitems")
						.then(Commands.argument("value", BooleanArgument.bool())
								.executes(SurpriseDropsCommands::survivalItems)))
				.then(Commands.literal("reload").executes(SurpriseDropsCommands::reload))
				.then(Commands.literal("lookup")
						.then(Commands.argument("loot_table", IdentifierArgument.id())
								.suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> SuggestionContext.suggestResource(
										server.reloadableRegistries().lookup()
												.lookupOrThrow(Registries.LOOT_TABLE).listElementIds().map(ResourceKey::identifier),
										builder)))
								.executes(SurpriseDropsCommands::lookup))));
	}

	/** Permission level 2 on a server; the singleplayer host may always use it (FR-02). */
	private static boolean allowed(PermissionContext context) {
		if (context.get(PermissionContext.ENTITY) instanceof ServerPlayer player) {
			return SurpriseDropsServer.canEdit(player);
		}
		return context.permissionLevel().isEqualOrHigherThan(PermissionLevel.GAMEMASTERS);
	}

	private static int setEnabled(CommandContext<CommandSourceStack> ctx, boolean enabled) {
		CommandSourceStack source = ctx.getSource();
		SurpriseDropsServer.setEnabled(source.getServer(), source.getPlayer(), enabled);
		source.sendSuccess(() -> Component.translatable(enabled ? "surprisedrops.message.on" : "surprisedrops.message.off"), true);
		return 1;
	}

	private static int shuffle(CommandContext<CommandSourceStack> ctx, String seedText) {
		CommandSourceStack source = ctx.getSource();
		Long seed = SurpriseDropsHelper.parseSeed(seedText);
		long applied = SurpriseDropsServer.shuffle(source.getServer(), seed);
		source.sendSuccess(() -> SurpriseDropsServer.seedMessage("surprisedrops.message.shuffled", applied), true);
		return 1;
	}

	private static int multiplier(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		int min = IntegerArgument.getInteger(ctx, "min");
		int max = IntegerArgument.getInteger(ctx, "max");
		if (!SurpriseDropsHelper.isValidRange(min, max)) {
			source.sendFailure(Component.translatable("surprisedrops.command.invalid_range"));
			return 0;
		}
		MinecraftServer server = source.getServer();
		WorldState state = WorldState.get(server);
		state.setSettings(state.settings().withRange(min, max));
		SurpriseDrops.onSettingsChanged(server);
		source.sendSuccess(() -> Component.translatable("surprisedrops.command.multiplier", min, max), true);
		if (max > SurpriseDropsHelper.MULTIPLIER_WARNING_THRESHOLD) {
			source.sendSuccess(() -> Component.translatable("surprisedrops.screen.warning_large").withStyle(ChatFormatting.YELLOW), false);
		}
		return 1;
	}

	/** Changes which items can be chosen. Always reshuffles the seed (see {@link SurpriseDropsServer#setSurvivalItemsOnly}). */
	private static int survivalItems(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		boolean value = BooleanArgument.getBool(ctx, "value");
		MinecraftServer server = source.getServer();
		if (WorldState.get(server).settings().survivalItemsOnly() == value) {
			source.sendFailure(Component.translatable("surprisedrops.command.survival_unchanged",
					Component.translatable(value ? "options.on" : "options.off")));
			return 0;
		}
		long seed = SurpriseDropsServer.setSurvivalItemsOnly(server, value);
		source.sendSuccess(() -> SurpriseDropsServer.survivalMessage(value, seed), true);
		return 1;
	}

	private static int reload(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		SurpriseDropsConfig.load();
		LootReplacer.rebuildPool(source.getServer());
		source.sendSuccess(() -> Component.translatable("surprisedrops.command.reloaded", LootReplacer.pool(WorldState.get(source.getServer()).settings().survivalItemsOnly()).size()), true);
		return 1;
	}

	private static int lookup(CommandContext<CommandSourceStack> ctx) {
		CommandSourceStack source = ctx.getSource();
		MinecraftServer server = source.getServer();
		Identifier id = IdentifierArgument.getId(ctx, "loot_table");
		ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, id);
		Optional<?> exists = server.reloadableRegistries().lookup().lookupOrThrow(Registries.LOOT_TABLE).get(key);
		if (exists.isEmpty()) {
			source.sendFailure(Component.translatable("surprisedrops.command.unknown_table", id.toString()));
			return 0;
		}
		DropSettings settings = WorldState.get(server).settings();
		LootTable table = server.reloadableRegistries().getLootTable(key);
		DropCategory category = DropCategory.of(table.getParamSet());
		Item item = LootReplacer.assignedItem(settings, id);
		Component itemName = item == null ? Component.literal("-") : Component.literal(BuiltInRegistries.ITEM.getKey(item).toString()).withStyle(ChatFormatting.AQUA);
		String categoryName = category == null ? "none (always vanilla)" : category.name().toLowerCase(Locale.ROOT)
				+ (settings.affects(category) ? "" : " (category OFF)");
		source.sendSuccess(() -> Component.translatable("surprisedrops.command.lookup", id.toString(), itemName,
				settings.multiplierMin(), settings.multiplierMax(), categoryName,
				Component.translatable(settings.enabled() ? "options.on" : "options.off"),
				Component.translatable(settings.survivalItemsOnly() ? "options.on" : "options.off")), false);
		return 1;
	}
}
