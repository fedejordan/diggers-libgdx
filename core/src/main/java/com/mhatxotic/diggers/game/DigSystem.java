package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.Act;
import com.mhatxotic.diggers.data.Dir;
import com.mhatxotic.diggers.data.Job;
import com.mhatxotic.diggers.data.Ofl;
import com.mhatxotic.diggers.data.TileData;
import com.mhatxotic.diggers.data.Typ;
import com.mhatxotic.diggers.engine.Rng;

import java.util.List;

/**
 * Dig tile logic. Port of DigTile / DoDig / DigDirection* / ACTDig from
 * GameProc() in game.lua (~3110-3634).
 *
 * Each digTile() call updates the shared dig-context fields (dp, cp, tId*)
 * for the duration of that call, then applies tile changes and object-flag
 * updates through LevelData and CollisionSystem.
 */
public final class DigSystem {

    private static final int W     = LevelLoader.LEVEL_W;
    private static final int TILES = LevelLoader.LEVEL_TILES;
    private static final int PIX_W = LevelLoader.LEVEL_W * LevelLoader.TILE_PX;
    private static final int PIX_H = LevelLoader.LEVEL_H * LevelLoader.TILE_PX;

    /** Base treasure-spawn probability (2.5 %). Port of nChance in RollTheDice(). */
    private static final float BASE_CHANCE       = 0.025f;
    /** Pixel Y where depth bonus starts (half-way down). */
    private static final int   DEPTH_BONUS_START = 1024;
    /** Treasure type IDs. Port of aDigTileData in data.lua. */
    private static final int[] TREASURE_TYPES = {
        Typ.EMERALD, Typ.RUBY, Typ.DIAMOND, Typ.GOLD
    };

    private final LevelData        level;
    private final CollisionSystem  collision;
    private final PhysicsSystem    physics;
    private final List<GameObject> objects;
    /** Wired post-construction. If set, freshly spawned treasures that overlap
     *  the digger go straight to inventory (skipping the 1-second phase-in
     *  delay). Lua relies on SEARCH job to scoop them up afterward, but the
     *  Java port plays better with this immediate pickup. */
    private InventorySystem        inventory;
    public void setInventory(InventorySystem inv) { this.inventory = inv; }

    // ── Per-call dig context (set by direction setup, consumed by doDig) ──────
    /** Tile index at the "over" (feet/digging) position. Port of iDP. */
    private int dp;
    /** Tile index at the "centre" (waist) position. Port of iCP. */
    private int cp;
    /** Tile ID at dp.        Port of iTId.  */ private int tId;
    /** Tile ID above dp.     Port of iTIdA. */ private int tIdA;
    /** Tile ID below dp.     Port of iTIdB. */ private int tIdB;
    /** Tile ID at cp.        Port of iTIdC. */ private int tIdC;
    /** Tile ID left of dp.   Port of iTIdL. */ private int tIdL;
    /** Tile ID right of dp.  Port of iTIdR. */ private int tIdR;

    public DigSystem(LevelData level, CollisionSystem collision,
                     PhysicsSystem physics, List<GameObject> objects) {
        this.level     = level;
        this.collision = collision;
        this.physics   = physics;
        this.objects   = objects;
    }

    // ── Tile index helpers ────────────────────────────────────────────────────

    /**
     * Port of GetLevelOffsetFromObject(). Returns tile index for
     * (obj.x + obj.offsetX + pixX, obj.y + obj.offsetY + pixY), or -1 if
     * out of bounds.
     */
    private int getLevelOffset(GameObject obj, int pixX, int pixY) {
        int absX = pixX + obj.x + obj.offsetX;
        int absY = pixY + obj.y + obj.offsetY;
        if (absX < 0 || absX >= PIX_W || absY < 0 || absY >= PIX_H) return -1;
        return (absY / 16) * W + (absX / 16);
    }

    /**
     * Port of GetDigTileData(). Reads tiles surrounding dp (and cp for
     * centre) into the tId* fields.
     */
    private void fillDigContext() {
        tIdC = (cp >= 0 && cp < TILES) ? level.getTileAt(cp) & 0xFFFF : 0;
        tIdA = (dp >= W)               ? level.getTileAt(dp - W)     & 0xFFFF : 0;
        tIdB = (dp <  TILES - W)       ? level.getTileAt(dp + W)     & 0xFFFF : 0;
        tId  = level.getTileAt(dp) & 0xFFFF;
        tIdL = (dp > 0)                ? level.getTileAt(dp - 1)     & 0xFFFF : 0;
        tIdR = (dp < TILES - 1)        ? level.getTileAt(dp + 1)     & 0xFFFF : 0;
    }

    // ── Shared direction predicates ──────────────────────────────────────────

    /** Common check for L and UL. Caller must have set dp/cp and called fillDigContext(). */
    private boolean canDigLeftOrUpLeft() {
        int fL = TileData.flagsOf(tIdL);
        int fA = TileData.flagsOf(tIdA);
        return (fA & TileData.P) == 0
            && !((fL & TileData.W) != 0 && (fL & TileData.ER) != 0)
            && !((fA & TileData.W) != 0 && (fA & TileData.EB) != 0);
    }

    /** Common check for R and UR. Caller must have set dp/cp and called fillDigContext(). */
    private boolean canDigRightOrUpRight() {
        int fA = TileData.flagsOf(tIdA);
        int fR = TileData.flagsOf(tIdR);
        return (fA & TileData.P) == 0
            && !((fR & TileData.W) != 0 && (fR & TileData.EL) != 0)
            && !((fA & TileData.W) != 0 && (fA & TileData.EB) != 0);
    }

    // ── Direction setup + check ──────────────────────────────────────────────

    private boolean setupLeft(GameObject obj) {
        cp = 0;  // centre tile unused for L; match Lua iCP = 0
        dp = getLevelOffset(obj, 5, 15);
        if (dp < 0) dp = 0;
        fillDigContext();
        return canDigLeftOrUpLeft();
    }

    private boolean setupUpLeft(GameObject obj) {
        int raw = getLevelOffset(obj, 8, 15);
        cp = raw >= 0 ? raw : 0;
        dp = getLevelOffset(obj, 5, 15);
        if (dp < 0) dp = 0;
        fillDigContext();
        return canDigLeftOrUpLeft();
    }

    private boolean setupRight(GameObject obj) {
        cp = 0;
        dp = getLevelOffset(obj, 10, 15);
        if (dp < 0) dp = 0;
        fillDigContext();
        return canDigRightOrUpRight();
    }

    private boolean setupUpRight(GameObject obj) {
        int raw = getLevelOffset(obj, 8, 15);
        cp = raw >= 0 ? raw : 0;
        dp = getLevelOffset(obj, 10, 15);
        if (dp < 0) dp = 0;
        fillDigContext();
        return canDigRightOrUpRight();
    }

    private boolean setupDownLeft(GameObject obj) {
        int rawCP = getLevelOffset(obj, 8, 1);
        cp = rawCP >= 0 ? rawCP : 0;
        int rawDP = getLevelOffset(obj, 5, 1);
        dp = rawDP >= 0 ? rawDP : 0;
        fillDigContext();
        int fB = TileData.flagsOf(tIdB);
        int fL = TileData.flagsOf(tIdL);
        int fA = TileData.flagsOf(tIdA);
        return (fA & TileData.P) == 0
            && !((fB & TileData.W) != 0 && (fB & TileData.ET) != 0)
            && !((fL & TileData.W) != 0 && (fL & TileData.ER) != 0)
            && !((fA & TileData.W) != 0 && (fA & TileData.EB) != 0);
    }

    private boolean setupDownRight(GameObject obj) {
        int rawCP = getLevelOffset(obj, 8, 1);
        cp = rawCP >= 0 ? rawCP : 0;
        int rawDP = getLevelOffset(obj, 10, 1);
        dp = rawDP >= 0 ? rawDP : 0;
        fillDigContext();
        int fB = TileData.flagsOf(tIdB);
        int fR = TileData.flagsOf(tIdR);
        int fA = TileData.flagsOf(tIdA);
        return (fA & TileData.P) == 0
            && !((fB & TileData.W) != 0 && (fB & TileData.ET) != 0)
            && !((fR & TileData.W) != 0 && (fR & TileData.EL) != 0)
            && !((fA & TileData.W) != 0 && (fA & TileData.EB) != 0);
    }

    private boolean setupDown(GameObject obj) {
        cp = 0;
        int rawDP = getLevelOffset(obj, 8, 16);
        dp = rawDP >= 0 ? rawDP : 0;
        fillDigContext();
        int fL = TileData.flagsOf(tIdL);
        int fA = TileData.flagsOf(tIdA);
        int fR = TileData.flagsOf(tIdR);
        int fB = TileData.flagsOf(tIdB);
        return (fA & TileData.P) == 0
            && !((fB & TileData.W) != 0 && (fB & TileData.ET) != 0)
            && !((fL & TileData.W) != 0 && (fL & TileData.ER) != 0)
            && !((fR & TileData.W) != 0 && (fR & TileData.EL) != 0);
    }

    /**
     * Runs the direction-specific setup and feasibility check.
     * Port of oDirectionRequirements[iDirection](oObj) in GameProc().
     */
    private boolean directionSetupAndCheck(GameObject obj) {
        switch (obj.direction) {
            case Dir.UL: return setupUpLeft(obj);
            case Dir.UR: return setupUpRight(obj);
            case Dir.L:  return setupLeft(obj);
            case Dir.R:  return setupRight(obj);
            case Dir.DL: return setupDownLeft(obj);
            case Dir.D:  return setupDown(obj);
            case Dir.DR: return setupDownRight(obj);
            default:     return false;
        }
    }

    // ── Treasure spawn ────────────────────────────────────────────────────────

    /**
     * Port of RollTheDice(). Returns true and spawns a treasure object if the
     * probability check passes; returns false otherwise.
     *
     * The Lua CreateObject() at game.lua:3037 calls SetAction with the def's
     * init triplet right after construction. The Java {@link ObjectFactory}
     * doesn't (it has no PhysicsSystem reference), so we do it here — without
     * it the treasure spawns with action=0, sprite=0 (looks like a stray digger
     * frame), no PHASE-in animation, and no STOP/FALL flags applied.
     */
    private boolean rollTheDice(GameObject obj) {
        float chance = BASE_CHANCE;
        if (obj.y >= DEPTH_BONUS_START) {
            chance += ((obj.y - DEPTH_BONUS_START) / (float) DEPTH_BONUS_START) * chance;
        }
        if (Rng.next() > chance) return false;
        int typeId = TREASURE_TYPES[Rng.nextInt(TREASURE_TYPES.length)];
        GameObject treasure = ObjectFactory.create(typeId, obj.x, obj.y, objects);
        if (treasure == null) return false;
        physics.setAction(treasure,
            treasure.def.initAction, treasure.def.initJob, treasure.def.initDir);
        // Immediate pickup: the gem materialises at the digger's exact pixel
        // position, so we can drop the 60-tick phase-in window and add it to
        // the digger's inventory right now — provided the digger can still
        // carry the (weight=1) item. Match Lua's eventual SEARCH-pickup
        // outcome without forcing the player to manually toggle SEARCH after
        // every dig. addToInventory removes the world object and sets the
        // taken object to STOP, so it never becomes visible in the world.
        if (inventory != null
                && obj.parent != null
                && obj.inventoryWeight + treasure.weight <= obj.strength) {
            inventory.addToInventory(obj, treasure, objects.size() - 1);
            com.badlogic.gdx.Gdx.app.log("DigSystem",
                obj.def.name + " picked up " + treasure.def.name
                + " at (" + obj.x + "," + obj.y + ")");
        }
        return true;
    }

    // ── Execute a matched dig sub-entry ──────────────────────────────────────

    /**
     * Port of DoDig(). Applies tile changes and object-flag mutations for the
     * matched sub-entry. Always returns true (caller already verified match).
     *
     * @param sub 7-element array: {matchAbove, matchBelow, matchCentre,
     *            setOver, setAbove, setBelow, flags}
     */
    private boolean doDig(GameObject obj, int[] sub) {
        int setOver  = sub[3];
        int setAbove = sub[4];
        int setBelow = sub[5];
        int flags    = sub[6];

        if (setOver != DigData.NO) {
            if (setOver == -1) {
                tId = DigData.RAND_H[Rng.nextInt(DigData.RAND_H.length)];
            } else if (setOver == -2) {
                tId = DigData.RAND_V[Rng.nextInt(DigData.RAND_V.length)];
            } else {
                tId = setOver;
            }
            if ((flags & DigData.DF_OG) != 0 && rollTheDice(obj)) {
                obj.gemsFound++;
                if (obj.parent != null) obj.parent.gemsFound++;
            }
        }

        if (setAbove != DigData.NO) tIdA = setAbove;
        if (setBelow != DigData.NO) tIdB = setBelow;

        if ((flags & DigData.DF_OB) != 0) obj.flags |= Ofl.BUSY;
        if ((flags & DigData.DF_OI) != 0) obj.flags &= Ofl.iBUSY;

        // Write above tile (mirror of Lua: if iDP >= iLLAbsW then UpdateLevel(...))
        if (dp >= W) {
            int posA = dp - W;
            level.setTileAt(posA, (short) tIdA);
            collision.updateTile(posA, tIdA);
        }
        // Write centre tile
        level.setTileAt(dp, (short) tId);
        collision.updateTile(dp, tId);
        // Write below tile
        if (dp < TILES - W) {
            int posB = dp + W;
            level.setTileAt(posB, (short) tIdB);
            collision.updateTile(posB, tIdB);
        }

        return true;
    }

    // ── Main dig entry point ──────────────────────────────────────────────────

    /**
     * Port of DigTile(). Attempts to dig one tile in the object's current
     * direction. Returns true if a tile was changed, false if dig failed.
     */
    public boolean digTile(GameObject obj) {
        if (!directionSetupAndCheck(obj)) return false;

        int[][][] groups = DigData.groupsFor(obj.direction);
        if (groups == null) return false;

        for (int[][] group : groups) {
            if (tId != group[0][0]) continue;   // fromOver mismatch
            for (int i = 1; i < group.length; i++) {
                int[] sub = group[i];
                if (sub[0] != DigData.NO && tIdA != sub[0]) continue; // above mismatch
                if (sub[1] != DigData.NO && tIdB != sub[1]) continue; // below mismatch
                if (sub[2] != DigData.NO && tIdC != sub[2]) continue; // centre mismatch
                if (doDig(obj, sub)) return true;
            }
        }
        return false;
    }

    // ── ACT.DIG tick handler ──────────────────────────────────────────────────

    /**
     * Port of ACTDig(). Called every tick while an object has ACT.DIG action.
     * Waits for digDelay ticks, then attempts a dig. On success resumes the
     * saved lastAction; on failure stops and records the failed direction.
     */
    public void actDig(GameObject obj, long gameTicks) {
        if (obj.actionTimer < obj.digDelay) return;

        if (digTile(obj)) {
            int last = obj.lastAction;
            if (last != 0) {
                physics.setAction(obj, last, Job.KEEP, Dir.KEEP);
                obj.lastAction = 0;
            } else {
                physics.setAction(obj, Act.STOP, Job.NONE, Dir.KEEP);
            }
            obj.dug++;
            if (obj.parent != null) obj.parent.dug++;
            obj.lastDigTime = gameTicks;
        } else {
            obj.lastAction        = 0;
            obj.lastFailedDigDir  = obj.direction;
            obj.jobTimer          = obj.patienceWarning;
            physics.setAction(obj, Act.STOP, Job.NONE, Dir.KEEP);
        }
    }
}
