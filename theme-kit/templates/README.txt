Hudscope theme kit - templates
==============================

Every graphic of a theme as a 1:1 template (the pixel-art version of the theme Forge, exactly the size of its place) and next to it <name>_guides.png with the
same size: put the guides on a layer above your drawing and hide or delete that layer before you save.

Colours of the guides:
- red: must stay fully transparent (checked when the theme loads: glass and groove of the orb frame, the insides of skill frames, the
  window of the selection, the inside of the socket corners and of the tinted effect frame)
- orange: corners of a checked area, 3 x 3 pixels each, may be covered (rivets, corner pieces)
- yellow: the code draws here (items, icons); not checked, but keep it plain
- blue: place of another graphic, or what the code draws on this one (cast bar fill, text, fill rows of the medallion)
- cyan: filled by the code (XP groove, roll charges, attack indicator, effect time bar)
- pink: belt: rows 8-30, missing in belt_flat.png; orb frame: groove outside 55-175 degrees
- dark blue: claw zone of the glass (claws may reach in)
- grey hatching: belt ends under the orb frames
- orb_frame_guides_x4.png: guides for an orb frame at scale 4 (324 x 324), see Hudscope-Orb-Frame-Angles.png: white = cut the holes
  here, yellow = the core that must be fully transparent, green = keep the frame opaque up to here (since Hudscope 0.4.1)
- white dots: the edge of the place; overlays: one stage per box, the blue dotted line is the middle of the belt

Larger pictures are allowed: enlarge the canvas and say in the theme.json where the place is ("offsets", "belt", "beltFlat",
"orbFrame"); see Hudscope-Theme-Offsets.png. The overview of all parts: Hudscope-Theme-Overview.png (4x).

theme.json: a working one for these templates with the default values, also for the keys "layers" (what lies in front of what) and
"overhangFront" (since Hudscope 0.5.0; it may name "xp_divider" and "hotbar_selection"). It has no "animations": how steam, gears and
lanterns move is shown file by file in https://github.com/Drehverschluss/Hudscope/wiki/Example-Steampunk
Guide: https://github.com/Drehverschluss/Hudscope/wiki/Creating-a-theme
