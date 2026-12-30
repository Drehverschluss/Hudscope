package com.drehverschluss.hudscope.platform;

import com.drehverschluss.hudscope.platform.services.INetworkHelper;
import com.drehverschluss.hudscope.server.HudPayload;
import com.drehverschluss.hudscope.server.HudscopeServer;
import java.util.function.Consumer;
import net.minecraft.commands.Commands;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** NeoForge side of the connection between server and players, and the events of the server. Runs on both sides, no client class here. */
public class NeoForgeNetworkHelper implements INetworkHelper {
    /** Raised when the messages change so that older versions cannot read them any more. */
    private static final String VERSION = "1";

    private static Consumer<byte[]> onRules = data -> {};
    private static Consumer<byte[]> onAsk = data -> {};

    public static void register(IEventBus modBus) {
        modBus.addListener(RegisterPayloadHandlersEvent.class, event -> {
            // optional: nobody is kept from joining, with or without Hudscope on the other side
            PayloadRegistrar registrar = event.registrar(VERSION).optional();
            registrar.playToClient(HudPayload.Rules.TYPE, HudPayload.Rules.CODEC, (payload, context) -> onRules.accept(payload.data()));
            registrar.playToClient(HudPayload.Ask.TYPE, HudPayload.Ask.CODEC, (payload, context) -> onAsk.accept(payload.data()));
            registrar.playToServer(HudPayload.Layout.TYPE, HudPayload.Layout.CODEC, (payload, context) -> {
                if (context.player() instanceof ServerPlayer player) {
                    HudscopeServer.received(player, payload.data());
                }
            });
        });
        NeoForge.EVENT_BUS.addListener(ServerStartingEvent.class, event -> HudscopeServer.started(event.getServer()));
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedInEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                HudscopeServer.joined(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(PlayerEvent.PlayerLoggedOutEvent.class, event -> {
            if (event.getEntity() instanceof ServerPlayer player) {
                HudscopeServer.left(player);
            }
        });
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, event -> {
            if (event.getCommandSelection() == Commands.CommandSelection.DEDICATED) {
                event.getDispatcher().register(HudscopeServer.command());
            }
        });
    }

    /** What the client does with the messages of a server. */
    public static void client(Consumer<byte[]> rules, Consumer<byte[]> ask) {
        onRules = rules;
        onAsk = ask;
    }

    @Override
    public boolean knows(ServerPlayer player, CustomPacketPayload.Type<?> type) {
        return player.connection.hasChannel(type);
    }

    @Override
    public void send(ServerPlayer player, CustomPacketPayload payload) {
        PacketDistributor.sendToPlayer(player, payload);
    }
}
