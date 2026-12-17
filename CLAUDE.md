# CLAUDE.md

Context for Claude Code working in this repo. `README.md` is for people using or building the mod. The theory, design decisions and git workflow live here.

## What this is

Cobblemon Assistant: a small **client-only** Fabric mod. It scans the Pokémon the server has sent to the client and:

1. Makes wild shiny, legendary and alpha Pokémon **glow through walls**.
2. Lets the player add their own species to track (a **custom list**), set through an in-game screen.
3. Lets the player **pick the glow colour** for each category: Custom, Shiny, Legendary, and Alpha (all on by default).
4. Shows a small **HUD list** of tracked Pokémon nearby with distance and direction, which covers ones behind you or off-screen.
5. Sends **Discord notifications** for new sightings.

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
  PokemonScanner.java       finds PokemonEntity, reads synced data into a Sighting, classifies it, dedupes by UUID
  Category.java             enum CUSTOM, SHINY, LEGENDARY, ALPHA in priority order; default colour and enabled flag
  Config.java               reads and saves cobblemonassistant.json: toggles, colours, custom species
  SettingsScreen.java       the in-game interface, opened by a keybind; edits a draft and saves it through Config
  SpeciesListWidget.java    the scrolling custom species list in SettingsScreen
  SwatchStrip.java          the 16 preset colours in each category row
  SuggestionList.java       the species suggestions and which one is highlighted
  SpeciesSearch.java        normalise, rank and typo-match species names; pure Java
  LegendaryList.java        species with a legendary-type label (see above), read from Cobblemon's jar at startup
  GlowTracker.java          entity ID -> Category for Pokémon in range; replaced every scan, read by the mixins
  mixin/MinecraftMixin.java should this entity glow?
  mixin/EntityMixin.java    in which colour? Also lifts the render-distance cut-off for tracked Pokémon
src/main/resources/cobblemonassistant.mixins.json  mixin config
src/main/resources/assets/cobblemonassistant/lang/en_us.json  all text shown in the game
```

Planned, same package unless noted:
- `HudList`: corner-of-screen list of tracked Pokémon with distance and a direction arrow.
- `DiscordNotifier`: async, rate-limited webhook sender.

## How it works

Reference for me: the theory behind the mod, in the order things happen. Keep it up to date as steps land.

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
6. **`PokemonScanner` reads synced data.** For each `PokemonEntity` in `client.level.entitiesForRendering()`, it reads the values the server syncs for rendering (species ID, aspects such as `shiny`, alpha, label level, owner) into a `Sighting`. `classify` gives each wild one its highest-priority category that is enabled in `Config`, or none. A set of UUIDs it has already seen makes sure each Pokémon is reported once.
7. **`GlowTracker` is rebuilt every scan.** It maps entity IDs to categories for the Pokémon in range, so one that is caught or leaves drops out within a second.
8. **The mixins draw the glow.** For each entity it draws, Minecraft asks `shouldEntityAppearGlowing`, then `getTeamColor` for the outline colour. Our mixins answer both from `GlowTracker` (with the colour from `Config`), and Minecraft draws the outline through walls itself. A third hook, on `shouldRenderAtSqrDistance`, stops Minecraft from skipping small tracked Pokémon that are far away.

### Concepts worth knowing

- **Client vs server.** Even in single-player, a server runs the world and the client only displays it. The client knows only what the server sends: entities within tracking range, walls or not. That's why a glow can show Pokémon behind walls: the client already has them.
- **Ticks.** The game loop runs 20 times a second. Anything we do on a tick must be quick, or the game stutters. Slow work, such as network calls to Discord, has to go on another thread (step 7).
- **Events and callbacks.** Fabric API puts hooks into Minecraft and lets mods register functions to run there, so we rarely need to patch Minecraft ourselves.
- **Mixins.** Where no event exists, a mixin edits a Minecraft class as Fabric Loader loads it. Its methods are merged into the target class, so inside `EntityMixin`, `this` really is the `Entity`. The compiler doesn't know that, which is why we cast through `Object`. `@Inject` at `HEAD` runs our code first, and `cir.setReturnValue(...)` returns early with our answer. Doing nothing lets the vanilla method carry on. Keep mixins tiny: they run inside Minecraft's own code.
- **Config and Gson.** Gson turns JSON into Java objects by matching keys to field names, and back again. `Config` keeps what the file says (`FileContents`) apart from the checked values the mod uses (`Settings`), so nothing else has to handle missing or bad values. `enabled` is a `Boolean` in the file's version, because a missing `boolean` would look the same as `false`. Broken JSON means defaults, and the file isn't touched until the player saves from the settings screen, which first copies it to `cobblemonassistant.json.broken`. Missing entries are filled in and saved, so new settings can be added later.
- **Key bindings.** A `KeyMapping` is a key the player can change in Controls. Minecraft counts presses as they happen, and `consumeClick()` takes one off the count, so a tap between ticks isn't missed. Presses aren't counted while a screen is open.
- **Screens.** A `Screen` creates its widgets in `init()` and draws every frame in `render()`, where later drawing lands on top. `init()` runs again when the window is resized, so unsaved edits live in a field (the draft), not in the widgets. Save passes the draft to `Config.apply`. Cancel and Esc just close the screen.
- **Custom widgets.** `SwatchStrip` and `SuggestionList` extend `AbstractWidget`, the base of every vanilla button. It checks whether a click is inside and plays the sound, so we write only the drawing and what a click does. In a grid, `i % columns` is the column and `i / columns` is the row.
- **Keyboard focus.** Key presses reach the screen first, then the focused widget. `SettingsScreen.keyPressed` handles Enter, Tab and the arrows for the species box and returns `true`, and passes everything else to `super`, which uses Tab and the arrows to move focus. Clicking a widget focuses it, so after a click on a suggestion we give the focus back to the box.
- **Edit distance.** A table where `distance[i][j]` is the answer for the first `i` characters of `a` and the first `j` of `b`. Each cell is the smallest of the cell above plus 1 (delete), the cell to the left plus 1 (insert), and the diagonal cell plus 1 if the characters differ (substitute). It has one extra row and column for the empty string, so loops run to `length() + 1` and cell `i` is about character `i - 1`. Swapping two letters costs 2.
- **Colours and opacity.** Drawing calls like `GuiGraphics.fill` take `0xAARRGGBB`, where `AA` is the opacity. Ours are `0xRRGGBB`, so `0xFF000000 | rgb` makes them solid.
- **Language files.** Code uses a key such as `screen.cobblemonassistant.save`, and `Component.translatable` looks up the words in `en_us.json`.
- **Registries and IDs.** Minecraft names every entity type, item and block with a `namespace:path` ID, such as `minecraft:cow`. Cobblemon names species the same way: `cobblemon:pikachu`.

### Explaining it in 30 seconds

> It's a client-only Fabric mod. Fabric Loader reads `fabric.mod.json`, finds our entrypoint class and calls its init method. That registers a callback on the client tick event, so 20 times a second we get control. Once a second we read the client's copy of the world, which holds every entity the server has sent us, and note which Pokémon are rare. Two small mixins then tell Minecraft to draw its own glowing outline around those, in a colour per category. Gradle with the Loom plugin builds it: Loom fetches Minecraft, maps its obfuscated names to readable ones for development, and remaps our jar back for real installs.

## Roadmap

1. **Scaffold and entity logger.** Done.
2. **Recognise Pokémon.** Done: `PokemonScanner` logs each new wild shiny once (dedupe by UUID for the session, reset on leaving the world).
3. **Glow through walls (shiny, legendary, alpha).** Done.
   - Add `Category`, `LegendaryList` and alpha detection (`PokemonEntity.getIS_ALPHA()`). The scanner classifies every wild Pokémon in range each scan (highest-priority category or none) and rebuilds `GlowTracker`. New sightings are still logged once.
   - Mixins: `Minecraft#shouldEntityAppearGlowing(Entity)` returns true for tracked entities, and `Entity#getTeamColor()` returns the category colour for them. Vanilla's outline pass draws glowing entities through walls. Verify both method names with `genSources` before writing them.
   - Default colours: shiny gold, legendary purple, alpha red. All three are on.
   - Done when, in Cobbleverse, a spawned shiny and a spawned legendary each glow in their own colour through a wall, and stop glowing when they leave range or are caught.
3.1. **Glow range.** Done. Inject into `Entity#shouldRenderAtSqrDistance(double)` (in `EntityMixin`) so that entities in `GlowTracker` always pass the render-distance check. Without it, vanilla stops rendering an entity, and so its glow, at about its average hitbox side × 64 blocks × the Entity Distance setting: around 32 blocks for a 0.5-block Pokémon, well inside the ~80-block tracking range. `PokemonEntity` overrides this method but calls `super` when it has no passengers, so the `Entity` mixin applies to wild Pokémon. Verify the signature with `genSources`. Done when a small spawned shiny (for example Pikachu) still glows from about 60 blocks away. If Entity Culling or shaders turn out to break the glow, stop and tell me: the HUD list (step 6) may need to come earlier.
4. **Config file and custom list.** Done. `Config` loads and saves `cobblemonassistant.json` in `FabricLoader.getInstance().getConfigDir()`, creating it with defaults on first run. It holds per-category enabled and colour (hex), and the custom species list. (The notify toggles and webhook URL moved to step 7.) The glow reads colours and toggles from it, and adds the Custom category. Done when editing the file and relaunching changes colours and adds a custom species.
5. **In-game settings screen.** Done. A keybind (`;` by default) (`fabric-key-binding-api-v1`) opens a vanilla `Screen` to add and remove custom species (validated against `PokemonSpecies`), toggle categories, including Alpha, and edit each colour as hex with a preview swatch. Saving writes the config and applies it immediately. Done when everything from step 4 can be done in game without touching the file.
5.1. **Settings polish: colour swatches and species search.** Done. Both use vanilla widgets only.
   - **Colours.** Each category row gets a strip of preset swatches: Minecraft's 16 chat colours (`ChatFormatting` colour values), drawn with `GuiGraphics.fill` and clickable. Clicking one sets the hex box. Keep the hex box for any other colour, and keep the preview swatch. No full HSV picker. A hue slider (`AbstractSliderButton`) is an optional extra only if the swatches feel limiting.
   - **Species search.** Typing in the species box shows up to about 8 suggestions below it. Click or Enter adds the highlighted one, Tab completes the highlighted match into the box, and the up and down arrows move the highlight. Search over the display names of `PokemonSpecies.getImplemented()` (names are synced to the client), but store the species ID (`cobblemon:gyarados`) in the config. Build the index when the screen opens, not per keystroke.
   - **Ranking**, in a new pure-Java class `SpeciesSearch` with no Minecraft types, so it's easy to reason about:
     1. Normalise both the query and the names: lowercase, strip accents (`java.text.Normalizer`, NFD, then drop combining marks) and anything that isn't a letter or digit. So `flabebe` finds Flabébé, `mrmime` finds Mr. Mime, and `typenull` finds Type: Null.
     2. Rank as exact match, then names that start with the query, then names that contain it, and alphabetical within each group.
     3. Only if those find nothing, fall back to typo matching: names within an edit distance of 2 (1 for queries under 5 characters), closest first. For example, `garados` finds Gyarados.
   - The same box filters the existing custom list while typing, so a long list stays manageable.
   - Written by me: `SpeciesSearch.editDistance(String a, String b)`, the Levenshtein distance between two strings: the minimum number of single-character inserts, deletes and substitutions. It's the classic dynamic-programming problem (LeetCode 72, "Edit Distance"). Test cases: `kitten`→`sitting` = 3, `garados`→`gyarados` = 1, `""`→`abc` = 3, identical strings = 0.
   - Done when clicking a swatch recolours that category's glow after saving, `garados` suggests Gyarados, `mr mime` finds Mr. Mime, and Enter adds the highlighted suggestion.
6. **HUD list.** Using `fabric-rendering-v1`'s `HudRenderCallback`, draw a short list in a screen corner of the Pokémon in `GlowTracker`, nearest first and capped at about 5. Each line is coloured by its category, and shows the species name, distance in blocks, and an arrow for its direction relative to where the player is facing, e.g. `★ Pikachu · 54m ↗`. Add a config toggle and corner position, and expose them in the settings screen. Keep the per-frame work trivial: precompute the list during the scan and only format and draw in the callback. Done when a shiny behind you shows in the list with the right distance and arrow.
7. **Discord notifications.** Add the webhook URL (empty by default) and a notify toggle per category to `Config`. `DiscordNotifier` POSTs `{"content": "..."}` to the webhook from a background thread, with a queue and a simple rate limit, for new sightings in categories with notify enabled. Decide what should happen when a species is added to the list while one is already in range: it glows, but isn't reported, because its UUID was already seen. Include species, category, level and coordinates. Done when a spawned shiny sends exactly one message.

After each step: update the README (features and roadmap table) and "How it works" here, bump `mod_version`, and suggest a commit and PR.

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
- **Two different ranges:** the client knows Pokémon within the server's tracking range. Cobblemon leaves `POKEMON` at the vanilla default of 5 chunks (~80 blocks), further capped by `entity-broadcast-range-percentage` and view distance. Separately, vanilla only renders an entity within about its average hitbox side × 64 blocks × the Entity Distance setting. The glow is drawn with the entity, so it would obey that render range too; `EntityMixin` lifts it for tracked Pokémon. Cobblemon's own name label is stricter still: within 64 blocks, and only while you look at the Pokémon. Nothing beyond tracking range is ever known to the client.
- **Glow hooks:** there's no Fabric event for "should this entity glow", hence the mixins. `shouldEntityAppearGlowing` and `getTeamColor` are called every frame for every visible entity, so the mixins must do a cheap map lookup (`GlowTracker`), never a scan.
- **Glow risks to test in Cobbleverse:** shader packs (Iris and Complementary are in the pack) may draw outlines differently or not at all, so test with shaders on and off. *Entity Culling* (also in the pack) isn't a problem: it calls `shouldEntityAppearGlowing` itself and never culls glowing entities.
- **Release behaviour:** entity outlines are a vanilla feature (the Glowing effect, spectator highlighting), so this is client-only rendering. It's still an ESP-style feature: fine in single-player, but a server may forbid it.

## Git

This is a solo project, so the aim isn't process for its own sake: keep a history I can read back, and a `main` that always builds.

**Branches and PRs**
1. Branch from `main` for each step or fix: `feat/pokemon-scanner`, `feat/glow` (steps 3 and 3.1), `feat/config`, `feat/settings-screen`, `feat/settings-polish` (step 5.1), `feat/hud-list`, `feat/discord`.
2. Commit as you go. Small messy commits are fine on a branch.
3. Push and open a PR into `main`, filling in `.github/pull_request_template.md`.
4. Read the diff on GitHub as if someone else wrote it. This is where most problems get caught.
5. Squash and merge, so `main` gets one clean commit per step. Delete the branch afterwards.

**Commits**
- One logical change per commit. "Add glow tracker" is one commit. "Add glow tracker, rename scanner, bump Fabric API" is three.
- Each commit on `main` should at least compile, so `git bisect` and rollbacks stay useful.
- Short imperative subject (under about 60 characters), a blank line, then *why* if it isn't obvious. A type prefix (`feat:`, `fix:`, `docs:`, `build:`, `refactor:`) is optional.
- Check `git diff --staged` before committing, for stray debug logs, accidental files and secrets. If a webhook URL ever gets pushed, delete the webhook in Discord and make a new one.

**Versions**
- Bump `mod_version` in `gradle.properties` when a step lands: step 4 → `0.4.0`, a fix or sub-step → `0.3.1`.
- Tag it (`git tag v0.4.0`, then `git push --tags`) and, for a download, attach the jar from `build/libs/` to a GitHub release.
