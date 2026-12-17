package io.github.technicpotato.cobblemonassistant;

import java.util.Locale;

import net.minecraft.network.chat.Component;

public enum Category {
	CUSTOM(0x40E0FF, true),
	SHINY(0xFFD700, true),
	LEGENDARY(0xB44CFF, true),
	ALPHA(0xFF4040, true);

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
