package dev.cjber.retrostructures.capture;

import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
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
import net.minecraft.world.Heightmap;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.ChunkStatus;
import net.minecraft.world.gen.GeneratorOptions;
import net.minecraft.world.gen.WorldPreset;
import net.minecraft.world.gen.WorldPresets;
import net.minecraft.world.gen.chunk.ChunkGenerator;
import net.minecraft.world.gen.chunk.placement.StructurePlacement;
import net.minecraft.world.gen.chunk.placement.StructurePlacementCalculator;
import net.minecraft.world.gen.noise.NoiseConfig;
import net.minecraft.world.gen.structure.Structure;
import net.minecraft.world.level.LevelInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Scripted client capture mode used by scripts/capture.sh. It runs only when
 * RETROSTRUCTURES_CAPTURE is set and lives in the capture source set, outside the release jar.
 */
public final class CaptureClient implements ClientModInitializer {
	private static final Logger LOGGER = LoggerFactory.getLogger("retrostructures-capture");
	private static final String WORLD_NAME = "retrostructures-demo";
	private static final long SEED = 4242L;
	private static final Identifier VILLAGE_ID = new Identifier("minecraft", "village_plains");
	private static final double EYE_HEIGHT = 1.62;
	private static final int VIEW_DISTANCE = 4;
	private static final int STATE_TIMEOUT = 3600;
	private static final int PREPARE_TIMEOUT = 12000;
	private static final int TOTAL_TIMEOUT = 24000;

	private static boolean enabled;
	private static boolean worldRequested;
	private static boolean taskDone;
	private static volatile String taskError;
	private static volatile boolean stepDone;
	private static volatile int stepTick;
	private static int state;
	private static int ticks;
	private static int stage;
	private static int totalTicks;
	private static int chunkX;
	private static int chunkZ;
	private static BlockPos center;
	private static View leadView;
	private static View chatView;
	private static View listView;
	private static int leadTime = 12100;
	private static int footprintMinX;
	private static int footprintMinZ;
	private static int footprintMaxX;
	private static int footprintMaxZ;
	private static File pendingFile;
	private static String pendingName;
	private static int screenshotTicks;

	private record View(double eyeX, double eyeY, double eyeZ, double lookX, double lookY, double lookZ) {
	}

	private record Candidate(ChunkPos pos, int relief) {
	}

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
			fail(client, "Timed out at state " + state);
			return;
		}
		if (ticks > (state == 2 ? PREPARE_TIMEOUT : STATE_TIMEOUT) && state > 0) {
			fail(client, "Timed out in state " + state + " at tick " + ticks);
			return;
		}
		switch (state) {
			case 0 -> tickCreateWorld(client);
			case 1 -> tickWorldReady(client);
			case 2 -> tickPrepare(client);
			case 3 -> tickChatShot(client);
			case 4 -> tickLeadShot(client);
			case 5 -> tickListShot(client);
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
			client.options.hudHidden = true;
		}
		if (!worldRequested && ticks > 60 && client.currentScreen != null && client.getOverlay() == null && client.world == null) {
			worldRequested = true;
			try {
				GameRules rules = new GameRules();
				rules.get(GameRules.DO_DAYLIGHT_CYCLE).set(false, null);
				rules.get(GameRules.DO_WEATHER_CYCLE).set(false, null);
				rules.get(GameRules.DO_MOB_SPAWNING).set(false, null);
				rules.get(GameRules.SPAWN_RADIUS).set(2, null);
				LevelInfo levelInfo = new LevelInfo(
						WORLD_NAME, GameMode.SPECTATOR, false, Difficulty.PEACEFUL, true, rules, DataConfiguration.SAFE_MODE);
				GeneratorOptions options = new GeneratorOptions(SEED, false, false);
				client.createIntegratedServerLoader().createAndStart(
						WORLD_NAME,
						levelInfo,
						options,
						registryManager -> {
							Registry<WorldPreset> presets = registryManager.get(RegistryKeys.WORLD_PRESET);
							return presets.getOrThrow(WorldPresets.DEFAULT).createDimensionsRegistryHolder();
						});
			} catch (RuntimeException exception) {
				fail(client, "Could not create capture world: " + exception);
				return;
			}
			go(1);
		}
	}

	private static void tickWorldReady(MinecraftClient client) {
		if (ticks < 30) {
			return;
		}
		IntegratedServer server = client.getServer();
		if (server == null || client.player == null || client.world == null) {
			return;
		}
		client.options.hudHidden = true;
		client.getTutorialManager().setStep(TutorialStep.NONE);
		client.getToastManager().clear();
		client.inGameHud.getChatHud().clear(false);
		taskDone = false;
		taskError = null;
		server.execute(() -> {
			try {
				ServerWorld world = server.getOverworld();
				prepareWorld(server);
				prepareSite(server, world);
			} catch (Throwable throwable) {
				LOGGER.error("Could not prepare the capture scene", throwable);
				taskError = throwable.toString();
			} finally {
				taskDone = true;
			}
		});
		go(2);
	}

	private static void tickPrepare(MinecraftClient client) {
		if (!taskDone) {
			return;
		}
		if (taskError != null) {
			fail(client, "Scene preparation failed: " + taskError);
			return;
		}
		go(3);
	}

	private static void tickChatShot(MinecraftClient client) {
		IntegratedServer server = client.getServer();
		if (server == null) {
			return;
		}
		if (stage == 0) {
			client.options.hudHidden = false;
			client.getTutorialManager().setStep(TutorialStep.NONE);
			client.getToastManager().clear();
			client.inGameHud.getChatHud().clear(false);
			stepDone = false;
			server.execute(() -> {
				runServerCommand(server, "time set 12100");
				runServerCommand(server, "weather clear");
				runServerCommand(server, look(chatView));
				stepTick = server.getTicks();
				stepDone = true;
			});
			stage = 1;
			ticks = 0;
		} else if (stage == 1 && ticks >= 40 && stepDone && server.getTicks() >= stepTick + 2 && viewReady(client, chatView)) {
			client.inGameHud.getChatHud().clear(false);
			client.getToastManager().clear();
			stepDone = false;
			server.execute(() -> {
				ServerPlayerEntity player = firstPlayer(server);
				if (player == null) {
					LOGGER.error("No capture player");
					stepTick = server.getTicks();
					stepDone = true;
					return;
				}
				ServerWorld world = server.getOverworld();
				for (int cx = footprintMinX - 1; cx <= footprintMaxX + 1; cx++) {
					for (int cz = footprintMinZ - 1; cz <= footprintMaxZ + 1; cz++) {
						loadChunk(world, cx, cz);
					}
				}
				ServerCommandSource source = player.getCommandSource().withLevel(4).withPosition(Vec3d.ofCenter(center));
				server.getCommandManager().executeWithPrefix(source, "retrostructures run minecraft:village_plains 0");
				server.getCommandManager().executeWithPrefix(source, "retrostructures run minecraft:village_plains 0");
				server.getCommandManager().executeWithPrefix(source, "retrostructures status");
				stepTick = server.getTicks();
				stepDone = true;
			});
			stage = 2;
			ticks = 0;
		} else if (stage == 2 && ticks >= 15 && stepDone && server.getTicks() >= stepTick + 3) {
			beginScreenshot(client, "command-feedback.png");
			stage = 3;
			ticks = 0;
		} else if (stage == 3 && screenshotReady()) {
			LOGGER.info("Captured command-feedback.png");
			go(4);
		}
	}

	private static void tickLeadShot(MinecraftClient client) {
		IntegratedServer server = client.getServer();
		if (server == null) {
			return;
		}
		if (stage == 0) {
			client.options.hudHidden = true;
			stepDone = false;
			server.execute(() -> {
				runServerCommand(server, "time set " + leadTime);
				runServerCommand(server, "weather clear");
				runServerCommand(server, look(leadView));
				stepTick = server.getTicks();
				stepDone = true;
			});
			stage = 1;
			ticks = 0;
		} else if (stage == 1 && ticks >= 60 && stepDone && server.getTicks() >= stepTick + 3 && viewReady(client, leadView)) {
			beginScreenshot(client, "retrostructures.png");
			stage = 2;
			ticks = 0;
		} else if (stage == 2 && screenshotReady()) {
			LOGGER.info("Captured retrostructures.png");
			go(5);
		}
	}

	private static void tickListShot(MinecraftClient client) {
		IntegratedServer server = client.getServer();
		if (server == null) {
			return;
		}
		if (stage == 0) {
			client.options.hudHidden = false;
			client.getTutorialManager().setStep(TutorialStep.NONE);
			client.getToastManager().clear();
			client.inGameHud.getChatHud().clear(false);
			stepDone = false;
			server.execute(() -> {
				runServerCommand(server, "time set 6000");
				runServerCommand(server, "weather clear");
				runServerCommand(server, look(listView));
				stepTick = server.getTicks();
				stepDone = true;
			});
			stage = 1;
			ticks = 0;
		} else if (stage == 1 && ticks >= 40 && stepDone && server.getTicks() >= stepTick + 2 && viewReady(client, listView)) {
			client.inGameHud.getChatHud().clear(false);
			client.getToastManager().clear();
			stepDone = false;
			server.execute(() -> {
				ServerPlayerEntity player = firstPlayer(server);
				if (player == null) {
					LOGGER.error("No capture player");
					stepTick = server.getTicks();
					stepDone = true;
					return;
				}
				ServerCommandSource source = player.getCommandSource().withLevel(4).withPosition(new Vec3d(center.getX() + 0.5, center.getY(), center.getZ() + 0.5));
				server.getCommandManager().executeWithPrefix(source, "retrostructures list");
				stepTick = server.getTicks();
				stepDone = true;
			});
			stage = 2;
			ticks = 0;
		} else if (stage == 2 && ticks >= 15 && stepDone && server.getTicks() >= stepTick + 3) {
			beginScreenshot(client, "structure-list.png");
			stage = 3;
			ticks = 0;
		} else if (stage == 3 && screenshotReady()) {
			LOGGER.info("Captured structure-list.png");
			finish(client);
		}
	}

	private static void prepareWorld(MinecraftServer server) {
		runServerCommand(server, "difficulty peaceful");
		runServerCommand(server, "weather clear");
		runServerCommand(server, "gamerule doDaylightCycle false");
		runServerCommand(server, "gamerule doWeatherCycle false");
		runServerCommand(server, "gamerule doMobSpawning false");
		runServerCommand(server, "gamemode spectator @a");
		runServerCommand(server, "kill @e[type=!player]");
	}

	private static void prepareSite(IntegratedServer server, ServerWorld world) {
		ChunkGenerator generator = world.getChunkManager().getChunkGenerator();
		NoiseConfig noiseConfig = world.getChunkManager().getNoiseConfig();
		StructurePlacementCalculator calculator = world.getChunkManager().getStructurePlacementCalculator();
		List<StructurePlacement> placements = new ArrayList<>();
		for (var setEntry : world.getRegistryManager().get(RegistryKeys.STRUCTURE_SET).streamEntries().toList()) {
			for (var entry : setEntry.value().structures()) {
				var key = entry.structure().getKey();
				if (key.isPresent() && key.get().getValue().equals(VILLAGE_ID)) {
					placements.add(setEntry.value().placement());
					break;
				}
			}
		}
		if (placements.isEmpty()) {
			throw new IllegalStateException("No structure set holds " + VILLAGE_ID);
		}

		// Seed 4242 has a gently rolling plains village at this village start chunk.
		List<Candidate> candidates = List.of(new Candidate(new ChunkPos(455, -58), 0));
		LOGGER.info("Using village candidate chunk 455, -58");

		Structure structure = world.getRegistryManager().get(RegistryKeys.STRUCTURE).get(VILLAGE_ID);
		if (structure == null) {
			throw new IllegalStateException("Village structure is not registered");
		}
		for (Candidate candidate : candidates.subList(0, Math.min(candidates.size(), 20))) {
			ChunkPos pos = candidate.pos();
			loadChunk(world, pos.x, pos.z);
			StructureStart start = structure.createStructureStart(
					world.getRegistryManager(),
					generator,
					generator.getBiomeSource(),
					noiseConfig,
					world.getStructureTemplateManager(),
					calculator.getStructureSeed(),
					pos,
					0,
					world,
					structure.getValidBiomes()::contains);
			if (start == null || !start.hasChildren()) {
				continue;
			}
			BlockBox box = start.getBoundingBox();
			if (box.getMaxX() - box.getMinX() < 20 || box.getMaxZ() - box.getMinZ() < 20) {
				continue;
			}
			int minGround = Integer.MAX_VALUE;
			int maxGround = Integer.MIN_VALUE;
			for (int gx = box.getMinX(); gx <= box.getMaxX(); gx += 8) {
				for (int gz = box.getMinZ(); gz <= box.getMaxZ(); gz += 8) {
					int ground = generator.getHeight(gx, gz, Heightmap.Type.WORLD_SURFACE_WG, world, noiseConfig);
					minGround = Math.min(minGround, ground);
					maxGround = Math.max(maxGround, ground);
				}
			}
			int groundRange = maxGround - minGround;
			LOGGER.info("Candidate chunk {}, {} score {}, ground range {}, box {} to {}",
					pos.x, pos.z, candidate.relief(), groundRange, box.getMinY(), box.getMaxY());
			if (groundRange > 35) {
				continue;
			}
			ChunkPos minChunk = new ChunkPos(box.getMinX() >> 4, box.getMinZ() >> 4);
			ChunkPos maxChunk = new ChunkPos(box.getMaxX() >> 4, box.getMaxZ() >> 4);
			for (int cx = minChunk.x - 2; cx <= maxChunk.x + 2; cx++) {
				for (int cz = minChunk.z - 2; cz <= maxChunk.z + 2; cz++) {
					loadChunk(world, cx, cz);
				}
			}
			if (flooded(world, box, generator, noiseConfig)) {
				continue;
			}
			int x = pos.getStartX() + 8;
			int z = pos.getStartZ() + 8;
			int centerGround = groundY(world, x, z);
			chunkX = pos.x;
			chunkZ = pos.z;
			center = new BlockPos(x, centerGround, z);
			leadView = chooseLeadView(world, box, centerGround);
			chatView = makeView(world, box, centerGround, 30.0, 0.32, 8.0, 3.0);
			listView = makeView(world, box, centerGround, -45.0, 0.36, 7.0, 3.0);
			double centerX = (box.getMinX() + box.getMaxX() + 1) / 2.0;
			leadTime = leadView.eyeX() < centerX ? 23300 : 12100;
			footprintMinX = minChunk.x;
			footprintMinZ = minChunk.z;
			footprintMaxX = maxChunk.x;
			footprintMaxZ = maxChunk.z;
			runServerCommand(server, String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f 0 0", x + 0.5, center.getY() + 1.0, z + 0.5));
			LOGGER.info("Chose village at chunk {}, {}; views lead {} chat {} list {}", chunkX, chunkZ, leadView, chatView, listView);
			return;
		}
		throw new IllegalStateException("No village site found");
	}

	private static boolean flooded(ServerWorld world, BlockBox box, ChunkGenerator generator, NoiseConfig noiseConfig) {
		int wet = 0;
		int total = 0;
		for (int x = box.getMinX() - 4; x <= box.getMaxX() + 4; x += 6) {
			for (int z = box.getMinZ() - 4; z <= box.getMaxZ() + 4; z += 6) {
				int height = generator.getHeight(x, z, Heightmap.Type.WORLD_SURFACE_WG, world, noiseConfig);
				BlockPos pos = new BlockPos(x, height - 1, z);
				if (!world.getBlockState(pos).getFluidState().isEmpty()) {
					wet++;
				}
				total++;
			}
		}
		return wet * 10 > total;
	}

	private static View chooseLeadView(ServerWorld world, BlockBox box, int centerGround) {
		View best = null;
		double bestScore = -1.0;
		for (int angle = 0; angle < 360; angle += 15) {
			int distanceToChat = Math.abs(((angle - 30) + 540) % 360 - 180);
			int distanceToList = Math.abs(((angle + 45) + 540) % 360 - 180);
			if (distanceToChat < 45 || distanceToList < 45) {
				continue;
			}
			View view = makeView(world, box, centerGround, angle, 0.38, 11.0, 4.0);
			double score = visibility(world, view, box);
			if (score > bestScore) {
				bestScore = score;
				best = view;
			}
		}
		if (best == null) {
			return makeView(world, box, centerGround, 150.0, 0.38, 11.0, 4.0);
		}
		LOGGER.info("Lead view score {}", bestScore);
		return best;
	}

	private static double visibility(ServerWorld world, View view, BlockBox box) {
		int eyeChunkX = (int) Math.floor(view.eyeX()) >> 4;
		int eyeChunkZ = (int) Math.floor(view.eyeZ()) >> 4;
		if (world.getChunkManager().getChunk(eyeChunkX, eyeChunkZ, ChunkStatus.FULL, false) == null) {
			return -1.0;
		}
		double cx = (box.getMinX() + box.getMaxX() + 1) / 2.0;
		double cz = (box.getMinZ() + box.getMaxZ() + 1) / 2.0;
		double spanX = Math.max(8.0, (box.getMaxX() - box.getMinX()) * 0.5);
		double spanZ = Math.max(8.0, (box.getMaxZ() - box.getMinZ()) * 0.5);
		double[][] offsets = {{0, 0}, {0.35, 0.35}, {-0.35, 0.35}, {0.35, -0.35}, {-0.35, -0.35}};
		double total = 0.0;
		for (double[] offset : offsets) {
			double tx = cx + offset[0] * spanX;
			double tz = cz + offset[1] * spanZ;
			double ty = groundY(world, (int) Math.floor(tx), (int) Math.floor(tz)) + 2.5;
			int clear = 0;
			int count = 12;
			for (int i = 1; i <= count; i++) {
				double t = i / (double) count;
				double x = view.eyeX() + (tx - view.eyeX()) * t;
				double y = view.eyeY() + (ty - view.eyeY()) * t;
				double z = view.eyeZ() + (tz - view.eyeZ()) * t;
				BlockPos pos = new BlockPos((int) Math.floor(x), (int) Math.floor(y), (int) Math.floor(z));
				if (world.getBlockState(pos).getCollisionShape(world, pos).isEmpty()) {
					clear++;
				}
			}
			total += clear / (double) count;
		}
		return total / offsets.length;
	}

	private static View makeView(ServerWorld world, BlockBox box, int centerGround, double angleDeg, double distanceFactor, double aboveGround, double lookUp) {
		double cx = (box.getMinX() + box.getMaxX() + 1) / 2.0;
		double cz = (box.getMinZ() + box.getMaxZ() + 1) / 2.0;
		double span = Math.max(box.getMaxX() - box.getMinX() + 1, box.getMaxZ() - box.getMinZ() + 1);
		double distance = span * distanceFactor + 8.0;
		double angle = Math.toRadians(angleDeg);
		double eyeX = cx + Math.cos(angle) * distance;
		double eyeZ = cz + Math.sin(angle) * distance;
		int ground = groundY(world, (int) Math.floor(eyeX), (int) Math.floor(eyeZ));
		double lookY = centerGround + lookUp;
		double eyeY = Math.max(ground + aboveGround, lookY + 6.0);
		return new View(eyeX, eyeY, eyeZ, cx, lookY, cz);
	}

	private static void loadChunk(ServerWorld world, int chunkX, int chunkZ) {
		Chunk chunk = world.getChunkManager().getChunk(chunkX, chunkZ, ChunkStatus.FULL, true);
		if (chunk == null) {
			throw new IllegalStateException("Could not load chunk " + chunkX + ", " + chunkZ);
		}
	}

	private static ServerPlayerEntity firstPlayer(MinecraftServer server) {
		List<ServerPlayerEntity> players = server.getPlayerManager().getPlayerList();
		return players.isEmpty() ? null : players.get(0);
	}

	private static void runServerCommand(MinecraftServer server, String command) {
		server.getCommandManager().executeWithPrefix(server.getCommandSource().withSilent(), command);
	}

	private static int groundY(ServerWorld world, int x, int z) {
		for (int y = 200; y >= world.getBottomY(); y--) {
			BlockState state = world.getBlockState(new BlockPos(x, y, z));
			if (!state.isAir() && state.getFluidState().isEmpty()) {
				return y;
			}
		}
		return world.getSeaLevel();
	}

	private static String look(View view) {
		double dx = view.lookX() - view.eyeX();
		double dy = view.lookY() - view.eyeY();
		double dz = view.lookZ() - view.eyeZ();
		double yaw = Math.toDegrees(Math.atan2(-dx, dz));
		double pitch = -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
		return String.format(Locale.ROOT, "tp @a %.2f %.2f %.2f %.2f %.2f",
				view.eyeX(), view.eyeY() - EYE_HEIGHT, view.eyeZ(), yaw, pitch);
	}

	private static boolean viewReady(MinecraftClient client, View view) {
		if (client.world == null) {
			return false;
		}
		int eyeChunkX = (int) Math.floor(view.eyeX()) >> 4;
		int eyeChunkZ = (int) Math.floor(view.eyeZ()) >> 4;
		if (client.world.getChunkManager().getChunk(eyeChunkX, eyeChunkZ, ChunkStatus.FULL, false) == null) {
			return false;
		}
		return client.worldRenderer.isRenderingReady(new BlockPos(
				(int) Math.floor(view.lookX()), (int) Math.floor(view.lookY()), (int) Math.floor(view.lookZ())));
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
		ScreenshotRecorder.saveScreenshot(client.runDirectory, filename, client.getFramebuffer(), message -> {
		});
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

	private static void finish(MinecraftClient client) {
		LOGGER.info("Retrostructures screenshots captured");
		state = 15;
		client.scheduleStop();
	}

	private static void go(int next) {
		state = next;
		stage = 0;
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
