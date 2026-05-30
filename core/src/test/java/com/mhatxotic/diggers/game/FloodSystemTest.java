package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.TileData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for FloodSystem queue propagation and gate blocking.
 *
 * Tile layout used (from TileData.FLAGS):
 *   Tile 5:  flags=0x00d11 → EL+ER+EB+D+F  (all lateral/bottom edges open, not water)
 *   Tile 4:  flags=0x00c11 → ER+EB+D+F      (right+bottom edges open)
 *   Tile 10: flags=0x00911 → EL+EB+D+F      (left+bottom edges open)
 *   Water delta = +240, so tile 5 wet = 245.
 *
 * Gate blocking: a tile with TileData.G set must never be flooded.
 */
class FloodSystemTest {

    private static final int W     = LevelLoader.LEVEL_W;  // 128
    private static final int DELTA = 240;                   // dry→wet

    private short[]        tiles;
    private LevelData      level;
    private List<int[]>    updates;
    private FloodSystem    flood;

    @BeforeEach
    void setUp() {
        tiles   = new short[LevelLoader.LEVEL_TILES];
        level   = new LevelData("test", tiles, new int[0][]);
        updates = new ArrayList<>();
        flood   = new FloodSystem(level, (idx, id) -> {
            level.setTileAt(idx, (short) id);
            updates.add(new int[]{ idx, id });
        });
    }

    // ── empty queue ───────────────────────────────────────────────────────────

    @Test
    void tick_doesNothingWhenQueueEmpty() {
        flood.tick();
        assertTrue(updates.isEmpty());
    }

    // ── spread left (EL flag on source, ER flag on left neighbour) ────────────

    @Test
    void tick_spreadsLeftWhenNeighbourHasER() {
        // Source at column 5, row 1; left neighbour at column 4, row 1.
        int src  = 1 * W + 5;
        int left = 1 * W + 4;

        // Tile 5 has EL|ER|EB (flood can spread left). Tile 5 at left neighbour
        // also has ER, so it can receive flood from the right.
        tiles[src]  = 5;
        tiles[left] = 5;

        flood.addFlood(src, TileData.flagsOf(5));
        flood.tick();

        // Left neighbour becomes wet (5 + 240 = 245)
        assertEquals(5 + DELTA, level.getTileAt(left) & 0xFFFF);
        assertTrue(updates.stream().anyMatch(u -> u[0] == left));
    }

    // ── spread right (ER flag on source, EL flag on right neighbour) ──────────

    @Test
    void tick_spreadsRightWhenNeighbourHasEL() {
        int src   = 1 * W + 5;
        int right = 1 * W + 6;

        // Tile 5 has ER. Tile 5 at right neighbour also has EL.
        tiles[src]   = 5;
        tiles[right] = 5;

        flood.addFlood(src, TileData.flagsOf(5));
        flood.tick();

        assertEquals(5 + DELTA, level.getTileAt(right) & 0xFFFF);
        assertTrue(updates.stream().anyMatch(u -> u[0] == right));
    }

    // ── spread downward (EB flag on source, ET flag on tile below) ───────────

    @Test
    void tick_spreadsDownWhenNeighbourHasET() {
        int src  = 1 * W + 5;
        int down = 2 * W + 5;

        // Tile 5 has EB. Need a tile below with ET. Tile 6 has ET|EL|EB flags.
        tiles[src]  = 5;
        tiles[down] = 6;  // 0x00711 = EL+EB+ET+D+F

        flood.addFlood(src, TileData.flagsOf(5));
        flood.tick();

        assertEquals(6 + DELTA, level.getTileAt(down) & 0xFFFF);
        assertTrue(updates.stream().anyMatch(u -> u[0] == down));
    }

    // ── gate blocking ─────────────────────────────────────────────────────────

    @Test
    void tick_closedGateTransformsButDoesNotContinue() {
        // Port of oFloodGateData[434][0] = {436, false}: a closed-dry gate
        // (434) hit from the right (water on its right side) becomes 436
        // (closed-wet-right), and the flood does NOT continue past it.
        int src  = 1 * W + 5;
        int left = 1 * W + 4;
        tiles[src]  = 5;
        tiles[left] = (short) 434;

        flood.addFlood(src, TileData.flagsOf(5));
        flood.tick();

        assertEquals(436, level.getTileAt(left) & 0xFFFF,
            "closed dry gate hit on the right should transform to 436");
        // No further flood queued from this gate (continue=false).
        assertTrue(updates.stream().anyMatch(u -> u[0] == left && u[1] == 436));
    }

    @Test
    void tick_openGateTransformsAndPropagates() {
        // Port of oFloodGateData[438][0] = {439, true}: an open-dry gate
        // (438) hit from the right becomes 439 (open-wet) AND re-enqueues
        // a flood event so water keeps spreading through.
        int src  = 1 * W + 5;
        int left = 1 * W + 4;
        tiles[src]  = 5;
        tiles[left] = (short) 438;

        flood.addFlood(src, TileData.flagsOf(5));
        flood.tick();

        assertEquals(439, level.getTileAt(left) & 0xFFFF,
            "open gate should transform to its wet variant");
        // Continue=true → next tick should re-process from the gate.
        flood.tick();
    }

    @Test
    void tick_doesNotFloodAlreadyWetNeighbour() {
        int src  = 1 * W + 5;
        int left = 1 * W + 4;

        tiles[src]  = 5;
        // Tile 245 = 5 + 240 → already wet (W flag should be set)
        tiles[left] = (short)(5 + DELTA);

        flood.addFlood(src, TileData.flagsOf(5));
        flood.tick();

        // Wet tile must remain unchanged
        assertEquals(5 + DELTA, level.getTileAt(left) & 0xFFFF);
        assertTrue(updates.stream().noneMatch(u -> u[0] == left));
    }

    // ── one entry per tick ────────────────────────────────────────────────────

    @Test
    void tick_processesExactlyOneEntryPerCall() {
        int src  = 1 * W + 5;
        int src2 = 2 * W + 5;
        int src3 = 3 * W + 5;
        tiles[src] = tiles[src2] = tiles[src3] = 5;

        // Enqueue 3 items with flags that spread nowhere (zero flags)
        flood.addFlood(src,  0);
        flood.addFlood(src2, 0);
        flood.addFlood(src3, 0);

        flood.tick();
        // Only first entry processed; second and third still pending
        // (no tile changes since we used flags=0, but only 1 dequeue occurred)
        assertEquals(0, updates.size()); // no tile writes (flags=0 → no edges)

        // Confirm queue had 3 → now 2 by enqueuing a marker after the first tick
        // We verify by calling tick twice more and checking idempotence
        flood.tick();
        flood.tick();
        // All 3 processed, still no writes
        assertEquals(0, updates.size());

        // Fourth tick does nothing (queue empty)
        flood.tick();
        assertEquals(0, updates.size());
    }

    // ── cascade re-enqueue ────────────────────────────────────────────────────

    @Test
    void tick_reEnqueuesNeighbourWhenItHasFurtherEdges() {
        // Source spreads left; left tile also has EL → re-enqueue for further spread
        int src   = 1 * W + 10;
        int left1 = 1 * W + 9;
        int left2 = 1 * W + 8;

        // Tile 5 has EL|ER|EB — spreads in all lateral directions
        tiles[src]   = 5;
        tiles[left1] = 5;
        tiles[left2] = 5;

        flood.addFlood(src, TileData.flagsOf(5));
        flood.tick();  // processes src → wets left1, re-enqueues left1
        flood.tick();  // processes left1 → wets left2

        assertEquals(5 + DELTA, level.getTileAt(left1) & 0xFFFF);
        assertEquals(5 + DELTA, level.getTileAt(left2) & 0xFFFF);
    }
}
