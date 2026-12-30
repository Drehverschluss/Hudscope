package com.drehverschluss.hudscope;

import com.drehverschluss.hudscope.compat.HudSources;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.HudscopeConfigs;
import com.drehverschluss.hudscope.config.JsonConfigFile;
import com.drehverschluss.hudscope.hud.Hud;
import com.drehverschluss.hudscope.hud.belt.XpRenderer;
import com.drehverschluss.hudscope.input.SkillKeys;
import com.drehverschluss.hudscope.layer.LayerSpots;
import com.drehverschluss.hudscope.layer.LayerWatch;
import com.drehverschluss.hudscope.screen.ConfigScreen;
import com.drehverschluss.hudscope.screen.LayoutEditorScreen;
import com.drehverschluss.hudscope.screen.book.SkillBookScreen;
import com.drehverschluss.hudscope.server.ServerLink;
import com.drehverschluss.hudscope.state.StateCollector;
import com.drehverschluss.hudscope.theme.ThemeManager;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.packs.resources.ResourceManager;

/** Client start and reload of Hudscope, called by the loader module. */
public final class HudscopeClient {
    /** Opens the config screen; not bound by default. */
    public static final KeyMapping CONFIG_KEY = new KeyMapping("key.hudscope.config", InputConstants.UNKNOWN.getValue(), "key.categories.hudscope");
    /** Opens the layout editor; not bound by default. */
    public static final KeyMapping LAYOUT_KEY = new KeyMapping("key.hudscope.layout", InputConstants.UNKNOWN.getValue(), "key.categories.hudscope");
    /** Opens the skill book; not bound by default. */
    public static final KeyMapping BOOK_KEY = new KeyMapping("key.hudscope.skill_book", InputConstants.UNKNOWN.getValue(), "key.categories.hudscope");

    private HudscopeClient() {}

    /** Client start: config and sources. */
    public static void init() {
        HudscopeConfigs.load();
        HudSources.init();
        LayerSpots.load();
    }

    /** Resources reloaded (F3+T, also once during startup): read the themes and the config again. */
    public static void onResourcesReloaded(ResourceManager manager) {
        ThemeManager.reload(manager);
        XpRenderer.clearGraphics();
        LayerSpots.reloaded();
        reload();
    }

    /** Reads the config again and allows drawing again after a failure. */
    public static List<HudscopeConfigs.Loaded> reload() {
        Hud.clearFailure();
        return HudscopeConfigs.load();
    }

    /** Start of a client tick, before the game reads its keys. */
    public static void startTick() {
        SkillKeys.tick();
    }

    /** End of a client tick. */
    public static void tick() {
        ServerLink.tick();
        StateCollector.tick();
        LayerWatch.tick();
        while (CONFIG_KEY.consumeClick()) {
            openConfig();
        }
        while (LAYOUT_KEY.consumeClick()) {
            if (!openLayoutEditor()) {
                ServerLink.say(ServerLink.editorLocked());
            }
        }
        while (BOOK_KEY.consumeClick()) {
            openSkillBook();
        }
    }

    /** In a world. Opens the screen a moment later, because the chat closes the current screen after a command. */
    public static void openConfig() {
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen == null) {
                mc.setScreen(new ConfigScreen(null));
            }
        });
    }

    /**
     * In a world with the HUD shown, like {@link #openConfig}: the layout editor needs the real HUD.
     *
     * @return false: the server sets everything the editor changes ({@link ServerLink#editorLocked})
     */
    public static boolean openLayoutEditor() {
        if (!ServerLink.editorOpen()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen == null && mc.level != null && mc.player != null) {
                mc.setScreen(new LayoutEditorScreen(null));
            }
        });
        return true;
    }

    /** In a world, like {@link #openConfig}. @return false: the option Skill Book is off, there is none */
    public static boolean openSkillBook() {
        if (!HudscopeConfig.skillBook()) {
            return false;
        }
        Minecraft mc = Minecraft.getInstance();
        mc.tell(() -> {
            if (mc.screen == null && mc.level != null && mc.player != null) {
                mc.setScreen(new SkillBookScreen(null));
            }
        });
        return true;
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
