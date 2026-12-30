package com.drehverschluss.hudscope.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import org.joml.Vector3f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The light on items in the HUD, for a picture of them ({@code layer.LayerRecording}). */
@Mixin(value = RenderSystem.class, remap = false)
public interface RenderSystemAccessor {
    @Accessor("shaderLightDirections")
    static Vector3f[] hudscope$lights() {
        throw new AssertionError();
    }
}
