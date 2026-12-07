package com.drehverschluss.hudscope.client;

import com.drehverschluss.hudscope.HudscopeClient;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Client commands: {@code /hudscope config} opens the config screen, {@code /hudscope reload} reads the config files again. */
public final class ClientCommands {
    private ClientCommands() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, event -> event.getDispatcher().register(
                Commands.literal("hudscope").then(Commands.literal("config").executes(context -> {
                    HudscopeClient.openConfig();
                    return 1;
                })).then(Commands.literal("reload").executes(context -> {
                    for (Component line : HudscopeClient.reloadCommand()) {
                        context.getSource().sendSuccess(() -> line, false);
                    }
                    return 1;
                }))));
    }
}
