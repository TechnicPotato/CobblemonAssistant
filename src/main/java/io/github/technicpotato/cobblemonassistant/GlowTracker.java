package io.github.technicpotato.cobblemonassistant;

import java.util.Map;

/**
 * Which entities should glow right now: entity ID to Category. The scanner replaces the
 * whole map every scan, and the mixins look entities up in it every frame.
 *
 * It's static because mixin code is merged into Minecraft's classes, so there's no
 * constructor of ours to pass an instance through.
 */
public final class GlowTracker {
	// The map is never edited, only swapped for a new one. volatile makes the swap visible
	// to every thread at once, so no reader can see a half-filled map.
	private static volatile Map<Integer, Category> glowing = Map.of();

	private GlowTracker() {}

	public static void replace(Map<Integer, Category> current) {
		glowing = Map.copyOf(current);
	}

	/** The entity's category, or null if it shouldn't glow. */
	public static Category get(int entityId) {
		return glowing.get(entityId);
	}
}
