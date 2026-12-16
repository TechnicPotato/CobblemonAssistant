# CLAUDE.md

Context for Claude Code working in this repo. Read `README.md` too: it explains the structure and the git workflow.

## What this is

Cobblemon Assistant: a small **client-only** Fabric mod. It scans entities the server has sent to the client, recognises Cobblemon Pokémon (species, shiny), parses incoming chat, and sends Discord webhook notifications.

Targets, which must keep working in both:
- Cobblemon Academy 2.0 (Minecraft 1.21.1, Fabric, Cobblemon 1.7.x)
- COBBLEVERSE (Minecraft 1.21.1, Fabric, Cobblemon 1.7.3)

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

- Minimal dependencies. Use only the individual Fabric API modules needed, via `fabricApi.module(...)` in `build.gradle`, and add the matching ID to `depends` in `fabric.mod.json`. No config libraries (use Gson, which ships with Minecraft), no Kotlin, no mixins unless an event genuinely doesn't exist.
- Java, standard library first (`java.net.http.HttpClient` for webhooks, `java.util.regex` for chat).
- One class per job. `CobblemonAssistant` stays a thin entrypoint that wires things together.
- No CI or build pipeline: this is a one-person project.

## Commands

```
.\gradlew.bat runClient   # test client with the mod loaded (game files in run/)
.\gradlew.bat build       # jar in build/libs/
.\gradlew.bat genSources  # decompile Minecraft so you can read its source in the IDE
```

## Layout

```
build.gradle, gradle.properties, settings.gradle   build config; versions live in gradle.properties
src/main/resources/fabric.mod.json                 mod metadata, client entrypoint, dependencies
src/main/java/io/github/technicpotato/cobblemonassistant/
  CobblemonAssistant.java   entrypoint (ClientModInitializer); registers events
```

Planned classes, same package: `PokemonScanner`, `ChatWatcher`, `DiscordNotifier`, `Config`.

## Roadmap

1. **Scaffold and entity logger.** Done when `runClient` loads the mod and logs `Client sees: {...}` every 5 s in a world.
2. **Recognise Pokémon.** Add Cobblemon as a compile dependency. Each scan, find `PokemonEntity`s and read species, form and aspects (shiny). Log new sightings once each (dedupe by entity UUID; forget UUIDs that leave range). Done when spawning a shiny in single-player logs it once.
3. **Chat parsing.** Use `fabric-message-api-v1` (`ClientReceiveMessageEvents.GAME` and `.CHAT`), take the plain text from `Component.getString()`, and match a list of regexes. Done when a test message such as `/say` triggers a log line.
4. **Discord and config.**
   - `Config` loads and saves `cobblemonassistant.json` in `FabricLoader.getInstance().getConfigDir()`. It holds the webhook URL, the species/shiny filters and the chat regexes, and is created with defaults on first run.
   - `DiscordNotifier` POSTs `{"content": "..."}` to the webhook from a background thread, using a queue with a simple rate limit.
   - Done when a shiny or a matching chat line sends one Discord message.

After each step: update the README status table, bump `mod_version`, and suggest a commit and PR.

## Technical notes and gotchas

- **Mappings:** we use Mojang names. In 1.21.1 it's `ResourceLocation` (not `Identifier`), `Minecraft` (not `MinecraftClient`), `ClientLevel`, `Component` (not `Text`). Cobblemon's source uses the same names, which helps when reading it.
- **Tick budget:** everything in a tick callback runs on the game thread, 20 times a second. Scan every N ticks, keep it cheap, and never do I/O or network on it.
- **`client.level` is null** in menus. Check it first.
- **Visibility:** the client only knows entities within the server's tracking range, but walls don't matter. Iterate with `client.level.entitiesForRendering()`.
- **Cobblemon dependency:** confirm the correct maven coordinates and repo for Cobblemon 1.7.3 (Fabric, 1.21.1) before adding it. Options are Cobblemon's own maven or the Modrinth maven (`https://api.modrinth.com/maven`, `maven.modrinth:cobblemon:<version>`). CurseForge's maven doesn't serve 1.7.3. Use `modCompileOnly` for Cobblemon, and `modLocalRuntime` for whatever `runClient` needs to start with it (Cobblemon itself, Fabric Language Kotlin, full Fabric API). In `fabric.mod.json`, depend on `"cobblemon": ">=1.7.0"`, not one exact version.
- **What the client knows about a Pokémon:** species, form and aspects are synced for rendering. IVs, EVs, nature and moves of wild Pokémon generally aren't. Don't promise filters on data the client doesn't have, and check what actually arrives before building on it.
- **Discord:** webhooks rate-limit (roughly 5 requests per 2 seconds), so queue and throttle. Never log or print the webhook URL.
- **Secrets:** the webhook URL lives only in the config file under `run/config/` (gitignored) or the player's `.minecraft/config/`. Never hard-code it, and never write it to a tracked file.
- **Server-specific chat:** message wording differs between servers and packs, so chat patterns belong in config, not in code.

## Git

Branch per step (`feat/pokemon-scanner`, `feat/chat-watcher`, ...), with short imperative commit messages. Use the PR template in `.github/`, and squash-merge into `main`. Full guidance is in `README.md`.
