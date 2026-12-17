package io.github.technicpotato.cobblemonassistant;

import java.util.List;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Fabric client entrypoint; registers the scanner, HUD, settings key, and notifier. */
public class CobblemonAssistant implements ClientModInitializer {
	public static final String MOD_ID = "cobblemonassistant";
	public static final Logger LOG = LoggerFactory.getLogger(MOD_ID);

	private static final int SCAN_INTERVAL_TICKS = 20;
	private int ticksSinceScan = 0;

	private final PokemonScanner scanner = new PokemonScanner(LegendaryList.load());

	private final HudList hudList = new HudList();

	private final DiscordNotifier notifier = new DiscordNotifier();

	private final KeyMapping settingsKey = new KeyMapping(
			"key.cobblemonassistant.settings", GLFW.GLFW_KEY_SEMICOLON, "key.categories.cobblemonassistant");

	@Override
	public void onInitializeClient() {
		LOG.info("Cobblemon Assistant loaded");
		Config.load(FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json"));
		KeyBindingHelper.registerKeyBinding(settingsKey);
		ClientTickEvents.END_CLIENT_TICK.register(this::onTick);
		HudRenderCallback.EVENT.register(hudList);
	}

	private void onTick(Minecraft client) {
		if (client.level == null) {
			scanner.reset();
			hudList.clear();
			return;
		}

		while (settingsKey.consumeClick()) {
			client.setScreen(new SettingsScreen(notifier));
		}

		if (++ticksSinceScan < SCAN_INTERVAL_TICKS) return;
		ticksSinceScan = 0;

		List<PokemonScanner.Match> found = scanner.scan(client.level);
		for (PokemonScanner.Match match : found) {
			PokemonScanner.Sighting s = match.sighting();
			LOG.info("Spotted {} {} lv{} at {}",
					match.category(),
					s.species(),
					s.level(),
					s.pos().toShortString());
		}
		if (client.player != null) {
			hudList.update(scanner.inRange(), client.player.position());
			notifier.report(found, client.player.position());
		}
	}
}
