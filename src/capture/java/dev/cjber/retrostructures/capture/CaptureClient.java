package dev.cjber.retrostructures.capture;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.block.BlockState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.tutorial.TutorialStep;
import net.minecraft.client.util.ScreenshotRecorder;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.resource.DataConfiguration;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.ServerCommandSource;
import net.minecraft.server.integrated.IntegratedServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.structure.StructureStart;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.BlockBox;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Difficulty;
import net.minecraft.world.GameMode;
import net.minecraft.world.GameRules;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPreset;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.gen.chunk.placement.StructurePlacement;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.level.LevelInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scripted client capture mode used by scripts/capture.sh. It runs only when
 * RETROSTRUCTURES_CAPTURE is set and lives in the test-only capture source set,
 * outside the release jar.
 */
public final class CaptureClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("retrostructures-capture");
	private static final String WORLD_NAME = "retrostructures-demo";
	private static final long SEED = 4242L;
	private static final Identifier VILLAGE_ID = new Identifier("minecraft", "village_plains");
	private static final Identifier OUTPOST_ID = new Identifier("minecraft", "pillager_outpost");
	private static final double EYE_HEIGHT = 1.62;
	private static final int VIEW_DISTANCE = 12;
	private static final int STATE_TIMEOUT = 3600;
	private static final int TOTAL_TIMEOUT = 12000;
	private static final int SHOT_COUNT = 4;

	private static boolean enabled;
	private static int state;
	private static int ticks;
	private static int totalTicks;
	private static int shotIndex;
	private static int stage;
	private static int villageChunkX;
	private static int villageChunkZ;
	private static int outpostChunkX;
	private static int outpostChunkZ;
	private static double villageCameraX;
	private static double villageCameraY;
	private static double villageCameraZ;
	private static double villageLookX;
	private static double villageLookY;
	private static double villageLookZ;
	private static File pendingFile;
	private static String pendingName;
	private static int screenshotTicks;

	public CaptureClient() {
	}

	@Override
	public void onInitializeClient() {
		enabled = System.getenv("RETROSTRUCTURES_CAPTURE") != null;
		if (enabled) {
			ClientTickEvents.END_CLIENT_TICK.register(CaptureClient::tick);
		}
	}

	private static void tick(MinecraftClient client) {
		if (!enabled || state == 15) {
			return;
		}
		ticks++;
		totalTicks++;
		if (totalTicks > TOTAL_TIMEOUT) {
			fail(client, "Timed out waiting at state " + state);
			return;
		}
		if (ticks > STATE_TIMEOUT && state > 0) {
			fail(client, "Timed out in state " + state + " at tick " + ticks);
			return;
		}
		switch (state) {
			case 0 -> tickCreateWorld(client);
			case 1 -> tickScenes(client);
			default -> {
			}
		}
	}

	private static void tickCreateWorld(MinecraftClient client) {
		if (ticks == 10) {
			client.getWindow().setWindowedSize(1600, 900);
			client.options.getViewDistance().setValue(VIEW_DISTANCE);
			client.options.getFov().setValue(70);
			client.options.tutorialStep = TutorialStep.NONE;
			client.options.hideBundleTutorial = true;
			client.options.pauseOnLostFocus = false;
			client.options.hudHidden = false;
		}
		if (ticks > 60 && client.currentScreen != null && client.getOverlay() == null && client.world == null) {
			try {
				GameRules rules = new GameRules();
				rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false, null);
				rules.get(GameRules.DO_WEATHER_CYCLE).set(false, null);
				rules.get(GameRules.DO_MOB_SPAWNING).set(false, null);
				LevelInfo levelInfo = new LevelInfo(
						WORLD_NAME, GameMode.SPECTATOR, false, Difficulty.PEACEFUL, true, rules, DataConfiguration.SAFE_MODE);
				GeneratorOptions options = new GeneratorOptions(SEED, false, false);
				client.createIntegratedServerLoader().createAndStart(
						WORLD_NAME,
						levelInfo,
						options,
						registryManager -> {
							Registry<WorldPreset> presets = registryManager.get(RegistryKeys.WORLD_PRESET);
							return presets.getOrThrow(WorldPresets.FLAT).createDimensionsRegistryHolder();
						});
			} catch (RuntimeException exception) {
				fail(client, "Could not create capture world: " + exception);
				return;
			}
			go(1);
		}
	}

	private static void tickScenes(MinecraftClient client) {
		IntegratedServer server = client.getServer();
		if (server == null || client.player == null || client.world == null) {
			return;
		}
		if (shotIndex >= SHOT_COUNT) {
			finish(client);
			return;
		}
		switch (shotIndex) {
			case 0 -> tickPreviewShot(client, server);
			case 1 -> tickVillageShot(client, server);
			case 2 -> tickOutpostShot(client, server);
			case 3 -> tickListShot(client, server);
			default -> {
			}
		}
	}

	private static void tickPreviewShot(MinecraftClient client, IntegratedServer server) {
		if (stage == 0) {
			if (ticks >= 20) {
				client.options.hudHidden = false;
				client.getTutorialManager().setStep(TutorialStep.NONE);
				client.getToastManager().clear();
				client.inGameHud.getChatHud().clear(false);
				stage = 1;
				ticks = 0;
				server.execute(() -> {
					ServerWorld world = server.getOverworld();
					prepareWorld(server, world);
					int[] chunk = findCandidateChunk(world, VILLAGE_ID, 0, 0, 256, null);
					if (chunk == null) {
						LOGGER.error("No village start chunk found");
						chunk = new int[] {0, 0};
					}
					villageChunkX = chunk[0];
					villageChunkZ = chunk[1];
					int x = villageChunkX * 16 + 8;
					int z = villageChunkZ * 16 + 8;
					int ground = groundY(world, x, z);
					runServerCommand(server, String.format(Locale.ROOT,
							"tp @a %.2f %.2f %.2f 0 0", x + 0.5, ground + 12.0, z + 0.5));
				});
			}
		} else if (stage == 1 && ticks >= 60) {
			stage = 2;
			ticks = 0;
			server.execute(() -> {
				ServerWorld world = server.getOverworld();
				int x = villageChunkX * 16 + 8;
				int z = villageChunkZ * 16 + 8;
				BlockPos center = new BlockPos(x, groundY(world, x, z), z);
				ServerPlayerEntity player = firstPlayer(server);
				if (player != null) {
					int placed = runPlayerCommandAt(server, player,
							player.getCommandSource().withLevel(4).withPosition(Vec3d.ofCenter(center)),
							"retrostructures preview minecraft:village_plains 0");
					LOGGER.info("Preview reported {}", placed);
				}
				int ground = groundY(world, x, z);
				double eyeX = x - 18.0;
				double eyeY = ground + 9.0;
				double eyeZ = z + 22.0;
				runServerCommand(server, look(eyeX, eyeY, eyeZ, x, ground + 2.0, z));
			});
		} else if (stage == 2 && ticks >= 80) {
			beginScreenshot(client, "preview.png");
			stage = 3;
			ticks = 0;
		} else if (stage == 3 && screenshotReady()) {
			LOGGER.info("Captured preview.png");
			nextShot();
		}
	}

	private static void tickVillageShot(MinecraftClient client, IntegratedServer server) {
		if (stage == 0) {
			client.options.hudHidden = false;
			client.getTutorialManager().setStep(TutorialStep.NONE);
			client.getToastManager().clear();
			client.inGameHud.getChatHud().clear(false);
			stage = 1;
			ticks = 0;
			server.execute(() -> {
				ServerWorld world = server.getOverworld();
				int x = villageChunkX * 16 + 8;
				int z = villageChunkZ * 16 + 8;
				BlockPos center = new BlockPos(x, groundY(world, x, z), z);
				ServerPlayerEntity player = firstPlayer(server);
				if (player != null) {
					int placed = runPlayerCommandAt(server, player,
							player.getCommandSource().withLevel(4).withPosition(Vec3d.ofCenter(center)),
							"retrostructures run minecraft:village_plains 0");
					LOGGER.info("Village run placed {}", placed);
				}
				frameStructure(server, world, VILLAGE_ID, center, true, "village");
			});
		} else if (stage == 1 && ticks >= 90) {
			beginScreenshot(client, "village-placed.png");
			stage = 2;
			ticks = 0;
		} else if (stage == 2 && screenshotReady()) {
			LOGGER.info("Captured village-placed.png");
			nextShot();
		}
	}

	private static void tickOutpostShot(MinecraftClient client, IntegratedServer server) {
		if (stage == 0) {
			client.options.hudHidden = false;
			client.getTutorialManager().setStep(TutorialStep.NONE);
			client.getToastManager().clear();
			client.inGameHud.getChatHud().clear(false);
			stage = 1;
			ticks = 0;
			server.execute(() -> {
				ServerWorld world = server.getOverworld();
				int[] avoid = new int[] {villageChunkX, villageChunkZ};
				int[] chunk = findCandidateChunk(world, OUTPOST_ID, villageChunkX + 128, villageChunkZ + 128, 256, avoid);
				if (chunk == null) {
					LOGGER.error("No pillager outpost start chunk found");
					chunk = new int[] {villageChunkX + 128, villageChunkZ + 128};
				}
				outpostChunkX = chunk[0];
				outpostChunkZ = chunk[1];
				int x = outpostChunkX * 16 + 8;
				int z = outpostChunkZ * 16 + 8;
				int ground = groundY(world, x, z);
				runServerCommand(server, String.format(Locale.ROOT,
						"tp @a %.2f %.2f %.2f 0 0", x + 0.5, ground + 12.0, z + 0.5));
			});
		} else if (stage == 1 && ticks >= 60) {
			stage = 2;
			ticks = 0;
			server.execute(() -> {
				ServerWorld world = server.getOverworld();
				int x = outpostChunkX * 16 + 8;
				int z = outpostChunkZ * 16 + 8;
				BlockPos center = new BlockPos(x, groundY(world, x, z), z);
				ServerPlayerEntity player = firstPlayer(server);
				if (player != null) {
					int placed = runPlayerCommandAt(server, player,
							player.getCommandSource().withLevel(4).withPosition(Vec3d.ofCenter(center)),
							"retrostructures run minecraft:pillager_outpost 0");
					LOGGER.info("Outpost run placed {}", placed);
				}
				frameStructure(server, world, OUTPOST_ID, center, false, "outpost");
			});
		} else if (stage == 2 && ticks >= 90) {
			beginScreenshot(client, "outpost-placed.png");
			stage = 3;
			ticks = 0;
		} else if (stage == 3 && screenshotReady()) {
			LOGGER.info("Captured outpost-placed.png");
			nextShot();
		}
	}

	private static void tickListShot(MinecraftClient client, IntegratedServer server) {
		if (stage == 0) {
			client.options.hudHidden = false;
			client.getTutorialManager().setStep(TutorialStep.NONE);
			client.getToastManager().clear();
			client.inGameHud.getChatHud().clear(false);
			stage = 1;
			ticks = 0;
			server.execute(() -> {
				ServerWorld world = server.getOverworld();
				if (villageCameraX != 0 || villageCameraZ != 0) {
					runServerCommand(server, look(villageCameraX, villageCameraY, villageCameraZ,
							villageLookX, villageLookY, villageLookZ));
				}
				int x = villageChunkX * 16 + 8;
				int z = villageChunkZ * 16 + 8;
				ServerPlayerEntity player = firstPlayer(server);
				if (player != null) {
					runPlayerCommandAt(server, player, player.getCommandSource().withLevel(4)
							.withPosition(new Vec3d(x + 0.5, groundY(world, x, z) + 1.0, z + 0.5)),
							"retrostructures list 1");
				}
			});
		} else if (stage == 1 && ticks >= 80) {
			beginScreenshot(client, "structure-list.png");
			stage = 2;
			ticks = 0;
		} else if (stage == 2 && screenshotReady()) {
			LOGGER.info("Captured structure-list.png");
			nextShot();
		}
	}

	private static void frameStructure(
			IntegratedServer server, ServerWorld world, Identifier structureId, BlockPos center, boolean remember, String label) {
		StructureStart start = findStart(world, structureId, center, 1);
		if (start == null) {
			LOGGER.error("No start found for {}", label);
			return;
		}
		BlockBox box = start.getBoundingBox();
		double cx = (box.getMinX() + box.getMaxX() + 1) / 2.0;
		double cz = (box.getMinZ() + box.getMaxZ() + 1) / 2.0;
		double sizeX = box.getMaxX() - box.getMinX() + 1;
		double sizeZ = box.getMaxZ() - box.getMinZ() + 1;
		double distance = Math.max(sizeX, sizeZ) * 0.5 + 10.0;
		double eyeX = cx - distance * 0.55;
		double eyeY = box.getMaxY() + 7.0;
		double eyeZ = cz + distance * 0.85;
		double lookX = cx;
		double lookY = box.getMinY() + 4.0;
		double lookZ = cz;
		if (remember) {
			villageCameraX = eyeX;
			villageCameraY = eyeY;
			villageCameraZ = eyeZ;
			villageLookX = lookX;
			villageLookY = lookY;
			villageLookZ = lookZ;
		}
		runServerCommand(server, look(eyeX, eyeY, eyeZ, lookX, lookY, lookZ));
	}

	private static int[] findCandidateChunk(
			ServerWorld world, Identifier target, int originChunkX, int originChunkZ, int searchRadius, int[] avoid) {
		StructurePlacementCalculator calculator = world.getChunkManager().getStructurePlacementCalculator();
		List<StructurePlacement> placements = new ArrayList<>();
		for (var setEntry : world.getRegistryManager().get(RegistryKeys.STRUCTURE_SET).streamEntries().toList()) {
			for (var entry : setEntry.value().structures()) {
				var key = entry.structure().getKey();
				if (key.isPresent() && key.get().getValue().equals(target)) {
					placements.add(setEntry.value().placement());
					break;
				}
			}
		}
		if (placements.isEmpty()) {
			return null;
		}
		for (int radius = 0; radius <= searchRadius; radius++) {
			for (int dx = -radius; dx <= radius; dx++) {
				for (int dz = -radius; dz <= radius; dz++) {
					if (Math.max(Math.abs(dx), Math.abs(dz)) != radius) {
						continue;
					}
					int cx = originChunkX + dx;
					int cz = originChunkZ + dz;
					if (avoid != null && Math.max(Math.abs(cx - avoid[0]), Math.abs(cz - avoid[1])) <= 16) {
						continue;
					}
					for (StructurePlacement placement : placements) {
						if (placement.shouldGenerate(calculator, cx, cz)) {
							return new int[] {cx, cz};
						}
					}
				}
			}
		}
		return null;
	}

	private static void prepareWorld(MinecraftServer server, ServerWorld world) {
		runServerCommand(server, "difficulty peaceful");
		runServerCommand(server, "time set noon");
		runServerCommand(server, "weather clear");
		runServerCommand(server, "gamerule doDaylightCycle false");
		runServerCommand(server, "gamerule doWeatherCycle false");
		runServerCommand(server, "gamerule doMobSpawning false");
		runServerCommand(server, "gamemode spectator @a");
		runServerCommand(server, "kill @e[type=!player]");
	}

	private static ServerPlayerEntity firstPlayer(MinecraftServer server) {
		List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
		return players.isEmpty() ? null : players.get(0);
	}

	private static int runPlayerCommandAt(MinecraftServer server, ServerPlayerEntity player, ServerCommandSource source, String command) {
		return server.getCommandManager().executeWithPrefix(source, command);
	}

	private static void runServerCommand(MinecraftServer server, String command) {
		server.getCommandManager().executeWithPrefix(server.getCommandSource().withSilent(), command);
	}

	private static StructureStart findStart(ServerWorld world, Identifier structureId, BlockPos center, int radius) {
		Structure structure = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(structureId);
		if (structure == null) {
			return null;
		}
		ChunkPos centerChunk = new ChunkPos(center);
		for (int dx = -radius; dx <= radius; dx++) {
			for (int dz = -radius; dz <= radius; dz++) {
				Chunk chunk = world.getChunkManager().getChunk(centerChunk.x + dx, centerChunk.z + dz, ChunkStatus.FULL, false);
				if (chunk == null) {
					continue;
				}
				StructureStart start = chunk.getStructureStart(structure);
				if (start != null && start.hasChildren()) {
					return start;
				}
			}
		}
		return null;
	}

	private static int groundY(ServerWorld world, int x, int z) {
		for (int y = 200; y >= world.getBottomY(); y--) {
			BlockState state = world.getBlockState(new BlockPos(x, y, z));
			if (!state.isAir() && state.getFluidState().isEmpty()) {
				return y;
			}
		}
		return 64;
	}

	private static String look(double x, double y, double z, double lookX, double lookY, double lookZ) {
		double dx = lookX - x;
		double dy = lookY - y;
		double dz = lookZ - z;
		double yaw = Math.toDegrees(Math.atan2(-dx, dz));
		double pitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		return String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.2f %.2f",
				x, y - EYE_HEIGHT, z, yaw, pitch);
	}

	private static void beginScreenshot(MinecraftClient client, String filename) {
		File directory = new File(client.runDirectory, "screenshots");
		if (!directory.isDirectory() && !directory.mkdirs()) {
			fail(client, "Could not create screenshot directory " + directory);
			return;
		}
		pendingFile = new File(directory, filename);
		if (pendingFile.exists() && !pendingFile.delete()) {
			LOGGER.warn("Could not delete old screenshot {}", pendingFile);
		}
		pendingName = filename;
		screenshotTicks = 0;
		ScreenshotRecorder.saveScreenshot(
				client.runDirectory, filename, client.getFramebuffer(), message -> {});
	}

	private static boolean screenshotReady() {
		screenshotTicks++;
		if (screenshotTicks > 300) {
			LOGGER.error("Timed out waiting for screenshot {}", pendingName);
			pendingFile = null;
			pendingName = null;
			return true;
		}
		if (screenshotTicks < 8) {
			return false;
		}
		if (pendingFile != null && pendingFile.isFile() && pendingFile.length() > 0) {
			pendingFile = null;
			pendingName = null;
			return true;
		}
		return false;
	}

	private static void nextShot() {
		shotIndex++;
		stage = 0;
		go(1);
	}

	private static void finish(MinecraftClient client) {
		LOGGER.info("Retrostructures screenshots captured");
		state = 15;
		client.scheduleStop();
	}

	private static void go(int next) {
		state = next;
		ticks = 0;
	}

	private static void fail(MinecraftClient client, String message) {
		LOGGER.error("Capture failed: {}", message);
		if (client != null) {
			client.scheduleStop();
		}
		state = 15;
	}
}
