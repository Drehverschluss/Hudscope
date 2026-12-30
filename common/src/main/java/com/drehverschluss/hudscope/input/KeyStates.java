package com.drehverschluss.hudscope.input;

import com.drehverschluss.hudscope.mixin.KeyMappingAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

/** Pressing the key mappings of the game and of other mods without a key. */
public final class KeyStates {
    private KeyStates() {}

    /** Both are on the same key (whatever modifier they have). */
    public static boolean sameKey(KeyMapping a, KeyMapping b) {
        return !a.isUnbound() && a.saveString().equals(b.saveString());
    }

    /** Lets the mapping go, unless the player holds its own key right now. */
    public static void release(KeyMapping mapping) {
        mapping.setDown(Minecraft.getInstance().screen == null && !mapping.isUnbound() && physicallyDown(InputConstants.getKey(mapping.saveString())));
    }

    private static boolean physicallyDown(InputConstants.Key key) {
        long window = Minecraft.getInstance().getWindow().getWindow();
        return switch (key.getType()) {
            case KEYSYM -> InputConstants.isKeyDown(window, key.getValue());
            case MOUSE -> GLFW.glfwGetMouseButton(window, key.getValue()) == GLFW.GLFW_PRESS;
            case SCANCODE -> false;
        };
    }

    /** One more press for whoever counts them ({@code consumeClick}). */
    public static void click(KeyMapping mapping) {
        if ((Object) mapping instanceof KeyMappingAccessor access) {
            access.hudscope$setClickCount(access.hudscope$getClickCount() + 1);
        }
    }

    /** Takes all presses away. @return how many there were */
    public static int takeClicks(KeyMapping mapping) {
        int clicks = 0;
        while (mapping.consumeClick()) {
            clicks++;
        }
        return clicks;
    }
}
