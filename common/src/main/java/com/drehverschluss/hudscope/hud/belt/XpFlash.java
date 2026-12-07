package com.drehverschluss.hudscope.hud.belt;

/**
 * Feedback of the XP in the medallion, in real time: a short brightening when XP come in, one flash of the whole ring or fill
 * on a level up. Nothing happens when the HUD starts or was not drawn for a while.
 */
final class XpFlash {
    static final long GAIN_MS = 300;
    static final long LEVEL_UP_MS = 500;
    /** Share of white at the start, fades to 0. */
    static final float GAIN_LIGHT = 0.4f;
    static final float LEVEL_UP_LIGHT = 0.85f;
    /** Longer gaps between two frames count as a pause. */
    private static final long PAUSE_MS = 500;
    /** A new player entity (joining, respawn, other dimension) is without XP until the server sends them. */
    private static final int NEW_PLAYER_TICKS = 100;

    private int level;
    private float progress;
    private long lastFrame = Long.MIN_VALUE / 2;
    private long gainAt = Long.MIN_VALUE / 2;
    private long levelUpAt = Long.MIN_VALUE / 2;

    /**
     * @param now         {@code Util.getMillis()} of this frame
     * @param playerTicks age of the player entity
     */
    void update(int level, float progress, long now, int playerTicks) {
        boolean paused = now - lastFrame > PAUSE_MS;
        boolean firstSync = playerTicks < NEW_PLAYER_TICKS && this.level == 0 && this.progress == 0f;
        if (!paused && !firstSync) {
            if (level > this.level) {
                levelUpAt = now;
            } else if (level == this.level && progress > this.progress) {
                gainAt = now;
            }
        }
        this.level = level;
        this.progress = progress;
        lastFrame = now;
    }

    /** Share of white to mix into the shown part, 0-1. */
    float light() {
        return Math.max(GAIN_LIGHT * left(gainAt, GAIN_MS), LEVEL_UP_LIGHT * left(levelUpAt, LEVEL_UP_MS));
    }

    /** Opacity of the whole ring or fill after a level up: full for the first half, then it fades to the new progress. */
    float whole() {
        return Math.min(1f, 2f * left(levelUpAt, LEVEL_UP_MS));
    }

    /** 1 at the start, 0 at the end and afterwards. */
    private float left(long start, long duration) {
        return Math.max(0f, 1f - (lastFrame - start) / (float) duration);
    }
}
