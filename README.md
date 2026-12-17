# Cobblemon Assistant

A client-side Fabric mod that makes rare wild Pokémon, and any species you choose, glow through walls, so you don't walk past them. Built for [Cobblemon](https://cobblemon.com) 1.8 on Minecraft 1.21.1, and tested with the COBBLEVERSE modpack.

![Two Pokémon outlined through a hillside, with the nearby list in the top left corner](docs/images/glow.png)

*A shiny Abomasnow and a Chi-Yu behind a hill, with the nearby list in the top left. You can change the colours.*

## Features

Wild Pokémon in these categories get a coloured outline that you can see through walls:

| Category | Default colour | Includes |
|---|---|---|
| Tracked | Cyan | Any species you add to your own list |
| Shiny | Gold | Any shiny |
| Legendary | Purple | Legendaries, mythicals, Ultra Beasts and Paradox Pokémon |
| Alpha | Red | Any alpha |

- If a Pokémon fits more than one category, the highest in the table wins, so a shiny legendary glows gold.
- Legendaries added by other mods or datapacks aren't recognised. Add them to your Tracked list instead.
- Press `;` in game to choose colours, switch categories off, or add your own species.
- Trainers' Pokémon are ignored. To tell them apart, the mod also ignores any Pokémon it first sees in the middle of a battle, until a few seconds after the battle ends.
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

- Minecraft 1.21.1 with Fabric Loader 0.17.2 or newer
- Fabric API
- Cobblemon 1.8.0 or newer

COBBLEVERSE already includes all of these.

1. Download `cobblemon-assistant-<version>.jar` from the [latest release](https://github.com/TechnicPotato/CobblemonAssistant/releases/latest).
2. Put it in your `mods` folder, and delete any older version of this mod.
3. Start the game, join a world and press `;` to open the settings.

Only you need it: the server doesn't have to install anything.

Found a bug? [Open an issue](https://github.com/TechnicPotato/CobblemonAssistant/issues) and say which versions of the mod and Cobblemon you're using. If you attach a log, use `logs/latest.log`. Don't attach your settings file, because it can contain your Discord webhook.

## Settings

Press `;` in a world to open the settings. You can change the key under **Options > Controls > Key Binds > Cobblemon Assistant**.

The settings are in three tabs. Click one, or press Ctrl+Tab to go to the next.

- **General:** switch each category on or off, and click a colour to use it. For any other colour, type it as `#RRGGBB`. The larger square shows your choice. You can also choose which corner the nearby list goes in, or turn it off.
- **Species:** start typing a name and pick from the suggestions to track that Pokémon in any form. Capitals, accents, spaces and punctuation don't matter, and small typos are fine: `garados` finds Gyarados. Typing also filters the list of species you already track.
- **Discord:** send finds to a Discord channel. See [Discord notifications](#discord-notifications).

<img src="docs/images/species.png" width="500" alt="The Species tab, with suggestions for a half-typed name">

In the species box, Up and Down choose a suggestion, Enter adds it, and Tab completes its name.

**Save** applies your changes on every tab straight away. **Cancel** or Esc throws them all away. If Save is greyed out, the red message above it says what to fix. The game doesn't pause while the screen is open, so find somewhere safe first.

### Discord notifications

The mod can post each new find in a Discord channel. It does this through a **webhook**: a private web address that Discord makes for one channel. You don't need a bot, and the mod never asks for your Discord login.

**1. Make the webhook in Discord**

Use Discord on a computer or in a browser. You need a server where you have the **Manage Webhooks** permission, such as one you made yourself.

1. Pick a channel, or make a private one. Everyone who can read it will see where your finds are.
2. Hover over the channel and click the gear (**Edit Channel**).
3. Go to **Integrations > Webhooks > New Webhook**.
4. Click the new webhook to open it. You can change its name and picture here.
5. Click **Copy Webhook URL**.

**2. Add it to the mod**

1. In a world, press `;` and open the **Discord** tab.
2. Click the box and press Ctrl+V. The address shows as `****`, so it can't be read from a screenshot or a stream.
3. Click **Send test message**. A message should appear in your channel.
4. Choose which categories to send, then click **Save**.

<img src="docs/images/discord_a.png" width="500" alt="The Discord tab, with the webhook address hidden">

Each find then appears on a card in the category's colour:

<img src="docs/images/discord_b.png" width="500" alt="Two Discord messages: a legendary Chi-Yu and a shiny Abomasnow, with levels, distances and coordinates">

Pokémon found at the same moment share one message. Leaving a world and coming back reports the ones still there again.

To get alerts on your phone, set that channel's notifications to **All Messages** in the Discord app.

**If it doesn't work**

| What you see | What to do |
|---|---|
| The `****` is red | It isn't a Discord webhook address. Copy it again: it starts with `https://discord.com/api/webhooks/` |
| "Discord doesn't know this webhook" | It was deleted, or part of the address is missing. Copy it again or make a new one |
| "Couldn't reach Discord" | Check your internet connection, or whether a firewall is blocking the game |
| The test works, but finds don't arrive | Click **Save**, and check that the category is on in both the General and Discord tabs |

**Keep the address private.** Anyone who has it can post in your channel. It's stored in `config/cobblemonassistant.json`, so don't share that file or include it in a modpack. If the address gets out, delete the webhook in Discord and make a new one.

To stop all messages, empty the box and click **Save**.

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

Install **Java 25**. Then, in the project folder:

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

## Licence

[MIT](LICENSE). This is a fan-made mod. It isn't affiliated with Cobblemon, COBBLEVERSE, Mojang, Nintendo or The Pokémon Company.
