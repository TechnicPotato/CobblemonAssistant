package io.github.technicpotato.cobblemonassistant;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;

/**
 * Finds Cobblemon Pokémon in the client's world, reports each interesting one once, and
 * keeps GlowTracker up to date with the ones in range.
 *
 * It uses only the entity data synchronized to the client for rendering.
 */
public class PokemonScanner {

	/** What the client knows about one Pokémon entity. */
	public record Sighting(
			UUID uuid,
			String species,
			Set<String> aspects,
			int level,
			boolean wild,
			boolean alpha,
			BlockPos pos) {

		public boolean shiny() {
			return aspects.contains("shiny");
		}
	}

	// Every Pokémon UUID we've already reported this session. Only matches are stored, so a
	// Pokémon that starts matching later (its species added, or its category switched on) is
	// still reported once. Not cleared when a Pokémon leaves range, so one at the edge of range
	// isn't reported over and over. Cleared when you change world or server.
	private final Set<UUID> seen = new HashSet<>();

	private final LegendaryList legendaries;

	public PokemonScanner(LegendaryList legendaries) {
		this.legendaries = legendaries;
	}

	/** A Pokémon to report, and why. */
	public record Match(Sighting sighting, Category category) {}

	/** Updates the glow, and returns the interesting Pokémon that weren't seen before. */
	public List<Match> scan(ClientLevel level) {
		List<Match> found = new ArrayList<>();
		// Built from scratch each scan, so Pokémon that were caught or left drop out.
		Map<Integer, Category> glowing = new HashMap<>();
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof PokemonEntity pokemon)) continue;

			Sighting sighting = read(pokemon);
			// Keep checking until the species data has synced.
			if (sighting == null) continue;

			Category category = classify(sighting);
			if (category != null) glowing.put(entity.getId(), category);

			// category is checked first, so non-matching Pokémon are never added to seen.
			if (category != null && seen.add(sighting.uuid())) {
				found.add(new Match(sighting, category));
			}
		}
		GlowTracker.replace(glowing);
		return found;
	}

	public void reset() {
		seen.clear();
		GlowTracker.replace(Map.of());
	}

	private static Sighting read(PokemonEntity pokemon) {
		SynchedEntityData data = pokemon.getEntityData();

		// Species is empty until the server has synced this entity.
		String species = data.get(PokemonEntity.getSPECIES());
		if (species.isEmpty()) return null;

		return new Sighting(
				pokemon.getUUID(),
				species,
				Set.copyOf(data.get(PokemonEntity.getASPECTS())),
				data.get(PokemonEntity.getLABEL_LEVEL()),
				pokemon.getOwnerUUID() == null,
				data.get(PokemonEntity.getIS_ALPHA()),
				pokemon.blockPosition());
	}

	/** The highest-priority enabled category this Pokémon fits, or null if none. */
	private Category classify(Sighting sighting) {
		if (!sighting.wild()) return null;
		if (Config.enabled(Category.CUSTOM) && Config.isCustom(sighting.species())) return Category.CUSTOM;
		if (Config.enabled(Category.SHINY) && sighting.shiny()) return Category.SHINY;
		if (Config.enabled(Category.LEGENDARY) && legendaries.contains(sighting.species())) return Category.LEGENDARY;
		if (Config.enabled(Category.ALPHA) && sighting.alpha()) return Category.ALPHA;
		return null;
	}
}
