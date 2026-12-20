package com.drehverschluss.hudscope.state;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;

/**
 * How the player moves, for what the HUD lets run faster or slower. The distance of the last tick only decides whether the player moves at all;
 * how is said by the flags of the game, because the distance alone does not tell (walking with Speed III is faster than sprinting). A mount has
 * no such flags, there the distance decides.
 */
final class PlayerMovement {
    /** Blocks per tick below which something stands still (sneaking is 0.065). */
    private static final double MOVES = 0.01;
    /** Blocks per tick of a sprinting player: a mount that is faster counts as sprinting. */
    private static final double SPRINTING = 0.28;

    private PlayerMovement() {}

    /** At the end of a client tick. */
    static HudState.Movement read(Player player) {
        Entity body = player.getRootVehicle();
        double x = body.getX() - body.xo;
        double z = body.getZ() - body.zo;
        double distance = Math.sqrt(x * x + z * z);
        if (body != player) {
            return distance < MOVES ? HudState.Movement.STILL : distance < SPRINTING ? HudState.Movement.WALK : HudState.Movement.SPRINT;
        }
        // a ladder; falling and sinking is no moving of the player
        boolean climbing = player.onClimbable() && Math.abs(body.getY() - body.yo) >= MOVES;
        if (distance < MOVES && !climbing) {
            return HudState.Movement.STILL;
        }
        if (player instanceof LocalPlayer local ? local.isMovingSlowly() : player.isCrouching() || player.isVisuallyCrawling()) {
            return HudState.Movement.SNEAK;
        }
        return player.isSprinting() || player.isFallFlying() ? HudState.Movement.SPRINT : HudState.Movement.WALK;
    }
}
