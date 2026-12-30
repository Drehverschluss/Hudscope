<p align="center">
  <img src="common/src/main/resources/hudscope.png" alt="Hudscope" width="160">
</p>

<h1 align="center">Hudscope - Combined RPG HUD</h1>

<p align="center">
  <img alt="Minecraft 1.21.1" src="https://img.shields.io/badge/Minecraft-1.21.1-5b8731">
  <img alt="NeoForge" src="https://img.shields.io/badge/NeoForge-21.1-e68c37">
  <img alt="License MIT" src="https://img.shields.io/badge/License-MIT-blue">
  <img alt="Client side, optional on servers" src="https://img.shields.io/badge/Side-Client%2C%20optional%20on%20servers-8a5cc2">
</p>

🔮 **One HUD instead of ten.** Hudscope is a NeoForge mod for Minecraft 1.21.1 (Java 21) that replaces the vanilla HUD with one layout inspired by Diablo: a health orb on the left, a mana orb on the right and a belt between them with the hotbar, skill slots, armor and level. Mana, spells, cooldowns, roll charges, stamina, class resources and status effects all have their place in that one HUD instead of being spread across the screen by different mods. A layout editor moves and sizes every part, and also what Minecraft and most other mods show on your screen. In the Skill Book you put your spells of Spell Engine and Iron's Spells 'n Spellbooks into up to 27 slots and give them keys. Ten themes change the look, by dimension if you like, and resource packs can add their own, also with animations.

I built Hudscope mainly for my modpack [ImmersiveRPG & MineColonies](https://www.curseforge.com/minecraft/modpacks/immersiverpg-minecolonies), but it works in any pack and on its own.

> **Client side, optional on servers.** Hudscope works on every server, also if the server doesn't have it. If you run a server, you can install it there too and set the same HUD for everybody. **If an operator changes the HUD there, it changes for all players on that server.** See [Servers](https://github.com/Drehverschluss/Hudscope/wiki/Servers).
>
> **Every integration is optional.** The only requirement is NeoForge. If one of the other mods is missing, its part of the HUD is simply not there.
>
> **Nothing is added to your world.** Hudscope shows values the game and the other mods already have, and its keys use spells through the mods they belong to.

- Wiki: [github.com/Drehverschluss/Hudscope/wiki](https://github.com/Drehverschluss/Hudscope/wiki)
- CurseForge: [curseforge.com/minecraft/mc-mods/hudscope](https://www.curseforge.com/minecraft/mc-mods/hudscope)
- Bug reports and suggestions: [issue tracker](https://github.com/Drehverschluss/Hudscope/issues)

## Screenshots

![The whole HUD while casting a fireball](docs/images/hudscope-title.png)

The same scene without and with Hudscope, with the same mods installed:

![Without and with Hudscope](docs/images/before-after.png)

The liquid in the orbs moves, and lost health and spent mana stay bright for a moment:

![Liquid in motion](docs/images/liquid.gif)

| Health orb | Right orb |
|---|---|
| ![Health orb: normal, low, absorption, freezing, poison, fatal poison, wither, riding](docs/images/orbs-health.png) | ![Right orb: mana, mana debt, hunger without a mana mod, stamina, exhausted, air](docs/images/orbs-mana.png) |

| Status effects: frame and remaining time | Experience |
|---|---|
| ![Six looks of the status effects](docs/images/effects-looks.png) | ![Fill, ring and bar](docs/images/xp-styles.png) |

| Effects beside the orbs (default) | Above the orbs | In the corners |
|---|---|---|
| ![Beside the orbs](docs/images/effects-beside-orbs.png) | ![Above the orbs](docs/images/effects-above-orbs.png) | ![In the corners](docs/images/effects-corners.png) |

The config screen shows every change on the real HUD at once:

![Config screen](docs/images/config-screen.png)

The layout editor: drag the parts of the real HUD where you want them:

![The layout editor](docs/images/layout-editor.png)

It also moves what Minecraft and most other mods show:

![Moving a boss bar, a title and the party list of other mods in the layout editor](docs/images/editor-other-mods.gif)

The Skill Book: drag a spell into a slot, hover it and press a key:

![Dragging a spell into a slot of the Skill Book and giving it a key](docs/images/skill-book.gif)

## How it works

Once per client tick, Hudscope collects the values of the player and of the installed mods into one state; every frame it draws that state in its own HUD layer. The vanilla layers it replaces (hotbar, health, armor, food, air, XP, effects and so on) are wrapped, not removed: with the HUD switched off or in spectator mode, the originals are drawn again. HUD parts of other mods that Hudscope replaces are hidden only while its HUD is on.

The liquid in the orbs is drawn by a small shader in whole GUI pixels. Under an orb frame in a higher resolution it reaches a little under the frame, so the frame draws a smooth edge. If the shader cannot be loaded, the same picture is drawn without it. The belt, frames and slots come from the active theme: pictures at one texture pixel per GUI pixel, or in a higher resolution that is drawn smoothly scaled down. Themes are loaded like any other resource, from the mod and from resource packs, and every file is checked when resources load; what is broken or missing comes from the theme's fallback, at the end from Forge.

Every part of the HUD hangs on an anchor: the belt at the bottom of the screen, the other parts on the belt or on each other, or, once detached in the layout editor, on one of nine screen anchors. The layout stores only what differs from the default, so the default layout is exactly the one of 0.3. Every part is drawn on a layer of its own, with the belt at 0: the player's layer counts first, then the one of the theme, then the default. A part with a size of its own is drawn through a pose that ends on whole screen pixels; without sizes nothing changes.

Displays of the game and other mods are moved without any code for the single mod: right before a HUD layer is drawn, Hudscope moves and scales the pose, and puts it back right after. That way everything another mod draws around this layer comes along. Where a display is and how large it is, Hudscope reads from what is drawn. A layer you did not change is left alone.

Spells come from one source per mod and are put into the slots by one set of rules: your places first, then the free slots in the usual order. A key of Hudscope casts through the spell mod itself, with its cooldowns, costs and rules.

On a dedicated server Hudscope only knows the layout an operator gave it, and sends it to players who have Hudscope 0.6.0 or newer. The client puts it over the player's own settings and never writes it into the player's files. All messages are optional, so nobody is kept from joining.

Hudscope raises Minecraft's `leftHeight` and `rightHeight`, so the item name, the action bar and displays of other mods that follow these values move above the HUD by themselves. A few small optional mixins lift the chat above the left orb and let the layout editor see and move other displays.

Optional mods are only touched from Hudscope's own `compat` classes, which are loaded only when the mod is there. If an integration throws, for example after an update of the other mod, only that integration is switched off; the log has the details, one chat line tells you, and the game goes on.

## Installation

1. Install NeoForge `21.1.265` or newer for Minecraft `1.21.1`.
2. Put `hudscope-neoforge-0.6.0+1.21.1.jar` into the `mods` folder of your **client**. A server does not need it; put it there too if you want to set the HUD for all its players.
3. Optional: any of the mods below; Hudscope picks them up automatically.

| Mod | Lowest version | What it adds |
|---|---|---|
| Spell Engine | `1.10.9` | skill slots, cooldowns, cast bar |
| Iron's Spells 'n Spellbooks | `1.21.1-3.16.4` | skill slots, cooldowns, cast bar, mana orb |
| RunelessRPG | `0.4.2` | mana orb |
| Combat Roll | `2.0.6` | roll charges |
| Paraglider | `21.1.5` | stamina ring |
| Icarus | `4.8.1` | stamina ring while flying with wings |
| AppleSkin | `3.0.9` | preview of the food in your hand |
| Artifacts | `13.2.5` | artifacts on cooldown |
| JourneyMap | `1.21.1-6.0.10` | effects in the corner make room for the minimap |
| RarityCore | `1211.14.9` | rarity backgrounds that fill the hotbar slots |
| Cold Sweat | `2.4.5` | body temperature in the orbs, frames and belt, frozen health, temperature readout |

These are the versions I tested. NeoForge does not start the game with an older version of one of these mods; update the mod in that case.

## What it does

### Layout editor

![Dragging the health orb: it snaps to the edge of the screen and back home](docs/images/layout-drag.gif)

- **Move every part:** the belt, both orbs, the shield, the medallion, the roll charges, skill bars 2 and 3, the cast bar, the artifacts, the class resources, the temperature readout and both blocks of status effects. Open the editor with the *Edit Layout* button in the config screen, with `/hudscope layout` or with its own key (*Options → Controls → Hudscope*, not bound by default).
- **Attached or detached:** an attached part moves with its parent (the shield with the belt, the class resources with the cast bar); a detached part hangs on a corner, an edge or the middle of the screen and keeps its distance to it at every window size and GUI scale. Right click a part to detach, attach, reset, hide or show it.
- **A size for every part:** drag a corner of the selected part, turn the mouse wheel over it or press + and -, from 50 to 200%. Attached parts grow with the part they are attached to, so a larger belt makes the whole HUD larger.
- **Displays of the game and other mods:** the button *Other Mods* lists boss bars, titles, the scoreboard and what other mods show. Tick one and move, size or hide it like a part of Hudscope.
- **In front or behind:** right click a part and choose *Bring forward* or *Send backward*, or press Page Up and Page Down. That way the shield can stand half behind the belt. The numbers for armor, level, health and mana stay readable: the belt never covers them.
- **Snapping** to the edges and the middle of the screen, to other parts and to the part's home, which attaches it again; hold Shift to place freely. A grid of 2, 4 or 8 pixels, arrow keys for single pixels, Undo with Ctrl+Z, Reset Part and Reset All. The buttons are gone while you drag, and Tab hides them.
- **The real HUD with example data**, so the cast bar, artifacts, class resources and effects can be placed even when you have none right now. Hidden parts stay visible, faded; parts of mods you don't have are grey with a hint.
- **Where an orb is moved away,** the end of the belt below it shows in full, with all the decorations of the theme.
- The layout is the same for every theme and is stored in `client.json`, so a modpack can ship it.

![Dragging a corner of the belt: the whole HUD grows with it](docs/images/resize.gif)

![The shield at its usual place and half behind the belt](docs/images/layer-shield.png)

![Three own layouts: orbs in the corners, the whole HUD in the lower left, effects in the upper corners](docs/images/layouts.png)

### Skill Book

![The Skill Book](docs/images/skill-book.png)

- **All your spells in one book,** sorted by mod and by where they come from. Drag a spell into a slot, two spells change places. Everything you don't touch fills the free slots by itself, so you don't have to set anything up.
- **Three skill bars with nine slots each.** Bars 2 and 3 appear when something is in them. One key brings the next bar into the belt, or every bar gets keys of its own.
- **Keys:** move the mouse over a slot and press a key, also with Shift, Ctrl or Alt, or a mouse button. The book tells you if the key already does something else.
- **Values:** what a spell does with the gear you wear right now, as its mod says it.
- **Controls:** everything in the controls of the game can be in a slot too, for example opening your backpack.
- Open it with `/hudscope skills`, from the layout editor or with a key of its own. You can also switch it off, then the spells fill the belt by themselves.

![Three skill bars with spells of Spell Engine and Iron's Spells, and the next bar moving into the belt](docs/images/skill-bars.gif)

### Orbs

- **Health orb** (left): health as a moving liquid with the number in the middle, absorption as a golden layer on top. Green with poison, dark green with Fatal Poison (More RPG Library), dark grey with wither, icy while freezing. It pulses at low health.
- **Hunger** in the groove on the outside of the health orb, with saturation as a yellow line. On a mount it shows the mount's health.
- **Mana orb** (right): mana from RunelessRPG, red while you are in mana debt, blinking when a spell needs more mana than you have. Without RunelessRPG it shows the mana of Iron's Spells 'n Spellbooks.
- **Ring of the right orb:** air under water, the stamina of your Icarus wings while flying, otherwise Paraglider's stamina. Red while exhausted, pulsing when it runs low.
- **Without a mana mod** the right orb shows hunger and saturation.

### Belt

- **Nine skill slots** right above the nine hotbar slots for the spells of Spell Engine and Iron's Spells 'n Spellbooks, with key, cooldown and the spell you are casting highlighted. The frame color tells where a spell comes from: blue = weapon, purple = spell book, gold = relic, silver = armor or set bonus, grey = anything else.
- **Hotbar and offhand**, both always visible.
- **Armor** as a shield with its value; armor toughness darkens the shield from below.
- **Level medallion** with the progress to the next level as a fill or a ring, or a classic XP bar between skills and hotbar.
- **Combat Roll charges** as arrows with the key for rolling; with more than four charges, a number counts the others. In the layout editor you can move them, for example below the crosshair, detach them or hide them.
- **Without a spell mod** there is no skill row and the belt is lower.

### Above the belt

![Artifacts, cast bar and class resources above the belt](docs/images/above-the-belt.png)

- **Cast bar** for both spell mods in the color of the spell school, only while casting. Spell Engine's messages ("On Cooldown", "Missing Mana") appear in the same place.
- **Class resources** to its right: the effect icon with its stacks, gold when full, for example Arcane Charge or Rage.
- **Artifacts** on cooldown to its left.

### Status effects

Good effects on the left, harmful and neutral ones on the right, each with icon, level and remaining time. They keep their place while they last and blink during their last 10 seconds; "+N" counts the ones that do not fit, and a new effect always gets a place. Choose the position for each side (beside the orb, above it, or in the upper corner), a colored frame, and the time as a bar, a number or not at all.

### Temperature (Cold Sweat)

![The HUD from cold to hot and back](docs/images/temperature-loop.gif)

![Both orbs in the cold and in the heat](docs/images/temperature-cold-hot.png)

- **Cold:** rime grows at the rim of the glass, ice crystals spread inwards with the strength of Cold Sweat's frozen hearts, and at the damage threshold the whole glass frosts over. The frames get frost, and icicles at the damage threshold.
- **Frozen health:** an ice lid at the top of the health orb shows the health that cannot heal right now. It starts exactly where healing stops.
- **Heat:** a glowing rim, then soot and flickering embers grow inwards, the liquid boils with bigger bubbles, splashes and steam. At the damage threshold the glass is sooted with glowing cracks, and the frames glow red.
- **Belt:** frost and icicles, or soot, glowing edges and lines of lava creep from the orbs onto the belt; the colder or hotter you are, the further, until they nearly meet in the middle. From +75 the glowing edges of the frames break open into cracks of lava.
- **Damage:** the health orb flashes when you take cold or heat damage. In the cold the liquid in both orbs gets sluggish, and at the damage threshold it stands completely still.
- **Readout** to the left above the belt with Cold Sweat's own icons. With a thermometer it also shows your body temperature and the temperature around you:

![Temperature readout without and with a thermometer](docs/images/temperature-readout.png)

### Themes

![The ten built-in themes](docs/images/themes-overview.png)

- **Ten themes are built in:** Forge (stone and bronze, the default), Nether Fortress, Archwood, Arcane Purple-Gold, Deepslate with Diamond, Deepslate with Ores, Geode, End, Vanilla and Vanilla (Riveted). A theme changes how the belt, the orb frames, the slots and the frames look; the layout stays the same.
- **High resolution:** Forge and the seven themes by The Floofy Poofy draw their belt, orb frames, shield and medallion in four times the resolution, smoothly scaled down, so they are sharp at every GUI scale, with smooth edges around the glass and the grooves. The small parts (slots, frames, cast bar, dividers) stay pixel art.
- **The Vanilla themes** have the look of the normal Minecraft interface: light stone, slots like in the inventory, narrow strips instead of a wide belt. Their orb frames and medallion are in high resolution, the straight parts are pixel art. Your armor is shown by the armor icon of the game, so a resource pack that changes it changes the HUD too.
- **The classic pixel look:** if you prefer it, switch on the built-in resource pack *Hudscope Pixel Themes* under *Options → Resource Packs*, the same way as Programmer Art. It has pixel-art versions of all ten themes and needs no download.
- **By dimension:** Nether Fortress in the Nether and End in the End by default, any theme for any dimension (also of other mods) in the config. The HUD switches the moment you change dimension.
- **Decorations** such as battlements, lanterns or crystals may reach beyond the belt and the orbs. They lie behind items, icons and numbers, and the item name and the effects move only where a decoration needs it. Switch them off and every graphic is cut to its place.
- **Animations:** a theme can move, for example with steam, turning gears or flickering lanterns. The built-in themes have no animations; the example theme Steampunk below shows them. One switch in the config lets everything stand still.
- **Your own themes** come in resource packs (see [Data-driven customization](#data-driven-customization)). `/hudscope themes` lists every theme found, the pack it comes from and the warnings of the last resource load.

![The themes Vanilla and Vanilla (Riveted)](docs/images/themes-vanilla.png)

**Steampunk, an example theme to download** (since 0.5.0): the steam and the gears follow you, calm while you stand and fast while you sprint, the lanterns flicker, and with Cold Sweat the gauge at the health orb shows your body temperature.

![The theme Steampunk while standing, walking and sprinting](docs/images/steampunk.gif)

It is not part of the mod. Put [Hudscope-Steampunk-Theme.zip](https://github.com/Drehverschluss/Hudscope/raw/main/theme-kit/Hudscope-Steampunk-Theme.zip) into your `resourcepacks` folder, switch it on under *Options → Resource Packs* and choose "Steampunk" or "Steampunk (Pixel)" in the Hudscope settings, section *Theme*.

![Steampunk in high resolution and as pixel art](docs/images/steampunk-hd-pixel.png)

![The HUD switches its theme by dimension](docs/images/themes-by-dimension.png)

![The built-in pack Hudscope Pixel Themes in the resource pack list](docs/images/pixel-pack-list.png)

![The themes as pixel art (built-in pack) and in high resolution](docs/images/themes-pixel-vs-hd.png)

### One HUD for a server

- Hudscope on the server changes nothing by itself. An operator (permission level 3) arranges the HUD in the layout editor and clicks *For All Players*, or uses `/hudscope server adopt`. **That changes the HUD for all players on that server who have Hudscope 0.6.0 or newer.**
- Layout, displays of other mods and theme can be set one by one. Keys and the Skill Book always stay with the player.
- Nobody's own settings are touched. They are back as soon as you leave the server.

![Two players on the same server with the same HUD, and the question before it changes for everybody](docs/images/server-hud.png)

### Special cases

- **Riding:** the jump bar appears between skills and hotbar.
- **Creative:** only the belt, with both ends in full, without orbs, armor and level. With Cold Sweat the temperature around you is shown above it.
- **Spectator:** the vanilla HUD.
- **Narrow GUI** (less than 474 GUI pixels wide, or less than the belt with everything attached to it needs after you moved it sideways): the whole HUD is drawn one GUI scale smaller, so it always fits and stays sharp.

## Configuration

Open the config screen from the mod list, with `/hudscope config` or with the key *Open settings* (*Options → Controls → Hudscope*, not bound by default). In a world, every change shows on the HUD at once; the *Edit Layout* button opens the layout editor. The file is `config/hudscope/client.json`; `/hudscope reload` or F3+T reads it again. What you set in the Skill Book is in `config/hudscope/skills.json`.

![The theme settings in the config screen](docs/images/config-themes.png)

| Section | Option | Meaning |
|---|---|---|
| `hud` | `enabled` | Hudscope replaces the vanilla HUD (default `true`) |
| `orbs` | `showNumbers` | Numbers on the orbs (default `true`) |
| `orbs` | `lowHealthPulse` | The health orb pulses at or below this share of your health (default `0.25`, `0` = off) |
| `orbs` | `damageTrail` | Lost health and spent mana stay bright for a moment (default `true`) |
| `orbs` | `slosh` | The liquid sloshes when values change, when you turn quickly, jump or land (default `true`) |
| `belt` | `toughnessFull` | Armor toughness at which the shield is completely dark (default `12`) |
| `theme` | `default` | Theme id, for example `hudscope:geode` (default `hudscope:forge`). A theme that is not loaded shows Forge |
| `theme` | `byDimension` | In a dimension of `dimensions` the HUD shows its theme (default `true`) |
| `theme` | `dimensions` | Pairs of dimension and theme (default `minecraft:the_nether` = `hudscope:nether_fortress`, `minecraft:the_end` = `hudscope:end`) |
| `theme` | `decorations` | Draw the decorations of a theme beyond the belt and the orbs (default `true`) |
| `theme` | `animations` | Parts of a theme may move, for example steam or gears (default `true`). `false`: they stand still, only gauges keep showing their value |
| `layout` | `belt`, `leftOrb`, `rightOrb`, `shield`, `medallion`, `rollCharges`, `skillBar2`, `skillBar3`, `castBar`, `artifacts`, `classResources`, `temperature`, `goodEffects`, `badEffects` | Where each part is, written by the layout editor; only parts that differ from the default are listed. `{ "x": 0, "y": -40 }`: attached, moved by that many GUI pixels; with `"anchor": "BOTTOM_LEFT"` (one of nine screen anchors): detached, `x`/`y` count from that edge; `"hidden": true` hides it (not the belt, the orbs or the cast bar); `"layer": -1` puts it behind the belt (-1000 to 1000, higher is further in front, the belt is at 0); `"scale": 1.5` is its size (0.5 to 2). For the skill bars 2 and 3: without `hidden` shown while something is in them, `false` always, `true` never; `"vertical": true` stands them upright |
| `xp` | `style` | `MEDALLION` (default) or `BAR` |
| `xp` | `medallion` | `FILL` (default) or `RING` |
| `xp` | `divider` | `ENGRAVED` (default) or `BRONZE` |
| `skills` | `skillBook` | Places and keys of your own, skill bars 2 and 3 (default `true`). `false`: the spells fill the belt by themselves |
| `skills` | `keyMode` | `SHARED` (default): the nine keys of bar 1 belong to the bar in the belt. `PER_BAR`: every bar has its own nine keys |
| `skills` | `oneSpellAtATime` | While a spell of one mod is being cast, the keys of Hudscope start none of another mod (default `false`) |
| `skills` | `showKeys` | Key on every skill slot (default `true`) |
| `skills` | `showCooldownNumbers` | Cooldown as a number (default `true`) |
| `effects` | `goodPosition`, `badPosition` | `BESIDE_ORB` (default), `ABOVE_ORB`, `SCREEN_CORNER` or `FREE` (where the layout editor put the block), for the left and the right side |
| `effects` | `frame` | `COLORED` (default) or `NONE` |
| `effects` | `time` | `BAR` (default), `TEXT` or `NONE` |
| `effects` | `maxRows` | Rows per side (default `3`) |
| `effects` | `neutralEffectsSide` | `RIGHT` (default) or `LEFT` |
| `effects` | `showHiddenEffects` | Also show effects without an icon in the vanilla HUD (default `true`) |
| `effects` | `hiddenEffects` | Effect ids that are never shown |
| `temperature` | `enabled` | Only with Cold Sweat: Hudscope shows your body temperature and hides Cold Sweat's icons at the hotbar (default `true`) |
| `temperature` | `orbEffects` | Which orbs show ice and heat: `BOTH` (default), `HEALTH` or `OFF`. The ice lid and the flash are always in the health orb |
| `temperature` | `beltEffects` | Frost, icicles, soot, glow and lava lines creep onto the belt (default `true`) |
| `temperature` | `indicator` | Temperature readout to the left above the belt (default `true`) |
| `chat` | `lift` | Lift the chat above the left orb: `AUTO` (default), `ALWAYS` or `NEVER` |
| `layers` | `hiddenLayers` | Ids of further HUD layers of other mods to hide |
| `layers` | `layout` | Displays of the game and other mods you moved, sized or hid in the layout editor |

## Data-driven customization

The files are in `config/hudscope/`, so a modpack can ship them as its defaults: `client.json`, `skills.json` and `class_resources.json`. Leave out `seen_layers.json` and the folder `seen_layers`: they only remember what this one game has seen. More on the wiki page [For pack makers](https://github.com/Drehverschluss/Hudscope/wiki/For-Pack-Makers).

**Class resources:** `class_resources.json` lists the status effects that are shown as class resources. Any effect that stacks through its level works:

```json
{
  "classResources": {
    "entries": [
      { "effect": "wizards:arcane_charge", "maxStacks": 3, "showDuration": false },
      { "effect": "berserker_rpg:rage", "maxStacks": 10, "showDuration": true }
    ]
  }
}
```

`maxStacks` is the number of stacks from which the number is gold, `showDuration` adds the remaining seconds. Effects of mods that are not installed are skipped. The default list covers Wizards, Berserker, Forcemaster, Rogues, Stormcaller and Paladins.

**Displays of other mods:** move, size or hide them in the layout editor and ship the section `layers` of `client.json`. Displays of mods that are missing are skipped. They are changed only while the Hudscope HUD is on.

**Places of spells:** `skills.json` says which spell is in which slot. Two spells may have the same slot if a player never has them at the same time, for example the spells of two classes.

**Hiding effects:** `effects.hiddenEffects`, for example `["minecraft:night_vision"]`.

**Layout for a modpack:** arrange the HUD in the layout editor, then ship the section `layout` of `client.json` with your pack defaults:

```json
{
  "layout": {
    "leftOrb": { "anchor": "BOTTOM_LEFT", "x": 16, "y": 0 },
    "rightOrb": { "anchor": "BOTTOM_RIGHT", "x": -16, "y": 0 },
    "temperature": { "hidden": true }
  }
}
```

**Your own themes:** a resource pack adds a theme in `assets/<namespace>/hudscope_themes/<id>/`: a `theme.json` and one PNG per graphic, at one texture pixel per GUI pixel, or in a higher resolution with a small `<picture>.png.mcmeta` (`{ "hudscope": { "scale": 4 } }`). Every graphic you leave out comes from the fallback theme (Forge unless you name another one), and every graphic may be larger than its place for decorations. A pack can also replace single graphics of a built-in theme. A `.png.mcmeta` only counts from the pack of its picture or a pack above it: a 1:1 picture without one is drawn at scale 1, also where the built-in picture is HD. Replace the shield of the seven themes by The Floofy Poofy together with its toughness, and the level medallion together with its ring and fills, since they must have the same size. If you replace only the orb frame of a built-in theme, also copy its `theme.json` with the `groove` angles of your frame. Instead of pictures of its own, a theme can also show a GUI sprite of the game, a mod or a resource pack as its armor shield (`sprites`).

```json
{
  "format": 1,
  "name": "My Theme",
  "author": "me",
  "belt": { "x": 0, "y": -8 },
  "offsets": { "castbar": { "x": -4, "y": -6 } },
  "groove": { "from": 55, "to": 175 },
  "colors": { "grooveEmpty": "#10201E" },
  "fallback": "hudscope:forge"
}
```

**In front, behind and moving** (since 0.5.0): three more optional keys of the `theme.json`. `layers` sets which part of the HUD lies in front of which, `overhangFront` draws a gear or a gem on the XP divider in front of the skill frames, and `animations` lets parts of the theme move:

```json
{
  "layers": { "leftOrb": -10, "rightOrb": -10 },
  "overhangFront": ["xp_divider"],
  "animations": [
    { "file": "steam", "on": "orb_frame", "x": 20, "y": -44, "frames": 16, "time": 1600, "speed": { "by": "movement", "still": 0.6, "sprint": 2.0 } },
    { "file": "lantern_glow", "on": "orb_frame", "x": -10, "y": 20, "pulse": "flicker", "from": 0.6, "to": 1.0, "time": 3200 },
    { "file": "gauge_needle", "on": "orb_frame", "x": 60, "y": -11, "frames": 49, "value": { "by": "temperature", "from": -150, "to": 150 } }
  ]
}
```

An animation is a strip of pictures (`frames`) or one picture that pulses (`pulse`). `speed` lets it follow the movement of the player, `link` keeps gears that mesh together, and `value` shows the body temperature, health, mana, hunger or air, like the needle of a gauge:

![The gauge of Steampunk from cold to hot and back](docs/images/steampunk-gauge.gif)

Every file, size, area that must stay transparent and key is explained on the wiki page [Creating a theme](https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme), and [Example: Steampunk](https://github.com/Drehverschluss/Hudscope/wiki/Example-Steampunk) goes through a complete theme file by file. Templates of every graphic and the two example resource packs, "Hudscope Example Theme" (small and simple) and "Hudscope Steampunk Theme" (everything a theme can do), are in [theme-kit/](theme-kit/).

![The theme of the example resource pack](docs/images/example-theme.png)

`/hudscope themes` shows whether your theme loaded and what is wrong with it; the same lines are in the log. Themes with pictures in a higher resolution also get the lines "higher resolution: ..." and "edges: ...", themes with a sprite of the game the line "game sprites: ...", and themes with layers, an overhang in front or animations the lines "layers: ...", "overhang in front: ..." and "animations: ...". The end of the list with the built-in themes, and the entry of Steampunk:

![/hudscope themes](docs/images/hudscope-themes-command.png)

![/hudscope themes: the entry of Steampunk with its animations](docs/images/hudscope-themes-steampunk.png)

## Mod compatibility

- **Spell Engine:** its spell hotbar and cast bar are replaced. Keys and order stay Spell Engine's own. The row turns dark while the keys go to the hotbar (bypass key or sneaking option).
- **Iron's Spells 'n Spellbooks:** its spells are in the skill slots next to those of Spell Engine. Its spell bar, mana bar and cast bar are hidden only while Hudscope shows the same. With RunelessRPG the orb shows the mana of RunelessRPG and Iron's own mana bar stays, unless my RunelessRPG Mana Bridge makes both mods share one mana.
- **RunelessRPG:** its mana bar is handed over to Hudscope (from 0.4.3 on through its API).
- **Combat Roll:** its display is replaced; color, opacity and visibility still follow Combat Roll's config. If you hide the roll charges in the layout editor, its own display stays hidden too.
- **Paraglider, Icarus:** the stamina wheel and the stamina bar are replaced by the ring.
- **AppleSkin:** its overlays are replaced; the preview follows AppleSkin's switches.
- **Artifacts:** its cooldown display is replaced, with Curios or Accessories.
- **Farmer's Delight:** its overlays on the vanilla bars are hidden, the effects are shown with the others.
- **JourneyMap:** effects in the upper corner move beside or below the minimap.
- **Cold Sweat:** your body temperature in the orbs, frames and belt, frozen health as an ice lid, and a readout with Cold Sweat's icons. Its temperature icons at the hotbar are hidden; its screen effects keep working, its food effects panel moves above the right orb when needed. Its switches for frozen health, icon bobbing (of the readout), icons, readout, gauge, units and high contrast apply.
- **RarityCore:** its rarity backgrounds fill the hotbar and offhand slots, behind the bronze corners, and follow RarityCore's config. Inventories and tooltips stay as they are.
- **Inventory HUD+:** its effect display is hidden, because Hudscope shows the same.
- **Miki's Fantasy HUD:** replaces the same HUD. If both are installed, Hudscope's is shown and the log has a warning; remove one of them.
- **JourneyMap and Jade** draw in their own way, so the layout editor can't move them. Both have settings for their place.
- **ChatDeck:** the automatic chat lift stays off.
- **ImmediatelyFast, Iris** (tested with Complementary Unbound + Euphoria Patches): the orbs look the same.

### Known limitations

- Displays of mods that draw outside of the HUD layers, such as JourneyMap and Jade, cannot be moved in the layout editor.
- The parts drawn into the belt (hotbar, skill row, XP) have no layers of their own. Displays of other mods that are drawn after the HUD lie in front of it.
- Shader packs have only been tested a little.
- What a server sets makes the HUD the same for everyone. It is no protection against changed clients.

## Project layout

The project uses the MultiLoader layout: shared code in `common`, loader-specific code in one module per loader. There is only a NeoForge module.

| Module / package | Content |
|---|---|
| `common` | Shared code and all resources; compiles against vanilla Minecraft only |
| `common` → `state` | Collects the values once per tick (`HudState`, `StateCollector`) |
| `common` → `hud` | Layout, scaling and drawing: `orb` (liquid, shader and fallback), `belt`, `effect` |
| `common` → `compat` | Optional integrations, one package per mod, only used when the mod is installed |
| `common` → `theme` | Loading and checking the themes (`ThemeManager`), the list of all graphics (`ThemePart`), animations (`ThemeAnimation`) |
| `common` → `layout` | Anchors, places and layers of the parts (`HudLayout`, `HudPart`, `Placement`, `HudLayers`) |
| `common` → `layer` | Displays of the game and other mods: finding, moving, examples and last pictures |
| `common` → `skill`, `input` | Which spell is in which slot, the bars, the keys of Hudscope |
| `common` → `config`, `screen` | JSON config, config screen, layout editor and Skill Book (`screen/book`) |
| `common` → `server` | What a dedicated server sets for its players, and its commands |
| `common` → `mixin` | Small optional mixins (chat, access to vanilla displays) |
| `neoforge` | Entry points, HUD layers, commands, the built-in resource pack, the NeoForge side of the platform services |
| `buildSrc` | Shared Gradle setup of the modules |
| `common/src/main/resources/assets/hudscope/hudscope_themes/` | The ten built-in themes |
| `common/src/main/resources/resourcepacks/hudscope_pixel_themes/` | The built-in resource pack Hudscope Pixel Themes (the pixel-art versions) |
| `theme-kit/` | Templates and two example resource packs for theme makers (not in the jar) |
| `theme-kit/steampunk/` | The resource pack Hudscope Steampunk Theme, with its ZIP next to it |

## Development

Requires Java 21.

- The optional mods are compiled against from the Modrinth Maven and CurseMaven (compile-only), Cold Sweat too. Iron's Spells 'n Spellbooks comes from the Modrinth Maven as well. Combat Roll, JourneyMap and RarityCore are used by reflection. No local jars are needed to build.
- For the dev runs, every jar in `libs/test/` (git-ignored) is added via `localRuntime`. Put the mods you want to test with there.

```
./gradlew build                  # jar in neoforge/build/libs (hudscope-neoforge-<version>+1.21.1.jar)
./gradlew :neoforge:runClient    # dev client (game directory run/)
./gradlew :neoforge:runServer    # dev dedicated server (accept the EULA in run/eula.txt on first start)
```

### Testing

1. `runClient` without jars in `libs/test/`: flat belt, health orb and hunger orb.
2. With Spell Engine and Wizards: hold a staff, cast, watch the slots, cooldowns and the cast bar.
3. With RunelessRPG, Combat Roll and Paraglider: mana orb, roll arrows and stamina ring; their own displays are gone.
4. `/hudscope config`: switch on the example effects and try positions, frame and time.
5. GUI scale 2, 3 and 4, a small window, riding, creative and spectator mode.
6. With Cold Sweat: `/temp set @s -120`, `-60`, `0`, `60` and `120` for ice and heat in the orbs, frames and belt; a thermometer in the hotbar for the numbers in the readout.
7. Switch through the themes in the config screen, go to the Nether and the End, and run `/hudscope themes`; with the two example resource packs from `theme-kit/` their themes load without warnings. With Steampunk, stand, walk and sprint: steam and gears change their speed. Switch on *Hudscope Pixel Themes* in the resource pack list: all ten themes are pixel art, `/hudscope themes` shows no "higher resolution" lines.
8. `/hudscope layout`: drag a few parts with and without Shift, detach an orb (the end of the belt below it shows in full), send the shield behind the belt with Page Down, undo with Ctrl+Z, drag a corner of the belt, then Done; after a restart the layout is still there. *Other Mods*: tick *Titles* and *Boss Bars* and move them.
9. `/hudscope skills` with Spell Engine or Iron's Spells: drag a spell into a slot, give it a key, close the book and cast.
10. Turn the HUD off in the config: the vanilla HUD and the displays of the other mods are back.
11. `runServer`: the server starts, and nothing changes for its players until an operator uses `/hudscope server adopt`.

## License and credits

MIT, see [LICENSE](LICENSE). Details on all mods Hudscope works with are in [CREDITS.md](CREDITS.md).

- Theme designs: [The Floofy Poofy](https://www.curseforge.com/members/thefloofypoofy/projects) designed the looks the themes are based on and allowed me to use them. The Steampunk theme in `theme-kit/` is based on one of these designs too.
- The pictures of the Vanilla themes were made for Hudscope. Their armor icon is drawn at runtime from the installed game; nothing by Mojang is part of Hudscope.
- The look is inspired by the HUD of the Diablo games. Hudscope is not affiliated with Blizzard Entertainment, uses no graphics, fonts or logos of these games, and all trademarks belong to their owners.
- The roll arrows and the key cap are drawn at runtime from the textures of the installed [Combat Roll](https://www.curseforge.com/minecraft/mc-mods/combat-roll) by Daedelus (GPL-3.0). They are not part of Hudscope.
- The temperature icons are drawn at runtime from the textures of the installed [Cold Sweat](https://www.curseforge.com/minecraft/mc-mods/cold-sweat) by iMikul, chubbymomo and skinnymomo (GPL-3). They are not part of Hudscope.
- The project is based on the [MultiLoader Template](https://github.com/jaredlll08/MultiLoader-Template) by Jared (CC0-1.0).
- Bug reports and suggestions: [issue tracker](https://github.com/Drehverschluss/Hudscope/issues).
