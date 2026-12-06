package com.drehverschluss.hudscope.state;

import com.drehverschluss.hudscope.config.ClassResource;
import com.drehverschluss.hudscope.config.ClassResourcesConfig;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.player.Player;

/** The class resources of {@code class_resources.json} whose effects exist in this game, and which of them the player has. */
public final class ClassResources {
    private static List<ClassResource> configured;
    private static Map<Holder<MobEffect>, ClassResource> known = Map.of();

    private ClassResources() {}

    /** The effects shown as class resources; they do not belong in the effect rows. Unknown ids of the config are left out. */
    public static Set<Holder<MobEffect>> effects() {
        return known().keySet();
    }

    private static Map<Holder<MobEffect>, ClassResource> known() {
        List<ClassResource> entries = ClassResourcesConfig.entries();
        if (entries != configured) {
            Map<Holder<MobEffect>, ClassResource> next = new LinkedHashMap<>();
            for (ClassResource entry : entries) {
                BuiltInRegistries.MOB_EFFECT.getHolder(entry.effect()).ifPresent(effect -> next.put(effect, entry));
            }
            known = next;
            configured = entries;
        }
        return known;
    }

    static List<HudState.Resource> read(Player player) {
        List<HudState.Resource> active = new ArrayList<>();
        known().forEach((effect, entry) -> {
            MobEffectInstance instance = player.getEffect(effect);
            if (instance != null) {
                active.add(new HudState.Resource(effect, configured.indexOf(entry), instance.getAmplifier() + 1, entry.maxStacks(),
                        entry.showDuration() && !instance.isInfiniteDuration() ? instance.getDuration() : -1));
            }
        });
        return List.copyOf(active);
    }
}
