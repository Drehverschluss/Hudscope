<!-- Logo will be added later:
<p align="center">
  <img src="common/src/main/resources/hudscope_logo.png" alt="Hudscope" width="160">
</p>
-->

<h1 align="center">Hudscope - Combined RPG HUD</h1>

<p align="center">
  <img alt="Minecraft 1.21.1" src="https://img.shields.io/badge/Minecraft-1.21.1-5b8731">
  <img alt="NeoForge" src="https://img.shields.io/badge/NeoForge-21.1-e68c37">
  <img alt="License MIT" src="https://img.shields.io/badge/License-MIT-blue">
  <img alt="Client-side" src="https://img.shields.io/badge/Side-Client-8a5cc2">
</p>

> **Work in progress.** Hudscope is in early development. The current version is only the project base and does not change the HUD yet. Everything marked as *planned* below describes where it is going, not what it does today.

Hudscope is a client-side NeoForge mod for Minecraft 1.21.1 (Java 21) that replaces the vanilla HUD with one fixed, Diablo-style layout for RPG modpacks: a health orb on the left, a mana orb on the right and a belt between them that holds the hotbar, nine skill slots and the XP bar. Mana, skills, combat roll charges, stamina, class resources and status effects all live in that one HUD instead of being spread across the screen by different mods.

> **Client-side only.** Servers do not need Hudscope, and a server with or without it never shows up as incompatible. Every integration is optional: without the other mods, Hudscope simply leaves their part out.

## Screenshots

<!-- Screenshots will be added later. -->

## How it works

Hudscope only reads values that the game and the other mods already send to the client (health, food, armor, effects, mana, spell cooldowns and so on) and draws them in its own layout. It adds no items, blocks or server logic and sends nothing to the server.

The layout is fixed on purpose: the orbs, the belt and the slots are drawn as one piece, sized for a 1080p screen up to GUI scale 4. The orb frames and glass come from textures, while the fill levels, waves and bubbles are drawn in code.

<!-- Details (rendering, which vanilla and mod HUD parts are hidden) will be added later. -->

## Installation

1. Install NeoForge `21.1` for Minecraft `1.21.1`.
2. Put `hudscope-neoforge-<version>+1.21.1.jar` into the `mods` folder of the **client**. It is not needed on the server.
3. Optional: install any of the mods listed under [Mod compatibility](#mod-compatibility); Hudscope picks them up automatically.

<!-- Table with tested versions will be added later. -->

## What it does

Planned building blocks (none of this is in the current version yet):

- **Health orb** (left, *planned*): fill by health, a golden layer for absorption, the value in the middle. Hunger as a ring in a groove of the orb frame, saturation as a thin inner ring.
- **Mana orb** (right, *planned*): mana from a mana mod. The ring on its frame shows air under water and stamina otherwise; it turns red while exhausted.
- **Orb effects** (*planned*): a wave on the surface, rising bubbles, a smooth slosh to the new level, a short trail after damage or spending mana, color changes for poison, wither and freezing, and a pulse at low health.
- **Belt** (*planned*): nine skill slots above the nine hotbar slots (the skill above slot N uses key N), the XP bar between them, the offhand slot, armor and armor toughness on the upper left, the level medallion on the upper right.
- **Above the belt** (*planned*): combat roll charges on the left, a cast bar in the middle while casting, and the current class resource on the right while it has stacks.
- **Status effects** (*planned*): beneficial effects above the health orb, harmful ones above the mana orb, four per row and up to three rows, each with a remaining time bar. The vanilla effect box in the top right corner is hidden.
- **Without the other mods** (*planned*): without a mana mod the right orb becomes a hunger orb; without Spell Engine there is no skill row and the belt gets lower.

## Configuration

<!-- Will be added later. -->

There is no config yet.

## Data-driven customization

<!-- Will be added later (planned: the list of class resources, i.e. effect id, max stacks and color, is editable in the config). -->

Nothing yet.

## Mod compatibility

All integrations are planned and optional. Hudscope is built against them as compile-only dependencies and never ships any of them.

| Mod | What Hudscope takes over (planned) |
|---|---|
| Spell Engine | Skill slots, cooldowns and the cast bar; hides Spell Engine's own spell hotbar and cast bar |
| RunelessRPG | Mana orb, mana debt, blinking when mana runs short; RunelessRPG hands its mana bar over to Hudscope |
| AppleSkin | Saturation ring and the preview while eating |
| Combat Roll | Roll charges; hides Combat Roll's own HUD |
| Paraglider | Stamina in the right ring; hides the stamina wheel at the crosshair |
| Class mods (Wizards, Berserker, Forcemaster, Rogues, Stormcaller) | Class resources such as Arcane Charge or Rage, read from their status effects |

<!-- Tested versions, more integrations and notes on other HUD mods will be added later. -->

## Project layout

The project uses the MultiLoader layout: shared code in `common`, loader-specific code in one module per loader. For now there is only a NeoForge module; a Fabric module can be added later.

| Module | Content |
|---|---|
| `common` | Shared code and all resources (assets, language files). Compiles against vanilla Minecraft only, no loader classes. `platform/` holds the service interfaces for everything that differs between loaders |
| `neoforge` | The `@Mod` entry points (`HudscopeNeoForge`, `HudscopeNeoForgeClient`), the NeoForge implementations of the services and `neoforge.mods.toml` |
| `buildSrc` | Shared Gradle setup of the modules (`multiloader-common`, `multiloader-loader`) |

## Development

Requires Java 21. Gradle 9.2.1 (wrapper), ModDevGradle, NeoForge 21.1.

- Optional mods will be compiled against from the Modrinth Maven (`maven.modrinth:*`), so no local jars are needed to build.
- For the dev runs, every jar in `libs/test/` (git-ignored) is added via `localRuntime`. Put the mod jars you want to test with there.

```
./gradlew build                  # jar in neoforge/build/libs (hudscope-neoforge-<version>+1.21.1.jar)
./gradlew :neoforge:runClient    # dev client (game directory run/)
./gradlew :neoforge:runServer    # dev dedicated server (game directory run/, accept the EULA in run/eula.txt)
```

<!-- Testing steps will be added later. -->

## License and credits

MIT, see [LICENSE](LICENSE).

- The project is based on the [MultiLoader Template](https://github.com/jaredlll08/MultiLoader-Template) by Jared (CC0-1.0).
- Hudscope is not affiliated with any of the mods it integrates with.
- Bug reports and suggestions: [issue tracker](https://github.com/Drehverschluss/Hudscope/issues).
