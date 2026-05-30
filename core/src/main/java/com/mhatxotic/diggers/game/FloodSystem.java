package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.TileData;

import java.util.ArrayDeque;
import java.util.Deque;

/**
 * Flood propagation queue. Port of the aFloodData processing block inside
 * GameProc() in game.lua.
 *
 * One queue entry is consumed per game tick. Each entry attempts to spread
 * water into adjacent tiles based on the exposure edges of the flooded tile.
 * Water tiles are plain tile IDs + 240 (dry tile → wet equivalent).
 *
 * Flood gates (tile flag {@link TileData#G}) transform per
 * {@link #GATE_DATA} when water hits them, possibly continuing to propagate
 * through open gates. Port of {@code oFloodGateData} in data.lua:2149.
 */
public final class FloodSystem {

    private static final int W           = LevelLoader.LEVEL_W;
    private static final int TILES       = LevelLoader.LEVEL_TILES;
    private static final int WATER_DELTA = 240; // dry tileId + 240 = wet version

    /**
     * Flood-gate transformation table. {@code GATE_DATA[id][side]} returns
     * {@code {newTileId, continue ? 1 : 0}} where side 0 = flood from right
     * (water hitting the gate's right side) and side 1 = flood from left.
     * Tile ids 434..439 are gate variants; everything else returns null.
     */
    private static final int[][][] GATE_DATA = new int[440][][];
    static {
        GATE_DATA[434] = new int[][]{ {436, 0}, {435, 0} }; // dry/dry
        GATE_DATA[435] = new int[][]{ {435, 0}, {437, 0} }; // wet-left/dry
        GATE_DATA[436] = new int[][]{ {436, 0}, {437, 0} }; // dry/wet-right
        GATE_DATA[437] = new int[][]{ {437, 0}, {437, 0} }; // wet-both
        GATE_DATA[438] = new int[][]{ {439, 1}, {439, 1} }; // open dry — continues
        GATE_DATA[439] = new int[][]{ {439, 1}, {439, 1} }; // open wet — continues
    }

    /** Callback to update a tile in the zone bitmap when terrain changes. */
    @FunctionalInterface
    public interface TileUpdater {
        void update(int tileIndex, int newTileId);
    }

    private final LevelData    level;
    private final TileUpdater  updater;
    private final Deque<int[]> queue = new ArrayDeque<>(); // {tileIndex, tileFlags}

    public FloodSystem(LevelData level, CollisionSystem collision) {
        this(level, collision::updateTile);
    }

    FloodSystem(LevelData level, TileUpdater updater) {
        this.level   = level;
        this.updater = updater;
    }

    /** Queue a flood event: spread water from this tile using the given edge flags. */
    public void addFlood(int tileIndex, int tileFlags) {
        queue.add(new int[]{ tileIndex, tileFlags });
    }

    /**
     * Process one queued flood item per tick.
     * Port of the aFloodData block in GameProc() (game.lua ~3725-3811).
     */
    public void tick() {
        if (queue.isEmpty()) return;
        int[] item      = queue.poll();
        int   tilePos   = item[0];
        int   tileFlags = item[1];

        // EL → flood left (the left neighbour is to the LEFT of us; the water
        // is moving from right→left, so it hits the neighbour's RIGHT side).
        if ((tileFlags & TileData.EL) != 0) {
            int pos = tilePos - 1;
            if (pos >= 0 && pos < TILES) {
                int id    = level.getTileAt(pos) & 0xFFFF;
                int flags = TileData.flagsOf(id);
                if ((flags & TileData.W) == 0 && (flags & TileData.ER) != 0) {
                    if ((flags & TileData.G) != 0 && id < GATE_DATA.length
                            && GATE_DATA[id] != null) {
                        int[] e = GATE_DATA[id][0]; // FFR (flood from right)
                        level.setTileAt(pos, (short) e[0]);
                        updater.update(pos, e[0]);
                        if (e[1] != 0) addFlood(pos, flags);
                    } else if ((flags & TileData.G) == 0) {
                        int newId = id + WATER_DELTA;
                        level.setTileAt(pos, (short) newId);
                        updater.update(pos, newId);
                        if ((flags & TileData.EL) != 0) addFlood(pos, flags);
                    }
                }
            }
        }

        // ER → flood right (water moves left→right, hits neighbour's LEFT side).
        if ((tileFlags & TileData.ER) != 0) {
            int pos = tilePos + 1;
            if (pos >= 0 && pos < TILES) {
                int id    = level.getTileAt(pos) & 0xFFFF;
                int flags = TileData.flagsOf(id);
                if ((flags & TileData.W) == 0 && (flags & TileData.EL) != 0) {
                    if ((flags & TileData.G) != 0 && id < GATE_DATA.length
                            && GATE_DATA[id] != null) {
                        int[] e = GATE_DATA[id][1]; // FFL (flood from left)
                        level.setTileAt(pos, (short) e[0]);
                        updater.update(pos, e[0]);
                        if (e[1] != 0) addFlood(pos, flags);
                    } else if ((flags & TileData.G) == 0) {
                        int newId = id + WATER_DELTA;
                        level.setTileAt(pos, (short) newId);
                        updater.update(pos, newId);
                        if ((flags & TileData.ER) != 0) addFlood(pos, flags);
                    }
                }
            }
        }

        // EB → flood below
        if ((tileFlags & TileData.EB) != 0) {
            int pos = tilePos + W;
            if (pos >= 0 && pos < TILES) {
                int id    = level.getTileAt(pos) & 0xFFFF;
                int flags = TileData.flagsOf(id);
                if ((flags & TileData.W) == 0 && (flags & TileData.ET) != 0 &&
                        (flags & TileData.G) == 0) {
                    int newId = id + WATER_DELTA;
                    level.setTileAt(pos, (short) newId);
                    updater.update(pos, newId);
                    addFlood(pos, flags); // always continue downward flooding
                }
            }
        }
    }
}
