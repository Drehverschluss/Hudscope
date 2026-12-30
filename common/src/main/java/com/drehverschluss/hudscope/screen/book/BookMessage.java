package com.drehverschluss.hudscope.screen.book;

import java.util.Arrays;
import net.minecraft.network.chat.Component;

/**
 * What the skill book says in its box on the right page. Every message has a short form ({@code <key>.short}) with the same arguments, which is
 * shown where the long one does not fit.
 *
 * @param warning in white on red
 */
record BookMessage(String key, boolean warning, Object... args) {
    static BookMessage of(String key, Object... args) {
        return new BookMessage(key, false, args);
    }

    static BookMessage warning(String key, Object... args) {
        return new BookMessage(key, true, args);
    }

    Component full() {
        return Component.translatable("hudscope.book." + key, args);
    }

    Component brief() {
        return Component.translatable("hudscope.book." + key + ".short", args);
    }

    @Override
    public String toString() {
        return key + Arrays.toString(args);
    }
}
