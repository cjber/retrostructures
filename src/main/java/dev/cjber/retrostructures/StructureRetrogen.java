package dev.cjber.retrostructures;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

import org.jetbrains.annotations.Nullable;

import net.minecraft.registry.DynamicRegistryManager;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.registry.entry.RegistryEntryList;
import net.minecraft.server.world.ServerChunkManager;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureSet;
import net.minecraft.structure.StructureStart;
import net.minecraft.structure.StructureTemplateManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.ChunkSectionPos;
import net.minecraft.util.math.random.CheckedRandom;
import net.minecraft.util.math.random.ChunkRandom;
import net.minecraft.world.StructureWorldAccess;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.GenerationStep;
import net.minecraft.world.gen.StructureAccessor;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.StructurePlacement;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.structure.Structure;

import dev.cjber.retrostructures.config.RetrostructuresConfig;

/**
 * Places structure starts and their blocks into chunks that already exist.
 * Placement rules, biome checks, weighted structure-set choices and loot come
 * from the loaded registries and data files, so structures from any mod or
 * datapack work without naming them here.
 */
public final class StructureRetrogen {
	public static final int MAX_RADIUS = 32;

	private StructureRetrogen() {
	}

	public record Result(
			int placed,
			int alreadyRecorded,
			int existingStarts,
			int unloadedChunks,
			int incomplete,
			int overlaps,
			boolean limitReached,
			boolean preview,
			List<String> placedNames) {
	}

	private record SetCandidate(
			StructurePlacement placement,
			List<StructureSet.WeightedEntry> entries,
			Set<Structure> setStructures) {
	}

	public static Result run(ServerWorld world, @Nullable Identifier target, int radius, BlockPos center) {
		return run(world, target, radius, center, false);
	}

	/**
	 * Scans the loaded chunks around {@code center}. When {@code preview} is true it
	 * computes the same placements without writing starts, references, blocks, loot or
	 * placement records.
	 */
	public static Result run(ServerWorld world, @Nullable Identifier target, int radius, BlockPos center, boolean preview) {
		ServerChunkManager chunkManager = world.getChunkManager();
		ChunkGenerator generator = chunkManager.getChunkGenerator();
		StructurePlacementCalculator placementCalculator = chunkManager.getStructurePlacementCalculator();
		NoiseConfig noiseConfig = chunkManager.getNoiseConfig();
		StructureAccessor accessor = world.getStructureAccessor();
		StructureTemplateManager templateManager = world.getStructureTemplateManager();
		DynamicRegistryManager registryManager = world.getRegistryManager();
		Registry<Structure> structureRegistry = registryManager.get(RegistryKeys.STRUCTURE);
		PlacedStructures placed = PlacedStructures.get(world);
		RetrostructuresConfig config = Retrostructures.config();
		int maxPlacements = config.maxPlacementsPerRun();

		List<SetCandidate> candidates = new ArrayList<>();
		boolean matchedTarget = false;

		Registry<StructureSet> structureSetRegistry = registryManager.get(RegistryKeys.STRUCTURE_SET);
		for (RegistryEntry<StructureSet> setEntry : structureSetRegistry.streamEntries().toList()) {
			StructureSet set = setEntry.value();
			List<StructureSet.WeightedEntry> entries = new ArrayList<>();
			Set<Structure> setStructures = new HashSet<>();

			for (StructureSet.WeightedEntry entry : set.structures()) {
				Structure structure = entry.structure().value();
				setStructures.add(structure);
				RegistryKey<Structure> key = entry.structure().getKey().orElse(null);
				if (key == null) {
					continue;
				}
				Identifier structureId = key.getValue();
				if (config.isDisabled(structureId.toString())) {
					continue;
				}
				if (target == null) {
					entries.add(entry);
				} else if (structureId.equals(target)) {
					entries.add(entry);
					matchedTarget = true;
				}
			}

			if (!entries.isEmpty()) {
				candidates.add(new SetCandidate(set.placement(), entries, setStructures));
			}
		}

		if (target != null && !matchedTarget) {
			return new Result(0, 0, 0, 0, 0, 0, false, preview, List.of());
		}

		int placedCount = 0;
		int alreadyRecorded = 0;
		int existingStarts = 0;
		int unloadedChunks = 0;
		int incomplete = 0;
		int overlaps = 0;
		boolean limitReached = false;
		List<String> placedNames = new ArrayList<>();
		ChunkPos centerChunk = new ChunkPos(center);

		scan:
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				if (dx * dx + dz * dz > radius * radius) {
					continue;
				}

				int chunkX = centerChunk.x + dx;
				int chunkZ = centerChunk.z + dz;
				Chunk chunk = chunkManager.getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
				if (chunk == null) {
					unloadedChunks++;
					continue;
				}

				ChunkPos chunkPos = new ChunkPos(chunkX, chunkZ);
				ChunkSectionPos sectionPos = ChunkSectionPos.from(chunk);

				for (SetCandidate candidate : candidates) {
					boolean hasExisting = false;
					for (Structure setStructure : candidate.setStructures()) {
						StructureStart existing = chunk.getStructureStart(setStructure);
						if (existing != null && existing.hasChildren()) {
							hasExisting = true;
							break;
						}
					}
					if (hasExisting) {
						existingStarts++;
						continue;
					}

					if (!candidate.placement().shouldGenerate(placementCalculator, chunkX, chunkZ)) {
						continue;
					}

					List<StructureSet.WeightedEntry> remaining = new ArrayList<>(candidate.entries());
					ChunkRandom choiceRandom = new ChunkRandom(new CheckedRandom(0));
					choiceRandom.setCarverSeed(placementCalculator.getStructureSeed(), chunkX, chunkZ);

					while (!remaining.isEmpty()) {
						int totalWeight = 0;
						for (StructureSet.WeightedEntry entry : remaining) {
							totalWeight += entry.weight();
						}
						int pick = choiceRandom.nextInt(totalWeight);
						int index = 0;
						for (; index < remaining.size(); index++) {
							pick -= remaining.get(index).weight();
							if (pick < 0) {
								break;
							}
						}
						StructureSet.WeightedEntry entry = remaining.get(index);
						RegistryEntry<Structure> structureEntry = entry.structure();
						Structure structure = structureEntry.value();
						RegistryKey<Structure> structureKey = structureEntry.getKey().orElse(null);

						if (structureKey == null) {
							remaining.remove(index);
							continue;
						}

						Identifier structureId = structureKey.getValue();
						String recordKey = PlacedStructures.key(world, structureId, chunkX, chunkZ);
						if (placed.contains(recordKey)) {
							alreadyRecorded++;
							break;
						}

						RegistryEntryList<Biome> validBiomes = structure.getValidBiomes();
						Predicate<RegistryEntry<Biome>> biomePredicate = validBiomes::contains;
						StructureStart start = structure.createStructureStart(
								registryManager,
								generator,
								generator.getBiomeSource(),
								noiseConfig,
								templateManager,
								placementCalculator.getStructureSeed(),
								chunkPos,
								0,
								world,
								biomePredicate
						);

						if (!start.hasChildren()) {
							remaining.remove(index);
							continue;
						}

						BlockBox box = start.getBoundingBox();
						ChunkPos minChunk = new ChunkPos(
								ChunkSectionPos.getSectionCoord(box.getMinX()),
								ChunkSectionPos.getSectionCoord(box.getMinZ())
						);
						ChunkPos maxChunk = new ChunkPos(
								ChunkSectionPos.getSectionCoord(box.getMaxX()),
								ChunkSectionPos.getSectionCoord(box.getMaxZ())
						);
						List<ChunkPos> positions = ChunkPos.stream(minChunk, maxChunk).toList();
						List<Chunk> coveredChunks = new ArrayList<>(positions.size());
						boolean allLoaded = true;

						for (ChunkPos coveredPos : positions) {
							Chunk covered = chunkManager.getChunk(coveredPos.x, coveredPos.z, ChunkStatus.FULL, false);
							if (covered == null) {
								allLoaded = false;
								break;
							}
							coveredChunks.add(covered);
						}

						if (!allLoaded) {
							incomplete++;
							break;
						}

						if (overlapsExistingStart(chunkManager, coveredChunks, box)) {
							overlaps++;
							break;
						}

						if (!preview) {
							accessor.setStructureStart(sectionPos, structure, start, chunk);

							for (int i = 0; i < positions.size(); i++) {
								ChunkPos coveredPos = positions.get(i);
								if (Math.abs(coveredPos.x - chunkX) <= 8 && Math.abs(coveredPos.z - chunkZ) <= 8) {
									coveredChunks.get(i).addStructureReference(structure, chunkPos.toLong());
								}
							}

							int featureIndex = featureStepIndex(structureRegistry, structure);
							int stepOrdinal = structure.getFeatureGenerationStep().ordinal();
							StructureWorldAccess worldAccess = world;

							for (int i = 0; i < positions.size(); i++) {
								ChunkPos coveredPos = positions.get(i);
								ChunkRandom placeRandom = new ChunkRandom(new CheckedRandom(0));
								long populationSeed = placeRandom.setPopulationSeed(
										world.getSeed(),
										coveredPos.getStartX(),
										coveredPos.getStartZ()
								);
								placeRandom.setDecoratorSeed(populationSeed, featureIndex, stepOrdinal);
								BlockBox chunkBox = new BlockBox(
										coveredPos.getStartX(),
										world.getBottomY() + 1,
										coveredPos.getStartZ(),
										coveredPos.getEndX(),
										world.getTopY() - 1,
										coveredPos.getEndZ()
								);
								start.place(worldAccess, accessor, generator, placeRandom, chunkBox, coveredPos);
							}

							placed.record(recordKey);
						}

						placedCount++;
						placedNames.add(structureId + " at " + chunkX + ", " + chunkZ);
						if (maxPlacements > 0 && placedCount >= maxPlacements) {
							limitReached = true;
							break scan;
						}
						break;
					}
				}
			}
		}

		return new Result(
				placedCount, alreadyRecorded, existingStarts, unloadedChunks, incomplete, overlaps,
				limitReached, preview, placedNames);
	}

	private static boolean overlapsExistingStart(
			ServerChunkManager chunkManager, List<Chunk> coveredChunks, BlockBox box) {
		for (Chunk covered : coveredChunks) {
			for (StructureStart existing : covered.getStructureStarts().values()) {
				if (existing.hasChildren() && existing.getBoundingBox().intersects(box)) {
					return true;
				}
			}
			for (var reference : covered.getStructureReferences().entrySet()) {
				var iterator = reference.getValue().longIterator();
				while (iterator.hasNext()) {
					long packed = iterator.nextLong();
					ChunkPos origin = new ChunkPos(packed);
					if (origin.equals(covered.getPos())) {
						continue;
					}
					Chunk originChunk = chunkManager.getChunk(origin.x, origin.z, ChunkStatus.FULL, false);
					if (originChunk == null) {
						continue;
					}
					StructureStart existing = originChunk.getStructureStart(reference.getKey());
					if (existing != null && existing.hasChildren() && existing.getBoundingBox().intersects(box)) {
						return true;
					}
				}
			}
		}
		return false;
	}

	private static int featureStepIndex(Registry<Structure> registry, Structure structure) {
		GenerationStep.Feature step = structure.getFeatureGenerationStep();
		int index = 0;
		for (Structure candidate : registry) {
			if (candidate == structure) {
				return index;
			}
			if (candidate.getFeatureGenerationStep() == step) {
				index++;
			}
		}
		return 0;
	}
}
