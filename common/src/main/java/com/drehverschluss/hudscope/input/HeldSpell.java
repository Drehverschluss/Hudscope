package com.drehverschluss.hudscope.input;

import com.drehverschluss.hudscope.compat.ModLink;

/** A spell (or a function of the controls screen) while the key that started it is held. */
public interface HeldSpell {
    /** At the start of every client tick, before the game reads its keys. @return false: it is over, also if the key is still held */
    boolean tick();

    /** The key was let go, or something else ended it (a screen, another bar, death ...). Must leave nothing pressed. Called once. */
    void stop();

    /** The same with every call through the connection to the mod. */
    static HeldSpell guarded(ModLink link, HeldSpell held) {
        return held == null ? null : new HeldSpell() {
            @Override
            public boolean tick() {
                return link.get(held::tick, false);
            }

            @Override
            public void stop() {
                link.run(held::stop);
            }
        };
    }
}
