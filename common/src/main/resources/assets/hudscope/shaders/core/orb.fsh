#version 150
// Hudscope orb: liquid with wave, bubbles, absorption layer, damage trail, gloss, and the groove around the orb.
// One quad of 71 x 71 GUI pixels per orb; texCoord0 counts GUI pixels of the quad, the orb centre is the middle of
// pixel 35. Every value is computed per GUI pixel, so the picture stays on the GUI pixel grid at every GUI scale.
// Keep in sync with OrbPixels.java (the fallback that draws the same pixels with GuiGraphics).
//
// Geometry (radii from the centre of the middle pixel to pixel centres, like the measurement list):
//   r < 27.5        liquid (diameter 55)
//   r 31.5 - 35.5   groove on the outer half, 55 to 175 degrees (0 = bottom, 90 = outside, 180 = top)
// Everything else is left to the orb frame graphic drawn on top.

in vec2 texCoord0;

uniform vec4 Levels;       // rows from the bottom (of 55): x liquid top, y absorption top, z trail top, w line row (0 = none)
uniform vec4 Fx;           // x time in s, y pulse 0-1, z flash 0-1, w side (-1 left orb, +1 right orb)
uniform vec4 Groove;       // x end angle of the fill in degrees (0 = empty), y end angle of the inner line, z pulse 0-1, w preview 0-1
uniform vec4 Preview;      // after eating the held food: x liquid top, y line row, z end angle of the fill, w of the inner line
uniform vec4 ColorTop;     // liquid, upper part
uniform vec4 ColorBottom;  // liquid, lower part
uniform vec4 ColorSurface; // liquid, surface row
uniform vec4 ColorTrail;   // damage trail
uniform vec4 ColorGold;    // absorption layer
uniform vec4 ColorLine;    // line in the liquid (saturation on the hunger orb)
uniform vec4 ColorGlass;   // empty glass
uniform vec4 GrooveFill;
uniform vec4 GrooveLine;
uniform vec4 GrooveEmpty;

out vec4 fragColor;

const float DIAMETER = 55.0;
const float BUBBLE_X[6] = float[6](-14.0, -6.0, 3.0, 10.0, 17.0, -21.0);
const float BUBBLE_SPEED[6] = float[6](5.0, 7.5, 4.2, 6.3, 8.1, 5.6);
const float BUBBLE_OFFSET[6] = float[6](3.0, 21.0, 40.0, 11.0, 30.0, 47.0);

// Top row of a layer in this column: +-1 px wave that travels, not on an empty or full layer.
float waveTop(float top, float column, float time) {
    if (top <= 0.0 || top >= DIAMETER) {
        return top;
    }
    return top + clamp(floor(sin(column * 0.45 + time * 2.6) * 1.2 + 0.5), -1.0, 1.0);
}

vec3 liquid(vec2 c, float d2) {
    float row = 27.0 - c.y; // 0 = bottom row of the liquid, 54 = top row
    float time = Fx.x;
    float lifeTop = waveTop(Levels.x, c.x, time);
    float goldTop = waveTop(Levels.y, c.x, time);
    float trailTop = waveTop(Levels.z, c.x, time);
    float top = max(lifeTop, goldTop);

    vec3 glass = mix(ColorGlass.rgb, ColorBottom.rgb, 0.3 * Fx.y);
    glass = mix(glass, ColorTop.rgb, 0.35 * Fx.z);
    vec3 col = glass;
    if (row < lifeTop) {
        bool deep = row < 17.0 || (row == 17.0 && mod(c.x, 2.0) == 0.0);
        col = deep ? ColorBottom.rgb : ColorTop.rgb;
        if (row == top - 1.0) {
            col = ColorSurface.rgb;
        }
        col = mix(col, ColorSurface.rgb, 0.45 * Fx.y);
        col = mix(col, vec3(1.0), 0.45 * Fx.z);
    } else if (row < goldTop) {
        col = row == top - 1.0 ? mix(ColorGold.rgb, vec3(1.0), 0.45) : ColorGold.rgb;
    } else if (row < trailTop) {
        col = ColorTrail.rgb;
    }
    float previewTop = waveTop(Preview.x, c.x, time);
    if (row >= top && row < previewTop) {
        col = mix(col, ColorTop.rgb, Groove.w);
    }
    if (Levels.w > 0.0 && row == Levels.w - 1.0 && row < top - 1.0) {
        col = ColorLine.rgb;
    } else if (Preview.y > 0.0 && row == Preview.y - 1.0 && row < max(top, previewTop) - 1.0) {
        col = mix(col, ColorLine.rgb, Groove.w);
    }
    if (row < top - 2.0) {
        for (int i = 0; i < 6; i++) {
            if (c.x == BUBBLE_X[i] && row == floor(mod(time * BUBBLE_SPEED[i] + BUBBLE_OFFSET[i], DIAMETER))) {
                col = mix(col, vec3(1.0), 0.5);
            }
        }
    }
    if (d2 > 702.25) { // outermost ring: a little darker, so the liquid looks round
        col *= 0.82;
    }
    // gloss on the glass, upper left on both orbs (screen space)
    float th = degrees(atan(-c.y, -c.x));
    if (d2 > 462.25 && d2 < 600.25 && th >= 28.0 && th <= 62.0) {
        bool core = d2 > 506.25 && d2 < 552.25 && th >= 36.0 && th <= 54.0;
        col = mix(col, vec3(1.0), core ? 0.32 : 0.16);
    }
    return col;
}

void main() {
    vec2 c = floor(texCoord0) - 35.0;
    float d2 = dot(c, c);
    vec3 col;
    if (d2 < 756.25) {
        col = liquid(c, d2);
    } else if (d2 > 992.25 && d2 < 1260.25) {
        float outward = c.x * Fx.w; // > 0 on the outer side (left of the left orb, right of the right orb)
        float angle = degrees(atan(outward, c.y)); // 0 = bottom, 90 = outside, 180 = top
        if (angle < 54.0 || angle > 176.0) {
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
            col = angle <= Preview.z ? mix(empty, filled, Groove.w) : empty;
        }
        bool line = d2 < 1122.25; // the inner 2 px
        if (line && angle <= Groove.y) {
            col = GrooveLine.rgb;
        } else if (line && angle <= Preview.w) {
            col = mix(col, GrooveLine.rgb, Groove.w);
        }
    } else {
        discard;
    }
    fragColor = vec4(col, 1.0);
}
