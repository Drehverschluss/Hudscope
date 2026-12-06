package com.drehverschluss.hudscope.hud.orb;

/**
 * What one orb with its groove shows in this frame, already in pixel units: the input of the shader (uniforms) and of
 * the fallback ({@link OrbPixels}).
 *
 * @param liquidRows    top of the liquid in rows from the bottom (0-55)
 * @param goldRows      top of the absorption layer (= liquidRows without absorption)
 * @param trailRows     top of the damage trail (at least goldRows)
 * @param lineRow       row of the line in the liquid (saturation on the hunger orb), 0 = none
 * @param time          animation time in seconds (wave, bubbles)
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
public record OrbView(float liquidRows, float goldRows, float trailRows, float lineRow,
                      float time, float pulse, float flash, int side,
                      float grooveEnd, float grooveLineEnd, float groovePulse, Preview preview,
                      OrbStyle style, int lineColor, int grooveFill, int grooveLine) {
    /**
     * The blinking preview of the held food: the same four levels after eating, 0 = nothing to show there.
     *
     * @param liquidRows    top of the liquid (above what is there now)
     * @param lineRow       row of the line in the liquid
     * @param grooveEnd     end angle of the groove fill
     * @param grooveLineEnd end angle of the inner line of the groove
     * @param strength      0-1, how strong the preview is blended in this frame
     */
    public record Preview(float liquidRows, float lineRow, float grooveEnd, float grooveLineEnd, float strength) {
        public static final Preview NONE = new Preview(0f, 0f, 0f, 0f, 0f);
    }
}
