package dev.accords;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: show the title card. Registered in {@link Net}. */
public record JoinCardPayload(boolean first, String next) implements CustomPacketPayload {

    public static final Type<JoinCardPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, "join_card"));
    static final StreamCodec<ByteBuf, JoinCardPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, JoinCardPayload::first,
            ByteBufCodecs.STRING_UTF8, JoinCardPayload::next,
            JoinCardPayload::new);

    @Override
    public Type<JoinCardPayload> type() {
        return TYPE;
    }
}
