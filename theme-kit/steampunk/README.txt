Hudscope Steampunk Theme 1.1.0
==============================

A steampunk theme for the mod Hudscope - Combined RPG HUD: brass orb frames with chimneys, rising steam, turning gears, flickering lanterns and a gauge that shows your body temperature, a belt of copper pipes and gears, a riveted shield and medallion, and Cold Sweat frost, soot and lava made for it. The pack has two themes:

  Steampunk           hudscope_steampunk:steampunk         in high resolution
  Steampunk (Pixel)   hudscope_steampunk:steampunk_pixel   the same look as pixel art

Needs Hudscope 0.5.0 or later (Minecraft 1.21.1, NeoForge).

How to use it
-------------
1. Put the ZIP file into the folder "resourcepacks" of your game.
2. Options > Resource Packs: turn on "Hudscope Steampunk Theme".
3. Open the settings of Hudscope (Mods > Hudscope > Config, or the command /hudscope config). In the section "Theme" click the button of "Theme" until it shows "Steampunk" or "Steampunk (Pixel)", then click "Done". Or set it in config/hudscope/client.json:
     "theme": { "default": "hudscope_steampunk:steampunk" }

Only in one dimension
---------------------
Keep your normal theme, turn on "Theme by Dimension" in the same section and add a pair to "Themes of Dimensions", for example
  minecraft:the_nether = hudscope_steampunk:steampunk
Dimensions of other mods work the same way.

Gears, steam and lanterns
-------------------------
Gears and steam follow you: calm while you stand, faster while you walk, fastest while you sprint. If you do not want anything to move, turn off "Animations" in the same section. Gears and steam then stand still and the lanterns burn steadily; only the needle of the gauge still follows your temperature.

The gauge (needs the mod Cold Sweat)
------------------------------------
The gauge at the health orb shows your body temperature from -150 to +150: the needle points up at 0, to the left (blue) when you get cold and to the right (red) when you get hot. The thick marks stand at 50, 100 and 150. From 100 on, where cold and heat hurt, the needle trembles. Without Cold Sweat it stays in the middle. The temperature display of Hudscope shows the same; if you do not need both, hide it in the layout editor (/hudscope layout).

"/hudscope themes" lists every loaded theme and tells you if something is wrong.

New in 1.1.0
------------
- The steam rises out of both chimneys, and the lanterns flicker calmly.
- The blue glass tubes at both ends of the belt slowly glow brighter and darker.
- All gears turn, the ones that mesh in opposite directions. Their speed and the speed of the steam follow your movement.
- The gauge at the health orb shows your body temperature (Cold Sweat).
- The frames of the skill slots are closed at the bottom. The gear between the two rows now lies in front of them.

Credits
-------
Theme design: The Floofy Poofy designed the look this theme is based on and allowed me to use it.

License: MIT, like the theme kit of Hudscope. Use the files for your own themes as you like.

Hudscope and this pack are made by Drehverschluss.
https://github.com/Drehverschluss/Hudscope
