package com.drehverschluss.hudscope.server;

import com.drehverschluss.hudscope.Constants;
import io.netty.buffer.ByteBuf;
import java.util.function.Function;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * The three messages between a server and its players. All carry bare bytes: taking them off the wire never fails, so nothing in them can end
 * the connection. What they mean is read later, where a mistake only means that they are ignored.
 */
public interface HudPayload extends CustomPacketPayload {
    byte[] data();

    private static <T extends HudPayload> StreamCodec<ByteBuf, T> codec(Function<byte[], T> make) {
        return StreamCodec.of((buffer, payload) -> buffer.writeBytes(payload.data()), buffer -> {
            byte[] data = new byte[buffer.readableBytes()];
            buffer.readBytes(data);
            return make.apply(data);
        });
    }

    private static <T extends CustomPacketPayload> Type<T> type(String path) {
        return new Type<>(ResourceLocation.fromNamespaceAndPath(Constants.MOD_ID, path));
    }

    /** Server to player: what the server sets ({@code ServerRules}). */
    record Rules(byte[] data) implements HudPayload {
        public static final Type<Rules> TYPE = HudPayload.type("server_rules");
        public static final StreamCodec<ByteBuf, Rules> CODEC = HudPayload.codec(Rules::new);

        @Override
        public Type<Rules> type() {
            return TYPE;
        }
    }

    /** Server to an operator who wants to give the server a layout: send me these areas (their names, with commas). */
    record Ask(byte[] data) implements HudPayload {
        public static final Type<Ask> TYPE = HudPayload.type("ask_layout");
        public static final StreamCodec<ByteBuf, Ask> CODEC = HudPayload.codec(Ask::new);

        @Override
        public Type<Ask> type() {
            return TYPE;
        }
    }

    /** The answer. */
    record Layout(byte[] data) implements HudPayload {
        public static final Type<Layout> TYPE = HudPayload.type("layout");
        public static final StreamCodec<ByteBuf, Layout> CODEC = HudPayload.codec(Layout::new);

        @Override
        public Type<Layout> type() {
            return TYPE;
        }
    }
}
