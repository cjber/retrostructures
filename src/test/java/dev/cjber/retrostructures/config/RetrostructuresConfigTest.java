package dev.cjber.retrostructures.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class RetrostructuresConfigTest {
	@Test
	void defaultsMatchTheDocumentedSettings() {
		RetrostructuresConfig config = RetrostructuresConfig.defaults();
		assertEquals(8, config.defaultRadius());
		assertEquals(32, config.maxRadius());
		assertEquals(0, config.maxPlacementsPerRun());
		assertTrue(config.disabledStructures().isEmpty());
	}

	@Test
	void defaultsRoundTripThroughJson() {
		RetrostructuresConfig defaults = RetrostructuresConfig.defaults();
		RetrostructuresConfig parsed = RetrostructuresConfig.fromJson(defaults.toJson());
		assertEquals(defaults.defaultRadius(), parsed.defaultRadius());
		assertEquals(defaults.maxRadius(), parsed.maxRadius());
		assertEquals(defaults.maxPlacementsPerRun(), parsed.maxPlacementsPerRun());
		assertEquals(defaults.disabledStructures(), parsed.disabledStructures());
	}

	@Test
	void parsesConfiguredValues() {
		JsonObject json = JsonParser.parseString(
				"{\"defaultRadius\":4,\"maxRadius\":16,\"disabledStructures\":[\"apotheosis:some_dungeon\"],\"maxPlacementsPerRun\":12}")
				.getAsJsonObject();
		RetrostructuresConfig config = RetrostructuresConfig.fromJson(json);
		assertEquals(4, config.defaultRadius());
		assertEquals(16, config.maxRadius());
		assertEquals(12, config.maxPlacementsPerRun());
		assertTrue(config.isDisabled("apotheosis:some_dungeon"));
		assertFalse(config.isDisabled("minecraft:village_plains"));
	}

	@Test
	void clampsOutOfRangeValuesAndDropsBadIds() {
		JsonObject json = JsonParser.parseString(
				"{\"defaultRadius\":50,\"maxRadius\":10,\"disabledStructures\":[\" Apotheosis:Some_Dungeon \",\"not an id\",\"apotheosis:some_dungeon\",\"MOD:Thing\"],\"maxPlacementsPerRun\":-5}")
				.getAsJsonObject();
		RetrostructuresConfig config = RetrostructuresConfig.fromJson(json);
		assertEquals(10, config.defaultRadius());
		assertEquals(10, config.maxRadius());
		assertEquals(0, config.maxPlacementsPerRun());
		assertEquals(List.of("apotheosis:some_dungeon", "mod:thing"), config.disabledStructures());

		JsonObject high = JsonParser.parseString(
				"{\"defaultRadius\":99,\"maxRadius\":999,\"disabledStructures\":null,\"maxPlacementsPerRun\":99999}")
				.getAsJsonObject();
		RetrostructuresConfig clamped = RetrostructuresConfig.fromJson(high);
		assertEquals(32, clamped.maxRadius());
		assertEquals(32, clamped.defaultRadius());
		assertEquals(RetrostructuresConfig.MAX_PLACEMENTS_LIMIT, clamped.maxPlacementsPerRun());
		assertTrue(clamped.disabledStructures().isEmpty());

		JsonObject zero = JsonParser.parseString("{\"defaultRadius\":-1,\"maxRadius\":0}")
				.getAsJsonObject();
		RetrostructuresConfig minimum = RetrostructuresConfig.fromJson(zero);
		assertEquals(1, minimum.maxRadius());
		assertEquals(0, minimum.defaultRadius());
	}

	@Test
	void wrongTypesFallBackToDefaults() {
		JsonObject json = JsonParser.parseString(
				"{\"defaultRadius\":\"wide\",\"maxRadius\":true,\"disabledStructures\":\"everything\",\"maxPlacementsPerRun\":null}")
				.getAsJsonObject();
		RetrostructuresConfig config = RetrostructuresConfig.fromJson(json);
		assertEquals(RetrostructuresConfig.DEFAULT_RADIUS, config.defaultRadius());
		assertEquals(RetrostructuresConfig.MAX_RADIUS, config.maxRadius());
		assertEquals(RetrostructuresConfig.DEFAULT_MAX_PLACEMENTS, config.maxPlacementsPerRun());
		assertTrue(config.disabledStructures().isEmpty());
	}

	@Test
	void loadWritesDefaultsThenRoundTrips(@TempDir Path directory) throws IOException {
		Path path = directory.resolve("config").resolve("retrostructures.json");
		RetrostructuresConfig created = RetrostructuresConfig.load(path);
		assertTrue(Files.exists(path), "first load should write the default config file");
		assertEquals(8, created.defaultRadius());

		String edited = Files.readString(path).replace("\"defaultRadius\": 8", "\"defaultRadius\": 3");
		Files.writeString(path, edited);
		RetrostructuresConfig loaded = RetrostructuresConfig.load(path);
		assertEquals(3, loaded.defaultRadius());
		assertEquals(32, loaded.maxRadius());
	}

	@Test
	void brokenFileFallsBackToDefaults(@TempDir Path directory) throws IOException {
		Path path = directory.resolve("retrostructures.json");
		Files.writeString(path, "{ not json");
		RetrostructuresConfig config = RetrostructuresConfig.load(path);
		assertEquals(8, config.defaultRadius());
		assertEquals(32, config.maxRadius());
		assertEquals(0, config.maxPlacementsPerRun());
	}
}
