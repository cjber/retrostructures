package dev.cjber.retrostructures.gametest;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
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

public class RetrostructuresGameTest {
	private static final Identifier DUNGEON_ID = new Identifier("retrostructures-gametest", "test_dungeon");

	@GameTest(templateName = FabricGameTest.EMPTY_STRUCTURE, tickLimit = 200)
	public void placesStructureWithLootOnce(TestContext context) {
		ServerWorld world = context.getWorld();
		BlockPos plot = context.getAbsolutePos(new BlockPos(0, 0, 0));
		int chunkX = (plot.getX() >> 4) + 64;
		int chunkZ = (plot.getZ() >> 4) + 64;

		// Generate the chunks first so the test mirrors a world made before the structure existed.
		for (int dx = -1; dx <= 1; dx++) {
			for (int dz = -1; dz <= 1; dz++) {
				world.getChunkManager().getChunk(chunkX + dx, chunkZ + dz, ChunkStatus.FULL, true);
			}
		}

		Chunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, false);
		context.assertTrue(chunk != null, "center chunk should exist");

		Structure structure = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(DUNGEON_ID);
		context.assertTrue(structure != null, "test structure should be registered");
		StructureStart before = chunk.getStructureStart(structure);
		context.assertTrue(before == null || !before.hasChildren(), "structure should not exist before retrogen");

		ChunkPos startChunk = new ChunkPos(chunkX, chunkZ);
		BlockPos centerPos = startChunk.getStartPos().add(8, 100, 8);
		ServerCommandSource source = world.getServer().getCommandSource()
				.withWorld(world)
				.withPosition(Vec3d.ofCenter(centerPos));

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
}
