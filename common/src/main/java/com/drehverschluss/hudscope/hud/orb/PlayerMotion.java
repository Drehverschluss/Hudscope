package com.drehverschluss.hudscope.hud.orb;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;

/** Turning, jumping and landing of the player (or of what the player rides), as a push for the liquid in both orbs. */
final class PlayerMotion {
    /** Slower turns (degrees per second) do not move the liquid. */
    private static final float TURN_FROM = 60f;
    /** Rows the surface leans per degree per second above that. */
    private static final float LEAN_PER_DEGREE = 0.012f;
    private static final float MAX_LEAN = 4.5f;
    /** The mouse does not report in every frame: the turn speed is averaged over about this time. */
    private static final float TURN_SMOOTH_SECONDS = 0.05f;
    private static final float JUMP_FROM = 0.2f;
    private static final float LAND_FROM = 0.3f;
    private static final float ROWS_PER_SPEED = 7.5f;

    private Entity body;
    private float yaw;
    private float turnSpeed;
    private boolean onGround;
    private double fallSpeed;

    private float lean;
    private float push;

    void update(float dt) {
        lean = 0f;
        push = 0f;
        Entity camera = Minecraft.getInstance().getCameraEntity();
        Entity now = camera == null ? null : camera.getRootVehicle();
        float yawNow = camera == null ? 0f : camera.getViewYRot(1f);
        if (now == null || now != body) {
            body = now;
            yaw = yawNow;
            turnSpeed = 0f;
            fallSpeed = 0;
            onGround = now != null && now.onGround();
            return;
        }
        if (dt <= 0f) {
            return;
        }
        float turned = Mth.wrapDegrees(yawNow - yaw);
        yaw = yawNow;
        turnSpeed += (turned / dt - turnSpeed) * (1f - (float) Math.exp(-dt / TURN_SMOOTH_SECONDS));
        float fast = Math.max(0f, Math.abs(turnSpeed) - TURN_FROM);
        // turning right: the liquid stays behind and rises on the left
        lean = -Math.signum(turnSpeed) * Math.min(MAX_LEAN, fast * LEAN_PER_DEGREE);

        double speed = now.getDeltaMovement().y;
        if (onGround && !now.onGround() && speed > JUMP_FROM) {
            push = -ROWS_PER_SPEED * (float) Math.min(0.6, speed);
        } else if (!onGround && now.onGround() && fallSpeed > LAND_FROM) {
            push = ROWS_PER_SPEED * (float) Math.min(1.0, fallSpeed);
        }
        onGround = now.onGround();
        fallSpeed = onGround ? 0 : -speed;
    }

    /** Rows the surface leans, positive = higher on the right. */
    float lean() {
        return lean;
    }

    /** Bounce in rows from a jump or landing in this frame, else 0. */
    float push() {
        return push;
    }
}
