package io.github.technicpotato.cobblemonassistant;

/**
 * Why a Pokémon is interesting. Declared in priority order: a shiny legendary is SHINY.
 * Colours are 0xRRGGBB. Both values are hard-coded until the config file (step 4).
 */
public enum Category {
	SHINY(0xFFD700, true),      // gold
	LEGENDARY(0xB44CFF, true),  // purple
	ALPHA(0xFF4040, true);      // red

	public final int color;
	public final boolean enabled;

	Category(int color, boolean enabled) {
		this.color = color;
		this.enabled = enabled;
	}
}
