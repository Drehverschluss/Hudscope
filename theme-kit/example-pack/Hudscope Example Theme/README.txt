Hudscope Example Theme
======================

An example resource pack for Hudscope (Minecraft 1.21.1). It shows the two ways a resource pack can change the look of the HUD:

1. A theme of its own: "Verdigris (Example)", id hudscope_example:verdigris
   Folder: assets/hudscope_example/hudscope_themes/verdigris/
   - theme.json: name, author, offsets, groove, colors and fallback
   - belt.png and belt_flat.png with two crowns 8 px above the belt (offset "belt": y -8)
   - orb_frame.png with a finial 6 px above the frame (offset "orbFrame": y -6), the right orb is mirrored
   - castbar.png with a crown and horns, xp_divider_engraved.png with a larger diamond, armor_shield.png and armor_shield_tough.png with a gem
     (larger than their places, see "offsets")
   - every other graphic comes from the fallback theme hudscope:forge
   - no Cold Sweat overlays: they are optional, the frames and the belt then show no frost or soot

2. One graphic of a built-in theme replaced: assets/hudscope/hudscope_themes/forge/hotbar_selection.png
   The selection frame of Forge (and of every theme that takes it from Forge) is silver.

How to use it
-------------
1. Put the zip (or this folder) into the resourcepacks folder of your Minecraft instance.
2. Options > Resource Packs: move "Hudscope Example Theme" to the right (selected) side and click Done.
3. Choose the theme in "Hudscope Settings" (Mods > Hudscope > Config, the command /hudscope config, or the key "Open settings" if you
   gave it one): in the section "Theme", click the button of "Theme" until it shows "Verdigris (Example)", then click "Done".
   Or set it in config/hudscope/client.json:
     "theme": { "default": "hudscope_example:verdigris" }
4. A theme for one dimension only: add a pair to "Themes of Dimensions" (Tab completes dimensions and themes), for example
     minecraft:the_end = hudscope_example:verdigris
   "Theme by Dimension" must be on. Dimensions of other mods work the same way.
5. /hudscope themes lists every theme with the warnings of the last load. This pack loads without any.

Change a picture, press F3+T, and you see it at once.

Making your own theme: https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme
The graphics of this pack are made from the theme Forge of Hudscope (MIT license); use them for your own themes as you like.
