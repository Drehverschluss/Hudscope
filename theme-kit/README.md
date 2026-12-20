# Hudscope theme kit

Everything you need to make your own Hudscope theme in a resource pack. How it works, step by step: [Creating a theme](https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme).

| What | Download |
|---|---|
| `templates/`: every graphic of a theme as a 1:1 template (the pixel-art version of the theme Forge at the size of its place), a guide layer for each, an overview of all parts in 4x, the orb frame with its groove angles and the edges for frames in a higher resolution in 8x, a picture that explains offsets and a `theme.json` with the default values | [Hudscope-Theme-Templates.zip](Hudscope-Theme-Templates.zip) |
| `example-pack/Hudscope Example Theme/`: a resource pack with its own theme "Verdigris (Example)" and one replaced graphic of Forge | [Hudscope-Example-Theme.zip](Hudscope-Example-Theme.zip) (put it into your `resourcepacks` folder) |
| `steampunk/`: the resource pack "Hudscope Steampunk Theme" 1.1.0, a complete theme in high resolution and as pixel art, with animations. Needs Hudscope 0.5.0 | [Hudscope-Steampunk-Theme.zip](Hudscope-Steampunk-Theme.zip) (put it into your `resourcepacks` folder) |

**Where to start:** the example pack is small and easy to read, with 1:1 pictures and few files. Steampunk shows everything a theme can do: steam, turning gears and lanterns that follow the player, a gauge for the body temperature of Cold Sweat, a right orb frame of its own, pictures in high resolution and Cold Sweat overlays. It is explained file by file on the wiki: [Example: Steampunk](https://github.com/Drehverschluss/Hudscope/wiki/Example-Steampunk).

Steampunk is under the MIT license too. Its design is by The Floofy Poofy, who designed the look it is based on and allowed me to use it.

The templates and the example pack are made from the pixel-art Forge of Hudscope and are under the MIT license like the rest of this repository: use them for your own themes as you like.

## Higher resolution (since Hudscope 0.4.0)

A picture may have more pixels than its place: at scale 4, 4 x 4 pixels of the picture make one GUI pixel, so the picture is four times as wide and as high as its 1:1 template (a belt of 332 x 67 becomes 1328 x 268). Give it a file `<picture>.png.mcmeta` next to it in the same resource pack:

```json
{ "hudscope": { "scale": 4 } }
```

Offsets, places and all checks stay in GUI pixels. Ring and fill of the level medallion stay at scale 1. An orb frame may also name the angles where ornaments cover its groove on purpose (`"grooveCovered"`). Hudscope 0.3.1 and older does not know the `.png.mcmeta` and draws such pictures far too large, so say in your pack that it needs Hudscope 0.4.0 or later. Everything about it: [Creating a theme, Higher resolution](https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme#higher-resolution-since-040).

**Orb frames in a higher resolution (since Hudscope 0.4.1):** cut the glass and the groove as smooth circles, not in steps. Good radii from the middle of the orb, in GUI pixels: glass 27.5, groove 31.5 to 35.5. Only the core must be fully transparent (glass up to 27, groove 32 to 35). Keep the frame fully opaque right next to the holes (from the glass out to the groove, and outside the groove out to 37.2): then the liquid and the bars reach a little under the frame, and the edge you see is the one of your picture. `/hudscope themes` tells you whether it worked ("edges: ..."). The circles are in `Hudscope-Orb-Frame-Angles.png`, and `orb_frame_guides_x4.png` is a guide layer for a frame at scale 4 (324 x 324).

The templates and the example pack stay at 1:1.

## A sprite of the game as the armor shield (since Hudscope 0.4.1)

Instead of `armor_shield.png` and `armor_shield_tough.png` a theme can name a GUI sprite of the game, a mod or a resource pack in its `theme.json`. The built-in Vanilla themes do that:

```json
"sprites": {
  "armor_shield": { "sprite": "minecraft:hud/armor_full", "width": 27, "height": 27, "x": -1, "y": 1, "toughTint": "#6B666F" }
}
```

The sprite is read from the installed game, so nothing of it is in your pack. All rules: [Creating a theme, sprites](https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme#sprites-since-041).

## Layers, overhang in front and animations (since Hudscope 0.5.0)

Three optional keys of the `theme.json`; the `format` stays 1:

```json
"layers": { "leftOrb": -10, "rightOrb": -10 },
"overhangFront": ["xp_divider"],
"animations": [
  { "file": "steam", "on": "orb_frame", "x": 20, "y": -44, "frames": 16, "time": 1600 }
]
```

- `layers`: which part of the HUD lies in front of which. The belt is at 0, so here the orbs lie behind its ends. The player can change it in the layout editor. [Layers](https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme#layers-since-050)
- `overhangFront`: what the XP divider or the selection has beyond its place lies in front of the skill frames instead of behind them.
- `animations`: strips of pictures and pulsing lights on the belt, the orb frames and the XP divider. They can follow the movement of the player or show a value such as health or temperature. [Animations](https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme#animations-since-050)

Hudscope 0.4.1 and older warns about these keys and draws the theme without them, so say in your pack that it needs Hudscope 0.5.0 or later.

## The built-in HD themes

The seven themes by The Floofy Poofy (Nether Fortress, Archwood, Arcane Purple-Gold, Deepslate with Diamond, Deepslate with Ores, Geode, End) are built in at scale 4 since Hudscope 0.4.0, Forge since 0.4.1. The templates are the 1:1 Forge of the pixel look, with its groove from 55 to 175 degrees. If your pack replaces pictures of a built-in theme:

- A `.png.mcmeta` only counts from the pack of its picture or a pack above it. A 1:1 picture in your pack without one is drawn at scale 1, although the built-in picture is HD; an HD picture needs its own `.png.mcmeta`.
- The grooves of the built-in themes are longer than 55 to 175 degrees (Forge 46.7 to 177.9). If you replace only the orb frame, also put a copy of the `theme.json` of that theme with the `groove` of your frame into your pack (for the template frame `"groove": { "from": 55, "to": 175 }`). Otherwise your frame covers the ends of the groove, and Hudscope uses the built-in frame with a warning.
- A theme of your own that leaves parts out gets them from Forge, in high resolution. For the pixel look add the templates of these parts to your theme.
- In the seven themes by The Floofy Poofy two groups have pictures larger than their places (with a rim around them): the shield with its toughness is 28 x 33 GUI pixels, the level medallion with its ring and fills 30 x 30 (Archwood 34 x 34). The pictures of a group must have the same size and offset, so replace each group as a whole.
- The pixel-art versions of all ten themes are the built-in resource pack "Hudscope Pixel Themes" (in the mod, `resourcepacks/hudscope_pixel_themes/`): it replaces these pictures with 1:1 ones.
