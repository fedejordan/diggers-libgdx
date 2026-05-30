package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.ObjectData;
import com.mhatxotic.diggers.data.TileData;
import com.mhatxotic.diggers.data.Typ;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for DeploySystem. Uses the test-friendly constructor that takes
 * a TileWriter + ObjectSpawner so we don't need a real CollisionSystem
 * (which depends on Pixmap loading) or ObjectFactory (Gdx.app.log).
 */
class DeploySystemTest {

    /** Tile id 3 has flag 0x00011 → F (firm) flag set. Confirmed via TileData.FLAGS[3]. */
    private static final int FIRM_TILE = 3;

    private LevelData     level;
    private List<int[]>   writes;
    private Map<Integer, GameObject> spawned;

    @BeforeEach
    void setUp() {
        short[] tiles = new short[LevelLoader.LEVEL_TILES];
        level   = new LevelData("test", tiles, new int[0][]);
        writes  = new ArrayList<>();
        spawned = new HashMap<>();
    }

    private DeploySystem makeSystem() {
        return new DeploySystem(level,
            (idx, id) -> writes.add(new int[]{ idx, id }),
            (typeId, x, y, parent) -> {
                GameObject g = makeObject(typeId, x, y);
                spawned.put(typeId, g);
                return g;
            });
    }

    private GameObject makeObject(int typeId, int x, int y) {
        ObjectData.Def def = ObjectData.get(typeId);
        if (def == null) return null;
        return new GameObject(typeId, x, y, null, 1, def);
    }

    // ── deploy() dispatcher ───────────────────────────────────────────────────

    @Test
    void deployUnknownTypeReturnsFalse() {
        DeploySystem ds = makeSystem();
        // JENNITE is a gem, has no deploy logic
        GameObject obj = makeObject(Typ.JENNITE, 0, 0);
        assertNotNull(obj, "Test setup: JENNITE must exist");
        assertFalse(ds.deploy(obj));
        assertTrue(writes.isEmpty());
    }

    // ── DEPLOYTrack ───────────────────────────────────────────────────────────

    @Test
    void trackPlacesSegmentsOnFirmGround() {
        // Pre-condition: place tile id 7 (lookup → 210) at 5 cells starting
        // at x=8 (so tile at (1, ty) for the carrier at (0,0)... actually
        // tileIndexFromObject(obj, 8, 15) at obj=(0,0) reads tile (0,0)).
        // We place track-eligible tiles at (i, 0) for i=0..4 and firm tiles at (i, 1).
        for (int i = 0; i < 5; i++) {
            level.setTile(i, 0, (short) 7);
            level.setTile(i, 1, (short) FIRM_TILE);
        }
        DeploySystem ds = makeSystem();
        GameObject carrier = makeObject(Typ.TRACK, 0, 0);
        carrier.offsetX = 0; carrier.offsetY = 0;

        assertTrue(ds.deploy(carrier));
        // Each tile should be converted to track tile id 210
        assertEquals(5, writes.size(), "All 5 segments should write");
        for (int[] w : writes) assertEquals(210, w[1]);
    }

    @Test
    void trackSkipsNonFirmTilesButContinues() {
        // Lay 5 source tiles, but only the middle has firm ground below.
        for (int i = 0; i < 5; i++) level.setTile(i, 0, (short) 7);
        level.setTile(2, 1, (short) FIRM_TILE); // only segment 2 firm
        DeploySystem ds = makeSystem();
        GameObject carrier = makeObject(Typ.TRACK, 0, 0);

        assertTrue(ds.deploy(carrier), "Should succeed with at least one placed");
        assertEquals(1, writes.size(), "Only the firm-ground segment placed");
        assertEquals(210, writes.get(0)[1]);
    }

    @Test
    void trackBreaksOnUnconvertibleTile() {
        // First tile is convertible (id 7), second is unknown (id 0 = empty).
        // Lua breaks the loop when no track entry → so 2nd, 3rd, 4th, 5th never
        // checked. The test verifies the early exit.
        level.setTile(0, 0, (short) 7);
        level.setTile(0, 1, (short) FIRM_TILE);
        level.setTile(1, 0, (short) 99); // not in TRACK_LOOKUP
        level.setTile(2, 0, (short) 7);
        level.setTile(2, 1, (short) FIRM_TILE);
        DeploySystem ds = makeSystem();
        GameObject carrier = makeObject(Typ.TRACK, 0, 0);

        ds.deploy(carrier);
        assertEquals(1, writes.size(),
            "Loop breaks at first unconvertible tile; only segment 0 written");
    }

    @Test
    void trackFailsOnEmptyMap() {
        DeploySystem ds = makeSystem();
        GameObject carrier = makeObject(Typ.TRACK, 0, 0);
        // All zeros → tile id 0 not in TRACK_LOOKUP → deploy fails
        assertFalse(ds.deploy(carrier));
        assertTrue(writes.isEmpty());
    }

    // ── DEPLOYGate ────────────────────────────────────────────────────────────

    @Test
    void gateFailsWithoutFirmGround() {
        DeploySystem ds = makeSystem();
        GameObject carrier = makeObject(Typ.GATE, 0, 0);
        // Tile at (8, 16) of (0,0) = (0, 1). Empty (tile id 0) has no F flag.
        assertFalse(ds.deploy(carrier));
        assertTrue(writes.isEmpty());
        assertNull(spawned.get(Typ.GATEB), "No body sprite spawned on failure");
    }

    @Test
    void gateSucceedsOnFirmGround() {
        // Place firm ground at (0, 1) (the tile under the carrier at (0,0))
        level.setTile(0, 1, (short) FIRM_TILE);
        DeploySystem ds = makeSystem();
        GameObject carrier = makeObject(Typ.GATE, 0, 0);

        assertTrue(ds.deploy(carrier));
        // Tile at (firmLoc - W) = (0, 0) updated to flood-gate id 438
        assertEquals(1, writes.size());
        assertEquals(438, writes.get(0)[1]);
        assertNotNull(spawned.get(Typ.GATEB), "Gate body spawned");
    }

    @Test
    void gateFailsWhenSpawnerReturnsNull() {
        level.setTile(0, 1, (short) FIRM_TILE);
        DeploySystem ds = new DeploySystem(level,
            (idx, id) -> writes.add(new int[]{ idx, id }),
            (typeId, x, y, parent) -> null);  // spawner refuses
        GameObject carrier = makeObject(Typ.GATE, 0, 0);

        assertFalse(ds.deploy(carrier));
        assertTrue(writes.isEmpty(), "No tile write if body sprite couldn't spawn");
    }

    // ── DEPLOYLift ────────────────────────────────────────────────────────────

    @Test
    void liftFailsWithoutFirmFloor() {
        DeploySystem ds = makeSystem();
        GameObject carrier = makeObject(Typ.LIFT, 0, 0);
        // No firm tile anywhere below
        assertFalse(ds.deploy(carrier));
        assertTrue(writes.isEmpty());
    }

    @Test
    void liftFailsWithoutEnoughVerticalSpan() {
        // Floor at (0, 1), ceiling at (0, 0). Span = 16 px < 384 → fails.
        level.setTile(0, 1, (short) FIRM_TILE);
        level.setTile(0, 0, (short) FIRM_TILE);
        DeploySystem ds = makeSystem();
        GameObject carrier = makeObject(Typ.LIFT, 0, 16); // pos at row 1

        assertFalse(ds.deploy(carrier));
    }

    // ── Verify TRACK_LOOKUP table integrity via deployTrack behaviour ─────────

    @Test
    void trackTileConversionMatchesLuaTable() {
        // Pairs lifted from oTrainTrackData in game.lua
        int[][] pairs = {
            {  7, 210 }, { 95, 210 }, { 96, 210 }, {171, 210}, {172, 210},
            {150, 149 }, {170, 169 }, {247, 450 }, {329, 450}, {330, 450},
            {390, 389 }, {410, 409 },
        };
        for (int[] pair : pairs) {
            short[] tiles = new short[LevelLoader.LEVEL_TILES];
            LevelData lv = new LevelData("t", tiles, new int[0][]);
            lv.setTile(0, 0, (short) pair[0]);
            lv.setTile(0, 1, (short) FIRM_TILE);
            List<int[]> ws = new ArrayList<>();
            DeploySystem ds = new DeploySystem(lv,
                (idx, id) -> ws.add(new int[]{ idx, id }),
                (typeId, x, y, parent) -> null);
            GameObject carrier = makeObject(Typ.TRACK, 0, 0);
            ds.deploy(carrier);
            assertFalse(ws.isEmpty(),
                "TRACK_LOOKUP[" + pair[0] + "] should map to a track tile");
            assertEquals(pair[1], ws.get(0)[1],
                "Mapping for tile " + pair[0] + " should be " + pair[1]);
        }
    }
}
