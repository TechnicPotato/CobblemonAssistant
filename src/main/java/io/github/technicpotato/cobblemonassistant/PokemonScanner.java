package io.github.technicpotato.cobblemonassistant;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import com.cobblemon.mod.common.entity.pokemon.PokemonEntity;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;

/**
 * Finds Cobblemon Pokémon in the client's world and reports each one once.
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
			BlockPos pos) {

		public boolean shiny() {
			return aspects.contains("shiny");
		}
	}

	// Every Pokémon UUID we've already looked at this session. Deliberately not cleared
	// when a Pokémon leaves range: a shiny walking in and out of the edge of range
	// should not alert you over and over. Cleared when you change world or server.
	private final Set<UUID> seen = new HashSet<>();

	/** Returns the Pokémon worth reporting that weren't seen before. */
	public List<Sighting> scan(ClientLevel level) {
		List<Sighting> found = new ArrayList<>();
		for (Entity entity : level.entitiesForRendering()) {
			// Pattern matching instanceof: checks the type and casts in one step.
			if (!(entity instanceof PokemonEntity pokemon)) continue;

			Sighting sighting = read(pokemon);
			// Not synced yet. Don't mark it seen, so we look again next scan.
			if (sighting == null) continue;

			// Set.add returns false if it was already there, so this is "first time only".
			if (seen.add(sighting.uuid()) && isInteresting(sighting)) {
				found.add(sighting);
			}
		}
		return found;
	}

	public void reset() {
		seen.clear();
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
				pokemon.blockPosition());
	}

	/** The filter for what gets reported: wild shinies only. */
	private boolean isInteresting(Sighting sighting) {
		return sighting.shiny() && sighting.wild();
	}
}
