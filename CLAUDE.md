# CLAUDE.md

Context for Claude Code working in this repo. Read `README.md` too: it explains the structure and the git workflow.

## What this is

Cobblemon Assistant: a small **client-only** Fabric mod. It scans the Pokémon the server has sent to the client and:

1. Makes wild shiny and legendary Pokémon **glow through walls**.
2. Lets the player add their own species to track (a **custom list**), set through an in-game screen.
3. Lets the player **pick the glow colour** for each category: Custom, Shiny, Legendary, and Alpha (Alpha is off by default).
4. Sends **Discord notifications** for new sightings.

Behaviour decisions (made by me, don't change without asking):
- Only **wild** Pokémon (no owner) glow or notify.
- **Legendary** means any of Cobblemon's species labels `legendary`, `mythical`, `ultra_beast`, `paradox`.
- **Custom** entries are species only (`vulpix` matches every Vulpix, any form).
- When several categories match, the colour priority is **Custom > Shiny > Legendary > Alpha**.
- Chat parsing was dropped: not worth it.

Target: **COBBLEVERSE** (Minecraft 1.21.1, Fabric, Cobblemon 1.8.4). We compile against Cobblemon 1.8.4 and declare `>=1.8.0`, so 1.8 features such as `IS_ALPHA` are fair game. If Cobbleverse moves to a new Cobblemon major, update `cobblemon_version` and retest.

Stack: Java 21 for the mod and game, Java 25 for Gradle/Loom (`gradle/gradle-daemon-jvm.properties`), Gradle wrapper 9.9.x, Loom (`net.fabricmc.fabric-loom-remap`, the variant for obfuscated MC versions), **Mojang official mappings** (not Yarn). The developer is on Windows: use `.\gradlew.bat`.

## How to work with me

This is a learning project. I want to understand and be able to explain every part.

- **Go step by step.** Do one roadmap step at a time, and inside a step build the smallest piece that runs first. Don't jump ahead.
- **Explain as you go.** For each change, briefly say what the Minecraft, Fabric or Java concept is and why the code is shaped that way. Link to the Minecraft or Cobblemon class you're relying on.
- **Leave me something to write.** In each step, leave one or two small, well-defined pieces for me, marked `// TODO(you): ...` with a hint, and tell me what they are. Don't fill them in unless I ask.
- **Keep diffs small.** Propose the plan for a step before writing a lot of code.
- **Ask, don't guess,** when a choice changes behaviour (what to alert on, message format, and so on).
- Don't commit, push or open PRs unless I ask. When a step is done, suggest a commit message and PR description.

## Keep it light

- Minimal dependencies. Use only the individual Fabric API modules needed, via `fabricApi.module(...)` in `build.gradle`, and add the matching ID to `depends` in `fabric.mod.json`. No config libraries (use Gson, which ships with Minecraft), no GUI libraries (vanilla `Screen` and widgets), no Kotlin. Mixins only where no Fabric event exists; the glow needs them (see below), and each one should be as small as possible.
- Java, standard library first (`java.net.http.HttpClient` for webhooks).
- One class per job. `CobblemonAssistant` stays a thin entrypoint that wires things together.
- No CI or build pipeline: this is a one-person project.

## Commands

```
.\gradlew.bat build             # jar in build/libs/
.\gradlew.bat deployToInstance  # build + copy jar into the Cobbleverse instance (path in ~/.gradle/gradle.properties)
.\gradlew.bat genSources  # decompile Minecraft so you can read its source in the IDE
```

## Layout

```
build.gradle, gradle.properties, settings.gradle   build config; versions live in gradle.properties
src/main/resources/fabric.mod.json                 mod metadata, client entrypoint, dependencies
src/main/java/io/github/technicpotato/cobblemonassistant/
  CobblemonAssistant.java   entrypoint (ClientModInitializer); registers events, logs results
  PokemonScanner.java       finds PokemonEntity, reads synced data into a Sighting, dedupes by UUID
```

Planned, same package unless noted:
- `Category`: enum `CUSTOM, SHINY, LEGENDARY, ALPHA`, in priority order.
- `LegendaryList`: which species count as legendary (see the gotchas).
- `GlowTracker`: entity ID → `Category` for Pokémon currently in range. Rebuilt every scan, read by the mixins every frame.
- `mixin/` package: `MinecraftMixin` (should this entity glow?) and `EntityMixin` (what colour).
- `Config`: Gson-backed `cobblemonassistant.json` (toggles, colours, custom species, webhook URL, which categories notify).
- `SettingsScreen`: the in-game interface, opened by a keybind.
- `DiscordNotifier`: async, rate-limited webhook sender.

## Roadmap

1. **Scaffold and entity logger.** Done.
2. **Recognise Pokémon.** Done: `PokemonScanner` logs each new wild shiny once (dedupe by UUID for the session, reset on leaving the world).
3. **Glow through walls (shiny + legendary).**
   - Add `Category`, `LegendaryList` and alpha detection (`PokemonEntity.getIS_ALPHA()`). The scanner classifies every wild Pokémon in range each scan (highest-priority category or none) and rebuilds `GlowTracker`. New sightings are still logged once.
   - Mixins: `Minecraft#shouldEntityAppearGlowing(Entity)` returns true for tracked entities, and `Entity#getTeamColor()` returns the category colour for them. Vanilla's outline pass draws glowing entities through walls. Verify both method names with `genSources` before writing them.
   - Colours are hard-coded defaults for now. Alpha is off.
   - Done when, in Cobbleverse, a spawned shiny and a spawned legendary each glow in their own colour through a wall, and stop glowing when they leave range or are caught.
4. **Config file and custom list.** `Config` loads and saves `cobblemonassistant.json` in `FabricLoader.getInstance().getConfigDir()`, creating it with defaults on first run. It holds per-category enabled and colour (hex), the custom species list, notify toggles, and the webhook URL (empty by default). The glow reads colours and toggles from it, and adds the Custom category. Done when editing the file and relaunching changes colours and adds a custom species.
5. **In-game settings screen.** A keybind (`fabric-key-binding-api-v1`) opens a vanilla `Screen` to add and remove custom species (validated against `PokemonSpecies`), toggle categories, including Alpha, and edit each colour as hex with a preview swatch. Saving writes the config and applies it immediately. Done when everything from step 4 can be done in game without touching the file.
6. **Discord notifications.** `DiscordNotifier` POSTs `{"content": "..."}` to the webhook from a background thread, with a queue and a simple rate limit, for new sightings in categories with notify enabled. Include species, category, level and coordinates. Done when a spawned shiny sends exactly one message.

After each step: update the README status table, bump `mod_version`, and suggest a commit and PR.

## Technical notes and gotchas

- **Mappings:** we use Mojang names. In 1.21.1 it's `ResourceLocation` (not `Identifier`), `Minecraft` (not `MinecraftClient`), `ClientLevel`, `Component` (not `Text`). Cobblemon's source uses the same names, which helps when reading it.
- **Tick budget:** everything in a tick callback runs on the game thread, 20 times a second. Scan every N ticks, keep it cheap, and never do I/O or network on it.
- **`client.level` is null** in menus. Check it first.
- **Visibility:** the client only knows entities within the server's tracking range, but walls don't matter. Iterate with `client.level.entitiesForRendering()`.
- **Cobblemon dependency:** comes from the Modrinth maven (`maven.modrinth:cobblemon:1.8.4F`; `F` is the Fabric build, `NF` NeoForge), as `modCompileOnly` only.
- **Cobblemon can't run in `runClient`.** It crashes there with `ClassNotFoundException: net.minecraft.class_4048`: Loom remaps Cobblemon's bytecode to Mojang names for dev, but not the class names Kotlin stores in its `@Metadata`, and Cobblemon's Kotlin reflection reads those. Since this mod depends on Cobblemon, `runClient` can't be used at all: all testing is `deployToInstance` plus launching the Cobbleverse instance from Prism. Logs are in the instance's `minecraft/logs/latest.log`, or Prism's log window. `fabric.mod.json` depends on `"cobblemon": ">=1.8.0"`.
- **Reading Pokémon on the client:** use the synced data keys, which are static on `PokemonEntity`: `getSPECIES()` (a string ID like `cobblemon:pikachu`, `""` until synced), `getASPECTS()` (a `Set<String>`; contains `"shiny"`), `getLABEL_LEVEL()`. Wild means `getOwnerUUID() == null`. Cobblemon's own client code derives `pokemon.shiny` from the aspects in the same way. Transformed or Illusion Pokémon report the mocked species.
- **What the client knows about a Pokémon:** species, form and aspects are synced for rendering. IVs, EVs, nature and moves of wild Pokémon generally aren't. Don't promise filters on data the client doesn't have, and check what actually arrives before building on it.
- **Discord:** webhooks rate-limit (roughly 5 requests per 2 seconds), so queue and throttle. Never log or print the webhook URL.
- **Secrets:** the webhook URL lives only in the config file in the instance's `config/` folder. Never hard-code it, and never write it to a tracked file.
- **Legendary labels aren't synced to clients.** Cobblemon's `Species.encode` (the species data sent to clients) doesn't include `labels`. In single-player they happen to be present, but on a server they'd be empty. So `LegendaryList` should read the labels from Cobblemon's own bundled species files (`data/cobblemon/species/**.json`, via `FabricLoader.getInstance().getModContainer("cobblemon")` and `findPath`) once at startup, rather than relying on `PokemonSpecies` labels.
- **Glow hooks:** there's no Fabric event for "should this entity glow", hence the mixins. `shouldEntityAppearGlowing` and `getTeamColor` are called every frame for every visible entity, so the mixins must do a cheap map lookup (`GlowTracker`), never a scan.
- **Glow risks to test in Cobbleverse:** *Entity Culling* (in the pack) skips entities it thinks you can't see, which could hide outlines behind walls. Shader packs (Iris and Complementary are in the pack) may draw outlines differently or not at all. Test with shaders on and off, and if Entity Culling hides the glow, check its config or API for an exception before writing a workaround.
- **Release behaviour:** entity outlines are a vanilla feature (the Glowing effect, spectator highlighting), so this is client-only rendering. It's still an ESP-style feature: fine in single-player, but a server may forbid it.

## Git

Branch per step (`feat/pokemon-scanner`, `feat/glow`, `feat/config`, `feat/settings-screen`, `feat/discord`), with short imperative commit messages. Use the PR template in `.github/`, and squash-merge into `main`. Full guidance is in `README.md`.
