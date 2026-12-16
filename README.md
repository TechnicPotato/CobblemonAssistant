# Cobblemon Assistant

A client-side Fabric mod that makes rare wild Pokémon, and any species you choose, glow through walls, so you don't walk past them. Built for [Cobblemon](https://cobblemon.com) 1.8 on Minecraft 1.21.1, and tested with the COBBLEVERSE modpack.

## Features

Wild Pokémon in these categories get a coloured outline that you can see through walls:

| Category | Default colour | Includes |
|---|---|---|
| Custom | Cyan | Any species you add to your own list |
| Shiny | Gold | Any shiny |
| Legendary | Purple | Legendaries, mythicals, Ultra Beasts and Paradox Pokémon |
| Alpha | Red | Any alpha |

- If a Pokémon fits more than one category, the highest in the table wins, so a shiny legendary glows gold.
- The glow stops when the Pokémon is caught or leaves range.
- Each find is also written to the game log once, with its level and coordinates.

Range depends on what the server sends to your game, which is usually about 80 blocks.

> **Playing on a server?** Seeing Pokémon through walls may count as cheating there. Check the rules first.

## Installing

You need:

- Minecraft 1.21.1 with Fabric Loader 0.16 or newer
- Fabric API
- Cobblemon 1.8.0 or newer

COBBLEVERSE already includes all of these. Put the mod's jar in your `mods` folder and start the game. Only you need it: the server doesn't have to install anything.

There's no download yet, so for now you need to build the jar yourself.

## Settings

The first time you start the game with the mod, it creates `config/cobblemonassistant.json` in your game folder. Open it in any text editor, and restart the game after changing it:

```json
{
  "categories": {
    "CUSTOM": { "enabled": true, "color": "#40E0FF" },
    "SHINY": { "enabled": true, "color": "#FFD700" },
    "LEGENDARY": { "enabled": true, "color": "#B44CFF" },
    "ALPHA": { "enabled": false, "color": "#FF4040" }
  },
  "customSpecies": ["Vulpix", "Mr. Mime"]
}
```

This example tracks every Vulpix and Mr. Mime, and turns alphas off.

- **`enabled`**: `false` turns a category off.
- **`color`**: the outline colour, as `#RRGGBB`.
- **`customSpecies`**: the Pokémon you want to track, in any form. Capitals, spaces and punctuation don't matter. For Nidoran, write `nidoranf` or `nidoranm`. For Pokémon from an addon that uses its own namespace, write the full ID, such as `addon:species`.

If a setting doesn't seem to work, look in `logs/latest.log`. The mod lists the species it's tracking there, and reports anything in the file it couldn't read.

## Building from source

Install **Java 25** (runs the build) and **Java 21** (used to compile the mod). Then, in the project folder:

```
.\gradlew.bat build
```

On macOS or Linux, use `./gradlew build`. The jar appears in `build/libs/`. The first build downloads Minecraft, so it takes a few minutes.

### Testing changes

The mod can't be tested with Gradle's `runClient`, because Cobblemon crashes there. Test in a real modpack instance instead:

1. Add your instance's `mods` folder to `C:\Users\<you>\.gradle\gradle.properties`, with double backslashes:

   ```
   cobblemonassistant.modsDir=C:\\path\\to\\instance\\minecraft\\mods
   ```

2. Close the game, then build the mod and copy it in:

   ```
   .\gradlew.bat deployToInstance
   ```

3. Start the game and spawn something to look at, such as `/spawnpokemon pikachu shiny`.

`deployToInstance` replaces older copies of this mod and leaves your other mods alone.

## Roadmap

| Step | What it adds | Status |
|---|---|---|
| 1 | Mod loads | Done |
| 2 | Recognises wild Pokémon | Done |
| 3 | Shiny, legendary and alpha Pokémon glow, out to full range | Done |
| 4 | Config file: colours, on/off switches and your own list of species | Done |
| 5 | In-game settings screen | Next |
| 6 | On-screen list of nearby finds, with distance and direction | Planned |
| 7 | Discord notifications | Planned |

## Finding your way around the code

The code is in `src/main/java/io/github/technicpotato/cobblemonassistant/`:

| File | Job |
|---|---|
| `CobblemonAssistant` | Starts the mod and runs a scan every second |
| `PokemonScanner` | Finds wild Pokémon and sorts them into categories |
| `Category` | The categories and their default colours |
| `Config` | Reads your settings file |
| `LegendaryList` | Works out which species count as legendary |
| `GlowTracker` | Remembers what should be glowing right now |
| `mixin/` | Small hooks into Minecraft that draw the glow |

[CLAUDE.md](CLAUDE.md) explains how it all works, along with the design decisions and the git workflow.
