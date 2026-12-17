package io.github.technicpotato.cobblemonassistant;

import com.cobblemon.mod.common.api.pokemon.PokemonSpecies;
import com.cobblemon.mod.common.pokemon.Species;
import net.minecraft.resources.ResourceLocation;

/** Looks up Cobblemon species by name or ID. */
final class SpeciesNames {
	private SpeciesNames() {}

	/** Returns the matching species, or null when the name or ID is unknown. */
	static Species find(String name) {
		ResourceLocation id = ResourceLocation.tryParse(Config.normaliseSpecies(name));
		return id == null ? null : PokemonSpecies.getByIdentifier(id);
	}

	static String display(String speciesId) {
		Species species = find(speciesId);
		return species == null ? speciesId : species.getTranslatedName().getString();
	}
}
