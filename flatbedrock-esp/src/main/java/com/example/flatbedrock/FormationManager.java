package com.example.flatbedrock;

import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.World;
import net.minecraft.world.chunk.ChunkStatus;

import java.util.*;

public final class FormationManager {
    private static final int MAX_LEN = 4;
    private static final int[][] DIRS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};

    private final Map<Long, List<Formation>> cache = new HashMap<>();
    private final Set<Long> dirty = new LinkedHashSet<>();
    private ClientWorld lastWorld;
    private int tickCounter;

    public static long key(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    private static int keyX(long k) {
        return (int) (k >> 32);
    }

    private static int keyZ(long k) {
        return (int) k;
    }

    public List<Formation> get(int cx, int cz) {
        return cache.get(key(cx, cz));
    }

    public void clear() {
        cache.clear();
        dirty.clear();
    }

    public void markDirty3x3(int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                dirty.add(key(cx + dx, cz + dz));
    }

    public void onChunkUnload(int cx, int cz) {
        long k = key(cx, cz);
        cache.remove(k);
        dirty.remove(k);
    }

    public void onBlockChanged(BlockPos pos) {
        EspConfig c = EspConfig.INSTANCE;
        if (!c.enabled) return;
        int lo = c.scanMinY - 1;
        int hi = c.scanMaxY + c.airAboveBlocks + 1;
        if (pos.getY() < lo || pos.getY() > hi) return;
        markDirty3x3(pos.getX() >> 4, pos.getZ() >> 4);
    }

    public void rescanAllNearby() {
        cache.clear();
        dirty.clear();
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc.player == null) return;
        int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
        int r = EspConfig.INSTANCE.chunkRadius;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                dirty.add(key(pcx + dx, pcz + dz));
    }

    public void tick(MinecraftClient mc) {
        ClientWorld world = mc.world;
        ClientPlayerEntity player = mc.player;

        if (world != lastWorld) {
            clear();
            lastWorld = world;
        }
        EspConfig cfg = EspConfig.INSTANCE;
        if (world == null || player == null || !cfg.enabled) return;
        if (world.getRegistryKey() != World.OVERWORLD) return;

        int r = cfg.chunkRadius;
        int pcx = player.getBlockX() >> 4;
        int pcz = player.getBlockZ() >> 4;
        tickCounter++;

        if (tickCounter % 20 == 0) {
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++) {
                    long k = key(pcx + dx, pcz + dz);
                    if (!cache.containsKey(k)) dirty.add(k);
                }
            cache.keySet().removeIf(k -> cheb(k, pcx, pcz) > r + 2);
        }
        if (cfg.periodicRescanTicks > 0 && tickCounter % cfg.periodicRescanTicks == 0) {
            for (int dx = -r; dx <= r; dx++)
                for (int dz = -r; dz <= r; dz++)
                    dirty.add(key(pcx + dx, pcz + dz));
        }

        int budget = cfg.maxScansPerTick;
        Iterator<Long> it = dirty.iterator();
        while (it.hasNext() && budget > 0) {
            long k = it.next();
            int cx = keyX(k), cz = keyZ(k);
            if (cheb(k, pcx, pcz) > r + 1) {
                it.remove();
                continue;
            }
            if (!neighboursLoaded(world, cx, cz)) continue;
            it.remove();
            cache.put(k, scanChunk(world, cx, cz, cfg));
            budget--;
        }
    }

    private static int cheb(long k, int pcx, int pcz) {
        return Math.max(Math.abs(keyX(k) - pcx), Math.abs(keyZ(k) - pcz));
    }

    private static boolean neighboursLoaded(ClientWorld w, int cx, int cz) {
        for (int dx = -1; dx <= 1; dx++)
            for (int dz = -1; dz <= 1; dz++)
                if (w.getChunk(cx + dx, cz + dz, ChunkStatus.FULL, false) == null) return false;
        return true;
    }

    private static boolean isBedrock(ClientWorld w, BlockPos p) {
        return w.getBlockState(p).isOf(Blocks.BEDROCK);
    }

    private static List<Formation> scanChunk(ClientWorld w, int cx, int cz, EspConfig cfg) {
        List<Formation> out = new ArrayList<>();
        int x0 = cx << 4, z0 = cz << 4;
        int minY = Math.max(cfg.scanMinY, w.getBottomY());
        int maxY = Math.min(cfg.scanMaxY, w.getTopY() - 1 - cfg.airAboveBlocks);

        BlockPos.Mutable m = new BlockPos.Mutable();
        for (int y = minY; y <= maxY; y++) {
            Set<Long> done = new HashSet<>();
            for (int dx = 0; dx < 16; dx++) {
                for (int dz = 0; dz < 16; dz++) {
                    int x = x0 + dx, z = z0 + dz;
                    long id = BlockPos.asLong(x, y, z);
                    if (done.contains(id)) continue;
                    if (!isBedrock(w, m.set(x, y, z))) continue;

                    List<BlockPos> comp = flood(w, x, y, z);
                    if (comp == null) continue;
                    for (BlockPos p : comp) done.add(p.asLong());

                    Formation f = evaluate(w, comp, y, cx, cz, cfg);
                    if (f != null) out.add(f);
                }
            }
        }
        return out;
    }

    private static List<BlockPos> flood(ClientWorld w, int sx, int y, int sz) {
        List<BlockPos> comp = new ArrayList<>(MAX_LEN + 1);
        Set<Long> seen = new HashSet<>();
        Deque<BlockPos> queue = new ArrayDeque<>();
        BlockPos start = new BlockPos(sx, y, sz);
        queue.add(start);
        seen.add(start.asLong());
        while (!queue.isEmpty()) {
            BlockPos p = queue.poll();
            comp.add(p);
            if (comp.size() > MAX_LEN) return null;
            for (int[] d : DIRS) {
                BlockPos n = p.add(d[0], 0, d[1]);
                if (seen.add(n.asLong()) && isBedrock(w, n)) queue.add(n);
            }
        }
        return comp;
    }

    private static Formation evaluate(ClientWorld w, List<BlockPos> comp, int y, int cx, int cz, EspConfig cfg) {
        int size = comp.size();
        if (size != 3 && size != 4) return null;
        if (size == 3 && !cfg.show1x3) return null;
        if (size == 4 && !cfg.show1x4) return null;

        int minX = Integer.MAX_VALUE, maxX = Integer.MIN_VALUE, minZ = Integer.MAX_VALUE, maxZ = Integer.MIN_VALUE;
        for (BlockPos p : comp) {
            minX = Math.min(minX, p.getX());
            maxX = Math.max(maxX, p.getX());
            minZ = Math.min(minZ, p.getZ());
            maxZ = Math.max(maxZ, p.getZ());
        }
        if ((minX >> 4) != cx || (minZ >> 4) != cz) return null;

        int w1 = maxX - minX + 1, d1 = maxZ - minZ + 1;
        if (w1 * d1 != size) return null;
        if (w1 != 1 && d1 != 1) return null;

        if (cfg.requireAirAbove) {
            for (BlockPos p : comp)
                for (int k = 1; k <= cfg.airAboveBlocks; k++)
                    if (!w.getBlockState(p.up(k)).isAir()) return null;
        }

        Box box = new Box(minX, y, minZ, maxX + 1, y + 1, maxZ + 1);
        return new Formation(box, size);
    }
}
