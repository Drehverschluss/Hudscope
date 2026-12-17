#version 150
// Hudscope orb: liquid with its surface, bubbles, absorption layer, damage trail, gloss, and the groove around the orb.
// Waves, slosh and bubbles are computed on the CPU in whole pixels (Liquid.java); this shader only colours the pixels.
// One quad of 73 x 73 GUI pixels per orb; texCoord0 counts GUI pixels of the quad, the orb centre is the middle of
// pixel 36. Every value is computed per GUI pixel, so the picture stays on the GUI pixel grid at every GUI scale.
// Keep in sync with OrbPixels.java (the fallback that draws the same pixels with GuiGraphics).
//
// Geometry (radii from the centre of the middle pixel to pixel centres, like the measurement list):
//   r < 27.5        liquid (diameter 55)
//   r 31.5 - 35.5   groove on the outer half, between the angles of the theme (0 = bottom, 90 = outside, 180 = top)
// Under a soft frame (Soft, checked when the theme is loaded) both reach one GUI pixel or more further, under the frame:
//   r < 29          liquid, the extra pixels like the outermost ring
//   r 30.5 - 36.5   groove
// so the frame cuts the visible edge at its own resolution. Everything else is left to the orb frame graphic drawn on top.

in vec2 texCoord0;

uniform float Columns[165]; // edges of the layers per column, four rows packed in each value (Liquid.columns)
uniform float Bubbles[16];  // column + 64 * row + 4096 * kind (Bubbles.packed), 0 = none
uniform vec4 Spot;          // bright spot: x column, y row, z half width, w half height
uniform vec4 Fx;            // x pulse 0-1, y flash 0-1, z side (-1 left orb, +1 right orb), w preview 0-1
uniform vec4 Groove;        // x end angle of the fill in degrees (0 = empty), y end angle of the inner line, z pulse 0-1
uniform vec2 Preview;       // after eating the held food: x end angle of the fill, y of the inner line
uniform vec2 GrooveRange;  // the groove is drawn between these angles in degrees (theme, one degree more at both ends; "Forge" 54 and 176)
uniform vec2 Soft;         // x 1: the liquid reaches under the frame, y 1: the groove does (0: the GUI pixels of 0.4.0)
uniform vec4 ColorTop;     // liquid, bright spot
uniform vec4 ColorBottom;  // liquid, towards the glass
uniform vec4 ColorSurface; // surface of the liquid
uniform vec4 ColorTrail;   // damage trail
uniform vec4 ColorGold;    // absorption layer
uniform vec4 ColorLine;    // line in the liquid (saturation on the hunger orb)
uniform vec4 ColorGlass;   // empty glass
uniform vec4 GrooveFill;
uniform vec4 GrooveLine;
uniform vec4 GrooveEmpty;
uniform vec4 Cold;         // body temperature (Cold Sweat): x rime 0-1, y ice crystals 0-1, z whole glass frosted 0-1, w lowest row of the ice lid (-1 = none)
uniform vec4 Flash;        // flash when the temperature hurts: rgb colour, a strength 0-1
uniform vec4 ColorFrost;   // rime, crystals, lower edge of the ice lid
uniform vec4 ColorIce;     // ice lid, tips of the crystals, cracks (darker)
uniform vec4 Heat;         // body temperature: x glowing rim 0-1, y soot and embers 0-1, z whole glass sooted 0-1, w glow pulse 0-1
uniform vec2 Boil;         // x steam in the empty glass (0-120, a whole number), y step of the flicker (0-4095, a whole number)
uniform vec4 ColorSoot;
uniform vec4 ColorEmber;
uniform vec4 ColorEmberHot;
uniform vec4 ColorSteam;

out vec4 fragColor;

const vec3 WHITE = vec3(1.0);

// Number 0-3 (6 bits each) of a packed value.
int part(float value, int n) {
    return (int(value) >> (6 * n)) & 63;
}

// Tone of the liquid: 0 = middle of the bright spot, 2 = body, 4 = at the glass.
vec3 toned(int tone) {
    if (tone <= 0) return mix(ColorTop.rgb, ColorSurface.rgb, 0.3);
    if (tone == 1) return ColorTop.rgb;
    if (tone == 2) return mix(ColorTop.rgb, ColorBottom.rgb, 0.5);
    if (tone == 3) return ColorBottom.rgb;
    return ColorBottom.rgb * 0.72;
}

vec3 body(int cx, int row, int front, int ring) {
    int tone = 2 + ring;
    if (row < 8) tone++;
    if (row >= front - 2) tone--;
    vec2 d = vec2(float(cx), float(row)) - Spot.xy;
    float w = Spot.z * Spot.z;
    float h = Spot.w * Spot.w;
    float at = d.x * d.x * h + d.y * d.y * w;
    if (at < w * h) tone -= at * 4.0 < w * h ? 2 : 1;
    return toned(tone);
}

// One bubble: a ring with a highlight, faint in the liquid and clear on the surface; or the drops of a popped one.
vec3 bubble(vec3 col, int dx, int dy, int kind, bool inLiquid, bool inGold, vec3 gloss) {
    int ax = abs(dx);
    if (ax > 3 || abs(dy) > 3) return col;
    if (kind >= 9) { // a splash above the boiling surface: one drop, with a second pixel above it while it falls
        return dx == 0 && (dy == 0 || (kind == 10 && dy == 1)) ? mix(col, gloss, 0.8) : col;
    }
    if (kind >= 7) {
        bool drop = kind == 7 ? (ax == 2 && dy == 0) || (ax == 1 && dy == 2) : (ax == 3 && dy == 0) || (ax == 2 && dy == 2) || (ax == 0 && dy == 3);
        return drop ? mix(col, gloss, 0.75) : col;
    }
    bool onSurface = kind > 3;
    if (!onSurface && !inLiquid) return col;
    int size = onSurface ? kind - 3 : kind;
    int d = dx * dx + dy * dy;
    bool light = size == 1 ? d == 0 : dx == -1 && (dy == 1 || (size == 3 && dy == 0));
    bool ring = size == 1 ? d == 1 : size == 2 ? d == 4 || d == 5 : d >= 8 && d <= 10;
    if (light) return mix(col, gloss, onSurface ? 1.0 : 0.6);
    if (ring) {
        vec3 line = inGold ? mix(ColorGold.rgb, WHITE, 0.7) : onSurface ? mix(ColorSurface.rgb, WHITE, 0.5) : ColorSurface.rgb;
        return mix(col, line, onSurface ? 0.9 : 0.5);
    }
    if ((size == 3 && d < 8) || (size == 2 && d < 4)) {
        return mix(col, inGold ? ColorGold.rgb * 0.78 : ColorBottom.rgb, onSurface ? 0.75 : 0.2);
    }
    return col;
}

// Reflection on the glass, upper left on both orbs: an oval of 6 x 4 pixels and a small dot next to it.
float glossAt(int x, int y) {
    if (y >= 17 && y <= 20) {
        int from = y == 20 ? -13 : y == 18 ? -15 : -14;
        int to = y == 19 ? -9 : y == 17 ? -11 : -10;
        if (x >= from && x <= to) return x == from || x == to ? 0.6 : 0.88;
    }
    return (y == 15 || y == 16) && (x == -5 || x == -4) ? 0.62 : 0.0;
}

// Integer hash of a pixel, 0-255. uint arithmetic wraps modulo 2^32 like int in Java (OrbPixels.hash), so both agree exactly.
int hash8(int x, int y) {
    uint h = uint(x + 128) * 374761393u + uint(y + 128) * 668265263u;
    h = (h ^ (h >> 13u)) * 1274126177u;
    h = h ^ (h >> 16u);
    return int(h >> 24u);
}

// Distance band from the glass: 0 = the outermost ring of the liquid, 8 = 8 or more pixels inside. Compared on the squared
// radius with exact float constants, so no square root can round differently on the GPU and in Java.
int band(float d2) {
    if (d2 > 702.25) return 0;
    if (d2 > 650.25) return 1;
    if (d2 > 600.25) return 2;
    if (d2 > 552.25) return 3;
    if (d2 > 506.25) return 4;
    if (d2 > 462.25) return 5;
    if (d2 > 420.25) return 6;
    if (d2 > 380.25) return 7;
    return 8;
}

// Seed of the patterns in the glass: the right orb gets other ones, not mirrored. 0 on the left orb (its patterns of phase 13).
ivec2 seedOf() {
    return Fx.z > 0.0 ? ivec2(41, 23) : ivec2(0, 0);
}

// Cold: ice lid at the top (frozen health), rime and crystals from the glass inwards, frost over the whole glass.
vec3 cold(vec3 col, int cx, int cy, int row, int e, bool filled, ivec2 s) {
    if (Cold.w >= 0.0 && row >= int(Cold.w)) {
        col = mix(col, ColorIce.rgb, filled ? 0.55 : 0.38);
        if (row == int(Cold.w)) {
            col = mix(col, ColorFrost.rgb, 0.7);
        } else if (((3 * cx + 2 * row + 210) % 13 == 0 || (2 * cx - 3 * row + 300) % 17 == 0) && hash8((cx + 64) >> 2, row >> 2) < 150) {
            col = mix(col, ColorIce.rgb * 0.55, 0.6);
        }
    }
    if (Cold.y > 0.0) {
        float reach = Cold.y * float(1 + hash8((cx + s.x + 64) >> 1, (cy + s.y + 64) >> 1) % 7);
        if (float(e) < reach) {
            col = float(e) >= reach - 1.0 ? mix(col, ColorIce.rgb, 0.6) : mix(col, ColorFrost.rgb, 0.75);
        }
    }
    if (e == 0 && Cold.x > 0.0 && float(hash8(cx + s.x, cy + s.y)) < 255.0 * Cold.x) {
        col = mix(col, ColorFrost.rgb, 0.8);
    }
    if (Cold.z > 0.0) {
        col = mix(col, ColorFrost.rgb, 0.15 * Cold.z);
        if (float(hash8(cx + 17 + s.x, cy + 5 + s.y)) < 16.0 * Cold.z) {
            col = mix(col, ColorFrost.rgb, 0.7);
        }
    }
    return col;
}

// Heat: soot with flickering embers from the glass inwards, a glowing rim at the glass, the whole glass sooted with glowing cracks
// (diagonal pixel lines in pieces, in the outer 8 px),
// steam in the empty glass just above the liquid (surface = first empty row of this column).
vec3 heat(vec3 col, int cx, int cy, int row, int e, bool filled, int surface, ivec2 s) {
    int hx = cx + s.x;
    int hy = cy + s.y;
    int step = int(Boil.y);
    if (Heat.y > 0.0) {
        float reach = Heat.y * float(1 + hash8((hx + 64) >> 1, (hy + 96) >> 1) % 7);
        if (float(e) < reach) {
            bool tip = float(e) >= reach - 1.0;
            col = tip ? mix(col, mix(ColorSoot.rgb, ColorEmber.rgb, 0.25), 0.7) : mix(col, ColorSoot.rgb, 0.85);
            int h = hash8(hx + 3, hy + 11);
            if (h < 36) {
                int f = hash8(hx + 2 * hy + 64, step + h) & 3;
                col = f == 0 ? mix(col, ColorEmber.rgb, 0.35) : f == 3 ? mix(col, ColorEmberHot.rgb, 0.9) : mix(col, ColorEmber.rgb, 0.85);
            }
        }
    }
    if (e == 0 && Heat.x > 0.0 && float(hash8(hx + 5, hy + 9)) < 255.0 * Heat.x) {
        col = mix(col, ColorEmber.rgb, 0.45 + 0.4 * Heat.w);
    }
    if (Heat.z > 0.0) {
        col = mix(col, mix(ColorSoot.rgb, ColorEmber.rgb, 0.12), 0.38 * Heat.z);
        if (float(hash8(hx + 29, hy + 13)) < 7.0 * Heat.z) {
            col = mix(col, ColorEmber.rgb, 0.75);
        } else if (e < 8 && ((hx + hy + 300) % 11 == 0 || (hx - hy + 300) % 13 == 0) && hash8((hx + 64) >> 2, (hy + 64) >> 2) < 90) {
            col = mix(col, mix(ColorEmber.rgb, ColorEmberHot.rgb, Heat.w), 0.85 * Heat.z);
        }
    }
    int steam = int(Boil.x);
    int above = row - surface;
    if (steam > 0 && !filled && above < 14 && hash8((hx + 64) >> 1, (hy + step + 64) >> 1) < steam * (14 - above) / 14) {
        col = mix(col, ColorSteam.rgb, 0.3);
    }
    return col;
}

vec3 liquid(vec2 c, float d2) {
    int cx = int(c.x);
    // 0 = bottom row of the liquid, 54 = top row; the pixels under a soft frame take the row and column next to them
    int row = clamp(27 - int(c.y), 0, 54);
    int column = clamp(cx + 27, 0, 54);
    float a = Columns[column];
    float b = Columns[column + 55];
    float e = Columns[column + 110];
    int lifeFront = part(a, 1);
    int goldBack = part(a, 2);
    int goldFront = part(a, 3);
    int trailBack = part(b, 0);
    int previewBack = part(b, 2);
    bool hasGold = goldFront > lifeFront;
    int ring = d2 > 620.0 ? 2 : d2 > 440.0 ? 1 : 0; // towards the glass

    vec3 col;
    if (row < goldBack) {
        if (row >= goldFront) { // the surface seen from slightly above: a light line at the back, a dark one at the front
            if (row == goldBack - 1) {
                col = hasGold ? mix(ColorGold.rgb, WHITE, 0.7) : mix(ColorSurface.rgb, WHITE, 0.5);
            } else if (row == goldFront && goldBack - goldFront > 2) {
                col = hasGold ? ColorGold.rgb * 0.78 : ColorBottom.rgb;
            } else {
                col = hasGold ? mix(ColorGold.rgb, WHITE, 0.35) : ColorSurface.rgb;
            }
        } else if (row >= lifeFront) {
            col = (row == lifeFront ? ColorGold.rgb * 0.78 : ColorGold.rgb) * (ring == 2 ? 0.68 : ring == 1 ? 0.84 : 1.0);
        } else {
            col = body(cx, row, lifeFront, ring);
        }
        if (row < lifeFront || !hasGold) {
            col = mix(col, ColorSurface.rgb, 0.45 * Fx.x);
            col = mix(col, WHITE, 0.45 * Fx.y);
        }
    } else {
        col = ColorGlass.rgb * (ring == 2 ? 0.66 : ring == 1 ? 0.82 : 1.0);
        col = mix(col, ColorBottom.rgb, 0.3 * Fx.x);
        col = mix(col, ColorTop.rgb, 0.35 * Fx.y);
        if (row < trailBack) {
            col = mix(col, ColorTrail.rgb, row == trailBack - 1 ? 0.9 : row >= part(b, 1) ? 0.78 : 0.6);
        }
        if (row < previewBack) {
            col = mix(col, row >= part(b, 3) ? ColorSurface.rgb : toned(2), Fx.w);
        }
    }
    if (row + 1 == part(e, 0)) {
        col = ColorLine.rgb;
    } else if (row + 1 == part(e, 1)) {
        col = mix(col, ColorLine.rgb, Fx.w);
    }
    vec3 gloss = mix(ColorSurface.rgb, WHITE, 0.72);
    for (int i = 0; i < 16; i++) {
        if (Bubbles[i] > 0.0) {
            col = bubble(col, column - part(Bubbles[i], 0), row - part(Bubbles[i], 1), part(Bubbles[i], 2), row < goldBack, hasGold && row >= lifeFront, gloss);
        }
    }
    ivec2 s = seedOf();
    int e2 = band(d2);
    col = cold(col, cx, int(c.y), row, e2, row < goldBack, s);
    col = heat(col, cx, int(c.y), row, e2, row < goldBack, goldBack, s);
    col = mix(col, Flash.rgb, 0.55 * Flash.a);
    return mix(col, gloss, glossAt(cx, -int(c.y)));
}

void main() {
    vec2 c = floor(texCoord0) - 36.0;
    float d2 = dot(c, c);
    vec3 col;
    if (d2 < (Soft.x > 0.5 ? 841.0 : 756.25)) {
        col = liquid(c, d2);
    } else if (Soft.y > 0.5 ? d2 > 930.25 && d2 < 1332.25 : d2 > 992.25 && d2 < 1260.25) {
        float outward = c.x * Fx.z; // > 0 on the outer side (left of the left orb, right of the right orb)
        float angle = degrees(atan(outward, c.y)); // 0 = bottom, 90 = outside, 180 = top
        if (angle < GrooveRange.x || angle > GrooveRange.y) {
            discard;
        }
        bool inner = d2 < 1056.25;
        bool outer = d2 > 1190.25;
        vec3 filled = GrooveFill.rgb;
        vec3 empty = GrooveEmpty.rgb;
        if (inner) {
            filled *= 0.62;
            empty *= 0.45;
        } else if (outer) {
            filled = mix(filled, vec3(1.0), 0.2);
            empty = min(empty * 1.3, vec3(1.0));
        }
        if (angle <= Groove.x) {
            col = mix(filled, vec3(1.0), 0.5 * Groove.z);
        } else {
            col = angle <= Preview.x ? mix(empty, filled, Fx.w) : empty;
        }
        bool line = d2 < 1122.25; // the inner 2 px
        if (line && angle <= Groove.y) {
            col = GrooveLine.rgb;
        } else if (line && angle <= Preview.y) {
            col = mix(col, GrooveLine.rgb, Fx.w);
        }
    } else {
        discard;
    }
    fragColor = vec4(col, 1.0);
}
