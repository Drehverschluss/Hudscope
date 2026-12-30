package com.drehverschluss.hudscope.platform;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.client.LayerControl;
import com.drehverschluss.hudscope.client.RunelessEvents;
import com.drehverschluss.hudscope.hud.Hud;
import com.drehverschluss.hudscope.input.KeyOverlaps;
import com.drehverschluss.hudscope.platform.services.IHudPlatform;
import com.drehverschluss.hudscope.skill.SpellBinding;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.event.RegisterShadersEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * NeoForge side of {@link IHudPlatform}: registers the orb core shader on every shader (re)load. A shader that fails to
 * load (missing file, compile error, broken resource pack) never stops the game: the shader is then null and the HUD
 * falls back to drawing the orbs with {@code GuiGraphics} (the HUD logs that once).
 */
public class NeoForgeHudPlatform implements IHudPlatform {
    public static final ResourceLocation ORB_SHADER_ID = ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, ORB_SHADER);

    private static final int EFFECT_BOX_INSET = 3;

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
    public boolean isEffectVisible(MobEffectInstance effect) {
        return IClientMobEffectExtensions.of(effect).isVisibleInGui(effect);
    }

    @Override
    public boolean drawEffectIcon(MobEffectInstance effect, GuiGraphics g, int x, int y, float alpha) {
        // mods get the corner of the 24 x 24 vanilla box
        return IClientMobEffectExtensions.of(effect).renderGuiIcon(effect, Minecraft.getInstance().gui, g, x - EFFECT_BOX_INSET, y - EFFECT_BOX_INSET, 0f, alpha);
    }

    @Override
    public Set<ResourceLocation> hudLayers() {
        return LayerControl.knownLayers();
    }

    @Override
    public boolean replacedLayer(ResourceLocation id) {
        return LayerControl.REPLACED.contains(id) && Hud.isActive();
    }

    @Override
    public void bind(KeyMapping mapping, InputConstants.Key key, String modifier) {
        mapping.setKeyModifierAndCode(modifier.isEmpty() ? KeyModifier.NONE : KeyModifier.valueOf(modifier), key);
    }

    @Override
    public SpellBinding bound(KeyMapping mapping) {
        KeyModifier modifier = mapping.getKeyModifier();
        return mapping.isUnbound() ? null : new SpellBinding(mapping.saveString(), modifier == KeyModifier.NONE ? "" : modifier.name());
    }

    /**
     * Not {@code KeyMapping.same}: that also counts "1" and "Shift+1", but NeoForge only presses the one with the modifier then, and it counts
     * keys that only work in a screen.
     */
    @Override
    public KeyOverlaps.Kind overlap(KeyMapping mine, KeyMapping other) {
        IKeyConflictContext context = other.getKeyConflictContext();
        if (mine.isUnbound() || other.isUnbound() || !KeyConflictContext.IN_GAME.conflicts(context) && !context.conflicts(KeyConflictContext.IN_GAME)) {
            return KeyOverlaps.Kind.NONE;
        }
        if (mine.getKey().equals(other.getKey())) {
            return mine.getKeyModifier() == other.getKeyModifier() ? KeyOverlaps.Kind.SAME : KeyOverlaps.Kind.NONE;
        }
        boolean held = other.getKeyModifier() == KeyModifier.NONE && mine.getKeyModifier().matches(other.getKey())
                || mine.getKeyModifier() == KeyModifier.NONE && other.getKeyModifier().matches(mine.getKey());
        return held ? KeyOverlaps.Kind.MODIFIER : KeyOverlaps.Kind.NONE;
    }

    @Override
    public void sendToServer(CustomPacketPayload payload) {
        PacketDistributor.sendToServer(payload);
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
