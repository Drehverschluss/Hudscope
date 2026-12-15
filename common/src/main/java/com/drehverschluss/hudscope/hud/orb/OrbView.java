package com.drehverschluss.hudscope.hud.orb;

/**
 * What one orb with its groove shows in this frame, already in pixel units: the input of the shader (uniforms) and of
 * the fallback ({@link OrbPixels}).
 *
 * @param columns       edges of all layers per column ({@link Liquid#columns})
 * @param bubbles       {@link Bubbles#packed}
 * @param spot          {@link Liquid#spot}
 * @param pulse         0-1, low health pulse
 * @param flash         0-1, "not enough mana" blink
 * @param side          -1 left orb (groove on the left), +1 right orb
 * @param grooveEnd     end angle of the groove fill in degrees (55-176), 0 = empty
 * @param grooveLineEnd end angle of the inner line of the groove (saturation), 0 = none
 * @param groovePulse   0-1, low stamina pulse
 * @param preview       what the held food would restore
 * @param style         liquid colours
 * @param lineColor     colour of the line in the liquid
 * @param grooveFill    colour of the groove fill
 * @param grooveLine    colour of the inner line of the groove
 * @param cold          ice from the body temperature and the flash when it hurts
 * @param heat          glowing rim, soot, embers and steam from the body temperature
 */
record OrbView(float[] columns, float[] bubbles, float[] spot, float pulse, float flash, int side,
               float grooveEnd, float grooveLineEnd, float groovePulse, Preview preview,
               OrbStyle style, int lineColor, int grooveFill, int grooveLine, Cold cold, Heat heat) {
    /**
     * Ice and flash of the body temperature (Cold Sweat); the boiling is in the bubbles, the steam above the frame.
     *
     * @param rime     0-1, share of the outermost ring of the liquid that is rimed
     * @param crystals 0-1, how far the ice crystals have grown from the glass inwards (up to 7 px)
     * @param frost    0-1, frost over the whole glass
     * @param deck     lowest row of the ice lid (0-54, from the bottom), -1: none
     * @param flash    0-1, flash when the temperature hurts
     * @param flashColor colour of the flash (ARGB)
     */
    record Cold(float rime, float crystals, float frost, int deck, float flash, int flashColor) {
        static final Cold NONE = new Cold(0f, 0f, 0f, -1, 0f, 0xFFFFFFFF);
    }

    /**
     * Heat of the body temperature (Cold Sweat) in the glass; the boiling is in the bubbles, the steam above the frame.
     *
     * @param rim      0-1, share of the outermost ring of the liquid that glows
     * @param soot     0-1, how far soot and embers have grown from the glass inwards (up to 7 px)
     * @param scorched 0-1, the whole glass sooted with embers and glowing cracks
     * @param pulse    0-1, slow glow of the rim and the cracks
     * @param steam    0-1, steam in the empty glass above the liquid
     * @param step     changes a few times a second: the embers flicker, the steam rises (0-4095)
     */
    record Heat(float rim, float soot, float scorched, float pulse, float steam, int step) {
        static final Heat NONE = new Heat(0f, 0f, 0f, 0f, 0f, 0);
    }

    /**
     * The blinking preview of the held food: the same levels after eating, 0 = nothing to show there.
     *
     * @param liquidRows    top of the liquid in rows (above what is there now)
     * @param lineRow       row of the line in the liquid
     * @param grooveEnd     end angle of the groove fill
     * @param grooveLineEnd end angle of the inner line of the groove
     * @param strength      0-1, how strong the preview is blended in this frame
     */
    record Preview(float liquidRows, float lineRow, float grooveEnd, float grooveLineEnd, float strength) {
        static final Preview NONE = new Preview(0f, 0f, 0f, 0f, 0f);
    }
}
