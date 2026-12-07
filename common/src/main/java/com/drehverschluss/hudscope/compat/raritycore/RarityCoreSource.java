package com.drehverschluss.hudscope.compat.raritycore;

import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.compat.RaritySource;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.item.ItemStack;

/**
 * The rarity backgrounds of RarityCore (tested with 1211.14.9), through method handles on its internal classes. RarityCore adds a
 * background of 16 x 16 at the end of {@code GuiGraphics.renderItemDecorations}, except while its switch for tooltip items is on.
 */
public final class RarityCoreSource implements RaritySource {
    public static final String MOD_ID = "raritycore";

    private final ModLink link = new ModLink("RarityCore", "its backgrounds in the hotbar are 16 x 16 and do not fill the slots");
    private final Access access = link.get(Access::new, null);

    @Override
    public boolean active() {
        return link.works();
    }

    @Override
    public void background(GuiGraphics g, ItemStack stack, int x, int y, int size) {
        link.run(() -> access.draw(g, stack, x, y, size));
    }

    @Override
    public void withoutOwn(Runnable draw) {
        // null: the switch could not be used
        Boolean before = link.get(() -> {
            boolean on = access.isOff();
            access.setOff(true);
            return on;
        }, null);
        try {
            draw.run();
        } finally {
            if (before != null) {
                link.run(() -> access.setOff(before));
            }
        }
    }

    private static final class Access {
        private final MethodHandle draw;
        private final MethodHandle isOff;
        private final MethodHandle setOff;

        Access() {
            try {
                MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                draw = lookup.findStatic(Class.forName("org.yanbwe.raritycore.client.ItemBorderRenderer"), "renderRarityBorderScaled",
                        MethodType.methodType(void.class, GuiGraphics.class, ItemStack.class, int.class, int.class, int.class, int.class));
                Class<?> exclusion = Class.forName("org.yanbwe.raritycore.client.RarityExclusionManager");
                isOff = lookup.findStatic(exclusion, "isRenderingTooltipItem", MethodType.methodType(boolean.class));
                setOff = lookup.findStatic(exclusion, "setRenderingTooltipItem", MethodType.methodType(void.class, boolean.class));
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException(e);
            }
        }

        void draw(GuiGraphics g, ItemStack stack, int x, int y, int size) {
            try {
                draw.invokeExact(g, stack, x, y, size, size);
            } catch (Throwable e) {
                throw failed(e);
            }
        }

        /** RarityCore adds no backgrounds at the moment. */
        boolean isOff() {
            try {
                return (boolean) isOff.invokeExact();
            } catch (Throwable e) {
                throw failed(e);
            }
        }

        void setOff(boolean off) {
            try {
                setOff.invokeExact(off);
            } catch (Throwable e) {
                throw failed(e);
            }
        }

        private static IllegalStateException failed(Throwable e) {
            return new IllegalStateException(e);
        }
    }
}
