# Credits

## Hudscope

Hudscope by Drehverschluss, licensed under the [MIT License](LICENSE). The license text is also in the root of the mod jar.

## Theme designs

Theme designs: [The Floofy Poofy](https://www.curseforge.com/members/thefloofypoofy/projects) designed the looks the themes are based on and allowed me to use them.

The themes Nether Fortress, Archwood, Arcane Purple-Gold, Deepslate with Diamond, Deepslate with Ores, Geode and End are made from these designs, in two versions, and the permission covers both:

- **Built in, in high resolution:** I brought the belts and orb frames of the original pictures to Hudscope's layout in four times the resolution. The shield and medallion of Archwood come from its sheet of parts; the other six themes have a shield in the shape of the Archwood one in their colors and a medallion made from their orb frame.
- **Pixel art, in the built-in resource pack "Hudscope Pixel Themes":** the same belts and orb frames at one texture pixel per GUI pixel, with a shield and a medallion in the shapes of Forge in their colors.

For both I made the parts the designs did not have (slots, frames, cast bar, dividers) and the Cold Sweat overlays in their colors and shapes. For Archwood, The Floofy Poofy also drew a sheet of parts; the selection frame, the wreath of the level medallion and the cast bar come from it.

The Steampunk theme in `theme-kit/steampunk/` (the resource pack "Hudscope Steampunk Theme", not in the mod jar) is based on one of these designs too, in high resolution and as pixel art. It is under the MIT license like the rest of the repository.

## Assets

- The textures of the theme Forge (orb frame, belt, slots, shield, medallion, cast bar, effect frame, the frost, icicles, soot and glow on the frames and the belt), in high resolution and as pixel art, and the mod logo were made for Hudscope. The frame and magnifying glass of the logo are the same as in the logos of my mods Perilscope, Gearscope, Packscope and Statscope, so they belong together.
- The pictures of the themes Vanilla and Vanilla (Riveted) were made for Hudscope, in the look of the normal Minecraft interface. Their armor icon is the one of the installed game (or of a resource pack that changes it), drawn at runtime like the roll arrows of Combat Roll. Nothing by Mojang is part of Hudscope.
- The icon of the built-in resource pack "Hudscope Pixel Themes" is made from the mod logo.
- The templates and the example resource pack "Hudscope Example Theme" in `theme-kit/` are made from the pixel-art version of the theme Forge and are under the MIT license like the rest of the repository.
- The small numbers and key names are drawn with a pixel font in Hudscope's own code.
- Hudscope ships no textures, fonts, sounds or other files of other mods, resource packs or games. Icons of spells, effects and items come from the game and the installed mods at runtime.

## Combat Roll textures

The roll arrows and the key cap above them are drawn at runtime from the textures of the installed [Combat Roll](https://www.curseforge.com/minecraft/mc-mods/combat-roll) by Daedelus (GPL-3.0). These textures are not in the Hudscope jar; without Combat Roll there are no arrows.

## Cold Sweat textures

The temperature readout draws the body temperature icon and the world temperature frame at runtime from the textures of the installed [Cold Sweat](https://www.curseforge.com/minecraft/mc-mods/cold-sweat) by iMikul, chubbymomo and skinnymomo (GPL-3). These textures are not in the Hudscope jar; without Cold Sweat there is no readout.

## Inspiration

The layout with a health orb, a mana orb and a belt between them is inspired by the HUD of the Diablo games (Blizzard Entertainment). Only the idea of the layout is used: no logos, fonts or graphics of these games. Hudscope is not made by or affiliated with Blizzard Entertainment. Diablo is a trademark of Blizzard Entertainment, Inc.; all trademarks belong to their owners.

## Mods Hudscope works with (not bundled)

All of them are optional. Hudscope is compiled against some of them (`compileOnly`, from public Maven repositories) and only touches them when they are installed; Combat Roll, JourneyMap and RarityCore are used by reflection. No code of these mods is copied or bundled, and Hudscope is not made by or affiliated with their authors.

| Mod | Author | License (from the jar) | What Hudscope reads |
|---|---|---|---|
| Spell Engine | Daedelus | GPL-3.0 | spell hotbar, keys, cooldowns, cast progress, messages; the keys of Hudscope cast through it |
| Spell Power | Daedelus | GPL-3.0 | color of the spell schools |
| Iron's Spells 'n Spellbooks | Iron431, Lab3 | All Rights Reserved | spells, their icons at runtime, cooldowns, cast progress, mana; the keys of Hudscope cast through it |
| RunelessRPG | Drehverschluss | MIT | mana, mana debt, "not enough mana" |
| Combat Roll | Daedelus | GPL-3.0 | roll charges, key, display settings; arrow and key cap textures at runtime |
| Paraglider | Tictim | GPL-3.0 | stamina |
| Icarus | Cammie, Up | Icarus license (`LICENSE_icarus.md` in its jar) | stamina of the wings |
| AppleSkin | squeek | The Unlicense | food values and health of the food in your hand, its display switches |
| Artifacts | ochotonida | MIT | worn artifacts on cooldown |
| Cold Sweat | iMikul, chubbymomo, skinnymomo | GPL-3 | body and world temperature, frozen health, strength of the heat haze, thermometer, cold and heat damage, its HUD switches; icon textures at runtime |
| JourneyMap | Techbrew, Mysticdrew | All Rights Reserved | position of the minimap |
| RarityCore | Yanbwe | GPL-3.0 | nothing; its own code draws the rarity backgrounds in the size of the hotbar slots |
| Farmer's Delight | vectorwing | MIT | nothing; its overlays are hidden (layer ids) |
| More RPG Library | Fichte | MIT | the effect Fatal Poison (effect id) |
| Wizards, Rogues & Warriors, Paladins & Priests | Daedelus | All Rights Reserved | class resources (effect ids) |
| Berserker, Forcemaster | Fichte | All Rights Reserved | class resources (effect ids) |
| Stormcaller | Drehverschluss | MIT | class resource (effect id) |
| Curios API | C4 | LGPL-3.0-or-later | nothing directly; Spell Engine and Artifacts use its slots |

## Mods Hudscope can replace

- **Miki's Fantasy HUD** by Miki (All Rights Reserved): another HUD for the same bars. If both are installed, its HUD is hidden while Hudscope's is on (layer id).
- **Inventory HUD+** by DmitryLovin (All Rights Reserved): its effect display is hidden while Hudscope's HUD is on (layer id).

Nothing of these mods is used in Hudscope: no code, no textures and no layouts.

## Project template

The project is based on the [MultiLoader Template](https://github.com/jaredlll08/MultiLoader-Template) by Jared (CC0-1.0).

## License

Hudscope is licensed under the [MIT License](LICENSE).
