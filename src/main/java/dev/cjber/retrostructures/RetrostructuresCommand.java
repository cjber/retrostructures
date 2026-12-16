package dev.cjber.retrostructures;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType;
import com.mojang.brigadier.tree.LiteralCommandNode;
import org.jetbrains.annotations.Nullable;

import net.minecraft.command.argument.RegistryKeyArgumentType;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureSet;
import net.minecraft.text.ClickEvent;
import net.minecraft.text.HoverEvent;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

import dev.cjber.retrostructures.config.RetrostructuresConfig;

public final class RetrostructuresCommand {
	private static final SimpleCommandExceptionType NO_STRUCTURE_SET = new SimpleCommandExceptionType(
			Text.translatable("commands.retrostructures.error.no_structure_set")
	);

	private RetrostructuresCommand() {
	}

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		LiteralCommandNode<ServerCommandSource> root = dispatcher.register(
				CommandManager.literal("retrostructures")
						.requires(source -> source.hasPermissionLevel(2))
						.executes(RetrostructuresCommand::showHelp)
						.then(CommandManager.literal("list")
								.executes(context -> list(context, 1))
								.then(CommandManager.argument("page", IntegerArgumentType.integer(1))
										.executes(context -> list(context, IntegerArgumentType.getInteger(context, "page")))))
						.then(CommandManager.literal("status")
								.executes(RetrostructuresCommand::status))
						.then(CommandManager.literal("reload")
								.executes(RetrostructuresCommand::reload))
						.then(CommandManager.literal("run")
								.then(CommandManager.literal("all")
										.executes(context -> run(context, null, Retrostructures.config().defaultRadius(), false))
										.then(CommandManager.argument("radius", IntegerArgumentType.integer(0, StructureRetrogen.MAX_RADIUS))
												.executes(context -> run(context, null, IntegerArgumentType.getInteger(context, "radius"), false))))
								.then(CommandManager.argument("structure", RegistryKeyArgumentType.registryKey(RegistryKeys.STRUCTURE))
										.executes(context -> run(context, structureId(context), Retrostructures.config().defaultRadius(), false))
										.then(CommandManager.argument("radius", IntegerArgumentType.integer(0, StructureRetrogen.MAX_RADIUS))
												.executes(context -> run(context, structureId(context), IntegerArgumentType.getInteger(context, "radius"), false)))))
						.then(CommandManager.literal("preview")
								.then(CommandManager.literal("all")
										.executes(context -> run(context, null, Retrostructures.config().defaultRadius(), true))
										.then(CommandManager.argument("radius", IntegerArgumentType.integer(0, StructureRetrogen.MAX_RADIUS))
												.executes(context -> run(context, null, IntegerArgumentType.getInteger(context, "radius"), true))))
								.then(CommandManager.argument("structure", RegistryKeyArgumentType.registryKey(RegistryKeys.STRUCTURE))
										.executes(context -> run(context, structureId(context), Retrostructures.config().defaultRadius(), true))
										.then(CommandManager.argument("radius", IntegerArgumentType.integer(0, StructureRetrogen.MAX_RADIUS))
												.executes(context -> run(context, structureId(context), IntegerArgumentType.getInteger(context, "radius"), true)))))
		);

		dispatcher.register(CommandManager.literal("retrogen").requires(source -> source.hasPermissionLevel(2)).redirect(root));
	}

	private static int showHelp(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		RetrostructuresConfig config = Retrostructures.config();
		source.sendFeedback(() -> Text.translatable("commands.retrostructures.help.title"), false);
		source.sendFeedback(() -> Text.translatable("commands.retrostructures.help.list"), false);
		source.sendFeedback(() -> Text.translatable("commands.retrostructures.help.run", config.defaultRadius(), config.maxRadius()), false);
		source.sendFeedback(() -> Text.translatable("commands.retrostructures.help.preview", config.defaultRadius(), config.maxRadius()), false);
		source.sendFeedback(() -> Text.translatable("commands.retrostructures.help.status"), false);
		source.sendFeedback(() -> Text.translatable("commands.retrostructures.help.reload"), false);
		return 1;
	}

	private static int list(CommandContext<ServerCommandSource> context, int page) throws CommandSyntaxException {
		ServerCommandSource source = context.getSource();
		ServerWorld world = source.getWorld();
		RetrostructuresConfig config = Retrostructures.config();
		Set<String> ids = new TreeSet<>();
		for (var setEntry : world.getRegistryManager().get(RegistryKeys.STRUCTURE_SET).streamEntries().toList()) {
			if (!hasValidBiome(setEntry.value(), world)) {
				continue;
			}
			for (StructureSet.WeightedEntry entry : setEntry.value().structures()) {
				entry.structure().getKey().ifPresent(key -> {
					String id = key.getValue().toString();
					if (!config.isDisabled(id)) {
						ids.add(id);
					}
				});
			}
		}
		if (ids.isEmpty()) {
			source.sendFeedback(() -> Text.translatable("commands.retrostructures.list.empty"), false);
			return 0;
		}
		List<String> all = new ArrayList<>(ids);
		int pages = ListPage.pageCount(all.size(), ListPage.DEFAULT_PAGE_SIZE);
		if (page > pages) {
			throw new SimpleCommandExceptionType(
					Text.translatable("commands.retrostructures.error.page_out_of_range", page, pages)).create();
		}
		List<String> shown = ListPage.slice(all, page, ListPage.DEFAULT_PAGE_SIZE);
		source.sendFeedback(() -> Text.translatable("commands.retrostructures.list.header", all.size(), page, pages), false);
		int runRadius = config.defaultRadius();
		for (String id : shown) {
			MutableText line = Text.literal(id).formatted(Formatting.GREEN).styled(style -> style
					.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/retrostructures run " + id + " " + runRadius))
					.withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Text.translatable("commands.retrostructures.list.hover"))));
			source.sendFeedback(() -> line, false);
		}
		return all.size();
	}

	private static int status(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		int count = PlacedStructures.get(source.getWorld()).size();
		source.sendFeedback(() -> Text.translatable("commands.retrostructures.status", count), false);
		return count;
	}

	private static int reload(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		RetrostructuresConfig config = Retrostructures.reloadConfig();
		int defaultRadius = config.defaultRadius();
		int maxRadius = config.maxRadius();
		int disabled = config.disabledStructures().size();
		int maxPlacements = config.maxPlacementsPerRun();
		source.sendFeedback(() -> Text.translatable(
				"commands.retrostructures.reload.success", "retrostructures.json", defaultRadius, maxRadius, disabled, maxPlacements), false);
		return 1;
	}

	private static Identifier structureId(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
		return RegistryKeyArgumentType.getStructureEntry(context, "structure").registryKey().getValue();
	}

	private static int run(CommandContext<ServerCommandSource> context, @Nullable Identifier target, int radius, boolean preview) throws CommandSyntaxException {
		ServerCommandSource source = context.getSource();
		ServerWorld world = source.getWorld();
		RetrostructuresConfig config = Retrostructures.config();
		if (radius > config.maxRadius()) {
			throw new SimpleCommandExceptionType(
					Text.translatable("commands.retrostructures.error.radius_too_large", radius, config.maxRadius())).create();
		}
		if (target != null && config.isDisabled(target.toString())) {
			throw new SimpleCommandExceptionType(
					Text.translatable("commands.retrostructures.error.disabled_structure", target.toString())).create();
		}
		BlockPos center = BlockPos.ofFloored(source.getPosition());
		StructureRetrogen.Result result = StructureRetrogen.run(world, target, radius, center, preview);

		if (target != null && result.placed() == 0 && result.alreadyRecorded() == 0 && result.existingStarts() == 0
				&& result.unloadedChunks() == 0 && result.incomplete() == 0 && result.overlaps() == 0) {
			// Distinguish "no structure set" from "structure set matched but nothing placed" by checking the sets.
			if (!hasStructureSet(world, target)) {
				throw NO_STRUCTURE_SET.create();
			}
		}

		Text what = target == null
				? Text.translatable("commands.retrostructures.target.all")
				: Text.literal(target.toString());
		int placed = result.placed();
		int already = result.alreadyRecorded();
		int existing = result.existingStarts();
		int incomplete = result.incomplete();
		int overlaps = result.overlaps();
		int unloaded = result.unloadedChunks();
		source.sendFeedback(() -> Text.translatable(
				preview ? "commands.retrostructures.preview.summary" : "commands.retrostructures.run.summary",
				what, radius, placed, already, existing, incomplete, overlaps, unloaded
		), true);

		if (result.limitReached()) {
			int limit = config.maxPlacementsPerRun();
			source.sendFeedback(() -> Text.translatable("commands.retrostructures.limit_reached", limit), false);
		}

		if (!result.placedNames().isEmpty()) {
			List<String> shown = new ArrayList<>(result.placedNames().subList(0, Math.min(8, result.placedNames().size())));
			String names = String.join("; ", shown);
			int more = result.placedNames().size() - shown.size();
			Text namesText = more > 0
					? Text.literal(names + "; ").append(Text.translatable("commands.retrostructures.more", more))
					: Text.literal(names);
			source.sendFeedback(() -> Text.translatable(
					preview ? "commands.retrostructures.names.preview" : "commands.retrostructures.names.placed",
					namesText), false);
		}

		return placed;
	}

	private static boolean hasStructureSet(ServerWorld world, Identifier target) {
		for (var setEntry : world.getRegistryManager().get(RegistryKeys.STRUCTURE_SET).streamEntries().toList()) {
			for (StructureSet.WeightedEntry entry : setEntry.value().structures()) {
				if (entry.structure().getKey().map(key -> key.getValue().equals(target)).orElse(false)) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean hasValidBiome(StructureSet set, ServerWorld world) {
		var biomes = world.getChunkManager().getChunkGenerator().getBiomeSource().getBiomes();
		for (StructureSet.WeightedEntry entry : set.structures()) {
			if (entry.structure().value().getValidBiomes().stream().anyMatch(biomes::contains)) {
				return true;
			}
		}
		return false;
	}
}
