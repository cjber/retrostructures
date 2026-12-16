package dev.cjber.retrostructures.config;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;

/**
 * Settings from config/retrostructures.json. Kept free of Minecraft types so unit
 * tests cover parsing, clamping and defaults without launching the game.
 */
public final class RetrostructuresConfig {
	public static final int DEFAULT_RADIUS = 8;
	public static final int MAX_RADIUS = 32;
	public static final int DEFAULT_MAX_PLACEMENTS = 0;
	public static final int MAX_PLACEMENTS_LIMIT = 4096;

	private static final Pattern STRUCTURE_ID = Pattern.compile("[a-z0-9_.-]+:[a-z0-9_./-]+");
	private static final System.Logger LOGGER = System.getLogger("retrostructures");

	public int defaultRadius = DEFAULT_RADIUS;
	public int maxRadius = MAX_RADIUS;
	public List<String> disabledStructures = new ArrayList<>();
	public int maxPlacementsPerRun = DEFAULT_MAX_PLACEMENTS;

	public static RetrostructuresConfig defaults() {
		return new RetrostructuresConfig();
	}

	public static RetrostructuresConfig fromJson(JsonObject json) {
		RetrostructuresConfig config = new RetrostructuresConfig();
		config.defaultRadius = readInt(json, "defaultRadius", DEFAULT_RADIUS);
		config.maxRadius = readInt(json, "maxRadius", MAX_RADIUS);
		config.maxPlacementsPerRun = readInt(json, "maxPlacementsPerRun", DEFAULT_MAX_PLACEMENTS);
		JsonElement disabled = json.get("disabledStructures");
		if (disabled != null && disabled.isJsonArray()) {
			List<String> ids = new ArrayList<>();
			for (JsonElement element : disabled.getAsJsonArray()) {
				if (element.isJsonPrimitive() && element.getAsJsonPrimitive().isString()) {
					ids.add(element.getAsString());
				}
			}
			config.disabledStructures = ids;
		}
		config.normalize();
		return config;
	}

	public static RetrostructuresConfig load(Path path) {
		if (Files.exists(path)) {
			try {
				String text = Files.readString(path, StandardCharsets.UTF_8);
				JsonElement root = JsonParser.parseString(text);
				if (root.isJsonObject()) {
					return fromJson(root.getAsJsonObject());
				}
				LOGGER.log(System.Logger.Level.WARNING, "Config " + path + " is not a JSON object; using defaults");
			} catch (IOException | JsonParseException | IllegalStateException exception) {
				LOGGER.log(System.Logger.Level.WARNING, "Could not read config " + path + "; using defaults", exception);
			}
			return defaults();
		}
		RetrostructuresConfig config = defaults();
		try {
			config.save(path);
		} catch (IOException exception) {
			LOGGER.log(System.Logger.Level.WARNING, "Could not write default config " + path, exception);
		}
		return config;
	}

	public void save(Path path) throws IOException {
		Path parent = path.getParent();
		if (parent != null) {
			Files.createDirectories(parent);
		}
		String json = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(toJson()) + "\n";
		Files.writeString(path, json, StandardCharsets.UTF_8);
	}

	public JsonObject toJson() {
		JsonObject json = new JsonObject();
		json.addProperty("defaultRadius", defaultRadius);
		json.addProperty("maxRadius", maxRadius);
		json.add("disabledStructures", new GsonBuilder().create().toJsonTree(disabledStructures));
		json.addProperty("maxPlacementsPerRun", maxPlacementsPerRun);
		return json;
	}

	public void normalize() {
		maxRadius = clamp(maxRadius, 1, MAX_RADIUS);
		defaultRadius = clamp(defaultRadius, 0, maxRadius);
		maxPlacementsPerRun = clamp(maxPlacementsPerRun, 0, MAX_PLACEMENTS_LIMIT);
		if (disabledStructures == null) {
			disabledStructures = new ArrayList<>();
			return;
		}
		Set<String> seen = new LinkedHashSet<>();
		for (String raw : disabledStructures) {
			if (raw == null) {
				continue;
			}
			String id = raw.trim().toLowerCase(Locale.ROOT);
			if (STRUCTURE_ID.matcher(id).matches()) {
				seen.add(id);
			}
		}
		disabledStructures = new ArrayList<>(seen);
	}

	public boolean isDisabled(String structureId) {
		return disabledStructures.contains(structureId.trim().toLowerCase(Locale.ROOT));
	}

	public int defaultRadius() {
		return defaultRadius;
	}

	public int maxRadius() {
		return maxRadius;
	}

	public int maxPlacementsPerRun() {
		return maxPlacementsPerRun;
	}

	public List<String> disabledStructures() {
		return List.copyOf(disabledStructures);
	}

	private static int readInt(JsonObject json, String key, int fallback) {
		JsonElement element = json.get(key);
		if (element == null || !element.isJsonPrimitive() || !element.getAsJsonPrimitive().isNumber()) {
			return fallback;
		}
		try {
			return element.getAsInt();
		} catch (NumberFormatException exception) {
			return fallback;
		}
	}

	private static int clamp(int value, int min, int max) {
		return Math.max(min, Math.min(max, value));
	}
}
