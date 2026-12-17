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
			int entityId,
			UUID uuid,
			String species,
			Set<String> aspects,
			int level,
			boolean wild,
			boolean alpha,
			boolean legendary,
			boolean battling,
			BlockPos pos) {

		public boolean shiny() {
			return aspects.contains("shiny");
		}
	}

	// The Pokémon already reported in this world. Only matches go in, so one that starts matching
	// later is still reported. It stays in after leaving range, so it isn't reported again.
	private final Set<UUID> seen = new HashSet<>();

	// Scans to wait after a battle, so a trainer has time to recall their Pokémon.
	private static final int RECALL_SCANS = 5;

	// Pokémon that may belong to a trainer, and how many more scans to wait before trusting them.
	private Map<UUID, Integer> waiting = Map.of();

	private List<Match> inRange = List.of();

	private final LegendaryList legendaries;

	public PokemonScanner(LegendaryList legendaries) {
		this.legendaries = legendaries;
	}

	/** A tracked Pokémon, and why. */
	public record Match(Sighting sighting, Category category) {}

	/** Updates the glow, and returns the interesting Pokémon that weren't seen before. */
	public List<Match> scan(ClientLevel level) {
		List<Match> found = new ArrayList<>();
		List<Match> matches = new ArrayList<>();
		// Built from scratch each scan, so Pokémon that were caught or left drop out.
		Map<Integer, Category> glowing = new HashMap<>();
		Map<UUID, Integer> stillWaiting = new HashMap<>();
		for (Entity entity : level.entitiesForRendering()) {
			if (!(entity instanceof PokemonEntity pokemon)) continue;

			Sighting sighting = read(pokemon);
			if (sighting == null) continue;
			if (mayBeTrainers(sighting, stillWaiting)) continue;

			Category category = classify(sighting);
			if (category == null) continue;

			Match match = new Match(sighting, category);
			matches.add(match);
			glowing.put(entity.getId(), category);
			if (seen.add(sighting.uuid())) found.add(match);
		}
		GlowTracker.replace(glowing);
		waiting = stillWaiting;
		inRange = matches;
		return found;
	}

	/** Every match from the last scan, including ones already reported. */
	public List<Match> inRange() {
		return inRange;
	}

	public void reset() {
		seen.clear();
		waiting = Map.of();
		inRange = List.of();
		GlowTracker.replace(Map.of());
	}

	/**
	 * Some trainers' Pokémon have no owner, so they look wild. Unlike wild ones, they're already
	 * battling when they first appear. One we reported before its battle is known to be wild.
	 */
	private boolean mayBeTrainers(Sighting sighting, Map<UUID, Integer> stillWaiting) {
		if (seen.contains(sighting.uuid())) return false;
		int scansLeft = sighting.battling() ? RECALL_SCANS : waiting.getOrDefault(sighting.uuid(), 0) - 1;
		if (scansLeft <= 0) return false;
		stillWaiting.put(sighting.uuid(), scansLeft);
		return true;
	}

	private Sighting read(PokemonEntity pokemon) {
		SynchedEntityData data = pokemon.getEntityData();

		// Species is empty until the server has synced this entity.
		String species = data.get(PokemonEntity.getSPECIES());
		if (species.isEmpty()) return null;

		return new Sighting(
				pokemon.getId(),
				pokemon.getUUID(),
				species,
				Set.copyOf(data.get(PokemonEntity.getASPECTS())),
				data.get(PokemonEntity.getLABEL_LEVEL()),
				pokemon.getOwnerUUID() == null,
				data.get(PokemonEntity.getIS_ALPHA()),
				legendaries.contains(species),
				data.get(PokemonEntity.getBATTLE_ID()).isPresent(),
				pokemon.blockPosition());
	}

	/** The highest-priority enabled category this Pokémon fits, or null if none. */
	private Category classify(Sighting sighting) {
		if (!sighting.wild()) return null;
		if (Config.enabled(Category.CUSTOM) && Config.isCustom(sighting.species())) return Category.CUSTOM;
		if (Config.enabled(Category.SHINY) && sighting.shiny()) return Category.SHINY;
		if (Config.enabled(Category.LEGENDARY) && sighting.legendary()) return Category.LEGENDARY;
		if (Config.enabled(Category.ALPHA) && sighting.alpha()) return Category.ALPHA;
		return null;
	}
}
