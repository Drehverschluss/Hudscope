package com.drehverschluss.hudscope.compat;

import com.drehverschluss.hudscope.Constants;
import java.util.function.Consumer;

/**
 * The display of another mod that is not a HUD layer and has to be switched by a call. Hidden while the Hudscope HUD is on and
 * the integration works, given back otherwise, so the player always has one of the two.
 */
final class OwnDisplay {
    private final ModLink link;
    private final Consumer<Boolean> hide;
    private boolean hidden;

    /** @param hide called with true to hide the display, with false to give it back */
    OwnDisplay(ModLink link, Consumer<Boolean> hide) {
        this.link = link;
        this.hide = hide;
    }

    /** Every client tick; calls the mod only when something changed. */
    void update(boolean hudOn) {
        boolean wanted = hudOn && link.works();
        if (wanted == hidden) {
            return;
        }
        hidden = wanted;
        if (wanted) {
            link.run(() -> hide.accept(true));
            return;
        }
        // also after the integration failed, so not through the link
        try {
            hide.accept(false);
        } catch (RuntimeException | LinkageError e) {
            Constants.LOG.debug("Hudscope: giving back the display of a mod failed", e);
        }
    }
}
