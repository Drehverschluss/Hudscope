package com.drehverschluss.hudscope.compat.runelessrpg;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.compat.ManaSource;
import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.platform.ClientServices;
import com.drehverschluss.hudscope.platform.Services;
import com.drehverschluss.hudscope.state.HudState;
import net.minecraft.Util;
import net.minecraft.world.entity.player.Player;

/**
 * Entry to the RunelessRPG integration (mana orb), without any RunelessRPG class itself. From 0.4.3 on RunelessRPG has an API
 * that hides its own bar, number and tooltip ({@link #hideOwnDisplay}); with 0.4.2 Hudscope cancels the two layers of the bar.
 */
public final class RunelessSource implements ManaSource {
    public static final String MOD_ID = "runelessrpg";

    /** The orb blinks this long. RunelessRPG reports missing mana again and again while the key is held. */
    private static final long BLINK_MS = 900;

    private final ModLink link = new ModLink("RunelessRPG", "the right orb shows hunger, RunelessRPG shows its own mana bar");
    private final boolean displayApi = Services.PLATFORM.isModAtLeast(MOD_ID, "0.4.3");
    private ManaSource mana = player -> RunelessMana.read(player, displayApi);
    private volatile long insufficientAt;

    /** Only call this if RunelessRPG is installed. */
    public RunelessSource() {
        link.run(() -> ClientServices.HUD.onManaInsufficient(this::insufficient));
    }

    private void insufficient() {
        long now = Util.getMillis();
        if (now - insufficientAt >= BLINK_MS) {
            insufficientAt = now;
        }
    }

    public ModLink link() {
        return link;
    }

    /** RunelessRPG 0.4.3 or newer: use {@link #hideOwnDisplay}, its layers stay untouched. */
    public boolean hasDisplayApi() {
        return displayApi;
    }

    public void hideOwnDisplay(boolean hide) {
        RunelessMana.externalDisplay(Constants.MOD_ID, hide);
    }

    @Override
    public HudState.Mana read(Player player) {
        return link.get(() -> mana.read(player).withInsufficientAt(insufficientAt), HudState.Mana.ABSENT);
    }
}
