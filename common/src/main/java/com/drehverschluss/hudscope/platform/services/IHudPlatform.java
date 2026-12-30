package com.drehverschluss.hudscope.platform.services;

import com.drehverschluss.hudscope.input.KeyOverlaps;
import com.drehverschluss.hudscope.skill.SpellBinding;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Set;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.effect.MobEffectInstance;

/**
 * Client-side loader parts the HUD needs. Loaded only on the client ({@code ClientServices}), never on a dedicated
 * server.
 */
public interface IHudPlatform {
    /** Id of the orb core shader ({@code assets/hudscope/shaders/core/orb.json}). */
    String ORB_SHADER = "orb";

    /**
     * The orb core shader {@code hudscope:orb}, registered by the loader module when the shaders are (re)loaded; null
     * while it is not loaded (failed to compile, missing in a resource pack, not loaded yet). The HUD then draws the
     * orbs with {@code GuiGraphics} instead.
     */
    ShaderInstance orbShader();

    /** Why {@link #orbShader()} is null (for the log), or null when the shader is there. */
    String orbShaderProblem();

    /** RunelessRPG: calls the listener on every "not enough mana". Only if RunelessRPG is installed. */
    void onManaInsufficient(Runnable listener);

    /** False if the mod of the effect does not want it shown in the HUD. */
    boolean isEffectVisible(MobEffectInstance effect);

    /**
     * Lets the mod of the effect draw its own HUD icon, 18 x 18 at (x, y).
     *
     * @return false: the mod has no own drawing, nothing was drawn
     */
    boolean drawEffectIcon(MobEffectInstance effect, GuiGraphics g, int x, int y, float alpha);

    /** Ids of all HUD layers of the game and the mods; empty until a world was shown. */
    Set<ResourceLocation> hudLayers();

    /** One of the layers of the game Hudscope draws itself while its HUD is on. */
    boolean replacedLayer(ResourceLocation id);

    /** Puts a key mapping on this key. @param modifier {@code SHIFT}, {@code CONTROL}, {@code ALT}, or empty; ignored by a loader without combinations */
    void bind(KeyMapping mapping, InputConstants.Key key, String modifier);

    /** The key and modifier a key mapping has now; null: none. */
    SpellBinding bound(KeyMapping mapping);

    /** How the keys of two mappings go together in the game; {@code mine} is one of Hudscope, which only works while no screen is open. */
    KeyOverlaps.Kind overlap(KeyMapping mine, KeyMapping other);

    /** Only when the server just asked for it, so it knows the message. */
    void sendToServer(CustomPacketPayload payload);

    /** Registers a class with static event listeners of another mod on the game event bus, or unregisters it. */
    void setEventListener(Class<?> listeners, boolean registered);
}
