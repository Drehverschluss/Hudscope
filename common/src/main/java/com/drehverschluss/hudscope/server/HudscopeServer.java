package com.drehverschluss.hudscope.server;

import com.drehverschluss.hudscope.Constants;
import com.drehverschluss.hudscope.config.HudArea;
import com.drehverschluss.hudscope.config.JsonConfigFile;
import com.drehverschluss.hudscope.config.ServerRules;
import com.drehverschluss.hudscope.platform.Services;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.BiFunction;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/**
 * The part of Hudscope on a dedicated server: what the server sets for the HUD of its players ({@code config/hudscope/server.json}), sent to
 * everyone who joins and again after every change, and the command {@code /hudscope server}. Single player worlds and LAN have none of it.
 * <p>
 * A layout comes from the game of an operator, and only when the server asked for it. Whether someone may do that is decided here, never by the
 * game of the player. No client class here.
 */
public final class HudscopeServer {
    /** Like {@code /op}. */
    public static final int LEVEL = 3;
    static final long ANSWER_MILLIS = 10_000;
    private static final int LOGGED_WARNINGS = 5;
    private static final int LOGGED_LENGTH = 300;
    private static final String ALL = "all";
    private static final String CONFIRM = "confirm";

    private record Asked(Set<HudArea> areas, long until) {}

    private static final JsonConfigFile FILE = new JsonConfigFile(ServerRules.SPEC);
    private static final Map<UUID, Asked> ASKED = new HashMap<>();
    /** Who sent something nobody asked for: one line in the log each. */
    private static final Set<UUID> REPORTED = new HashSet<>();
    private static ServerRules rules = ServerRules.NONE;

    private HudscopeServer() {}

    // ------------------------------------------------------------------------------------------------ server and players

    public static void started(MinecraftServer server) {
        ASKED.clear();
        REPORTED.clear();
        rules = ServerRules.NONE;
        if (server.isDedicatedServer()) {
            load();
        }
    }

    public static void joined(ServerPlayer player) {
        if (player.server.isDedicatedServer()) {
            send(player);
        }
    }

    public static void left(ServerPlayer player) {
        ASKED.remove(player.getUUID());
        REPORTED.remove(player.getUUID());
    }

    /** @return false: the player has no Hudscope that knows this */
    private static boolean send(ServerPlayer player) {
        if (!Services.NETWORK.knows(player, HudPayload.Rules.TYPE)) {
            return false;
        }
        Services.NETWORK.send(player, new HudPayload.Rules(rules.toBytes()));
        return true;
    }

    /** To everyone. @return how many got it */
    private static int sendAll(MinecraftServer server) {
        return (int) server.getPlayerList().getPlayers().stream().filter(HudscopeServer::send).count();
    }

    /** Reads the file. One that cannot be used locks nothing. */
    private static JsonConfigFile.Result load() {
        JsonConfigFile.Result result = FILE.load();
        rules = ServerRules.of(result.values());
        int size = rules.toBytes().length;
        if (size > ServerRules.MOST_FROM_SERVER) {
            Constants.LOG.error("Hudscope config {}: {} bytes are too much to send (at most {}), nothing is locked", ServerRules.SPEC.displayPath(), size,
                    ServerRules.MOST_FROM_SERVER);
            rules = ServerRules.NONE;
        }
        if (result.broken() != null) {
            Constants.LOG.warn("Hudscope config {}: not usable, so nothing is locked", ServerRules.SPEC.displayPath());
        }
        Constants.LOG.info("Hudscope config {}: loaded, set by the server: {}", ServerRules.SPEC.displayPath(), names(rules.locked()));
        return result;
    }

    private static String names(Set<HudArea> areas) {
        return areas.isEmpty() ? "nothing" : String.join(", ", areas.stream().map(HudArea::key).toList());
    }

    /** The layout of an operator. Anything that was not asked for, is too large or cannot be read changes nothing. */
    public static void received(ServerPlayer player, byte[] data) {
        Asked asked = ASKED.remove(player.getUUID());
        String name = player.getGameProfile().getName();
        if (asked == null || System.currentTimeMillis() > asked.until || !player.server.isDedicatedServer() || !player.hasPermissions(LEVEL)) {
            if (REPORTED.add(player.getUUID())) {
                Constants.LOG.warn("Hudscope: ignored a layout from {}: {}", name, player.hasPermissions(LEVEL) ? "not asked for" : "no permission");
            }
            return;
        }
        List<String> warnings = new ArrayList<>();
        ServerRules read = ServerRules.fromBytes(data, ServerRules.MOST_FROM_PLAYER, warnings);
        warnings.stream().limit(LOGGED_WARNINGS).forEach(line -> Constants.LOG.warn("Hudscope: layout from {}: {}", name,
                line.substring(0, Math.min(LOGGED_LENGTH, line.length()))));
        if (read == null) {
            player.sendSystemMessage(ServerTexts.of("adopt.unusable").withStyle(ChatFormatting.RED));
            return;
        }
        ServerRules next = rules.adopt(asked.areas, read.values());
        if (next.toBytes().length > ServerRules.MOST_FROM_SERVER) {
            player.sendSystemMessage(ServerTexts.of("adopt.too_large").withStyle(ChatFormatting.RED));
            return;
        }
        CommandSourceStack source = player.createCommandSourceStack();
        change(source, next, ServerTexts.of("adopt.done", ServerTexts.areas(asked.areas)));
    }

    /** Writes and sends the new rules and says so. */
    private static void change(CommandSourceStack source, ServerRules next, Component done) {
        rules = next;
        boolean saved = FILE.save(next.values());
        int reached = sendAll(source.getServer());
        Constants.LOG.info("Hudscope: {} changed what the server sets, now: {}; {} of {} players have it", source.getTextName(), names(next.locked()), reached,
                source.getServer().getPlayerCount());
        tell(source, done);
        tell(source, reached(source.getServer(), reached));
        if (!saved) {
            tell(source, ServerTexts.of("not_saved", ServerRules.SPEC.displayPath()).withStyle(ChatFormatting.RED));
        }
    }

    private static Component reached(MinecraftServer server, int reached) {
        int all = server.getPlayerCount();
        return ServerTexts.of(reached < all ? "reached.some" : "reached", reached, all).withStyle(ChatFormatting.GRAY);
    }

    /** Also with the game rule {@code sendCommandFeedback} off: these are questions and results somebody waits for. */
    private static void tell(CommandSourceStack source, Component text) {
        ServerPlayer player = source.getPlayer();
        if (player != null) {
            player.sendSystemMessage(text);
        } else {
            source.sendSuccess(() -> text, false);
        }
    }

    // ------------------------------------------------------------------------------------------------ command

    /** {@code /hudscope server}, only for a dedicated server. */
    public static LiteralArgumentBuilder<CommandSourceStack> command() {
        LiteralArgumentBuilder<CommandSourceStack> adopt = Commands.literal("adopt").executes(c -> ask(c.getSource(), editorAreas(), null))
                .then(Commands.literal(CONFIRM).executes(c -> adopt(c.getSource(), editorAreas())));
        LiteralArgumentBuilder<CommandSourceStack> server = Commands.literal("server").requires(source -> source.hasPermission(LEVEL))
                .executes(c -> status(c.getSource()))
                .then(Commands.literal("status").executes(c -> status(c.getSource())))
                .then(Commands.literal("reload").executes(c -> reload(c.getSource())))
                .then(perArea("lock", (source, areas) -> lock(source, areas, true)))
                .then(perArea("unlock", (source, areas) -> lock(source, areas, false)));
        areas().forEach((name, areas) -> adopt.then(Commands.literal(name).executes(c -> ask(c.getSource(), areas, name))
                .then(Commands.literal(CONFIRM).executes(c -> adopt(c.getSource(), areas)))));
        return Commands.literal(Constants.MOD_ID).then(server.then(adopt));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> perArea(String name, BiFunction<CommandSourceStack, Set<HudArea>, Integer> action) {
        LiteralArgumentBuilder<CommandSourceStack> literal = Commands.literal(name);
        areas().forEach((area, areas) -> literal.then(Commands.literal(area).executes(c -> action.apply(c.getSource(), areas))));
        return literal;
    }

    private static Map<String, Set<HudArea>> areas() {
        Map<String, Set<HudArea>> areas = new LinkedHashMap<>();
        for (HudArea area : HudArea.values()) {
            areas.put(area.key(), EnumSet.of(area));
        }
        areas.put(ALL, EnumSet.allOf(HudArea.class));
        return areas;
    }

    /** What the layout editor changes, as far as the server sets it; both if it sets none of it yet. */
    private static Set<HudArea> editorAreas() {
        Set<HudArea> areas = EnumSet.of(HudArea.LAYOUT, HudArea.DISPLAYS);
        Set<HudArea> locked = EnumSet.copyOf(areas);
        locked.retainAll(rules.locked());
        return locked.isEmpty() ? areas : locked;
    }

    /** Null: fine, else why this source cannot give the server a layout. */
    private static Component cannotAdopt(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        return player == null ? ServerTexts.of("adopt.console", ServerRules.SPEC.displayPath())
                : !Services.NETWORK.knows(player, HudPayload.Ask.TYPE) ? ServerTexts.of("adopt.no_mod") : null;
    }

    private static int ask(CommandSourceStack source, Set<HudArea> areas, String name) {
        Component problem = cannotAdopt(source);
        if (problem != null) {
            source.sendFailure(problem);
            return 0;
        }
        String command = "/" + Constants.MOD_ID + " server adopt " + (name != null ? name + " " : "") + CONFIRM;
        tell(source, ServerTexts.of("adopt.warning").withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
        tell(source, ServerTexts.of("adopt.question", ServerTexts.areas(areas)));
        tell(source, ServerTexts.of("adopt.button").withStyle(style -> style.withColor(ChatFormatting.GREEN)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(command)))));
        return 1;
    }

    /** Asks the game of the operator for the layout; {@link #received} does the rest. */
    private static int adopt(CommandSourceStack source, Set<HudArea> areas) {
        Component problem = cannotAdopt(source);
        if (problem != null) {
            source.sendFailure(problem);
            return 0;
        }
        ServerPlayer player = source.getPlayer();
        ASKED.put(player.getUUID(), new Asked(areas, System.currentTimeMillis() + ANSWER_MILLIS));
        Services.NETWORK.send(player, new HudPayload.Ask(names(areas).replace(" ", "").getBytes(StandardCharsets.UTF_8)));
        return 1;
    }

    private static int lock(CommandSourceStack source, Set<HudArea> areas, boolean lock) {
        Set<HudArea> changed = EnumSet.copyOf(areas);
        changed.removeIf(area -> rules.locks(area) == lock);
        if (changed.isEmpty()) {
            source.sendFailure(ServerTexts.of(lock ? "lock.already" : "unlock.already", ServerTexts.areas(areas)));
            return 0;
        }
        ServerRules next = rules;
        for (HudArea area : changed) {
            next = next.lock(area, lock);
        }
        change(source, next, ServerTexts.of(lock ? "lock.done" : "unlock.done", ServerTexts.areas(changed)));
        changed.removeIf(area -> !rules.atDefault(area));
        if (lock && !changed.isEmpty()) {
            tell(source, ServerTexts.of("lock.default", ServerTexts.areas(changed)).withStyle(ChatFormatting.YELLOW));
        }
        return 1;
    }

    private static int reload(CommandSourceStack source) {
        JsonConfigFile.Result result = load();
        int reached = sendAll(source.getServer());
        String path = ServerRules.SPEC.displayPath();
        String backup = result.backup() != null ? result.backup() : "-";
        if (result.broken() != null) {
            tell(source, ServerTexts.of("reload.broken", path, result.broken(), backup).withStyle(ChatFormatting.RED));
        } else if (result.warnings() > 0) {
            tell(source, ServerTexts.of("reload.corrected", path, result.warnings(), backup).withStyle(ChatFormatting.YELLOW));
        }
        tell(source, ServerTexts.of("reload.done", path));
        areaLines(source);
        tell(source, reached(source.getServer(), reached));
        return 1;
    }

    private static int status(CommandSourceStack source) {
        tell(source, ServerTexts.of("status", ServerRules.SPEC.displayPath()));
        areaLines(source);
        MinecraftServer server = source.getServer();
        long with = server.getPlayerList().getPlayers().stream().filter(p -> Services.NETWORK.knows(p, HudPayload.Rules.TYPE)).count();
        tell(source, ServerTexts.of("status.players", with, server.getPlayerCount()).withStyle(ChatFormatting.GRAY));
        return 1;
    }

    private static void areaLines(CommandSourceStack source) {
        for (HudArea area : HudArea.values()) {
            String state = !rules.locks(area) ? "status.free" : rules.atDefault(area) ? "status.locked.default" : "status.locked";
            tell(source, ServerTexts.of(state, ServerTexts.area(area)).withStyle(rules.locks(area) ? ChatFormatting.GOLD : ChatFormatting.WHITE));
        }
    }
}
