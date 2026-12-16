package io.github.technicpotato.cobblemonassistant;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Entry point. Fabric Loader finds this class through "entrypoints.client" in fabric.mod.json
 * and calls onInitializeClient() once while the game starts. It only wires things together;
 * each job lives in its own class.
 */
public class CobblemonAssistant implements ClientModInitializer {
	public static final String MOD_ID = "cobblemonassistant";
	public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

	// The game runs at 20 ticks per second, so 20 ticks = one scan per second.
	private static final int SCAN_INTERVAL_TICKS = 20;
	private int ticksSinceScan = 0;

	private final PokemonScanner scanner = new PokemonScanner(LegendaryList.load());

	@Override
	public void onInitializeClient() {
		LOG.info("Cobblemon Assistant loaded");
		Config.load(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json"));
		// Ask Fabric to call onTick at the end of every client tick.
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
	}

	private void onTick(Minecraft client) {
		// level is null while you're in menus. Leaving a world is also the moment to
		// forget what we've seen, so a new world or server starts fresh.
		if (client.level == null) {
			scanner.reset();
			return;
		}

		if (++ticksSinceScan < SCAN_INTERVAL_TICKS) return;
		ticksSinceScan = 0;

		for (PokemonScanner.Match match : scanner.scan(client.level)) {
			PokemonScanner.Sighting s = match.sighting();
			LOG.info("Spotted {} {} lv{} at {}",
					match.category(),
					s.species(),
					s.level(),
					s.pos().toShortString());
		}
	}
}
