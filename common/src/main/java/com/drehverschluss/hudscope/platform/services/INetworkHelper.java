package com.drehverschluss.hudscope.platform.services;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/** Messages from a server to its players. Every one is optional: who does not know it can play all the same. */
public interface INetworkHelper {
    /** The game of the player can take this message. Never send it otherwise. */
    boolean knows(ServerPlayer player, CustomPacketPayload.Type<?> type);

    void send(ServerPlayer player, CustomPacketPayload payload);
}
