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
 * Everything here comes from the entity's synced data: the small set of values the
 * server sends with every Pokémon entity so the client can render it. That is the
 * honest limit of what a client mod can know (no IVs, nature or moves for wild ones).
 */
public class PokemonScanner {

	/** What the client knows about one Pokémon entity. */
	public record Sighting(
			UUID uuid,
			String species,       // e.g. "cobblemon:pikachu"
			Set<String> aspects,  // visual traits, e.g. "shiny", "alolan"
			int level,            // the level shown on its name label
			boolean wild,         // no owner
			boolean alpha,
			BlockPos pos) {

		public boolean shiny() {
			return aspects.contains("shiny");
		}
	}

	// Every Pokémon UUID we've already looked at this session. Deliberately not cleared
	// when a Pokémon leaves range: a shiny walking in and out of the edge of range
	// should not alert you over and over. Cleared when you change world or server.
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
			// Pattern matching instanceof: checks the type and casts in one step.
			if (!(entity instanceof PokemonEntity pokemon)) continue;

			Sighting sighting = read(pokemon);
			// Not synced yet. Don't mark it seen, so we look again next scan.
			if (sighting == null) continue;

			Category category = classify(sighting);
			if (category != null) glowing.put(entity.getId(), category);

			// Set.add returns false if it was already there, so this is "first time only".
			if (seen.add(sighting.uuid()) && category != null) {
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

		// These keys are static fields on PokemonEntity (Kotlin @JvmStatic, so Java
		// sees getters). The server fills them in; until then species is "".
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
