package io.github.technicpotato.cobblemonassistant;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

/**
 * Loads, validates, and saves the player's settings. FileContents mirrors the JSON;
 * Settings contains the normalized values used by the runtime.
 */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	static class FileContents {
		Map<String, FileCategory> categories = new LinkedHashMap<>();
		List<String> customSpecies;
		HudPosition hud;
		String webhookUrl;
	}

	static class FileCategory {
		Boolean enabled; // Nullable so a missing value differs from false.
		String color;
		Boolean notify;
	}

	private record Settings(boolean enabled, int color, boolean notifies) {}

	private static Path file;
	private static boolean fileIsBroken = false;
	private static FileContents contents = new FileContents();
	private static Map<Category, Settings> settings = check(contents);
	private static Set<String> customSpecies = Set.of();
	private static String webhookUrl = "";

	private Config() {}

	public static boolean enabled(Category category) {
		return settings.get(category).enabled();
	}

	/** The outline colour, as 0xRRGGBB. */
	public static int color(Category category) {
		return settings.get(category).color();
	}

	static boolean notifies(Category category) {
		return settings.get(category).notifies();
	}

	/** Empty when notifications are off. A secret: never log it. */
	static String webhookUrl() {
		return webhookUrl;
	}

	static HudPosition hudPosition() {
		return contents.hud;
	}

	/** @param speciesId a full ID, e.g. "cobblemon:vulpix" */
	public static boolean isCustom(String speciesId) {
		return customSpecies.contains(speciesId);
	}

	/** Loads settings, filling missing values with defaults. */
	public static void load(Path path) {
		file = path;
		FileContents loaded = null;
		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file)) {
				loaded = GSON.fromJson(reader, FileContents.class);
			} catch (IOException | JsonParseException e) {
				fileIsBroken = true;
				// Gson ends its messages with the path to the mistake, which can include a misplaced webhook URL.
				String reason = String.valueOf(e.getMessage()).replaceFirst("(?s) path .*", "");
				CobblemonAssistant.LOG.error("Can't read {}, so using the default settings: {}", file, reason);
				return;
			}
		}

		if (loaded == null) loaded = new FileContents();
		if (loaded.categories == null) loaded.categories = new LinkedHashMap<>();

		boolean changed = addMissing(loaded);
		use(loaded);
		if (changed) write(contents);
	}

	/** Returns a detached copy for the settings screen to edit. */
	static FileContents draft() {
		return GSON.fromJson(GSON.toJson(contents), FileContents.class);
	}

	/** Saves a draft, then starts using it. Returns false and changes nothing if it can't be saved. */
	static boolean apply(FileContents draft) {
		if (fileIsBroken && Files.exists(file)) {
			try {
				Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
			} catch (IOException e) {
				CobblemonAssistant.LOG.error("Can't back up {}, so not saving over it: {}", file, e.toString());
				return false;
			}
		}
		if (!write(draft)) return false;
		fileIsBroken = false;
		use(draft);
		return true;
	}

	private static void use(FileContents newContents) {
		contents = newContents;
		settings = check(contents);
		customSpecies = toIds(contents.customSpecies);
		CobblemonAssistant.LOG.info("Custom species: {}", customSpecies);

		String url = contents.webhookUrl.strip();
		webhookUrl = isWebhook(url) ? url : "";
		if (!url.isEmpty() && webhookUrl.isEmpty()) {
			CobblemonAssistant.LOG.warn("webhookUrl isn't a Discord webhook address, so notifications are off");
		}
	}

	/** Fills missing values with defaults and reports whether the file changed. */
	private static boolean addMissing(FileContents contents) {
		boolean changed = false;
		if (contents.customSpecies == null) {
			contents.customSpecies = new ArrayList<>();
			changed = true;
		}
		// Gson also gives null for a position it doesn't recognise.
		if (contents.hud == null) {
			contents.hud = HudPosition.TOP_LEFT;
			changed = true;
		}
		if (contents.webhookUrl == null) {
			contents.webhookUrl = "";
			changed = true;
		}
		for (Category category : Category.values()) {
			FileCategory entry = contents.categories.get(category.name());
			if (entry == null) {
				entry = new FileCategory();
				contents.categories.put(category.name(), entry);
			}
			if (entry.enabled == null) {
				entry.enabled = category.defaultEnabled;
				changed = true;
			}
			if (entry.color == null) {
				entry.color = formatColor(category.defaultColor);
				changed = true;
			}
			if (entry.notify == null) {
				entry.notify = true;
				changed = true;
			}
		}
		return changed;
	}

	private static Map<Category, Settings> check(FileContents contents) {
		addMissing(contents);
		Map<Category, Settings> checked = new EnumMap<>(Category.class);
		for (Category category : Category.values()) {
			FileCategory entry = contents.categories.get(category.name());
			checked.put(category, new Settings(
					entry.enabled, parseColor(entry.color, category.defaultColor), entry.notify));
		}
		return checked;
	}

	static Set<String> toIds(List<String> names) {
		Set<String> ids = new LinkedHashSet<>();
		for (String name : names) {
			if (name != null && !name.isBlank()) ids.add(normaliseSpecies(name));
		}
		return ids;
	}

	/** Turns what a player would type, like "Mr. Mime", into a species ID: "cobblemon:mrmime". */
	static String normaliseSpecies(String name) {
		if (name.contains(":")) {
			return name;
		}
		String parsed = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
		return "cobblemon:" + parsed;
	}

	static String formatColor(int rgb) {
		return String.format("#%06X", rgb);
	}

	static boolean isColor(String text) {
		return text.matches("#[0-9a-fA-F]{6}");
	}

	/** Turns "#FFD700" into 0xFFD700. Anything invalid gives the fallback and logs a warning. */
	static int parseColor(String text, int fallback) {
		if (isColor(text)) {
			String digits = text.substring(1);
			return Integer.parseInt(digits, 16);
		}
		CobblemonAssistant.LOG.warn("Colour \"{}\" isn't in the form #RRGGBB, so using the default", text);
		return fallback;
	}

	/** Whether this is a Discord webhook address, so finds can't be sent to another site by mistake. */
	static boolean isWebhook(String url) {
		// Discord's test versions use ptb. or canary., and old addresses use discordapp.com.
		return url.matches("https://(ptb\\.|canary\\.)?discord(app)?\\.com/api/webhooks/\\d+/[\\w-]+");
	}

	private static boolean write(FileContents toSave) {
		// Write elsewhere, then swap it in, so a crash can't leave a half-written config.
		Path temp = file.resolveSibling(file.getFileName() + ".tmp");
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(temp, GSON.toJson(toSave));
			try {
				Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
			} catch (AtomicMoveNotSupportedException e) {
				Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
			}
			return true;
		} catch (IOException e) {
			CobblemonAssistant.LOG.error("Can't save {}: {}", file, e.toString());
			return false;
		}
	}
}
