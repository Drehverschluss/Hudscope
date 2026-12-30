package com.drehverschluss.hudscope.server;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.ConfigKey;
import com.drehverschluss.hudscope.config.HudArea;
import com.drehverschluss.hudscope.config.HudscopeConfig;
import com.drehverschluss.hudscope.config.ServerRules;
import com.drehverschluss.hudscope.layer.LayerWatch;
import com.drehverschluss.hudscope.platform.ClientServices;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * The other end of {@link HudscopeServer} in the game of a player (client only): takes what the server sets, forgets it on the way out, and
 * says what the player may change here. The server checks everything itself, this only decides what the screens offer.
 */
public final class ServerLink {
    private static final int LOGGED_WARNINGS = 5;
    /** The server has a Hudscope that can set something, also if it sets nothing right now. */
    private static boolean present;
    /** Until when the own layout goes back to {@link #ownBefore} if the server takes over what was just adopted from the editor. */
    private static long adoptUntil;
    private static HudscopeConfig.Snapshot ownBefore;

    private ServerLink() {}

    /** Before and after every connection: only the own settings count. */
    public static void clear() {
        present = false;
        ownBefore = null;
        HudscopeConfig.rules(ServerRules.NONE);
    }

    public static void rules(byte[] data) {
        List<String> warnings = new ArrayList<>();
        ServerRules next = ServerRules.fromBytes(data, ServerRules.MOST_FROM_SERVER, warnings);
        warnings.stream().limit(LOGGED_WARNINGS).forEach(line -> Constants.LOG.warn("Hudscope: settings from the server: {}", line));
        if (next == null) {
            Constants.LOG.warn("Hudscope: the settings from the server cannot be used, nothing changes");
            return;
        }
        present = true;
        if (!next.locked().equals(HudscopeConfig.rules().locked())) {
            Constants.LOG.info("Hudscope: set by this server: {}", next.locked().isEmpty() ? "nothing" : next.locked());
        }
        Set<HudArea> before = HudscopeConfig.rules().locked();
        HudscopeConfig.rules(next);
        HudscopeConfig.Snapshot own = ownBefore;
        ownBefore = null;
        if (own != null && System.currentTimeMillis() < adoptUntil) {
            // what was tried out in the editor belongs to the server now, the own layout is again as it was
            List<ConfigKey<?>> keys = next.locked().stream().filter(area -> !before.contains(area)).<ConfigKey<?>>flatMap(area -> area.keys().stream()).toList();
            HudscopeConfig.restoreOwn(own, keys);
            if (!LayerWatch.ownScreen(Minecraft.getInstance().screen)) {
                // the editor was closed already and saved what was tried out
                HudscopeConfig.save();
            }
        }
    }

    /** Every client tick: without the permission there is no draft. */
    public static void tick() {
        if (HudscopeConfig.drafting() && !operator()) {
            HudscopeConfig.endDraft();
        }
    }

    /** The server wants the layout, because this player told it to take it. */
    public static void asked(byte[] data) {
        Set<HudArea> areas = EnumSet.noneOf(HudArea.class);
        List<String> names = Arrays.asList(new String(data, StandardCharsets.UTF_8).split(","));
        for (HudArea area : HudArea.values()) {
            if (names.contains(area.key())) {
                areas.add(area);
            }
        }
        byte[] layout = ServerRules.toBytes(areas, HudscopeConfig.forServer());
        if (layout.length > ServerRules.MOST_FROM_PLAYER) {
            say(ServerTexts.of("adopt.too_large").withStyle(ChatFormatting.RED));
            return;
        }
        ClientServices.HUD.sendToServer(new HudPayload.Layout(layout));
    }

    /**
     * Button of the layout editor: the same as the command, which has been asked already.
     *
     * @param before the settings when the editor was opened. If the server did not set the layout yet, the editor changed the own one so far;
     *               that one goes back to them
     */
    public static void adopt(HudscopeConfig.Snapshot before) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            ownBefore = before;
            adoptUntil = System.currentTimeMillis() + HudscopeServer.ANSWER_MILLIS;
            player.connection.sendCommand(Constants.MOD_ID + " server adopt confirm");
        }
    }

    /** The player may set the HUD for everyone on this server. */
    public static boolean operator() {
        LocalPlayer player = Minecraft.getInstance().player;
        return present && player != null && player.hasPermissions(HudscopeServer.LEVEL);
    }

    /** There is something to do in the layout editor: the server leaves a part of it to the player, or the player is an operator. */
    public static boolean editorOpen() {
        return operator() || !HudscopeConfig.locked(HudArea.LAYOUT) || !HudscopeConfig.locked(HudArea.DISPLAYS);
    }

    /** "This server sets the layout." */
    public static MutableComponent locked(HudArea area) {
        return Component.translatable("hudscope.locked." + area.key());
    }

    /** Why the layout editor does not open. */
    public static MutableComponent editorLocked() {
        return locked(HudArea.LAYOUT).append(" ").append(Component.translatable("hudscope.locked.back"));
    }

    /** Only in the own chat. */
    public static void say(Component text) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player != null) {
            player.displayClientMessage(text, false);
        }
    }
}
