package dev.accords.flight;

import dev.accords.Accords;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** The launch console's two packets. */
public final class ConsolePayloads {

    public static final int POLL = 0, TARGET = 1, LAUNCH = 2, ABORT = 3, NEXT = 4, COUNTDOWN = 5, CLOSE = 6;

    private ConsolePayloads() {
    }

    public record State(BlockPos pos, boolean open, CompoundTag status) implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, "console_state"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, State::pos,
                ByteBufCodecs.BOOL, State::open, ByteBufCodecs.TRUSTED_COMPOUND_TAG, State::status, State::new);

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }

    public record Action(BlockPos pos, int what, int x, int y, int z, boolean hasY) implements CustomPacketPayload {
        public static final Type<Action> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, "console_action"));
        public static final StreamCodec<ByteBuf, Action> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Action::pos,
                ByteBufCodecs.VAR_INT, Action::what, ByteBufCodecs.INT, Action::x, ByteBufCodecs.INT, Action::y, ByteBufCodecs.INT, Action::z,
                ByteBufCodecs.BOOL, Action::hasY, Action::new);

        @Override
        public Type<Action> type() {
            return TYPE;
        }
    }

    public static void register(PayloadRegistrar r) {
        r.playToClient(State.TYPE, State.CODEC, (p, ctx) ->
                ctx.enqueueWork(() -> dev.accords.client.LaunchScreen.receive(p.pos(), p.open(), p.status())));
        r.playToServer(Action.TYPE, Action.CODEC, (p, ctx) -> ctx.enqueueWork(() -> {
            if (ctx.player() instanceof ServerPlayer player && player.level().isLoaded(p.pos()) && player.canInteractWithBlock(p.pos(), 4)
                    && player.level().getBlockEntity(p.pos()) instanceof LaunchConsoleBlockEntity console) {
                console.act(player, p);
            }
        }));
    }
}
