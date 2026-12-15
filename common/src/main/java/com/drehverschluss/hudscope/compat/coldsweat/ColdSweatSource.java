package com.drehverschluss.hudscope.compat.coldsweat;

import com.drehverschluss.hudscope.compat.ModLink;
import com.drehverschluss.hudscope.compat.TemperatureSource;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.state.HudState;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

/**
 * Entry to the Cold Sweat integration, without any Cold Sweat class itself. Smooths the values once per tick like Cold Sweat's
 * own HUD (body: half the distance per tick; world: a tenth, "Temperature Smoothing"), and notices hits by cold and heat from
 * the damage type the client gets with every hit.
 */
public final class ColdSweatSource implements TemperatureSource {
    public static final String MOD_ID = "cold_sweat";
    private static final Set<ResourceLocation> COLD = Set.of(id("cold"), id("cold_scaling"));
    private static final Set<ResourceLocation> HEAT = Set.of(id("hot"), id("hot_scaling"));

    private final ModLink link = new ModLink("Cold Sweat", "the health orb shows no ice or heat, Cold Sweat's own temperature display is back");
    private Player player;
    private double body;
    private double world;
    private int lastHurtTime;
    private long coldHitAt;
    private long heatHitAt;
    /** The values of the last tick, null before the first one. */
    private HudState.Temperature last;
    /** A new player object waits at most this many ticks for its temperature from the server. */
    private static final int SYNC_TICKS = 10;

    /** Values of one tick as Cold Sweat has them; the world temperature already in the unit of the player. */
    record Raw(double body, double world, double freezingPoint, double burningPoint, double freeze, double scorch, double frozenShare, boolean thermometer,
               boolean celsius, int offset, double smoothing, boolean showFrozen, boolean bobbing, boolean icon, boolean readout, boolean gauge,
               boolean highContrast, boolean itemNameUp) {}

    public ModLink link() {
        return link;
    }

    /** The integration runs: Cold Sweat's own temperature displays are replaced. */
    public boolean active() {
        return link.works() && HudscopeConfig.temperatureEnabled();
    }

    @Override
    public HudState.Temperature read(Player p) {
        if (!HudscopeConfig.temperatureEnabled()) {
            player = null;
            last = null;
            return HudState.Temperature.ABSENT;
        }
        Raw raw = link.get(() -> ColdSweatTemperature.read(p), null);
        if (raw == null) {
            return HudState.Temperature.ABSENT;
        }
        if (p != player) { // new world, respawn, other dimension: start at the value, like Cold Sweat
            if (last != null && p.tickCount < SYNC_TICKS && raw.body() == 0) {
                // the new player is at 0 until the server sends the temperature: keep showing the last values meanwhile
                return last;
            }
            player = p;
            body = raw.body();
            world = raw.world();
            lastHurtTime = p.hurtTime;
        }
        body += (raw.body() - body) / 2;
        double diff = raw.world() - world;
        world += Math.abs(diff) <= 1 ? diff : Math.signum(diff) * Math.max(Math.abs(diff) / Math.max(1, raw.smoothing()), 0.25);
        hits(p);
        int[] gauge = link.get(() -> ColdSweatTemperature.gauge(world, raw.celsius(), raw.freezingPoint(), raw.burningPoint()), new int[]{0, 0xE0E0E0});
        int frozen = (int) Math.round(p.getMaxHealth() * raw.frozenShare() * raw.freeze());
        return last = new HudState.Temperature(link.works(), (float) body, (float) raw.freeze(), (float) raw.scorch(), frozen, raw.showFrozen(), raw.bobbing(), raw.thermometer(),
                (float) world, raw.celsius(), raw.offset(), gauge[0], gauge[1], raw.icon(), raw.readout(), raw.gauge(), raw.highContrast(), raw.itemNameUp(),
                coldHitAt, heatHitAt);
    }

    /** A new hit this tick (hurt time went up): by cold or by heat? */
    private void hits(Player p) {
        if (p.hurtTime > lastHurtTime) {
            DamageSource source = p.getLastDamageSource();
            ResourceLocation type = source == null ? null : source.typeHolder().unwrapKey().map(k -> k.location()).orElse(null);
            if (COLD.contains(type)) {
                coldHitAt = Util.getMillis();
            } else if (HEAT.contains(type)) {
                heatHitAt = Util.getMillis();
            }
        }
        lastHurtTime = p.hurtTime;
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
