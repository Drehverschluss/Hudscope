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
 */
record OrbView(float[] columns, float[] bubbles, float[] spot, float pulse, float flash, int side,
               float grooveEnd, float grooveLineEnd, float groovePulse, Preview preview,
               OrbStyle style, int lineColor, int grooveFill, int grooveLine) {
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
