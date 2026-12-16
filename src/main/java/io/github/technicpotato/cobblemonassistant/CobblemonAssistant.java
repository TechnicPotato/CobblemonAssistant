package io.github.technicpotato.cobblemonassistant;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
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

	// Name, default key, and the group it's listed under in Controls. Both texts are looked up
	// in assets/cobblemonassistant/lang/en_us.json. GLFW is the library that reads the keyboard.
	private final KeyMapping settingsKey = new KeyMapping(
			"key.cobblemonassistant.settings", GLFW.GLFW_KEY_SEMICOLON, "key.categories.cobblemonassistant");

	@Override
	public void onInitializeClient() {
		LOG.info("Cobblemon Assistant loaded");
		Config.load(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json"));
		KeyBindingHelper.registerKeyBinding(settingsKey);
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

		// Minecraft counts key presses, and consumeClick takes one off the count. It doesn't
		// count them while a screen is open, so typing ; in chat won't trigger this.
		while (settingsKey.consumeClick()) {
			client.setScreen(new SettingsScreen());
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
