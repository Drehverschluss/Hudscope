package com.drehverschluss.hudscope.compat;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/** The rarity background another mod (RarityCore) draws behind items, so it can fill the sockets of the belt. Must not throw. */
public interface RaritySource {
    RaritySource NONE = new RaritySource() {
        @Override
        public boolean active() {
            return false;
        }

        @Override
        public void background(GuiGraphics g, ItemStack stack, int x, int y, int size) {}

        @Override
        public void withoutOwn(Runnable draw) {
            draw.run();
        }
    };

    /** False: Hudscope draws no backgrounds; if the mod is there, it draws its own. */
    boolean active();

    /** Draws the background of the item in this size, if the settings of the mod give it one. */
    void background(GuiGraphics g, ItemStack stack, int x, int y, int size);

    /** Draws items without the backgrounds the mod would add to them. Exceptions of {@code draw} pass through. */
    void withoutOwn(Runnable draw);
}
