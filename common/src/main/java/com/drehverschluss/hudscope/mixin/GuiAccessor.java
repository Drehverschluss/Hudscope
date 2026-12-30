package com.drehverschluss.hudscope.mixin;

import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.components.SubtitleOverlay;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** What the game shows on the screen for a while, so the layout editor can put an example there ({@code layer.LayerSamples}). */
@Mixin(Gui.class)
public interface GuiAccessor {
    @Accessor("title")
    Component hudscope$title();

    @Accessor("title")
    void hudscope$title(Component title);

    @Accessor("subtitle")
    Component hudscope$subtitle();

    @Accessor("subtitle")
    void hudscope$subtitle(Component subtitle);

    @Accessor("titleTime")
    int hudscope$titleTime();

    @Accessor("titleTime")
    void hudscope$titleTime(int ticks);

    @Accessor("titleFadeOutTime")
    int hudscope$titleFadeOut();

    @Accessor("titleFadeOutTime")
    void hudscope$titleFadeOut(int ticks);

    @Accessor("titleStayTime")
    int hudscope$titleStay();

    @Accessor("titleStayTime")
    void hudscope$titleStay(int ticks);

    @Accessor("overlayMessageString")
    Component hudscope$message();

    @Accessor("overlayMessageString")
    void hudscope$message(Component message);

    @Accessor("overlayMessageTime")
    int hudscope$messageTime();

    @Accessor("overlayMessageTime")
    void hudscope$messageTime(int ticks);

    @Accessor("animateOverlayMessageColor")
    boolean hudscope$messageColors();

    @Accessor("animateOverlayMessageColor")
    void hudscope$messageColors(boolean animate);

    @Accessor("toolHighlightTimer")
    int hudscope$itemNameTime();

    @Accessor("toolHighlightTimer")
    void hudscope$itemNameTime(int ticks);

    @Accessor("lastToolHighlight")
    ItemStack hudscope$namedItem();

    @Accessor("lastToolHighlight")
    void hudscope$namedItem(ItemStack stack);

    @Accessor("subtitleOverlay")
    SubtitleOverlay hudscope$sounds();
}
