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
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockPos;

public final class RetrostructuresCommand {
	private static final SimpleCommandExceptionType NO_STRUCTURE_SET = new SimpleCommandExceptionType(
			Text.literal("That structure is not part of any structure set in this world, so it cannot generate naturally.")
	);

	private RetrostructuresCommand() {
	}

	public static void register(CommandDispatcher<ServerCommandSource> dispatcher) {
		LiteralCommandNode<ServerCommandSource> root = dispatcher.register(
				CommandManager.literal("retrostructures")
						.requires(source -> source.hasPermissionLevel(2))
						.executes(RetrostructuresCommand::showHelp)
						.then(CommandManager.literal("list")
								.executes(RetrostructuresCommand::list))
						.then(CommandManager.literal("status")
								.executes(RetrostructuresCommand::status))
						.then(CommandManager.literal("run")
								.then(CommandManager.literal("all")
										.executes(context -> run(context, null, StructureRetrogen.DEFAULT_RADIUS))
										.then(CommandManager.argument("radius", IntegerArgumentType.integer(0, StructureRetrogen.MAX_RADIUS))
												.executes(context -> run(context, null, IntegerArgumentType.getInteger(context, "radius")))))
								.then(CommandManager.argument("structure", RegistryKeyArgumentType.registryKey(RegistryKeys.STRUCTURE))
										.executes(context -> run(context, structureId(context), StructureRetrogen.DEFAULT_RADIUS))
										.then(CommandManager.argument("radius", IntegerArgumentType.integer(0, StructureRetrogen.MAX_RADIUS))
												.executes(context -> run(context, structureId(context), IntegerArgumentType.getInteger(context, "radius"))))))
		);

		dispatcher.register(CommandManager.literal("retrogen").requires(source -> source.hasPermissionLevel(2)).redirect(root));
	}

	private static int showHelp(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		source.sendFeedback(() -> Text.literal("Retrostructures places structures into already generated chunks."), false);
		source.sendFeedback(() -> Text.literal("/retrostructures list - list structure IDs that can be placed"), false);
		source.sendFeedback(() -> Text.literal("/retrostructures run <structure> [radius] - place one structure around you (default radius " + StructureRetrogen.DEFAULT_RADIUS + " chunks, max " + StructureRetrogen.MAX_RADIUS + ")"), false);
		source.sendFeedback(() -> Text.literal("/retrostructures run all [radius] - place every structure around you"), false);
		source.sendFeedback(() -> Text.literal("/retrostructures status - show how many placements are recorded"), false);
		return 1;
	}

	private static int list(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		ServerWorld world = source.getWorld();
		Set<String> ids = new TreeSet<>();
		for (var setEntry : world.getRegistryManager().get(RegistryKeys.STRUCTURE_SET).streamEntries().toList()) {
			if (!hasValidBiome(setEntry.value(), world)) {
				continue;
			}
			for (StructureSet.WeightedEntry entry : setEntry.value().structures()) {
				entry.structure().getKey().ifPresent(key -> ids.add(key.getValue().toString()));
			}
		}
		if (ids.isEmpty()) {
			source.sendFeedback(() -> Text.literal("No placeable structures are loaded."), false);
			return 0;
		}
		String joined = String.join(", ", ids);
		source.sendFeedback(() -> Text.literal("Placeable structures (" + ids.size() + "): " + joined), false);
		return ids.size();
	}

	private static int status(CommandContext<ServerCommandSource> context) {
		ServerCommandSource source = context.getSource();
		int count = PlacedStructures.get(source.getWorld()).size();
		source.sendFeedback(() -> Text.literal("Recorded placements in this world: " + count), false);
		return count;
	}

	private static Identifier structureId(CommandContext<ServerCommandSource> context) throws CommandSyntaxException {
		return RegistryKeyArgumentType.getStructureEntry(context, "structure").registryKey().getValue();
	}

	private static int run(CommandContext<ServerCommandSource> context, @Nullable Identifier target, int radius) throws CommandSyntaxException {
		ServerCommandSource source = context.getSource();
		ServerWorld world = source.getWorld();
		BlockPos center = BlockPos.ofFloored(source.getPosition());
		StructureRetrogen.Result result = StructureRetrogen.run(world, target, radius, center);

		if (target != null && result.placed() == 0 && result.alreadyRecorded() == 0 && result.existingStarts() == 0
				&& result.unloadedChunks() == 0 && result.incomplete() == 0) {
			// Distinguish "no structure set" from "structure set matched but nothing placed" by checking the sets.
			if (!hasStructureSet(world, target)) {
				throw NO_STRUCTURE_SET.create();
			}
		}

		String what = target == null ? "all structures" : target.toString();
		source.sendFeedback(() -> Text.literal(
				"Retrostructures for " + what + " in radius " + radius + ": placed " + result.placed()
						+ ", already recorded " + result.alreadyRecorded()
						+ ", existing starts " + result.existingStarts()
						+ ", partial structures skipped " + result.incomplete()
						+ ", unloaded chunks skipped " + result.unloadedChunks() + "."
		), true);

		if (!result.placedNames().isEmpty()) {
			List<String> shown = new ArrayList<>(result.placedNames().subList(0, Math.min(8, result.placedNames().size())));
			String names = String.join("; ", shown);
			if (result.placedNames().size() > shown.size()) {
				names += "; and " + (result.placedNames().size() - shown.size()) + " more";
			}
			final String placedSummary = names;
			source.sendFeedback(() -> Text.literal("Placed: " + placedSummary), false);
		}

		return result.placed();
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
