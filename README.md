# Cobblemon Assistant

A client-side Fabric mod that makes rare wild Pokémon, and any species you choose, glow through walls, so you don't walk past them. Built for [Cobblemon](https://cobblemon.com) 1.8 on Minecraft 1.21.1, and tested with the COBBLEVERSE modpack.

## Features

Wild Pokémon in these categories get a coloured outline that you can see through walls:

| Category | Default colour | Includes |
|---|---|---|
| Tracked | Cyan | Any species you add to your own list |
| Shiny | Gold | Any shiny |
| Legendary | Purple | Legendaries, mythicals, Ultra Beasts and Paradox Pokémon |
| Alpha | Red | Any alpha |

- If a Pokémon fits more than one category, the highest in the table wins, so a shiny legendary glows gold.
- Press `;` in game to choose colours, switch categories off, or add your own species.
- The glow stops when the Pokémon is caught or leaves range.
- Each find is also written to the game log once, with its level and coordinates.

A small list in the corner of the screen shows the five nearest, with the distance and an arrow pointing the way, even when they're behind you:

```
★ Pikachu · 12m ↑
◆ Mewtwo · 54m →
```

★ means shiny, ◆ legendary and α alpha. The arrow shows the direction across the ground, not whether the Pokémon is above or below you.

It can also send each find to a Discord channel, if you [set that up](#discord-notifications).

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

Press `;` in a world to open the settings. You can change the key under **Options > Controls > Key Binds > Cobblemon Assistant**.

The settings are in three tabs. Click one, or press Ctrl+Tab to go to the next.

- **General:** switch each category on or off, and click a colour to use it. For any other colour, type it as `#RRGGBB`. The larger square shows your choice. You can also choose which corner the nearby list goes in, or turn it off.
- **Species:** start typing a name and pick from the suggestions to track that Pokémon in any form. Capitals, accents, spaces and punctuation don't matter, and small typos are fine: `garados` finds Gyarados. Typing also filters the list of species you already track.

- **Discord:** send finds to a Discord channel. See [Discord notifications](#discord-notifications).

In the species box, Up and Down choose a suggestion, Enter adds it, and Tab completes its name.

**Save** applies your changes on every tab straight away. **Cancel** or Esc throws them all away. If Save is greyed out, the red message above it says what to fix. The game doesn't pause while the screen is open, so find somewhere safe first.

### Discord notifications

These are off until you add a webhook, which is an address that lets the mod post in one Discord channel:

1. In Discord, open the channel's settings and go to **Integrations > Webhooks > New Webhook**. Then choose **Copy Webhook URL**.
2. In game, press `;`, open the **Discord** tab and paste it into the box. It shows as `****`, so it can't be read from a screenshot.
3. Click **Send test message** and check your channel.
4. Click **Save**.

New finds are then posted with their level, distance and coordinates. You can switch messages off for each category on the same tab. To stop them all, empty the box.

- **Everyone in the channel can see the coordinates.**
- **Keep the webhook address private.** Anyone who has it can post in your channel. It's stored in your settings file, so don't share that file either. If it gets out, delete the webhook in Discord and make a new one.
- Leaving a world and coming back reports the Pokémon there again.

### Editing the file instead

The settings are stored in `config/cobblemonassistant.json` in your game folder. You can edit it in any text editor while the game is closed:

```json
{
  "categories": {
    "CUSTOM": { "enabled": true, "color": "#40E0FF", "notify": true },
    "SHINY": { "enabled": true, "color": "#FFD700", "notify": true },
    "LEGENDARY": { "enabled": true, "color": "#B44CFF", "notify": true },
    "ALPHA": { "enabled": false, "color": "#FF4040", "notify": true }
  },
  "customSpecies": ["Vulpix", "Mr. Mime"],
  "hud": "TOP_LEFT",
  "webhookUrl": ""
}
```

This example tracks every Vulpix and Mr. Mime, and turns alphas off. `CUSTOM` is the Tracked category.

`hud` is where the nearby list goes: `TOP_LEFT`, `TOP_RIGHT`, `BOTTOM_LEFT`, `BOTTOM_RIGHT` or `OFF`.

`notify` is whether a category's finds are sent to Discord, and `webhookUrl` is where they go.

In the file, spell names in full and without accents, such as `flabebe`. For Nidoran, write `nidoranf` or `nidoranm`.

For Pokémon from an addon that uses its own namespace, write the full ID, such as `addon:species`. This works in the settings screen too.

If the file has a mistake in it, the mod uses its default settings and says what's wrong in `logs/latest.log`. Saving from the settings screen then replaces the file, and keeps your old one as `cobblemonassistant.json.broken`.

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
| 5 | In-game settings screen | Done |
| 5.1 | Colour swatches and a forgiving species search | Done |
| 6 | On-screen list of nearby finds, with distance and direction | Done |
| 7 | Discord notifications | Done |
| 7.1 | Settings in tabs | Done |

## Finding your way around the code

The code is in `src/main/java/io/github/technicpotato/cobblemonassistant/`:

| File | Job |
|---|---|
| `CobblemonAssistant` | Starts the mod and runs a scan every second |
| `PokemonScanner` | Finds wild Pokémon and sorts them into categories |
| `Category` | The categories and their default colours |
| `Config` | Reads and saves your settings file |
| `SettingsScreen` | The in-game settings: the tabs, Save and Cancel |
| `SettingsTab` | What every tab has in common |
| `GeneralTab`, `SpeciesTab`, `DiscordTab` | The tabs |
| `SwatchStrip` | The colours to click on |
| `SuggestionList` | The suggestions under the species box |
| `SpeciesListWidget` | The scrolling list of species you track |
| `SpeciesNames` | Looks up a species by its name or ID |
| `SpeciesSearch` | Finds species by name, even with typos |
| `LegendaryList` | Works out which species count as legendary |
| `GlowTracker` | Remembers what should be glowing right now |
| `HudList` | Draws the nearby list |
| `HudPosition` | The corners it can go in |
| `Compass` | Works out which way the arrows point |
| `DiscordNotifier` | Sends finds to Discord in the background |
| `mixin/` | Small hooks into Minecraft that draw the glow |

[CLAUDE.md](CLAUDE.md) explains how it all works, along with the design decisions and the git workflow.
