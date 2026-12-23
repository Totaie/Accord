package dev.accords;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;

/**
 * Keeps each player's minimap waypoints on the server, so they turn up on every PC the player joins from. The server only
 * stores the text (world/accords/waypoints/&lt;player&gt;.txt, one waypoint per line) and never shows it to anybody else;
 * the client works out what changed (dev.accords.client.WaypointSync).
 */
public final class WaypointStore {

    /** Packed. A thousand waypoints are about 20 kB. */
    private static final int LIMIT = 256 * 1024;
    private static final int LIMIT_TEXT = 4 * 1024 * 1024;

    /** The last upload of each player, so nobody makes the disk busy. */
    private static final Map<UUID, Long> LAST = new ConcurrentHashMap<>();

    private WaypointStore() {
    }

    /** Both directions: the whole list, packed. */
    public record Sync(byte[] packed) implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Accords.MOD_ID, "waypoints"));
        public static final StreamCodec<ByteBuf, Sync> CODEC = ByteBufCodecs.byteArray(LIMIT).map(Sync::new, Sync::packed);

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    static void register(PayloadRegistrar r) {
        r.playBidirectional(Sync.TYPE, Sync.CODEC, (p, ctx) -> {
            if (ctx.flow().isClientbound()) {
                ctx.enqueueWork(() -> dev.accords.client.WaypointSync.received(unpack(p.packed())));
            } else {
                ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) {
                        store(player, p.packed());
                    }
                });
            }
        });
    }

    static void joined(ServerPlayer player) {
        // Single player has the files on the same PC already.
        if (!AccordsConfig.WAYPOINTS.get() || player.server.isSingleplayer() || !player.connection.hasChannel(Sync.TYPE)) {
            return;
        }
        String text = "";
        Path file = file(player.server, player.getUUID());
        try {
            if (Files.exists(file)) {
                text = Files.readString(file);
            }
        } catch (IOException e) {
            Accords.LOG.error("Can't read {}", file, e);
            return; // An empty list would look like "all deleted"
        }
        byte[] packed = pack(text);
        if (packed.length <= LIMIT) {
            PacketDistributor.sendToPlayer(player, new Sync(packed));
        }
    }

    private static void store(ServerPlayer player, byte[] packed) {
        long now = System.currentTimeMillis();
        if (!AccordsConfig.WAYPOINTS.get() || now - LAST.getOrDefault(player.getUUID(), 0L) < 1000) {
            return;
        }
        LAST.put(player.getUUID(), now);
        String text = unpack(packed);
        if (text == null) {
            return;
        }
        Path file = file(player.server, player.getUUID());
        net.minecraft.Util.ioPool().execute(() -> {
            try {
                Files.createDirectories(file.getParent());
                Path temp = file.resolveSibling(file.getFileName() + ".new");
                Files.writeString(temp, text);
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException e) {
                Accords.LOG.error("Can't save {}", file, e);
            }
        });
    }

    private static Path file(MinecraftServer server, UUID player) {
        return server.getWorldPath(LevelResource.ROOT).resolve("accords").resolve("waypoints").resolve(player + ".txt");
    }

    public static byte[] pack(String text) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (GZIPOutputStream zip = new GZIPOutputStream(out)) {
            zip.write(text.getBytes(StandardCharsets.UTF_8));
        } catch (IOException e) {
            throw new java.io.UncheckedIOException(e);
        }
        return out.toByteArray();
    }

    /** @return null when it is damaged or far too long */
    private static String unpack(byte[] packed) {
        try (GZIPInputStream zip = new GZIPInputStream(new ByteArrayInputStream(packed))) {
            byte[] text = zip.readNBytes(LIMIT_TEXT + 1);
            return text.length > LIMIT_TEXT ? null : new String(text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            return null;
        }
    }
}
