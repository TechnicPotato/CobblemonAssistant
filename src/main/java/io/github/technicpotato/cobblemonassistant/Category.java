package io.github.technicpotato.cobblemonassistant;

import java.util.Locale;

import net.minecraft.network.chat.Component;

/** Categories are ordered by classification priority and hold their default settings. */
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

	Component displayName() {
		return Component.translatable("category.cobblemonassistant." + name().toLowerCase(Locale.ROOT));
	}
}
