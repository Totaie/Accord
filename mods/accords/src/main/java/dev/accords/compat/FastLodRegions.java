package dev.accords.compat;

import com.kishku7.chunksmith.lod.CsLodChunk;
import com.kishku7.chunksmith.lod.CsLodCodec;
import com.kishku7.chunksmith.lod.CsLodRegionStore;
import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Supplier;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * Reads a far-terrain region with a few low-priority threads, on the client. Chunks are still handed on one by one, in
 * order, on Chunksmith's own thread; only unpacking and rebuilding them happens ahead of time.
 */
public final class FastLodRegions {

    private static final int AHEAD = 48;
    private static final int LONGEST_RECORD = 33554432;
    private static final int THREADS = Math.max(1, Math.min(5, Runtime.getRuntime().availableProcessors() / 3));
    private static final ExecutorService POOL = Executors.newFixedThreadPool(THREADS, r -> {
        Thread t = new Thread(r, "accords-far-terrain");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private static final Map<CsLodChunk.Section, LevelChunkSection> READY = Collections.synchronizedMap(new IdentityHashMap<>());

    private FastLodRegions() {
    }

    /** The section if it was rebuilt ahead of time, else null. */
    public static LevelChunkSection take(CsLodChunk.Section section) {
        return READY.remove(section);
    }

    public static int visit(Path root, int regionX, int regionZ, CsLodRegionStore.ChunkVisitor visitor, Supplier<Level> level) throws IOException {
        Path region = root.resolve("r." + regionX + "." + regionZ + ".cslod");
        if (!Files.isRegularFile(region)) {
            return 0;
        }
        int visited = 0;
        ArrayDeque<Future<CsLodChunk>> ahead = new ArrayDeque<>();
        try (RandomAccessFile file = new RandomAccessFile(region.toFile(), "r")) {
            for (int slot = 0; slot < 1024; slot++) {
                file.seek(slot * 8L);
                int offset = file.readInt();
                int length = file.readInt();
                if (offset <= 0 || length <= 0) {
                    continue;
                }
                if (length > LONGEST_RECORD) {
                    throw new IOException("CSLOD region " + region.getFileName() + " slot " + slot + ": record length " + length);
                }
                byte[] payload = new byte[length];
                file.seek(offset);
                file.readFully(payload);
                ahead.add(POOL.submit(() -> prepare(payload, level.get())));
                if (ahead.size() >= AHEAD) {
                    visitor.visit(await(ahead.poll()));
                    visited++;
                }
            }
            while (!ahead.isEmpty()) {
                visitor.visit(await(ahead.poll()));
                visited++;
            }
            return visited;
        } finally {
            for (Future<CsLodChunk> f : ahead) {
                f.cancel(false);
            }
            READY.clear();
        }
    }

    private static CsLodChunk prepare(byte[] payload, Level level) throws IOException {
        CsLodChunk chunk = CsLodCodec.decode(payload);
        if (level != null) {
            for (CsLodChunk.Section s : chunk.getSections()) {
                READY.put(s, FastLodSections.rebuild(level, chunk, s));
            }
        }
        return chunk;
    }

    private static CsLodChunk await(Future<CsLodChunk> f) throws IOException {
        try {
            return f.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("interrupted", e);
        } catch (ExecutionException e) {
            throw e.getCause() instanceof IOException io ? io : new IOException(e.getCause());
        }
    }
}
