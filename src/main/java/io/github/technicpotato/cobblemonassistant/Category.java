package io.github.technicpotato.cobblemonassistant;

/**
 * Why a Pokémon is interesting. Declared in priority order: a shiny legendary is SHINY.
 * CUSTOM is the player's own list of species.
 * These are only the defaults, with colours as 0xRRGGBB. Ask Config for the player's settings.
 */
public enum Category {
	CUSTOM(0x40E0FF, true),     // cyan
	SHINY(0xFFD700, true),      // gold
	LEGENDARY(0xB44CFF, true),  // purple
	ALPHA(0xFF4040, true);      // red

	public final int defaultColor;
	public final boolean defaultEnabled;

	Category(int defaultColor, boolean defaultEnabled) {
		this.defaultColor = defaultColor;
		this.defaultEnabled = defaultEnabled;
	}
}
