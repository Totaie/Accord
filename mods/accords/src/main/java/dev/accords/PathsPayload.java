package dev.accords;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Server to client: open the path chooser. {@code paths} is one path per line, "id\tname\tblurb\ticon";
 * {@code chosen} is the player's current choice, comma-separated ("" = not chosen yet, "none" = wandering).
 */
public record PathsPayload(String paths, String chosen) implements CustomPacketPayload {

    public static final Type<PathsPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, "paths"));
    static final StreamCodec<ByteBuf, PathsPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, PathsPayload::paths,
            ByteBufCodecs.STRING_UTF8, PathsPayload::chosen,
            PathsPayload::new);

    @Override
    public Type<PathsPayload> type() {
        return TYPE;
    }
}
