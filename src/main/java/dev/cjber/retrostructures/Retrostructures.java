package dev.cjber.retrostructures;

import java.nio.file.Path;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import dev.cjber.retrostructures.config.RetrostructuresConfig;

public final class Retrostructures implements ModInitializer {
	public static final String MOD_ID = "retrostructures";
	private static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	private static RetrostructuresConfig config = RetrostructuresConfig.defaults();

	public static RetrostructuresConfig config() {
		return config;
	}

	public static Path configPath() {
		return FabricLoader.getInstance().getConfigDir().resolve("retrostructures.json");
	}

	public static RetrostructuresConfig reloadConfig() {
		return applyConfig(RetrostructuresConfig.load(configPath()));
	}

	public static RetrostructuresConfig applyConfig(RetrostructuresConfig next) {
		config = next;
		return config;
	}

	@Override
	public void onInitialize() {
		reloadConfig();
		LOGGER.info("Retrostructures loaded with default radius {} and max radius {}",
				config.defaultRadius(), config.maxRadius());
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				RetrostructuresCommand.register(dispatcher));
	}
}
