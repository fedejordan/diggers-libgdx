package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.TileData;
import com.mhatxotic.diggers.data.Typ;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Device-deployment logic. Port of DEPLOYTrack / DEPLOYGate / DEPLOYLift +
 * ACTDeployObject in game.lua (~lines 633-733).
 *
 * Three device types know how to deploy themselves:
 *   • TRACK — lays up to 5 segments of train rail along firm ground
 *   • GATE  — places a flood gate (with companion invisible body sprite)
 *   • LIFT  — builds a vertical shaft cable between firm ground above and below
 *
 * Each deploy() call returns true on success. ACTDeployObject (in
 * CollisionSystem.actDeploy) flags the carrier object for removal once a
 * deploy succeeds — same as Lua's DestroyObjectUnknown(self) follow-up.
 */
public final class DeploySystem {

    private static final int W = LevelLoader.LEVEL_W;

    /**
     * Train-track tile conversion table. Port of {@code oTrainTrackData} in
     * game.lua. Keys are dirt / shaft tile IDs, values are the corresponding
     * track tile IDs.
     */
    private static final Map<Integer, Integer> TRACK_LOOKUP = new HashMap<>();
    static {
        TRACK_LOOKUP.put(  7, 210);
        TRACK_LOOKUP.put( 95, 210);
        TRACK_LOOKUP.put( 96, 210);
        TRACK_LOOKUP.put(171, 210);
        TRACK_LOOKUP.put(172, 210);
        TRACK_LOOKUP.put(150, 149);
        TRACK_LOOKUP.put(170, 169);
        TRACK_LOOKUP.put(247, 450);
        TRACK_LOOKUP.put(329, 450);
        TRACK_LOOKUP.put(330, 450);
        TRACK_LOOKUP.put(390, 389);
        TRACK_LOOKUP.put(410, 409);
    }

    /** Flood-gate tile id placed at the deploy location. */
    private static final int GATE_TILE_ID = 438;
    /** Lift cable top, middle and bottom tile ids. */
    private static final int LIFT_TILE_TOP    = 62;
    private static final int LIFT_TILE_MIDDLE = 189;
    private static final int LIFT_TILE_BOTTOM = 190;
    /** Minimum vertical span (px) required to deploy a lift. */
    private static final int LIFT_MIN_SPAN_PX = 384;

    /** Writes a new tile id at the given level index, updating collision zone. */
    @FunctionalInterface
    public interface TileWriter {
        void update(int tileIndex, int newTileId);
    }

    /** Spawns a child object (gate / lift body) into the world. */
    @FunctionalInterface
    public interface ObjectSpawner {
        GameObject create(int typeId, int pixX, int pixY, PlayerState parent);
    }

    private final LevelData    level;
    private final TileWriter   tileWriter;
    private final ObjectSpawner spawner;

    /** Production constructor wiring Collision + ObjectFactory + Physics. */
    public DeploySystem(LevelData level, CollisionSystem collision,
                        PhysicsSystem physics, List<GameObject> objects) {
        this(level, collision::updateTile,
             (id, x, y, p) -> {
                GameObject o = ObjectFactory.create(id, x, y, p, objects);
                if (o != null) physics.setAction(o,
                    o.def.initAction, o.def.initJob, o.def.initDir);
                return o;
             });
    }

    /** Test-friendly constructor: inject TileWriter + ObjectSpawner directly. */
    public DeploySystem(LevelData level, TileWriter tileWriter, ObjectSpawner spawner) {
        this.level      = level;
        this.tileWriter = tileWriter;
        this.spawner    = spawner;
    }

    // ── Dispatch ──────────────────────────────────────────────────────────────

    /**
     * Deploy {@code obj} based on its typeId. Returns true on success.
     * Unknown deploy types return false (no-op).
     */
    public boolean deploy(GameObject obj) {
        switch (obj.typeId) {
            case Typ.TRACK: return deployTrack(obj);
            case Typ.GATE:  return deployGate(obj);
            case Typ.LIFT:  return deployLift(obj);
            default:        return false;
        }
    }

    // ── TRACK ─────────────────────────────────────────────────────────────────

    /**
     * Port of DEPLOYTrack(). Lays up to 5 track segments starting at the
     * carrier's pixel position; each segment requires firm ground beneath.
     */
    private boolean deployTrack(GameObject obj) {
        boolean placedAny = false;
        for (int i = 0; i < 5; i++) {
            int segLoc = tileIndexFromObject(obj, (i * 16) + 8, 15);
            if (segLoc < 0) break;
            int   segId   = level.getTileAt(segLoc) & 0xFFFF;
            Integer track = TRACK_LOOKUP.get(segId);
            if (track == null) break;
            // Check tile below has F (firm) flag
            int below = segLoc + W;
            if (below >= LevelLoader.LEVEL_TILES) break;
            int belowId = level.getTileAt(below) & 0xFFFF;
            if ((TileData.flagsOf(belowId) & TileData.F) == 0) continue;
            tileWriter.update(segLoc, track);
            placedAny = true;
        }
        return placedAny;
    }

    // ── GATE ──────────────────────────────────────────────────────────────────

    /**
     * Port of DEPLOYGate(). Validates firm ground at (8, 16) of the carrier,
     * spawns the invisible body sprite (TYP.GATEB), and writes the closed
     * flood-gate tile id at the position above the firm ground.
     */
    private boolean deployGate(GameObject obj) {
        int firmLoc = tileIndexFromObject(obj, 8, 16);
        if (firmLoc < 0) return false;
        int firmId = level.getTileAt(firmLoc) & 0xFFFF;
        if ((TileData.flagsOf(firmId) & TileData.F) == 0) return false;

        int gateLoc = firmLoc - W;
        if (gateLoc < 0) return false;

        int tx = gateLoc % W;
        int ty = gateLoc / W;
        GameObject body = spawner.create(Typ.GATEB, tx * 16, ty * 16, obj.parent);
        if (body == null) return false;

        tileWriter.update(gateLoc, GATE_TILE_ID);
        return true;
    }

    // ── LIFT ──────────────────────────────────────────────────────────────────

    /**
     * Port of DEPLOYLift(). Walks downward from the carrier to find a firm
     * floor, then upward to find a firm ceiling at least {@code LIFT_MIN_SPAN_PX}
     * away. On success, draws the cable (top + middle column + bottom) and
     * spawns the body sprite (TYP.LIFTB).
     */
    private boolean deployLift(GameObject obj) {
        int origin = tileIndexFromObject(obj, 8, 0);
        if (origin < 0) return false;

        // Step 1: find firm ground below
        int floor = -1;
        for (int loc = origin; loc < LevelLoader.LEVEL_TILES; loc += W) {
            int id    = level.getTileAt(loc) & 0xFFFF;
            int flags = TileData.flagsOf(id);
            if ((flags & TileData.AD) != 0) continue;       // already dug
            if ((flags & TileData.F)  == 0) break;          // not firm → stop
            floor = loc;
            break;
        }
        if (floor < 0) return false;

        // Step 2: find firm ceiling above
        int ceil = findLiftCeiling(origin, floor);
        if (ceil < 0) return false;

        // Step 3: spawn body sprite at the carrier's snapped pos
        int bodyX = ((obj.x + 8) / 16) * 16;
        int bodyY = ((obj.y + 15) / 16) * 16;
        GameObject body = spawner.create(Typ.LIFTB, bodyX, bodyY, obj.parent);
        if (body == null) return false;

        // Step 4: draw cable top → middle column → bottom
        tileWriter.update(ceil, LIFT_TILE_TOP);
        for (int loc = ceil + W; loc < floor; loc += W) {
            tileWriter.update(loc, LIFT_TILE_MIDDLE);
        }
        tileWriter.update(floor, LIFT_TILE_BOTTOM);
        return true;
    }

    /**
     * Walk upward from {@code origin} to find a firm ceiling tile that's at
     * least {@code LIFT_MIN_SPAN_PX} above {@code floor}. Returns the tile
     * index of the ceiling, or -1 if no valid spot found.
     */
    private int findLiftCeiling(int origin, int floor) {
        for (int loc = origin; loc >= W; loc -= W) {
            int id    = level.getTileAt(loc) & 0xFFFF;
            int flags = TileData.flagsOf(id);
            if ((flags & TileData.AD) != 0) continue;
            if ((flags & TileData.F)  == 0) break;
            int spanPx = ((floor - loc) / W) * 16;
            if (spanPx < LIFT_MIN_SPAN_PX) break;
            return loc;
        }
        return -1;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /**
     * Port of GetLevelOffsetFromObject(): returns the tile index for the pixel
     * (obj.x + offsetX + pixX, obj.y + offsetY + pixY), or -1 if out of bounds.
     */
    private int tileIndexFromObject(GameObject obj, int pixX, int pixY) {
        int absX = pixX + obj.x + obj.offsetX;
        int absY = pixY + obj.y + obj.offsetY;
        int pixW = LevelLoader.LEVEL_W * LevelLoader.TILE_PX;
        int pixH = LevelLoader.LEVEL_H * LevelLoader.TILE_PX;
        if (absX < 0 || absX >= pixW || absY < 0 || absY >= pixH) return -1;
        return (absY / 16) * W + (absX / 16);
    }
}
