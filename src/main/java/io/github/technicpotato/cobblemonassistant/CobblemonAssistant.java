package io.github.technicpotato.cobblemonassistant;

import java.util.Map;
import java.util.TreeMap;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point. Fabric Loader finds this class through "entrypoints.client" in fabric.mod.json
 * and calls onInitializeClient() once while the game starts.
 */
public class CobblemonAssistant implements ClientModInitializer {
	public static final String MOD_ID = "cobblemonassistant";
	public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

	// The game runs at 20 ticks per second, so 100 ticks = one scan every 5 seconds.
	private static final int SCAN_INTERVAL_TICKS = 100;
	private int ticksSinceScan = 0;

	@Override
	public void onInitializeClient() {
		LOG.info("Cobblemon Assistant loaded");
		// Ask Fabric to call onTick at the end of every client tick.
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft client) {
		// level is null while you're in menus; there is nothing to scan.
		if (client.level == null) return;

		if (++ticksSinceScan < SCAN_INTERVAL_TICKS) return;
		ticksSinceScan = 0;

		// Every entity the server has sent us, walls or not. Count them by type ID,
		// e.g. "minecraft:cow" or "cobblemon:pokemon".
		Map<ResourceLocation, Integer> counts = new TreeMap<>();
		for (Entity entity : client.level.entitiesForRendering()) {
			ResourceLocation typeId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
			counts.merge(typeId, 1, Integer::sum);
		}

		LOG.info("Client sees: {}", counts);
	}
}
