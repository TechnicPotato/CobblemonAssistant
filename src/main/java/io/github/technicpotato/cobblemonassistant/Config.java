package io.github.technicpotato.cobblemonassistant;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.Locale;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;

/**
 * The player's settings, read from cobblemonassistant.json at startup and saved from SettingsScreen.
 *
 * There are two versions of them: FileContents is exactly what the JSON says, and Settings
 * is the checked version the rest of the mod uses. That way nothing else has to deal with
 * missing or misspelt values, and the colour text isn't parsed again every frame.
 *
 * Static for the same reason as GlowTracker: the mixins need it.
 */
public final class Config {
	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	/** The whole file. Gson fills in fields by name, so they must match the JSON keys. */
	static class FileContents {
		Map<String, FileCategory> categories = new LinkedHashMap<>();
		List<String> customSpecies;
	}

	static class FileCategory {
		Boolean enabled;  // Boolean, not boolean, so a missing value is null, not false
		String color;     // "#RRGGBB"
	}

	/** One category's settings, checked and ready to use. */
	private record Settings(boolean enabled, int color) {}

	private static Path file;
	private static boolean fileIsBroken = false;
	private static FileContents contents = new FileContents();
	private static Map<Category, Settings> settings = check(contents);
	private static Set<String> customSpecies = Set.of();

	private Config() {}

	public static boolean enabled(Category category) {
		return settings.get(category).enabled();
	}

	/** The outline colour, as 0xRRGGBB. */
	public static int color(Category category) {
		return settings.get(category).color();
	}

	/** @param speciesId a full ID, e.g. "cobblemon:vulpix" */
	public static boolean isCustom(String speciesId) {
		return customSpecies.contains(speciesId);
	}

	/** Reads the file, creating it or adding any missing entries. Never stops the game. */
	public static void load(Path path) {
		file = path;
		FileContents loaded = null;
		if (Files.exists(file)) {
			try (Reader reader = Files.newBufferedReader(file)) {
				loaded = GSON.fromJson(reader, FileContents.class);
			} catch (IOException | JsonParseException e) {
				fileIsBroken = true;
				// Return without saving, so a typo doesn't cost the player their settings.
				CobblemonAssistant.LOG.error("Can't read {}, so using the default settings: {}", file, e.getMessage());
				return;
			}
		}

		// Gson gives null for an empty file, or for "categories": null.
		if (loaded == null) loaded = new FileContents();
		if (loaded.categories == null) loaded.categories = new LinkedHashMap<>();

		boolean changed = addMissing(loaded);
		use(loaded);
		if (changed) save();
	}

	/** A copy of the file's contents to edit. Nothing changes until it's passed to apply. */
	static FileContents draft() {
		// Writing to JSON and reading it back copies everything inside as well.
		return GSON.fromJson(GSON.toJson(contents), FileContents.class);
	}

	/** Starts using an edited draft, and saves it. */
	static void apply(FileContents draft) {
		use(draft);
		if (fileIsBroken) {
			// The player may still want what they typed in there, so keep a copy.
			try {
				Files.copy(file, file.resolveSibling(file.getFileName() + ".broken"), StandardCopyOption.REPLACE_EXISTING);
				fileIsBroken = false;
			} catch (IOException e) {
				CobblemonAssistant.LOG.error("Can't back up {}, so not saving over it: {}", file, e.getMessage());
				return;
			}
		}
		save();
	}

	private static void use(FileContents newContents) {
		contents = newContents;
		settings = check(contents);
		customSpecies = toIds(contents.customSpecies);
		CobblemonAssistant.LOG.info("Custom species: {}", customSpecies);
	}

	/** Fills gaps with the defaults. Returns whether there were any. */
	private static boolean addMissing(FileContents contents) {
		boolean changed = false;
		if (contents.customSpecies == null) {
			contents.customSpecies = new ArrayList<>();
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
		}
		return changed;
	}

	private static Map<Category, Settings> check(FileContents contents) {
		addMissing(contents);
		// EnumMap: a Map made for enum keys, which looks them up by position in the enum.
		Map<Category, Settings> checked = new EnumMap<>(Category.class);
		for (Category category : Category.values()) {
			FileCategory entry = contents.categories.get(category.name());
			checked.put(category, new Settings(entry.enabled, parseColor(entry.color, category.defaultColor)));
		}
		return checked;
	}

	static Set<String> toIds(List<String> names) {
		// LinkedHashSet: no duplicates, and keeps the order they were added in.
		Set<String> ids = new LinkedHashSet<>();
		for (String name : names) {
			// A stray comma in the JSON list gives a null entry.
			if (name != null && !name.isBlank()) ids.add(normaliseSpecies(name));
		}
		return ids;
	}

	/** Turns what a player would type, like "Mr. Mime", into a species ID: "cobblemon:mrmime". */
	static String normaliseSpecies(String name) {
		// Already a full ID, possibly from an addon.
		if (name.contains(":")) {
			return name;
		}
		String parsed = name.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
		return "cobblemon:" + parsed;
	}

	/** Turns 0xFFD700 into "#FFD700", the opposite of parseColor. */
	static String formatColor(int rgb) {
		// %06X: hexadecimal, padded with zeros to 6 digits.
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

	private static void save() {
		try {
			Files.createDirectories(file.getParent());
			Files.writeString(file, GSON.toJson(contents));
		} catch (IOException e) {
			CobblemonAssistant.LOG.error("Can't save {}: {}", file, e.getMessage());
		}
	}
}
