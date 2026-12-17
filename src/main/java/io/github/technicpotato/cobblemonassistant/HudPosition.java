package io.github.technicpotato.cobblemonassistant;

/** Where HudList is drawn. The names are what the config file uses. */
enum HudPosition {
	OFF(false, false),
	TOP_LEFT(false, false),
	TOP_RIGHT(true, false),
	BOTTOM_LEFT(false, true),
	BOTTOM_RIGHT(true, true);

	final boolean right;
	final boolean bottom;

	HudPosition(boolean right, boolean bottom) {
		this.right = right;
		this.bottom = bottom;
	}
}
