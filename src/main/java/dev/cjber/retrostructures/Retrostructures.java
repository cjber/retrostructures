package dev.cjber.retrostructures;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;

public final class Retrostructures implements ModInitializer {
	public static final String MOD_ID = "retrostructures";

	@Override
	public void onInitialize() {
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
				RetrostructuresCommand.register(dispatcher, registryAccess));
	}
}
