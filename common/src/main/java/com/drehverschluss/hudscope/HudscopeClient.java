package com.drehverschluss.hudscope;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.HudscopeConfigs;
import com.drehverschluss.hudscope.config.JsonConfigFile;
import com.drehverschluss.hudscope.hud.Hud;
import com.drehverschluss.hudscope.hud.belt.XpRenderer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Client start and reload of Hudscope, called by the loader module. */
public final class HudscopeClient {
    private HudscopeClient() {}

    /** Client start: config and sources. */
    public static void init() {
        HudscopeConfigs.load();
        HudSources.init();
    }

    /** Resources reloaded (F3+T, also once during startup): read the config and the graphics of the medallion again. */
    public static void onResourcesReloaded() {
        XpRenderer.clearGraphics();
        reload();
    }

    /** Reads the config again and allows drawing again after a failure. */
    public static List<HudscopeConfigs.Loaded> reload() {
        Hud.clearFailure();
        return HudscopeConfigs.load();
    }

    /** {@code /hudscope reload}: reloads and returns the chat lines for the player. */
    public static List<Component> reloadCommand() {
        List<Component> lines = new ArrayList<>();
        for (HudscopeConfigs.Loaded file : reload()) {
            JsonConfigFile.Result result = file.result();
            String path = file.spec().displayPath();
            String backup = result.backup() != null ? result.backup() : "-";
            if (result.broken() != null) {
                lines.add(Component.translatable("message.hudscope.reload.broken", path, result.broken(), backup).withStyle(ChatFormatting.RED));
            } else if (result.warnings() > 0) {
                lines.add(Component.translatable("message.hudscope.reload.corrected", path, result.warnings(), backup).withStyle(ChatFormatting.YELLOW));
            }
        }
        lines.add(Component.translatable(HudscopeConfig.enabled() ? "message.hudscope.reload.on" : "message.hudscope.reload.off",
                HudscopeConfig.SPEC.displayPath()));
        return lines;
    }
}
