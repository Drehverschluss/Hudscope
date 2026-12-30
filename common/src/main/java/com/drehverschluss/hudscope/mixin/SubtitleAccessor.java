package com.drehverschluss.hudscope.mixin;

import java.util.List;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

/** One subtitle for a sound: whether the game would show it ({@code layer.LayerSamples}). */
@Mixin(targets = "net.minecraft.client.gui.components.SubtitleOverlay$Subtitle")
public interface SubtitleAccessor {
    @Accessor("playedAt")
    List<?> hudscope$playedAt();

    @Invoker("isAudibleFrom")
    boolean hudscope$audible(Vec3 ear);

    @Invoker("purgeOldInstances")
    void hudscope$purge(double displayTime);
}
