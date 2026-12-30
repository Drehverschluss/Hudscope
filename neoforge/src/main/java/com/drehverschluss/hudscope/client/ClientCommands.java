package com.drehverschluss.hudscope.client;

import com.drehverschluss.hudscope.HudscopeClient;
import com.drehverschluss.hudscope.server.ServerLink;
import com.drehverschluss.hudscope.theme.ThemeManager;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Client commands: {@code /hudscope config} opens the config screen, {@code /hudscope layout} the layout editor, {@code /hudscope skills} the
 * skill book, {@code /hudscope reload} reads the config files again, {@code /hudscope themes} lists the loaded themes with the warnings of their last load.
 * {@code /hudscope server} belongs to the server ({@code HudscopeServer}).
 */
public final class ClientCommands {
    private ClientCommands() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, event -> event.getDispatcher().register(
                Commands.literal("hudscope").then(Commands.literal("config").executes(context -> {
                    HudscopeClient.openConfig();
                    return 1;
                })).then(Commands.literal("layout").executes(context -> {
                    if (!HudscopeClient.openLayoutEditor()) {
                        context.getSource().sendFailure(ServerLink.editorLocked());
                        return 0;
                    }
                    return 1;
                })).then(Commands.literal("skills").executes(context -> {
                    if (!HudscopeClient.openSkillBook()) {
                        context.getSource().sendFailure(Component.translatable("message.hudscope.skill_book.off"));
                        return 0;
                    }
                    return 1;
                })).then(Commands.literal("reload").executes(context -> {
                    for (Component line : HudscopeClient.reloadCommand()) {
                        context.getSource().sendSuccess(() -> line, false);
                    }
                    return 1;
                })).then(Commands.literal("themes").executes(context -> {
                    for (Component line : ThemeManager.report()) {
                        context.getSource().sendSuccess(() -> line, false);
                    }
                    return 1;
                }))));
    }
}
