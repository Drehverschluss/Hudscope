package com.drehverschluss.hudscope.mixin;

import com.drehverschluss.hudscope.layer.LayerCapture;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.MeshData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Lets {@link LayerCapture} see what a HUD layer draws, for one frame a second. Without it the layout editor does not know where the layers of other mods are. */
@Mixin(BufferUploader.class)
public abstract class BufferUploaderMixin {
    @Inject(method = "_drawWithShader", at = @At("HEAD"), cancellable = true)
    private static void hudscope$look(MeshData mesh, CallbackInfo ci) {
        look(mesh, true, ci);
    }

    /** The mod has set up its shader itself. */
    @Inject(method = "draw", at = @At("HEAD"), cancellable = true)
    private static void hudscope$lookOwnShader(MeshData mesh, CallbackInfo ci) {
        look(mesh, false, ci);
    }

    @Unique
    private static void look(MeshData mesh, boolean shader, CallbackInfo ci) {
        if (LayerCapture.running() && LayerCapture.mesh(mesh, shader)) {
            mesh.close();
            ci.cancel();
        }
    }
}
