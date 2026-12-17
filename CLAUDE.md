# Project notes

`README.md` is for players and builders. This file keeps the project constraints, architecture, and workflow for future development.

## Project

Cobblemon Assistant is a client-only Fabric mod for Minecraft 1.21.1 and Cobblemon 1.8.x. It scans Pokémon entities the client knows about, highlights selected wild Pokémon, and provides an in-game settings screen.

Current features:

- Custom species, shiny, legendary, and alpha categories, in that priority order. Custom is shown to players as "Tracked"; the code and config file keep `CUSTOM`.
- Configurable category toggles and outline colours; custom entries match species across forms.
- A `;` keybind opens the settings screen, with General, Species, and Discord tabs, colour presets, and a typo-tolerant species search. Settings are saved to `config/cobblemonassistant.json`.
- Each matching Pokémon is logged once with category, species, level, and position, including one that starts matching after a settings change.
- A HUD list shows the five nearest tracked Pokémon with distance, a direction arrow, and icons for shiny, legendary, and alpha. The player picks its corner or turns it off.
- Optional Discord notifications: new finds are posted to the player's webhook, with a switch per category. Off until a webhook is set.

Only wild Pokémon qualify. Legendary labels are `legendary`, `mythical`, `ultra_beast`, and `paradox`. Chat parsing is out of scope. The client only sees data synchronized by the server; do not assume wild Pokémon IVs, EVs, nature, or moves are available.

Target COBBLEVERSE: Minecraft 1.21.1, Fabric, Cobblemon 1.8.4. Build against Cobblemon 1.8.4 and keep the metadata minimum at `>=1.8.0` unless compatibility changes. The mod uses Java 21 and Mojang mappings; Gradle/Loom runs on Java 25. On Windows, run the Gradle wrapper with `gradlew.bat`.

## Development preferences

- **Strict rule: the mod is strictly client-side and only uses what the server sends to the client.** Never read the integrated server through `Minecraft.getSingleplayerServer()`. The client's `entity.getPokemon()` holds placeholder IVs, EVs, nature, and moves for wild Pokémon, so never read those.
- This is a learning project. Work in small steps and explain relevant Fabric, Minecraft, and Java concepts as changes are made.
- Keep the entrypoint thin, dependencies minimal, and each class focused on one job. Prefer Fabric events; use small mixins only where no event exists.
- Comment code only where its purpose can't easily be deduced. Say why, not what.
- Ask before making a choice that changes player-visible behavior. Do not commit, push, or open a PR unless asked.
- For planned work, leave one or two small `// TODO(you):` exercises when practical, and explain them. Do not fill them in unless asked.
- After a feature step, update the README and this file, bump `mod_version`, and suggest a commit message and PR description.

## Build and test

```powershell
.\gradlew.bat build
.\gradlew.bat deployToInstance
```

`deployToInstance` copies the remapped jar to the path configured as `cobblemonassistant.modsDir` in the user's Gradle properties. Cobblemon's Kotlin metadata makes Loom's `runClient` unsuitable; test Cobblemon behavior in a real modpack instance.

## Architecture

1. Fabric reads `fabric.mod.json`, loads `CobblemonAssistant`, and applies `cobblemonassistant.mixins.json`.
2. `onInitializeClient` loads `Config`, registers the settings key, and subscribes to Fabric's end-client-tick and HUD render events.
3. `onTick` clears tracked state when no world is active, opens `SettingsScreen` on key press, and calls `PokemonScanner.scan` every 20 ticks.
4. The scanner reads synced fields from each `PokemonEntity`, classifies wild Pokémon using `Config` and `LegendaryList`, rebuilds `GlowTracker`, and returns the matches it has not reported yet for logging.
5. `MinecraftMixin` makes tracked entities glow. `EntityMixin` supplies the category colour and allows tracked Pokémon through vanilla's render-distance check. Both use cheap `GlowTracker` lookups during rendering.
6. After each scan, `HudList` keeps the five nearest matches from `PokemonScanner.inRange`. Each frame it draws them in the corner set by `HudPosition`, with `Compass` working out the arrow.
7. `DiscordNotifier` gets the scan's new matches, builds one message with an embed per category, and queues it for its background thread.

`LegendaryList` reads Cobblemon's bundled species JSON once at startup (see Gotchas). `SettingsScreen` holds a detached config draft, the tab bar, and Save and Cancel. `problem()` checks the whole draft every tick, so a mistake on a hidden tab still blocks Save and says why. `GeneralTab`, `SpeciesTab`, and `DiscordTab` extend `SettingsTab` and edit the same draft. Their helpers:

- `SpeciesNames`: looks up Cobblemon species by name or ID. Also used by `HudList` and `SpeciesListWidget`.
- `SpeciesListWidget`: the scrolling list of custom species, with Remove buttons.
- `SpeciesSearch`: normalizes, ranks, and typo-matches species names. Plain Java with no Minecraft types.
- `SuggestionList`: draws the suggestions under the species box and tracks which one is highlighted.
- `SwatchStrip`: the 16 clickable preset colours in each category row.

Text shown in-game belongs in `assets/cobblemonassistant/lang/en_us.json`.

## Important constraints

- Client tracking range is controlled by the server and is usually around 80 blocks; the mod cannot reveal entities the client has not received.
- Keep tick and render callbacks cheap. Do not perform file or network I/O in them.
- Glow mixins run frequently. Do not scan the world or parse config from a mixin.
- `GlowTracker` publishes immutable map snapshots. Mixins need static access because Minecraft invokes the injected methods directly.
- Config parsing must tolerate missing fields and preserve malformed files until the player chooses to save. Never log secrets or add machine-specific paths to tracked files.
- **Never log or print the webhook URL.** It lives only in the player's config file (and its `.tmp` and `.broken` copies). Exception messages can contain it, so `DiscordNotifier` logs only the exception type or HTTP status, and `Config` cuts the JSON path from parse errors. If one is ever pushed, delete it in Discord and make a new one.
- Only the game thread may touch the world, entities, or screens. `DiscordNotifier` hands its thread finished text, and results come back through `minecraft.execute`.
- Iris/shaders may affect outlines; verify in COBBLEVERSE with shaders on and off when changing rendering code.
- This is an ESP-style feature. A server may prohibit it; do not describe it as server-authorized.

## Gotchas

- **`runClient` can't be used.** Cobblemon crashes there with `ClassNotFoundException: net.minecraft.class_4048`. Loom remaps its bytecode to Mojang names for development, but not the class names Kotlin keeps in its metadata, and Cobblemon's Kotlin reflection reads those.
- **Cobblemon dependency:** `maven.modrinth:cobblemon:1.8.4F` from the Modrinth maven, compile-only (`modCompileOnly`). `F` is the Fabric build.
- **Trainers' Pokémon can look wild.** Cobblemon takes a Pokémon's owner from the party it's stored in, and COBBLEVERSE's trainer mod (RCT) doesn't set that up, so the owner is empty. `BATTLE_ID` is set before the entity is added to the world, so `PokemonScanner` skips any Pokémon already battling when first seen, and for five scans after, while it's recalled.
- **Species labels aren't synced.** `Species.encode`, which sends species to clients, leaves out `labels`. They happen to be present in single-player but would be empty on a server, so `LegendaryList` reads Cobblemon's bundled JSON instead.

## How it works

A short reference for the theory behind the mod. Keep it brief: update it when the code changes, but leave out general theory that can be looked up.

### Build time: Gradle and Loom

Gradle is the build tool. Loom is a Gradle plugin from Fabric that:

1. Downloads Minecraft 1.21.1.
2. Applies mappings. Shipped Minecraft has scrambled names like `brc`. Mappings turn them into readable names like `Minecraft` or `Entity`, so we can write code against them. This project uses Mojang's official mappings, the same names Cobblemon's source uses.
3. Compiles our code, then remaps it back to the names real Minecraft installs use (Fabric's "intermediary" names), so the jar works outside the dev environment.

`gradle.properties` holds every version number. `build.gradle` reads them, so updating a version means editing one line. `gradlew` (the wrapper) downloads the right Gradle version, and `settings.gradle` says where to find the Loom plugin.

There are two halves to the project: build-time files (everything Gradle reads) and runtime files (what ends up in the jar, under `src/main`).

### Runtime: from game start to a glow

1. **Fabric Loader starts** before Minecraft and reads `fabric.mod.json` from every mod jar.
2. **`fabric.mod.json` tells it** the mod's ID, that it is client-only (`"environment": "client"`), what it needs (`depends`), which mixin config to apply (`mixins`), and which class to start (`entrypoints.client`).
3. **The entrypoint runs.** Loader creates `CobblemonAssistant`, which loads `LegendaryList`, and calls `onInitializeClient()` once, which loads `Config`. This is our `main`.
4. **We register for an event.** Rather than looping ourselves, we hand Fabric API a callback: `ClientTickEvents.END_CLIENT_TICK.register(this::onTick)`. The game runs at 20 ticks per second, and our `onTick` now runs at the end of every one.
5. **`onTick` does the work.** In a menu (`client.level == null`) it resets the scanner. Otherwise it opens `SettingsScreen` if the key was pressed, and once a second it asks `PokemonScanner` for new sightings and logs them.
6. **`PokemonScanner` reads synced data.** For each `PokemonEntity` in `client.level.entitiesForRendering()`, it reads the values the server syncs for rendering (species ID, aspects such as `shiny`, alpha, label level, owner) into a `Sighting`. `classify` gives each wild one its highest-priority category that is enabled in `Config`, or none. A set of UUIDs it has already reported makes sure each Pokémon is reported once. Only matches go into that set, so a Pokémon that starts matching later, because its species was added or its category switched on, is still reported.
7. **`GlowTracker` is rebuilt every scan.** It maps entity IDs to categories for the Pokémon in range, so one that is caught or leaves drops out within a second.
8. **The mixins draw the glow.** For each entity it draws, Minecraft asks `shouldEntityAppearGlowing`, then `getTeamColor` for the outline colour. Our mixins answer both from `GlowTracker` (with the colour from `Config`), and Minecraft draws the outline through walls itself. A third hook, on `shouldRenderAtSqrDistance`, stops Minecraft from skipping small tracked Pokémon that are far away.
9. **`HudList` draws the nearby list.** The scan decides which Pokémon are listed and in what order. Each frame, `HudRenderCallback` draws them, looking each one up by entity ID so the distance and arrow don't lag behind the scan. The arrow is one character rotated with the `PoseStack`.

### Concepts worth knowing

- **Client vs server.** Even in single-player, a server runs the world and the client only displays it. The client knows only what the server sends: entities within tracking range, walls or not. That's why a glow can show Pokémon behind walls: the client already has them.
- **Ticks.** The game loop runs 20 times a second. Anything we do on a tick must be quick, or the game stutters. Slow work, such as network calls, has to go on another thread.
- **Webhooks and the sender thread.** A webhook is just a secret address: sending means one HTTP POST, and waiting for the reply would freeze the game thread. `DiscordNotifier` uses a single-thread executor, which is also the queue. It pauses 500 ms between messages, and if Discord answers 429 it waits for `Retry-After` and tries once more. It's a daemon thread, so it can't keep the game from closing.
- **Events and callbacks.** Fabric API puts hooks into Minecraft and lets mods register functions to run there, so we rarely need to patch Minecraft ourselves.
- **Mixins.** Where no event exists, a mixin edits a Minecraft class as Fabric Loader loads it. Its methods are merged into the target class, so inside `EntityMixin`, `this` really is the `Entity`. The compiler doesn't know that, which is why we cast through `Object`. `@Inject` at `HEAD` runs our code first, and `cir.setReturnValue(...)` returns early with our answer. Doing nothing lets the vanilla method carry on. Keep mixins tiny: they run inside Minecraft's own code.
- **Tabs.** Vanilla's `TabManager` adds a tab's widgets to the screen when it opens and removes them when it closes, so everything a tab shows must be a widget. A removed text box keeps the keyboard focus, so `SettingsScreen` clears it after Ctrl+Tab. After a resize, Minecraft calls `repositionElements` instead of `init`, so tabs keep their state.
- **Registries and IDs.** Minecraft names every entity type, item and block with a `namespace:path` ID, such as `minecraft:cow`. Cobblemon names species the same way: `cobblemon:pikachu`.

### Explaining it in 30 seconds

> It's a client-only Fabric mod. Fabric Loader reads `fabric.mod.json`, finds our entrypoint class and calls its init method. That registers a callback on the client tick event, so 20 times a second we get control. Once a second we read the client's copy of the world, which holds every entity the server has sent us, and note which Pokémon are rare. Two small mixins then tell Minecraft to draw its own glowing outline around those, in a colour per category. Gradle with the Loom plugin builds it: Loom fetches Minecraft, maps its obfuscated names to readable ones for development, and remaps our jar back for real installs.

## Roadmap

- **Steps 1-2, complete:** loader setup and entity scanner.
- **Step 3, complete:** shiny, legendary, and alpha glow, including range adjustment.
- **Steps 4-5, complete:** config file and in-game settings for categories, colours, and custom species.
- **Step 5.1, complete:** species search and colour presets.
- **Step 6, complete:** nearby HUD list with distance, direction, and a choice of corner.
- **Step 7, complete:** optional Discord notifications.
- **Step 7.1, complete:** settings split into tabs, so the species list has room at large GUI scales.
- **1.0.0:** first public release. From here, use semantic versioning: last number for fixes, middle for features, first for anything that breaks a player's settings.

## Git workflow

- Branch from `main` for each focused change. Keep commits small and ensure each commit builds.
- Do not commit, push, or open PRs unless asked. Before committing, inspect staged changes for debug output, accidental files, and secrets.
- Use a short imperative commit subject. Bump `mod_version` when a feature step lands; suggest a PR description when work is ready.
