# Changelog

## 0.6.0 – One editor for the whole screen, Skill Book and one HUD for a server (2026-12-30)

**Layout editor**

- Every part of the HUD can have its own size now, from 50 to 200%. In the layout editor, drag a corner of the selected part, turn the mouse wheel over it, press + and -, or use the new line "Size" in its right-click menu. The size stands behind the name of the part. Undo, Reset Part, Reset All and Cancel take it back like a move. Without sizes the HUD looks the same as before.
- Attached parts grow with the part they are attached to: a larger belt also makes the orbs, the shield and the cast bar larger. Detach a part to keep its size.
- The editor goes in steps of 5% and also snaps to the sizes at which the pixel art stays sharp on your screen, for example 133% at GUI scale 3. Hold Shift while you drag a corner or turn the wheel for steps of 1% without snapping.
- The editor shows the largest size that fits on the screen and snaps there. You can go beyond it, then the part says that it sticks out of the screen.
- If the screen gets too small for your sizes, for example in a smaller window, only what is larger than 100% shrinks until the HUD fits. Your sizes are kept and come back with the larger window.
- Temperature and artifacts on the left and class resources on the right make room next to a larger cast bar: they move outward up to the orb and stand above the cast bar if there is not enough room. If you moved them yourself, they stay where you put them.
- Effects next to an orb stand above it if a larger HUD leaves no room beside it.
- Fixed: a detached part is no longer attached again when you slowly drag it away from its place on the belt.
- Fixed: Undo takes back the whole drag, also when you drag a part slowly away from its place.
- In `client.json` the size is the new entry `scale` of a part in the section `layout` (0.5 to 2). `overflow` is set if you went beyond the largest size that fits.

**Displays of the game and other mods**

- The layout editor can now also move, size and hide what the game and other mods show on the screen, for example titles, boss bars, the scoreboard, Traveler's Titles, Better Party or Loot Journal. No support for the single mod is needed. Hudscope leaves alone what you do not change.
- The new button "Other Mods" in the editor opens a list by mod with a search. What you tick there gets a frame in the editor, and changed displays are always there. You can also hide them and put them back in the list.
- They work like the parts of Hudscope: drag, snap, arrow keys, corners, mouse wheel, + and -, right-click menu, undo and cancel. The size goes from 50 to 200% on top of the size the mod itself uses.
- With "Example Data" on, displays of the game that have nothing to show (boss bars, titles, scoreboard, messages above the hotbar, name of the held item, subtitles for sounds) show an example in the editor. The game draws it itself, so it looks as it will later, also with the frames of Enhanced Boss Bars. A real boss or title always comes first.
- Displays of other mods that are not there right now are shown pale, as they looked when they were seen last, also after a restart. The pictures are in `config/hudscope/seen_layers` and may be deleted.
- With the examples off, or if nobody has seen a display yet, it has a box at its place. If its mod shows it at several places, the box is around all of them and they move together. One that nobody has seen yet waits in the middle, and you can already move it.
- A moved display keeps its distance to its new corner in every window and GUI scale. If it grows over the edge of the screen, for example a scoreboard with a long line, it is pushed back in for as long as it needs that.
- "Reset All" asks whether the displays of other mods should go back too.
- Displays of mods that draw outside of the HUD layers cannot be moved. For JourneyMap and Jade the list says so; both have settings for their place.
- The list `hiddenLayers` in `client.json` now also hides the boss bars of Enhanced Boss Bars. What you change in the editor is in the new entry `layout` of the section `layers`, so modpacks can ship it. Entries of missing mods stay.

**Servers can set the HUD**

- If Hudscope is also installed on a dedicated server, the server can set the HUD for all its players. **If an operator changes it there, it changes for everyone on that server.** Installed alone it changes nothing: everything is up to the players until an operator locks something. Servers still do not need Hudscope, and nobody is kept from joining, with or without it or with an older version.
- A server can set three things, each on its own: the layout with all sizes, the displays of other mods, and the theme. What it does not set stays with the player. Keys, the skill book and whether the skill bars 2 and 3 are shown always belong to the player.
- Your own settings are never touched. They are back as soon as you leave the server, also after a kick or a crash, and only they are saved.
- For operators (permission level 3): `/hudscope server adopt` takes your layout for all players and asks before it does, `lock` and `unlock` with `layout`, `displays`, `theme` or `all`, `reload` and `status`. Every change reaches all players at once, and you see how many got it. The console can do all of it except `adopt`.
- In the layout editor an operator has the new button "For All Players". While the server sets the layout, operators work on a draft that only they see. If they close the editor with a changed draft, it asks whether to give it to everyone, discard it or keep editing.
- What a server sets is grey in the config screen and the skill book, with the reason in the tooltip, and the layout editor says so. If only a part is set, the rest can still be changed.
- If a player does not have the theme of the server, the HUD shows Forge. Displays of mods a player does not have are skipped.
- The settings of the server are in `config/hudscope/server.json` on the server. If the file is broken, nothing is locked, and the log says so.
- This makes the HUD the same for everyone, it is no protection against changed clients. Single player worlds and LAN are not affected.

**Names and buttons in the layout editor**

- While a part is selected, only its name is shown and the frames of the others are pale, so you can see where you put it. The name of another part appears under the mouse. A click beside everything brings all names back.
- The buttons and hints at the top are gone while you drag or size something with the mouse. Tab hides and shows them, so you can also reach what is below them.

**Iron's Spells 'n Spellbooks**

- The spells of Iron's Spells 'n Spellbooks (3.16.4 or newer) are now in the skill row of the belt, with their icon, cooldown and key. The color of the frame shows where a spell comes from: spell book, weapon, jewelry or armor, the same as for Spell Engine. The mod stays optional.
- The spell that is selected in Iron's Spells has a golden edge. Its slot shows the key that casts the selected spell; spells with a quick cast key show that one. You cast with the keys of Iron's Spells as before.
- Spells that can be cast several times in a row show the casts that are left as a small number in the corner of the slot.
- The cast bar also shows the casts of Iron's Spells, in the color of the school. If you cast with Iron's Spells and Spell Engine at the same time, it shows the spell you started last, and the other one again when that one ends.
- Without RunelessRPG the right orb shows the mana of Iron's Spells. With RunelessRPG it shows the mana of RunelessRPG, and the mana bar of Iron's Spells stays, unless my RunelessRPG Mana Bridge makes both mods share one mana.
- Hudscope hides the spell bar, mana bar and cast bar of Iron's Spells only while it shows the same itself. The bar for repeated casts, the spell wheel and everything else of Iron's Spells stay. If all nine slots are taken by Spell Engine, the spell bar of Iron's Spells stays too.
- With Iron's Spells but without Spell Engine the belt is flat until you have your first spell. Then the skill row stays until you leave the world, so the belt does not jump when you change your weapon.
- If a spell of an addon cannot be read, only this spell is left out, with one line in the log.

**Skill Book**

- A new screen in the look of an open book, where you decide which spell is in which slot. Open it with `/hudscope skills`, with the button "Skill Book" in the layout editor, or with a key of its own (unbound by default).
- On the left are the spells you have right now, with a bookmark for each spell mod and a search, sorted by where they come from: spell book, weapon, jewelry, armor. On the right are all three skill bars. Drag a spell into a slot, two spells change places; Shift+click takes the first free slot. All other spells stay where they are. Right-click a slot to hide its spell, and right-click it in the list to show it again. "Automatic" fills the slots in the usual order again.
- For the selected spell the book shows what its mod says about it, for example damage, mana cost, cooldown and range, with the equipment you wear right now. The whole text of the mod is in the tooltip.
- Give a slot a key: move the mouse over it and press the key, also with Shift, Ctrl or Alt, or the middle or a side mouse button. Delete takes the key away. It is the same key as in the controls of the game. Over a spell in the list, the key belongs to the spell itself, wherever it is.
- If the key also does something else, the book says so at once, with the name and category of everything else on it, and the slot stays red. The keys of the hotbar are only mentioned: what is in the slot goes first. The key is set all the same, and Hudscope never changes the keys of other mods.
- Every continuous spell of Iron's Spells has a small sign at its slot: H runs while you hold the key, 1X starts with one press and ends with the next one. For the channelled spells of Spell Engine, its own option for that also works with the keys of Hudscope.
- The bookmark "Controls" lists everything in the controls of the game, by category and with a search, for example opening your backpack or the map. Drag it into a slot, and choose any item as its sign.
- The book shows how many spells have no visible slot, has the three states of the skill bars, and switches between shared keys and one set each. Everything is in effect at once and saved when you close the book; "Cancel" puts everything back.

**Skill slots**

- When you change your weapon, its spell is gone from the belt at once. Before, it stood there for a moment with a grey frame and a wrong key.
- Without any settings the spells of Spell Engine come first, in the same order as before, then the ones of Iron's Spells.
- Two more skill bars with nine slots each ("Skill Bar 2" and "Skill Bar 3" in the layout editor). By default they are automatic: a bar appears as soon as something is in it and is gone as soon as it is empty. You can also switch each of them on or off for good, in the skill book or in the right-click menu of the layout editor. A bar stands right above the skill row, and the cast bar with everything beside it, the messages and the item name move up for it. Put it anywhere else, change its size, or turn it upright; everything else stays where it was then. A bar that is shown always has all nine slots, also empty ones. Switch it on for good if nothing should move when you change your weapon.
- Spells fill bar 1, then 2, then 3, also a bar that is switched off.
- 27 keys for the slots and a key "Next skill bar" in the controls of the game, all unbound by default. Combinations like Shift+1 and mouse buttons work. Without them everything works with the keys of the spell mods as before.
- Two ways to use the keys (option "Keys of the Bars"): *Shared* (default), the nine keys of bar 1 cast from the bar in the belt, and "Next skill bar" brings the next bar with something in it into the belt. If the bar in the belt gets empty, for example because you put your weapon away, the next one comes by itself, and the first one comes back as soon as it has something in it again. If you changed the bar yourself in between, your choice stays. *One Set Each*, every bar has its own nine keys and stays where it is.
- Continuous spells of Iron's Spells run while you hold a key of Hudscope. In the skill book you choose for each of them whether one press starts it and the next one ends it instead.
- If you select a spell of Iron's Spells with the mouse wheel and it is in another bar, that bar comes into the belt. If the selected spell is nowhere to be seen, the spell bar of Iron's Spells stays visible.
- Everything in the controls of the game can be in a slot too, for example opening your backpack or the map, also if it has no key. You put it there in the skill book. Functions of mods that look at the keyboard itself do not react.
- New option "One Spell at a Time" (off by default): while a spell of one mod is being cast, the keys of Hudscope start none of another mod.
- New option "Skill Book" (on by default). Off: there is no skill book, and the spells fill the belt by themselves, without extra bars, keys and places of your own. What you set is kept.
- For theme authors: the new color `skillBarFill` is the ground of the slots in the extra bars, and `layers` knows `skillBar2` and `skillBar3`.
- What you set in the skill book is in the new file `config/hudscope/skills.json`, so modpacks can ship it. Two spells may have the same slot if you never have them at the same time, for example the spells of a staff and a bow. If you have both, the one you put there last gets the slot and the other one moves to a free slot. Spells without a place fill the free slots by themselves.

## 0.5.0 – Layers, animated themes and roll charges in the layout editor (2026-12-20)

**Layout editor**

- The roll charges of Combat Roll are now a part of their own in the layout editor ("Roll Charges"): move them within the belt, detach them and put them anywhere on the screen, for example below the crosshair, or hide them. Detached, the key for rolling always stands above the arrows, also with the flat belt. Without Combat Roll the editor shows the frame of the part with the hint "needs Combat Roll". The default layout looks the same as before.
- What is around the roll charges makes room only where it has to: the item name and the action bar stay where they are and only move above the roll charges if they would lie on them. The attack indicator (video setting *Hotbar*) only leaves the belt while the roll charges cover its place; if you move them away or hide them, it stands in the right column of the belt again, as without Combat Roll. With the flat belt, the class resources use the free room up to the end of the belt once the roll charges are moved or hidden.
- Layers: you decide which part of the HUD lies in front of which, for example the shield half behind the belt. In the layout editor, right click a part and choose "Bring forward" or "Send backward", or press Page Up and Page Down; each step goes past the next part that lies on it. Behind the name of the part stands its layer, and Reset Part, Reset All and Undo take it back. Without layers the HUD looks the same as before.
- The belt never covers the armor, the level and the numbers of the orbs, and a part over the hotbar now lies in front of the items instead of behind them.
- A right click in the selected part now always opens its menu, also where a smaller part lies on it.
- In `client.json` the layer is the new entry `layer` of a part in the section `layout` (-1000 to 1000, higher is further in front, the belt is at 0).

**Animated themes**

- A theme can now have parts that move: steam out of a chimney, the light of a lantern, turning gears, the needle of a gauge. They can follow the game, for example run faster while you sprint. The built-in themes look the same as before, they have no animations yet.
- The new option `theme.animations` (config screen, section Theme, "Animations") lets them stand still; it is on by default. A gauge still follows its value.
- New example theme: Steampunk, a resource pack with two themes, in high resolution and as pixel art. Its steam and its gears follow your movement, its lanterns flicker, and a gauge shows your body temperature (Cold Sweat). It is not in the mod: the ZIP and all its files are in `theme-kit/` of the repository, under the MIT license. It needs Hudscope 0.5.0. Theme design by The Floofy Poofy.

**For theme makers** (the `format` stays 1)

- New optional entry `layers` in the `theme.json`, for example `"layers": { "shield": -10 }`; the layers of the player go first.
- New optional entry `overhangFront`: `"overhangFront": ["xp_divider"]` draws what the divider has beyond its place in front of the skill frames instead of behind them (a gear or a gem between two skills), still behind cooldowns, keys and items. `hotbar_selection` works the same way.
- New optional entry `animations`: a strip of pictures (`frames`, one below the other) or one picture whose opacity changes (`pulse`: `wave` or `flicker`, with `from` and `to`) on `belt`, `belt_flat`, `orb_frame`, the right orb frame of the theme or the XP divider (`xp_divider_engraved`, `xp_divider_bronze`, `xp_divider_plain`), for example `{ "file": "steam", "on": "orb_frame", "x": 20, "y": -44, "frames": 16, "time": 1600 }`. `start` delays an animation, `mirror` flips it and `reverse` lets a strip run backwards. Without a right frame of its own, the right orb shows the animations of the left one mirrored. Hudscope cuts a strip into single textures, so HD strips need no gaps between the pictures. One picture stays for at least 50 ms and a pulse takes at least 500 ms, so nothing flashes.
- `speed` lets an animation run faster or slower with the movement of the player: `{ "by": "movement", "still": 0.6, "sneak": 0.8, "walk": 1.0, "sprint": 2.0, "wobble": 0.2 }`, where `wobble` makes the speed calmly change by itself. `link` gives entries with the same name one clock, so gears that mesh stay together.
- `value` shows a value of the player instead of the time, for example the needle of a gauge: `{ "by": "temperature", "from": -150, "to": 150, "shake": { "below": -100, "above": 100 } }` picks the picture by the body temperature of Cold Sweat and lets it shake beyond a limit; `health`, `mana`, `hunger` and `air` (0 to 100) work the same way. If nothing delivers the value, the picture in the middle is shown.
- `/hudscope themes` lists the layers, the overhang in front and the animations of a theme. It warns about unknown names, wrong values and a part that a theme hides nearly whole behind the belt; an animation that is wrong is left out with a warning.

## 0.4.1 – Forge in HD, smooth edges and Vanilla themes (2026-12-18)

- Two new themes in the look of the normal Minecraft interface, for everyone who does not want a fantasy look: Vanilla (`hudscope:vanilla`) with smooth rings around the orbs and Vanilla (Riveted) (`hudscope:vanilla_riveted`) with four rivets on each ring. Light stone, slots like in the inventory, and only a narrow strip behind the slots instead of a belt across the whole HUD. Orb frames and level medallion are drawn at 4 times the resolution, the straight parts are pixel art, and both themes have their own Cold Sweat frost, soot and lava. Choose them in the config screen, section Theme.
- In the Vanilla themes your armor is shown by the armor icon of the game, with the number on it, and it gets darker from below with your armor toughness. The icon is read from the game, so a resource pack that changes it changes the HUD too.
- The theme Forge, the default look, is now built in at a higher resolution (4 times) like the other seven themes: belt, orb frames, shield and level medallion are drawn new and stay sharp at every GUI scale. Sizes and places are the same as before, and the small parts (slots, frames, selection, cast bar, dividers) stay pixel art.
- The pixel-art Forge of 0.4.0 is now part of the built-in resource pack "Hudscope Pixel Themes", so the pack gives the classic pixel look to all eight themes of 0.4.0. It also has pixel-art orb frames and medallions for the two Vanilla themes. Switch it on under Options > Resource Packs.
- The HD orb frames of the other seven built-in themes are cut anew: the glass is round and the groove smooth at the full resolution of the picture (no more stairs of GUI pixels). Ornaments over the groove stay whole and the bar runs on under them, claws and gems in the glass keep their own outline, and the groove ends right at the ornaments at both ends instead of at an end cap.
- The pixel-art orb frames of these seven themes are made from the new HD frames, so their ornaments over the groove are back.
- Under an HD orb frame that hides it, the liquid and the groove reach a little under the frame, so the frame draws the visible edge at its own resolution. The Cold Sweat overlays of the HD frames lie exactly on this new edge.
- New optional entry `sprites` in the `theme.json` for theme makers: a theme can show a GUI sprite of the game, a mod or a resource pack as its armor shield instead of pictures of its own, for example `"sprites": { "armor_shield": { "sprite": "minecraft:hud/armor_full", "width": 27, "height": 27, "x": -1, "y": 1, "toughTint": "#6B666F" } }`. `x`, `y` and `toughTint` (the color multiplied with the part that shows the toughness) may be left out. A picture in the theme goes first, and if the sprite is missing the shield comes from the fallback theme with a warning. `/hudscope themes` lists the sprites of a theme. The `format` stays 1.
- `/hudscope themes` lists the pictures of a higher resolution in one short line and shows for every HD orb frame how glass and groove meet it ("edges").
- Fixed: the check of HD orb frames now accepts a smooth cut. Only the core of glass and groove must be transparent, the outer half GUI pixel may be partly covered. HD frames made for 0.4.0 still load without a warning in themes of your own.
- Fixed: if a resource pack replaces a picture of Forge with one that cannot be used (broken, wrong size, glass or groove covered), the picture of the next resource pack below is used, in the end the built-in one, with a warning. Before, that part of the HUD was missing.
- The groove of the eight themes of 0.4.0 follows the new ends (for example Forge 46.7 to 177.9 instead of 55 to 175, Archwood 12.8 to 174 instead of 12 to 170).
- For resource packs that replace only the orb frame of a built-in theme: the grooves of the built-in themes are longer now. A frame cut for 0.4.0 covers the new ends, so it gets a warning and falls back to the built-in frame (in the seven other themes to the one of Forge). To keep your frame, add a copy of the `theme.json` of that theme with the old `groove` to your pack, for example 55 to 175 for Forge, or cut the frame for the new angles. Themes of your own with their own orb frame are not affected.
- For themes that take parts from Forge: these parts are HD now. For the pixel look add the 1:1 pictures from the theme templates to your theme, or switch on "Hudscope Pixel Themes".

## 0.4.0 – Layout editor and HD themes (2026-12-17)

- Layout editor: every part of the HUD can be moved, detached from the belt and (except the belt, the orbs and the cast bar) hidden. Open it with the "Edit Layout" button in the config screen, with /hudscope layout or with its own key (not bound by default). It shows the real HUD with example data over the darkened world, a frame with the name of every part and a line from an attached part to the point it hangs on.
- Dragging an attached part keeps it on its parent, and the parts attached to it come along. Right click opens a menu to detach or attach a part, reset it, and hide or show it. A part snaps to the edges and the middle of the screen, to the edges and middles of other parts, and to its home, which attaches it again. Hold Shift to place it freely. An optional grid of 2, 4 or 8 pixels, arrow keys for single pixels (Shift: 10), Undo with Ctrl+Z, Reset Part and Reset All.
- Hidden parts stay visible in the editor, faded, so they can be shown again. Parts of a mod that is missing are grey with a hint (for example "needs Cold Sweat"). In creative mode the orbs, the shield and the medallion are shown as frames, so they can still be placed.
- Dragging a block of effects frees it (effect position "Free (Editor)"); attaching it again puts it beside its orb.
- The layout is stored in the new config section "layout" of client.json, only where it differs from the default, and is the same for all themes. Done and Esc save, Cancel puts everything back. A detached part keeps its distance to its screen edge for every window size and GUI scale.
- If the belt with everything attached to it no longer fits on the screen, the HUD is drawn one GUI scale smaller, as before. The editor says so while you move the belt sideways; detach the belt to move it further.
- The ends of the belt are drawn whole wherever no orb lies on them: beside an orb that is moved or detached in the layout editor, and in creative mode (before, they were cut off at the width of the belt).
- The seven themes by The Floofy Poofy are now built in at a higher resolution (4 times): belts, orb frames, shields and level medallions are drawn smoothly scaled down and stay sharp at every GUI scale. Forge and the small parts (slots, frames, cast bar, dividers) stay pixel art.
- The pixel-art versions of these themes come with the mod as the built-in resource pack "Hudscope Pixel Themes". Switch it on under Options > Resource Packs (like Programmer Art) to get the 1:1 look of 0.3.x back.
- Fixed: in the pixel-art belts the middle piece of the crown (the diamond, the lava battlement, the emerald, the Enderman head and the others) was torn by about 2 pixels. The pixel-art belts now have the same shapes as the HD ones, including the original ends of Deepslate with Diamond, Nether Fortress and Deepslate with Ores.
- Changed for resource packs that replace pictures of these seven themes: the built-in pictures are HD now, each with a `.png.mcmeta`. A 1:1 picture without a `.png.mcmeta` in your pack is still drawn at scale 1 (a `.png.mcmeta` only counts from the pack of its picture or a pack above it). The shield and the level medallion of these themes changed their size: replace the shield together with its toughness, and the medallion together with its ring and fills.
- Theme pictures may have a higher resolution. A file `<picture>.png.mcmeta` next to the picture says how many picture pixels make one GUI pixel: `{ "hudscope": { "scale": 4 } }` (1 to 8). Sizes, offsets and every check stay in GUI pixels, so an HD picture is exactly scale times as large as its 1:1 version. HD pictures are drawn smoothly scaled down with mipmaps and stay sharp at every usual GUI scale; pictures with scale 1 are drawn exactly as before.
- The `scale` of a `theme.json` is now allowed (1 to 8) and is the default scale for the pictures of that theme from the same resource pack. Before, any value other than 1 made the theme invalid.
- An orb frame may cover parts of its groove with ornaments on purpose: `"grooveCovered": [[from, to], ...]` in its `.png.mcmeta`, in degrees like `groove`. The check leaves these ranges out, and the hunger and stamina bars run on under the ornament.
- The glass and the groove of an orb frame are checked by whole GUI pixels, the way the liquid is drawn. For pictures with scale 1 nothing changes.
- New messages for broken scales (a picture whose size is no whole multiple of its scale, a scale outside 1 to 8, a `.png.mcmeta` that cannot be read, a scaled ring or fill of the level medallion, unknown keys in the `.png.mcmeta`), and `/hudscope themes` lists the pictures with a higher resolution of each theme.
- Cold Sweat overlays may have a scale of their own; they must match their canvas in GUI pixels.

## 0.3.1 – Cold Sweat readout

- Fixed: the frame of Cold Sweat's temperature readout above the belt (flames when it is hot around you, icicles when it is cold) was drawn behind the body icon and sat 2 pixels off. It is now in front of the icon and in the same place as in Cold Sweat's own HUD.

## 0.3.0 – Themes

- Themes: a theme changes the look of the HUD (belt, orb frames, slots, frames, cast bar) without changing the layout. Eight are built in: Forge (the look of 0.2.0, unchanged and still the default), Nether Fortress, Archwood, Arcane Purple-Gold, Deepslate with Diamond, Deepslate with Ores, Geode and End. All of them except Forge are made from the HUD designs by The Floofy Poofy.
- The HUD switches its theme by dimension: Nether Fortress in the Nether and End in the End by default. New config section `theme`: `default`, `byDimension`, `dimensions` (pairs of dimension and theme, also for dimensions of other mods) and `decorations`. The config screen has a button that switches through the loaded themes and a field for the pairs with Tab completion.
- Themes may have decorations beyond the belt and the orbs (battlements, lanterns, crystals, a crown on the cast bar). They lie behind items, icons and numbers; the item name, the effects and the chat move up or aside only where a decoration needs it. `theme.decorations = false` cuts every graphic to its place.
- Resource packs can add their own themes in `assets/<namespace>/hudscope_themes/<id>/` with a `theme.json`, or replace single graphics of a built-in theme. Every graphic may be larger than its place (`offsets`). Every file is checked when resources load: a broken file falls back to the theme's fallback with a warning in the log, and an unknown theme shows Forge with a note in the chat.
- New command `/hudscope themes`: every theme found with its author, the pack it comes from and the warnings of the last resource load.
- Theme kit for resource pack makers: templates of every graphic with guides, an overview of all parts and the example resource pack "Hudscope Example Theme", in `theme-kit/` of the repository. The wiki page "Creating a theme" explains it step by step.
- Changed: all graphics of the HUD moved to `assets/hudscope/hudscope_themes/forge/`. Resource packs that replaced files in `textures/gui/hud/` or `textures/gui/sprites/hud/` need the new place.

## 0.2.0 – Cold Sweat

- Cold Sweat support (optional, 2.4.5 or newer). Both orbs show your body temperature in their glass. When you get cold, rime grows at the rim, ice crystals spread with the strength of Cold Sweat's frozen hearts, and at the damage threshold the whole glass frosts over. When you get hot, a glowing rim appears, soot and flickering embers grow inwards, the liquid boils with bigger bubbles, splashes and steam, and at the damage threshold the glass is sooted with glowing cracks.
- The orb frames get frost and icicles or soot and glowing edges that break open into cracks of lava. Frost, icicles, soot and lava lines creep onto the belt: the colder or hotter you are, the further, until they nearly meet in the middle.
- Frozen health from Cold Sweat is shown as an ice lid at the top of the health orb. It starts exactly where healing stops and follows Cold Sweat's "Show Frozen Health" switch.
- The health orb flashes when you take cold or heat damage. The colder you are, the more sluggish the liquid in both orbs gets; at the damage threshold it stands completely still, as if frozen.
- A small temperature readout sits to the left above the belt, with Cold Sweat's own icons and switches. With a thermometer it also shows your body temperature and the temperature around you in °C or °F. In creative mode it shows the temperature around you, like Cold Sweat does there.
- Cold Sweat's temperature icons at the hotbar are hidden while the Hudscope HUD is on. Its screen effects keep working, its food effects panel moves above the right orb when needed, and the item name sits right with Cold Sweat's custom hotbar layout.
- New config section "temperature": switch the whole integration, choose which orbs show the temperature (both, only the health orb or none), switch the effects on the belt and the readout.

## 0.1.3 – Belt in small mod sets

- Fixed: in some small mod sets the belt was drawn as the purple and black missing texture. Minecraft silently left it out of its GUI texture atlas, depending on the GUI textures of the other installed mods. The belt, the cast bar frame and the XP dividers are now separate textures outside that atlas, so they always load and look exactly as before. Resource packs that replace them now find them in `assets/hudscope/textures/gui/hud/` instead of `textures/gui/sprites/hud/`.

## 0.1.2 – Whole numbers for mana

- The mana orb now shows whole numbers only. Current and maximum mana are both rounded down, so a full orb with 112.5 maximum mana reads 112/112 instead of 112/112.5.

## 0.1.1 – Hotbar slots and RarityCore

- The hotbar and offhand slots are now 18 x 18 on the inside, so every item sits exactly in the middle with one pixel of space around it. The offhand slot looks like the hotbar slots, and the selection frame fits the new size.
- RarityCore: its rarity backgrounds now fill the whole hotbar and offhand slots, behind the bronze corners, instead of leaving an uneven dark edge. Colors, textures and switches still follow RarityCore's config. Needs RarityCore 1211.14.9 or newer if it is installed.

## 0.1.0 – First release

- One fixed HUD inspired by Diablo replaces the vanilla bars: health orb on the left, mana orb on the right, and a belt between them with hotbar, offhand, skill slots, armor and level.
- The orbs look like glass filled with liquid: waves, rising bubbles, sloshing when values change or you turn, jump and land. Lost health and spent mana stay bright for a moment and then drain away.
- Health orb with a golden layer for absorption, its own colors for poison, Fatal Poison (More RPG Library), wither and freezing, and a pulse at low health. Hunger and saturation in the groove of its frame, or the health of your mount while riding.
- Mana orb for RunelessRPG with mana debt in red and blinking when you do not have enough mana. Without a mana mod the orb shows hunger.
- The ring of the right orb shows air under water, the stamina of Icarus wings while flying and Paraglider's stamina otherwise.
- Nine skill slots for Spell Engine above the hotbar, with key, cooldown and a frame color for the source of the spell (weapon, spell book, relic, armor). Cast bar in the color of the spell school, messages of Spell Engine included. Without Spell Engine the belt is lower.
- Level medallion with the XP progress as a fill or a ring, or an XP bar. Armor shield that gets darker with armor toughness.
- Combat Roll charges as arrows with the key for rolling.
- Class resources such as Arcane Charge, Rage or Slice & Dice as an icon with stacks next to the cast bar, from a list you can extend with any status effect.
- Status effects beside the orbs, above them or in the upper corners, with or without a colored frame, with the remaining time as a bar, a number or not at all. Effects in the corner make room for JourneyMap's minimap.
- AppleSkin's food preview in the hunger groove and the health orb, artifacts on cooldown next to the cast bar.
- The displays of Spell Engine, RunelessRPG, Combat Roll, Paraglider, Icarus, AppleSkin, Artifacts, Farmer's Delight and the effects of Inventory HUD+ are hidden while the Hudscope HUD is on.
- The chat moves above the left orb when it would cover it; clicking and scrolling work there too.
- Config screen for all settings with the real HUD as a preview and example effects: from the mod list, with `/hudscope config` or with a key.
- For modpacks: JSON files in `config/hudscope/`, a list of further HUD layers to hide and a list of effects that are never shown.
- The HUD stays sharp at every GUI scale and is drawn one step smaller when the GUI is too narrow.
- If an integration fails after an update of the other mod, only that integration is switched off.
- Client only, every integration is optional, English and German.
