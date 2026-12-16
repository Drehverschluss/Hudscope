# Hudscope theme kit

Everything you need to make your own Hudscope theme in a resource pack. How it works, step by step: [Creating a theme](https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme).

| What | Download |
|---|---|
| `templates/`: every graphic of a theme as a 1:1 template (the theme Forge at the size of its place), a guide layer for each, an overview of all parts in 4x, the orb frame with its groove angles in 8x and a picture that explains offsets | [Hudscope-Theme-Templates.zip](Hudscope-Theme-Templates.zip) |
| `example-pack/Hudscope Example Theme/`: a resource pack with its own theme "Verdigris (Example)" and one replaced graphic of Forge | [Hudscope-Example-Theme.zip](Hudscope-Example-Theme.zip) (put it into your `resourcepacks` folder) |

The templates and the example pack are made from the theme Forge of Hudscope and are under the MIT license like the rest of this repository: use them for your own themes as you like.

## Higher resolution (since Hudscope 0.4.0)

A picture may have more pixels than its place: at scale 4, 4 x 4 pixels of the picture make one GUI pixel, so the picture is four times as wide and as high as its 1:1 template (a belt of 332 x 67 becomes 1328 x 268). Give it a file `<picture>.png.mcmeta` next to it in the same resource pack:

```json
{ "hudscope": { "scale": 4 } }
```

Offsets, places and all checks stay in GUI pixels; cut the glass and the groove of an orb frame as a stair of whole GUI pixels. Ring and fill of the level medallion stay at scale 1. An orb frame may also name the angles where ornaments cover its groove on purpose (`"grooveCovered"`). Hudscope 0.3.1 and older does not know the `.png.mcmeta` and draws such pictures far too large, so say in your pack that it needs Hudscope 0.4.0 or later. Everything about it: [Creating a theme, Higher resolution](https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme#higher-resolution-since-040).

The templates and the example pack stay at 1:1.
