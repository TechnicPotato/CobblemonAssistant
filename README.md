# Cobblemon Assistant

A small client-side Fabric mod for Minecraft 1.21.1, built for COBBLEVERSE (Cobblemon 1.8). It makes wild shiny, legendary and alpha Pokémon glow through walls, lets you add your own species to track and pick the glow colours in game, shows a small on-screen list of tracked Pokémon nearby, and sends Discord notifications for new sightings.

Status: step 3.1 of 7. Wild shinies glow gold, legendaries (including mythicals, Ultra Beasts and Paradox Pokémon) purple and alphas red, through walls and for as long as the server sends them to your client (about 80 blocks). If several apply, shiny wins, then legendary. Each one is also logged the first time the client sees it.

| Step | What it adds | Status |
|---|---|---|
| 1 | Mod loads, entity logger | Done |
| 2 | Recognise Pokémon (species, shiny) using Cobblemon | Done |
| 3 | Shiny, legendary and alpha Pokémon glow through walls | Done |
| 3.1 | Glow reaches full tracking range (~80 blocks), not just render distance | Done |
| 4 | Config file: glow colours, toggles, custom species list | Next |
| 5 | In-game settings screen (keybind) | Planned |
| 6 | HUD list of tracked Pokémon (distance, direction) | Planned |
| 7 | Discord notifications | Planned |

## Running it

Needs two JDKs installed: **Java 25** (Gradle and Loom run on it; Gradle picks it automatically via `gradle/gradle-daemon-jvm.properties`) and **Java 21** (the game runs on it, like a real 1.21.1 install).

```
.\gradlew.bat build             # produces build/libs/cobblemon-assistant-<version>.jar
.\gradlew.bat deployToInstance  # builds and copies the jar into your Cobbleverse mods folder
```

Testing happens in a real Cobbleverse instance, not Loom's `runClient` test game. The mod needs Cobblemon, and Cobblemon can't run in `runClient`: its Kotlin reflection breaks when Loom renames classes for development. Point `deployToInstance` at it once, in your personal `C:\Users\<you>\.gradle\gradle.properties`:

```
cobblemonassistant.modsDir=C:\\Users\\<you>\\AppData\\Roaming\\PrismLauncher\\instances\\<instance>\\minecraft\\mods
```

Then run `deployToInstance` and launch the instance from Prism. It only replaces `cobblemon-assistant-*.jar` and leaves every other mod alone.


## Project layout

```
CobblemonAssistant/
├── build.gradle            how to build: plugins, dependencies, Java version
├── gradle.properties       version numbers in one place (Minecraft, Loader, Fabric API)
├── settings.gradle         project name, and where Gradle finds the Loom plugin
├── gradlew, gradlew.bat    Gradle wrapper: downloads the right Gradle version for you
├── gradle/wrapper/         the wrapper's jar and the Gradle version it uses
└── src/main/
    ├── java/io/github/technicpotato/cobblemonassistant/
    │   ├── CobblemonAssistant.java   entrypoint: wires things up, runs the scan every second
    │   ├── PokemonScanner.java       finds Pokémon, sorts them into categories, reports each once
    │   ├── Category.java             shiny, legendary, alpha: colour and on/off for each
    │   ├── LegendaryList.java        which species are legendary, read from Cobblemon's jar
    │   ├── GlowTracker.java          which entities should glow right now
    │   └── mixin/                    edits to Minecraft's own code
    │       ├── MinecraftMixin.java   should this entity glow?
    │       └── EntityMixin.java      in which colour? Also keeps it drawn from far away
    └── resources/
        ├── fabric.mod.json                  the mod's ID card for Fabric Loader
        └── cobblemonassistant.mixins.json   tells Fabric Loader which mixins to apply
```

There are two halves: build-time files (everything Gradle reads) and runtime files (what ends up in the jar, under `src/main`).

## How it works

### Build time: Gradle and Loom

Gradle is the build tool. Loom is a Gradle plugin from Fabric that:

1. Downloads Minecraft 1.21.1.
2. Applies mappings. Shipped Minecraft has scrambled names like `brc`. Mappings turn them into readable names like `Minecraft` or `Entity`, so we can write code against them. This project uses Mojang's official mappings, the same names Cobblemon's source uses.
3. Compiles our code, then remaps it back to the names real Minecraft installs use (Fabric's "intermediary" names), so the jar works outside the dev environment.

`gradle.properties` holds every version number. `build.gradle` reads them, so updating a version means editing one line.

### Runtime: from game start to a glow

1. **Fabric Loader starts** before Minecraft and reads `fabric.mod.json` from every mod jar.
2. **`fabric.mod.json` tells it** the mod's ID, that it is client-only (`"environment": "client"`), what it needs (`depends`), and which class to start (`entrypoints.client`).
3. **The entrypoint runs.** Loader creates `CobblemonAssistant` and calls `onInitializeClient()` once. This is our `main`.
4. **We register for an event.** Rather than looping ourselves, we hand Fabric API a callback: `ClientTickEvents.END_CLIENT_TICK.register(this::onTick)`. The game runs at 20 ticks per second, and our `onTick` now runs at the end of every one.
5. **`onTick` does the work.** In a menu (`client.level == null`) it resets the scanner. Otherwise, once a second, it asks `PokemonScanner` for new sightings and logs them.
6. **`PokemonScanner` reads synced data.** For each `PokemonEntity` in `client.level.entitiesForRendering()`, it reads the values the server syncs for rendering (species ID, aspects such as `shiny`, alpha, label level, owner) into a `Sighting`. `classify` gives each wild one its highest-priority category, or none. A set of UUIDs it has already seen makes sure each Pokémon is reported once.
7. **`GlowTracker` is rebuilt every scan.** It maps entity IDs to categories for the Pokémon in range, so one that is caught or leaves drops out within a second.
8. **The mixins draw the glow.** For each entity it draws, Minecraft asks `shouldEntityAppearGlowing`, then `getTeamColor` for the outline colour. Our mixins answer both from `GlowTracker`, and Minecraft draws the outline through walls itself. A third hook, on `shouldRenderAtSqrDistance`, stops Minecraft from skipping small tracked Pokémon that are far away.

### Concepts worth knowing

- **Client vs server.** Even in single-player, a server runs the world and the client only displays it. The client knows only what the server sends: entities within tracking range, walls or not. That's why a glow can show Pokémon behind walls: the client already has them.
- **Ticks.** The game loop runs 20 times a second. Anything we do on a tick must be quick, or the game stutters. Slow work, such as network calls to Discord, has to go on another thread (step 7).
- **Events and callbacks.** Fabric API puts hooks into Minecraft and lets mods register functions to run there, so we rarely need to patch Minecraft ourselves.
- **Mixins.** Where no event exists, a mixin edits a Minecraft class as Fabric Loader loads it. Its methods are merged into the target class, so inside `EntityMixin`, `this` really is the `Entity`. Keep them tiny: they run inside Minecraft's own code.
- **Registries and IDs.** Minecraft names every entity type, item and block with a `namespace:path` ID, such as `minecraft:cow` or `cobblemon:pokemon`. `BuiltInRegistries.ENTITY_TYPE.getKey(...)` turns a type into its ID.

### Explaining it in 30 seconds

> It's a client-only Fabric mod. Fabric Loader reads `fabric.mod.json`, finds our entrypoint class and calls its init method. That registers a callback on the client tick event, so 20 times a second we get control. Once a second we read the client's copy of the world, which holds every entity the server has sent us, and act on what's there. Gradle with the Loom plugin builds it: Loom fetches Minecraft, maps its obfuscated names to readable ones for development, and remaps our jar back for real installs.

### Where the code is heading

As steps land, `CobblemonAssistant.java` stays a thin entrypoint that wires things together, and each job gets its own class:

- `PokemonScanner` (step 2) finds Pokémon and remembers which ones it already reported.
- `Category`, `LegendaryList` and `GlowTracker` (step 3) decide which Pokémon glow and in which colour. Small **mixins** hook Minecraft's own glow check and outline colour (and, since step 3.1, its render-distance check), because Fabric API has no event for that.
- `Config` (step 4) holds colours, toggles, the custom species list and the webhook URL, in `config/cobblemonassistant.json`.
- `SettingsScreen` (step 5) is the in-game interface for editing that config, opened by a keybind.
- `HudList` (step 6) draws a small corner list of tracked Pokémon with distance and direction.
- `DiscordNotifier` (step 7) sends webhooks off the game thread, with rate limiting.

One class per job keeps each file small enough to explain on its own.

## Commits and pull requests

This is a solo project, so the aim isn't process for its own sake. Keep a history you can read back, and a working `main` you can always build from.

### Commits

- **One logical change per commit.** "Add glow tracker" is one commit. "Add glow tracker, rename scanner, bump Fabric API" is three.
- **Commit when it builds.** Each commit on `main` should at least compile, so `git bisect` and rollbacks stay useful.
- **Message format.** A short imperative subject (under about 60 characters), a blank line, then *why* if it isn't obvious:

  ```
  Log entity types seen by the client every 5 seconds

  First step towards the Pokémon scanner: proves the client
  receives entities behind walls.
  ```

  Optional: prefix with a type (`feat:`, `fix:`, `docs:`, `build:`, `refactor:`). It's useful for scanning history, but not required.
- **Never commit secrets or generated files.** The Discord webhook URL will live in `run/config/`, which `.gitignore` already covers. Check `git status` before committing, and if a webhook URL does get pushed, delete the webhook in Discord and make a new one. `build/` and `.gradle/` are ignored too.
- **Review before you commit.** `git diff --staged` shows exactly what's going in. It catches stray debug logs and accidental files.

### Branches and pull requests

Even alone, a PR per step is worth it: it gives you a page to review the whole change, and it marks each milestone in history.

1. Branch from `main` for each step or fix: `git switch -c feat/pokemon-scanner`.
2. Commit as you go. Small messy commits are fine on a branch.
3. Push and open a PR into `main`. Fill in the template (`.github/pull_request_template.md`): what changed, why, how you tested it.
4. Read the diff on GitHub as if someone else wrote it. This is where you catch most problems.
5. **Squash and merge**, so `main` gets one clean commit per step. Delete the branch afterwards.

### Versions and releases

- Bump `mod_version` in `gradle.properties` when a step lands: step 2 → `0.2.0`, a bug fix → `0.2.1`.
- Tag it (`git tag v0.2.0 && git push --tags`) and, if you want a download, attach `build/libs/*.jar` to a GitHub release.
