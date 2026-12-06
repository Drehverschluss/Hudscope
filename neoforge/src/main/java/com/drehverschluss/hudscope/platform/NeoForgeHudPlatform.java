package com.drehverschluss.hudscope.platform;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.client.RunelessEvents;
import com.drehverschluss.hudscope.platform.services.IHudPlatform;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * NeoForge side of {@link IHudPlatform}: registers the orb core shader on every shader (re)load. A shader that fails to
 * load (missing file, compile error, broken resource pack) never stops the game: the shader is then null and the HUD
 * falls back to drawing the orbs with {@code GuiGraphics} (the HUD logs that once).
 */
public class NeoForgeHudPlatform implements IHudPlatform {
    public static final ResourceLocation ORB_SHADER_ID = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, ORB_SHADER);

    private static volatile ShaderInstance orbShader;
    private static volatile String orbShaderProblem = "the shaders were not loaded yet";

    /** Client start (mod event bus). */
    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterShadersEvent.class, NeoForgeHudPlatform::onRegisterShaders);
    }

    private static void onRegisterShaders(RegisterShadersEvent event) {
        try {
            ShaderInstance shader = new ShaderInstance(event.getResourceProvider(), ORB_SHADER_ID, DefaultVertexFormat.POSITION_TEX);
            event.registerShader(shader, loaded -> {
                orbShader = loaded;
                orbShaderProblem = null;
            });
        } catch (Exception | LinkageError e) {
            orbShader = null;
            orbShaderProblem = e.toString();
            Constants.LOG.debug("Hudscope: loading the core shader {} failed", ORB_SHADER_ID, e);
        }
    }

    @Override
    public ShaderInstance orbShader() {
        return orbShader;
    }

    @Override
    public String orbShaderProblem() {
        return orbShaderProblem;
    }

    @Override
    public void onManaInsufficient(Runnable listener) {
        RunelessEvents.onManaInsufficient(listener);
    }

    @Override
    public void setEventListener(Class<?> listeners, boolean registered) {
        if (registered) {
            NeoForge.EVENT_BUS.register(listeners);
        } else {
            NeoForge.EVENT_BUS.unregister(listeners);
        }
    }
}
