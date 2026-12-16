package io.github.technicpotato.cobblemonassistant;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;

/**
 * The species that count as legendary, read once at startup from the species files inside
 * Cobblemon's jar. Servers don't send species labels to clients, so we can't ask
 * Cobblemon's own PokemonSpecies for them.
 */
public class LegendaryList {
	private static final Set<String> LABELS = Set.of("legendary", "mythical", "ultra_beast", "paradox");

	private final Set<String> species;

	private LegendaryList(Set<String> species) {
		this.species = species;
	}

	/** @param speciesId a full ID, e.g. "cobblemon:mewtwo" */
	public boolean contains(String speciesId) {
		return species.contains(speciesId);
	}

	public static LegendaryList load() {
		long start = System.currentTimeMillis();
		Set<String> found = new HashSet<>();
		// orElseThrow is safe for the mod itself: fabric.mod.json requires Cobblemon.
		Path root = FabricLoader.getInstance().getModContainer("cobblemon").orElseThrow()
				.findPath("data/cobblemon/species").orElse(null);

		if (root == null) {
			CobblemonAssistant.LOG.error("Cobblemon's species files not found, so no legendaries will be detected");
			return new LegendaryList(found);
		}

		// try-with-resources: a stream over files holds them open until it's closed.
		try (Stream<Path> files = Files.walk(root)) {
			for (Path file : (Iterable<Path>) files::iterator) {
				String name = file.getFileName().toString();
				if (name.endsWith(".json") && hasLegendaryLabel(file)) {
					// The file name is the species ID: mewtwo.json is cobblemon:mewtwo.
					found.add("cobblemon:" + name.substring(0, name.length() - ".json".length()));
				}
			}
		} catch (IOException | RuntimeException e) {
			// Better to run with a partial list than to stop the game from starting.
			CobblemonAssistant.LOG.error("Could not read all of Cobblemon's species files", e);
		}

		CobblemonAssistant.LOG.info("Found {} legendary species in {} ms",
				found.size(), System.currentTimeMillis() - start);
		return new LegendaryList(found);
	}

	private static boolean hasLegendaryLabel(Path file) throws IOException {
		try (Reader reader = Files.newBufferedReader(file)) {
			JsonObject json = JsonParser.parseReader(reader).getAsJsonObject();
			if (!json.has("labels")) return false;
			for (JsonElement label : json.getAsJsonArray("labels")) {
				if (LABELS.contains(label.getAsString())) return true;
			}
			return false;
		}
	}
}
