package com.drehverschluss.hudscope;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.JsonConfigFile;
import com.drehverschluss.hudscope.hud.Hud;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;

/** Client start and reload of Hudscope, called by the loader module. */
public final class HudscopeClient {
    private HudscopeClient() {}

    /** Client start: config and sources. */
    public static void init() {
        HudscopeConfig.load();
        HudSources.init();
    }

    /** Resources reloaded (F3+T, also once during startup): read the config again. */
    public static void onResourcesReloaded() {
        reload();
    }

    /** Reads the config again and allows drawing again after a failure. */
    public static JsonConfigFile.Result reload() {
        Hud.clearFailure();
        return HudscopeConfig.load();
    }

    /** {@code /hudscope reload}: reloads and returns the chat lines for the player. */
    public static List<Component> reloadCommand() {
        JsonConfigFile.Result result = reload();
        String file = HudscopeConfig.SPEC.displayPath();
        List<Component> lines = new ArrayList<>();
        if (result.broken() != null) {
            lines.add(Component.translatable("message.hudscope.reload.broken", file, result.broken(),
                    result.backup() != null ? result.backup() : "-").withStyle(ChatFormatting.RED));
        } else if (result.warnings() > 0) {
            lines.add(Component.translatable("message.hudscope.reload.corrected", file, result.warnings(),
                    result.backup() != null ? result.backup() : "-").withStyle(ChatFormatting.YELLOW));
        }
        lines.add(Component.translatable(HudscopeConfig.enabled() ? "message.hudscope.reload.on" : "message.hudscope.reload.off", file));
        return lines;
    }
}
