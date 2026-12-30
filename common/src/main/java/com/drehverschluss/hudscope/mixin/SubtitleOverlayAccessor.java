package com.drehverschluss.hudscope.mixin;

import java.util.List;
import net.minecraft.client.gui.components.SubtitleOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The subtitles for sounds ({@code layer.LayerSamples}). */
@Mixin(SubtitleOverlay.class)
public interface SubtitleOverlayAccessor {
    /** Of a class nobody else can name: {@link SubtitleAccessor}. */
    @Accessor("subtitles")
    List<?> hudscope$subtitles();

    @Accessor("isListening")
    boolean hudscope$listening();

    @Accessor("isListening")
    void hudscope$listening(boolean listening);
}
