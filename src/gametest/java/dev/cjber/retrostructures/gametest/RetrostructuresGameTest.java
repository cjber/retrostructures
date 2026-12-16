package dev.cjber.retrostructures.gametest;

import java.util.List;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.ChestBlockEntity;
import net.minecraft.item.Items;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.test.GameTest;
import net.minecraft.test.TestContext;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.structure.Structure;

import dev.cjber.retrostructures.PlacedStructures;
import dev.cjber.retrostructures.Retrostructures;
import dev.cjber.retrostructures.StructureRetrogen;
import dev.cjber.retrostructures.config.RetrostructuresConfig;

public class RetrostructuresGameTest {
	private static final Identifier DUNGEON_ID = new Identifier("retrostructures-gametest", "test_dungeon");
	private static final Identifier BLOCKER_ID = new Identifier("retrostructures-gametest", "test_blocker");

	@GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
	public void placesStructureWithLootOnce(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos plot = context.getAbsolutePos(new BlockPos(0, 0, 0));
		int chunkX = (plot.getX() >> 4) + 64;
		int chunkZ = (plot.getZ() >> 4) + 64;

		// Generate the chunks first so the test mirrors a world made before the structure existed.
		prepareChunks(world, chunkX, chunkZ, 1);

		Chunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
		context.assertTrue(chunk != null, "center chunk should exist");

		Structure structure = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(DUNGEON_ID);
		context.assertTrue(structure != null, "test structure should be registered");
		StructureStart before = chunk.getStructureStart(structure);
		context.assertTrue(before == null || !before.hasChildren(), "structure should not exist before retrogen");

		ChunkPos startChunk = new ChunkPos(chunkX, chunkZ);
		BlockPos centerPos = startChunk.getStartPos().add(8, 100, 8);
		ServerCommandSource source = source(world, centerPos);

		int listed = world.getServer().getCommandManager().executeWithPrefix(source, "retrostructures list");
		context.assertTrue(listed > 0, "list command should report placeable structures");

		int placed = world.getServer().getCommandManager().executeWithPrefix(
				source, "retrostructures run retrostructures-gametest:test_dungeon 0");
		context.assertTrue(placed == 1, "first run should place one structure, got " + placed);

		chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
		StructureStart start = chunk.getStructureStart(structure);
		context.assertTrue(start != null && start.hasChildren(), "structure start should be saved in the existing chunk");

		BlockBox box = start.getBoundingBox();
		boolean foundGold = false;
		boolean foundChest = false;
		for (int x = box.getMinX(); x <= box.getMaxX(); x++) {
			for (int y = box.getMinY(); y <= box.getMaxY(); y++) {
				for (int z = box.getMinZ(); z <= box.getMaxZ(); z++) {
					BlockPos pos = new BlockPos(x, y, z);
					BlockState state = world.getBlockState(pos);
					if (state.isOf(Blocks.GOLD_BLOCK)) {
						foundGold = true;
					}
					if (state.isOf(Blocks.CHEST)) {
						foundChest = true;
						BlockEntity blockEntity = world.getBlockEntity(pos);
						context.assertTrue(blockEntity instanceof ChestBlockEntity, "chest block entity should exist");
						ChestBlockEntity chest = (ChestBlockEntity) blockEntity;
						chest.checkLootInteraction(null);
						boolean hasDiamond = false;
						for (int slot = 0; slot < chest.size(); slot++) {
							if (chest.getStack(slot).isOf(Items.DIAMOND)) {
								hasDiamond = true;
							}
						}
						context.assertTrue(hasDiamond, "chest should hold loot from its loot table");
					}
				}
			}
		}
		context.assertTrue(foundGold, "structure blocks should be placed");
		context.assertTrue(foundChest, "structure chest should be placed");

		PlacedStructures records = PlacedStructures.get(world);
		String recordKey = PlacedStructures.key(world, DUNGEON_ID, chunkX, chunkZ);
		context.assertTrue(records.contains(recordKey), "placement should be recorded");

		int second = world.getServer().getCommandManager().executeWithPrefix(
				source, "retrostructures run retrostructures-gametest:test_dungeon 0");
		context.assertTrue(second == 0, "second run should place nothing, got " + second);
		StructureStart after = chunk.getStructureStart(structure);
		context.assertTrue(after == start, "second run must not replace the existing start");
		context.complete();
	}

	@GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
	public void previewDoesNotModifyWorld(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos plot = context.getAbsolutePos(new BlockPos(0, 0, 0));
		int chunkX = (plot.getX() >> 4) + 72;
		int chunkZ = (plot.getZ() >> 4) + 72;
		prepareChunks(world, chunkX, chunkZ, 1);

		Chunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
		Structure structure = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(DUNGEON_ID);
		ServerCommandSource source = source(world, new ChunkPos(chunkX, chunkZ).getStartPos().add(8, 100, 8));

		int previewed = world.getServer().getCommandManager().executeWithPrefix(
				source, "retrostructures preview retrostructures-gametest:test_dungeon 0");
		context.assertTrue(previewed == 1, "preview should report one structure, got " + previewed);
		StructureStart before = chunk.getStructureStart(structure);
		context.assertTrue(before == null || !before.hasChildren(), "preview must not add a structure start");
		context.assertTrue(!PlacedStructures.get(world).contains(PlacedStructures.key(world, DUNGEON_ID, chunkX, chunkZ)),
				"preview must not record a placement");
		context.assertTrue(!hasBlockNear(world, chunkX, chunkZ, Blocks.CHEST), "preview must not place blocks");

		int placed = world.getServer().getCommandManager().executeWithPrefix(
				source, "retrostructures run retrostructures-gametest:test_dungeon 0");
		context.assertTrue(placed == 1, "run after preview should place one structure, got " + placed);
		chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
		StructureStart after = chunk.getStructureStart(structure);
		context.assertTrue(after != null && after.hasChildren(), "run should add the structure start");
		context.assertTrue(hasBlockInBox(world, after.getBoundingBox(), Blocks.GOLD_BLOCK),
				"run should place the structure blocks");
		context.complete();
	}

	@GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
	public void skipsOverlappingStructureStart(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos plot = context.getAbsolutePos(new BlockPos(0, 0, 0));
		int chunkX = (plot.getX() >> 4) + 80;
		int chunkZ = (plot.getZ() >> 4) + 80;
		prepareChunks(world, chunkX, chunkZ, 1);

		Chunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
		ChunkPos startChunk = new ChunkPos(chunkX, chunkZ);
		BlockPos centerPos = startChunk.getStartPos().add(8, 100, 8);
		ServerCommandSource source = source(world, centerPos);

		int placedBlocker = world.getServer().getCommandManager().executeWithPrefix(
				source, "retrostructures run retrostructures-gametest:test_blocker 0");
		context.assertTrue(placedBlocker == 1, "blocker structure should be placed first, got " + placedBlocker);

		Structure dungeon = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(DUNGEON_ID);
		StructureRetrogen.Result result = StructureRetrogen.run(world, DUNGEON_ID, 0, centerPos);
		context.assertTrue(result.placed() == 0, "overlapping dungeon must not be placed");
		context.assertTrue(result.overlaps() == 1, "overlap should be counted, got " + result.overlaps());
		StructureStart dungeonStart = chunk.getStructureStart(dungeon);
		context.assertTrue(dungeonStart == null || !dungeonStart.hasChildren(), "no dungeon start should be added");
		context.assertTrue(!PlacedStructures.get(world).contains(PlacedStructures.key(world, DUNGEON_ID, chunkX, chunkZ)),
				"overlapping dungeon must not be recorded");
		context.complete();
	}

	@GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
	public void configDefaultRadiusAndLimitsApply(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos plot = context.getAbsolutePos(new BlockPos(0, 0, 0));
		int chunkX = (plot.getX() >> 4) + 88;
		int chunkZ = (plot.getZ() >> 4) + 88;
		prepareChunks(world, chunkX, chunkZ, 1);

		Chunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
		Structure structure = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(DUNGEON_ID);
		ChunkPos startChunk = new ChunkPos(chunkX, chunkZ);
		BlockPos centerPos = startChunk.getStartPos().add(8, 100, 8);
		ServerCommandSource source = source(world, centerPos);

		try {
			RetrostructuresConfig config = RetrostructuresConfig.defaults();
			config.defaultRadius = 0;
			config.maxRadius = 1;
			Retrostructures.applyConfig(config);

			int placed = world.getServer().getCommandManager().executeWithPrefix(
					source, "retrostructures run retrostructures-gametest:test_dungeon");
			context.assertTrue(placed == 1, "default radius from config should place at radius 0, got " + placed);
			context.assertTrue(chunk.getStructureStart(structure) != null, "structure should be placed");
			Retrostructures.applyConfig(RetrostructuresConfig.defaults());

			int before = PlacedStructures.get(world).size();
			RetrostructuresConfig previewConfig = RetrostructuresConfig.defaults();
			previewConfig.maxPlacementsPerRun = 1;
			Retrostructures.applyConfig(previewConfig);
			StructureRetrogen.Result preview = StructureRetrogen.run(world, null, 1, centerPos, true);
			context.assertTrue(preview.placed() == 1, "max placements should stop preview after one, got " + preview.placed());
			context.assertTrue(preview.limitReached(), "limit should be reported");
			context.assertTrue(PlacedStructures.get(world).size() == before, "preview must not record placements");
		} finally {
			Retrostructures.applyConfig(RetrostructuresConfig.defaults());
		}
		context.complete();
	}

	@GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
	public void configRejectsLargeRadiusAndDisabledStructure(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos plot = context.getAbsolutePos(new BlockPos(0, 0, 0));
		int chunkX = (plot.getX() >> 4) + 96;
		int chunkZ = (plot.getZ() >> 4) + 96;
		prepareChunks(world, chunkX, chunkZ, 1);

		Chunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
		Structure structure = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(DUNGEON_ID);
		ChunkPos startChunk = new ChunkPos(chunkX, chunkZ);
		BlockPos centerPos = startChunk.getStartPos().add(8, 100, 8);
		ServerCommandSource source = source(world, centerPos);

		try {
			RetrostructuresConfig config = RetrostructuresConfig.defaults();
			config.maxRadius = 1;
			Retrostructures.applyConfig(config);

			int tooLarge = world.getServer().getCommandManager().executeWithPrefix(
					source, "retrostructures run retrostructures-gametest:test_dungeon 2");
			context.assertTrue(tooLarge == 0, "radius above maxRadius should be rejected, got " + tooLarge);
			StructureStart beforeDisable = chunk.getStructureStart(structure);
			context.assertTrue(beforeDisable == null || !beforeDisable.hasChildren(),
					"rejected radius must not place a structure");

			config.disabledStructures = List.of(DUNGEON_ID.toString());
			Retrostructures.applyConfig(config);
			int disabled = world.getServer().getCommandManager().executeWithPrefix(
					source, "retrostructures run retrostructures-gametest:test_dungeon 0");
			context.assertTrue(disabled == 0, "disabled structure should not be placed, got " + disabled);
			StructureRetrogen.Result direct = StructureRetrogen.run(world, DUNGEON_ID, 0, centerPos);
			context.assertTrue(direct.placed() == 0 && direct.placedNames().isEmpty(),
					"disabled structure must be ignored by the retrogen engine");
			StructureStart start = chunk.getStructureStart(structure);
			context.assertTrue(start == null || !start.hasChildren(), "disabled structure must not get a start");
			Retrostructures.applyConfig(config);
			config.disabledStructures = List.of();
			Retrostructures.applyConfig(config);
			int placed = world.getServer().getCommandManager().executeWithPrefix(
					source, "retrostructures run retrostructures-gametest:test_dungeon 0");
			context.assertTrue(placed == 1, "structure should place once no longer disabled, got " + placed);
		} finally {
			Retrostructures.applyConfig(RetrostructuresConfig.defaults());
		}
		context.complete();
	}

	@GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
	public void statusListAliasAndReloadWork(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos plot = context.getAbsolutePos(new BlockPos(0, 0, 0));
		int chunkX = (plot.getX() >> 4) + 104;
		int chunkZ = (plot.getZ() >> 4) + 104;
		prepareChunks(world, chunkX, chunkZ, 1);

		ChunkPos startChunk = new ChunkPos(chunkX, chunkZ);
		BlockPos centerPos = startChunk.getStartPos().add(8, 100, 8);
		ServerCommandSource source = source(world, centerPos);

		world.getServer().getCommandManager().executeWithPrefix(
				source, "retrostructures run retrostructures-gametest:test_dungeon 0");

		int status = world.getServer().getCommandManager().executeWithPrefix(source, "retrostructures status");
		int alias = world.getServer().getCommandManager().executeWithPrefix(source, "retrogen status");
		context.assertTrue(status == alias && status > 0, "status and /retrogen alias should agree");
		context.assertTrue(world.getServer().getCommandManager().executeWithPrefix(source, "retrostructures list") > 0,
				"list should report placeable structures");
		context.assertTrue(world.getServer().getCommandManager().executeWithPrefix(source, "retrostructures list 9999") == 0,
				"out of range page should fail");
		context.assertTrue(world.getServer().getCommandManager().executeWithPrefix(source, "retrostructures") == 1,
				"root command should show help");
		context.assertTrue(world.getServer().getCommandManager().executeWithPrefix(source, "retrostructures reload") == 1,
				"reload should succeed");
		context.assertTrue(world.getServer().getCommandManager().executeWithPrefix(source, "retrostructures run all 0") >= 0,
				"run all should execute");
		context.complete();
	}

	@GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
	public void unloadedChunksAreSkipped(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos center = new BlockPos(100000, 100, 100000);
		ChunkPos centerChunk = new ChunkPos(center);
		Chunk before = world.getChunkManager().getChunk(centerChunk.x, centerChunk.z, ChunkStatus.FULL, false);
		context.assertTrue(before == null, "test chunk should start unloaded");

		StructureRetrogen.Result result = StructureRetrogen.run(world, null, 0, center);
		context.assertTrue(result.placed() == 0, "unloaded center should place nothing");
		context.assertTrue(result.unloadedChunks() == 1, "unloaded center should be counted");
		Chunk after = world.getChunkManager().getChunk(centerChunk.x, centerChunk.z, ChunkStatus.FULL, false);
		context.assertTrue(after == null, "run must not generate new terrain");
		context.complete();
	}

	private static void prepareChunks(ServerWorld world, int chunkX, int chunkZ, int radius) {
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				world.getChunkManager().getChunk(chunkX + dx, chunkZ + dz, ChunkStatus.FULL, true);
			}
		}
	}

	private static ServerCommandSource source(ServerWorld world, BlockPos centerPos) {
		return world.getServer().getCommandSource().withWorld(world).withPosition(Vec3d.ofCenter(centerPos));
	}

	private static boolean hasBlockNear(ServerWorld world, int chunkX, int chunkZ, Block block) {
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				ChunkPos pos = new ChunkPos(chunkX + dx, chunkZ + dz);
				for (int x = pos.getStartX(); x <= pos.getEndX(); x++) {
					for (int y = 80; y <= 120; y++) {
						for (int z = pos.getStartZ(); z <= pos.getEndZ(); z++) {
							if (world.getBlockState(new BlockPos(x, y, z)).isOf(block)) {
								return true;
							}
						}
					}
				}
			}
		}
		return false;
	}

	private static boolean hasBlockInBox(ServerWorld world, BlockBox box, Block block) {
		for (int x = box.getMinX(); x <= box.getMaxX(); x++) {
			for (int y = box.getMinY(); y <= box.getMaxY(); y++) {
				for (int z = box.getMinZ(); z <= box.getMaxZ(); z++) {
					if (world.getBlockState(new BlockPos(x, y, z)).isOf(block)) {
						return true;
					}
				}
			}
		}
		return false;
	}
}
