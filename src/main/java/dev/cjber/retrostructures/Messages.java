package dev.cjber.retrostructures;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Map;

import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import net.minecraft.text.Text;

/**
 * Command text, rendered on the server from the bundled en_us.json. Clients without
 * the mod have no translations for this mod's keys, so the text is sent as literals.
 */
public final class Messages {
	private static final Map<String, String> TEMPLATES = load();

	private Messages() {
	}

	public static Text text(String key, Object... args) {
		String template = TEMPLATES.getOrDefault(key, key);
		Object[] rendered = new Object[args.length];
		for (int i = 0; i < args.length; i++) {
			rendered[i] = args[i] instanceof Text text ? text.getString() : args[i];
		}
		return Text.literal(String.format(Locale.ROOT, template, rendered));
	}

	private static Map<String, String> load() {
		String path = "/assets/" + Retrostructures.MOD_ID + "/lang/en_us.json";
		try (InputStream stream = Messages.class.getResourceAsStream(path)) {
			if (stream == null) {
				throw new IllegalStateException("Missing " + path);
			}
			try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
				return new Gson().fromJson(reader, new TypeToken<Map<String, String>>() { }.getType());
			}
		} catch (IOException exception) {
			throw new IllegalStateException("Could not read " + path, exception);
		}
	}
}
