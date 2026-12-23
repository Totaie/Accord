package dev.accords;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** Server to client: show a Field Notes card. "{key}" in the text becomes the Field Notes key's name. */
public record NotePayload(String title, String text, String icon) implements CustomPacketPayload {

    public static final Type<NotePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, "note"));
    static final StreamCodec<ByteBuf, NotePayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, NotePayload::title,
            ByteBufCodecs.STRING_UTF8, NotePayload::text,
            ByteBufCodecs.STRING_UTF8, NotePayload::icon,
            NotePayload::new);

    @Override
    public Type<NotePayload> type() {
        return TYPE;
    }
}
