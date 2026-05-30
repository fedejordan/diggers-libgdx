package com.mhatxotic.diggers.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Pixmap;
import com.mhatxotic.diggers.data.Act;
import com.mhatxotic.diggers.data.AIData;
import com.mhatxotic.diggers.data.Dir;
import com.mhatxotic.diggers.data.GameData;
import com.mhatxotic.diggers.data.Job;
import com.mhatxotic.diggers.data.Ofl;
import com.mhatxotic.diggers.data.TileData;
import com.mhatxotic.diggers.engine.Rng;

import java.util.List;

/**
 * Phase 9.3 + 9.4 + 9.5 — pixel-perfect terrain collision, per-tick movement,
 * jump / water / combat / health-regen / object interactions.
 *
 * Zone mask: a 2048×2048 bit-grid (512 KB) built from lmask.png tile masks.
 * Sprite footprints are read from smask.png at query time. Both are loaded
 * as CPU-side Pixmaps (not GPU textures) so individual pixels can be sampled.
 *
 * Mirrors in game.lua:
 *   IsCollideX/Y/IsCollidePlatform/IsObjectCollide
 *   MoveX/MoveY, AdjustPos*, MoveOtherObjects
 *   ACTWalk/ACTRun/ACTCreep/ACTDig/ACTDeath/ACTDying/ACTRest
 *   CheckObjectInWater, ProcessJumpLogic
 *   Object collision / fight loop inside GameProc()
 */
public final class CollisionSystem {

    // Standard sprite footprint mask IDs from smask.png
    public static final int MASK_NORMAL  = 478;
    public static final int MASK_BLOCK   = 474;
    /** Hitbox mask used for object-vs-object collision checks. Port of mask 477 in game.lua. */
    private static final int MASK_HITBOX = 477;

    // Dead-wait limit: 600 ticks = 10 seconds at 60 fps. Port of iTDeadWait.
    private static final int DEAD_WAIT = 600;

    // Level pixel dimensions (128 tiles × 16 px)
    private static final int LEVEL_PIX_W = LevelLoader.LEVEL_W * LevelLoader.TILE_PX;
    private static final int LEVEL_PIX_H = LevelLoader.LEVEL_H * LevelLoader.TILE_PX;
    private static final int T            = LevelLoader.TILE_PX;

    // ── Zone bitmask ─────────────────────────────────────────────────────────
    private final byte[] zone = new byte[(LEVEL_PIX_W * LEVEL_PIX_H) >> 3];

    // ── CPU-side mask pixmaps ─────────────────────────────────────────────────
    private final Pixmap smask;
    private final int    smaskCols;
    private final Pixmap lmask;
    private final int    lmaskCols;

    // ── Shared state ──────────────────────────────────────────────────────────
    private final LevelData        level;
    private final PhysicsSystem    physics;
    private final List<GameObject> objects;

    /** Wired after construction to avoid circular dependency. */
    private CombatSystem    combat;
    /** Wired after construction to avoid circular dependency. */
    private DigSystem       dig;
    /** Wired after construction to avoid circular dependency. */
    private AISystem        ai;
    /** Wired after construction to avoid circular dependency. */
    private DeploySystem    deploy;
    /** Wired after construction to avoid circular dependency. */
    private FloodSystem     flood;
    /** Wired after construction to avoid circular dependency. */
    private InventorySystem inventory;

    /** Callback invoked when a human player digger enters the trade centre. */
    public interface TradeCentreCallback {
        void onEnter(GameObject digger, long gameTicks);
    }
    private TradeCentreCallback humanTradeCallback;
    public void setHumanTradeCallback(TradeCentreCallback cb) { this.humanTradeCallback = cb; }

    // ========================================================================
    // Construction
    // ========================================================================

    public CollisionSystem(LevelData level, PhysicsSystem physics,
                           List<GameObject> objects) {
        this.level   = level;
        this.physics = physics;
        this.objects = objects;

        smask     = new Pixmap(Gdx.files.internal("tex/smask.png"));
        smaskCols = smask.getWidth() / T;

        lmask     = new Pixmap(Gdx.files.internal("tex/lmask.png"));
        lmaskCols = lmask.getWidth() / T;

        buildZone();
    }

    public void setCombat(CombatSystem combat)    { this.combat    = combat;    }
    public void setDig(DigSystem dig)             { this.dig       = dig;       }
    public void setAI(AISystem ai)                { this.ai        = ai;        }
    public void setDeploy(DeploySystem deploy)    { this.deploy    = deploy;    }
    public void setFlood(FloodSystem flood)       { this.flood     = flood;     }
    public void setInventory(InventorySystem i)   { this.inventory = i;         }

    // ========================================================================
    // Zone management
    // ========================================================================

    private void buildZone() {
        for (int i = 0; i < LevelLoader.LEVEL_TILES; i++) {
            copyTileToZone(i, level.tiles[i] & 0xFFFF);
        }
        addBorderBarriers();
    }

    /**
     * Update one tile in the zone. Called by the dig / flood systems when
     * terrain changes. Port of UpdateLevel() in game.lua.
     */
    public void updateTile(int tileIndex, int newTileId) {
        level.setTileAt(tileIndex, (short) newTileId);
        copyTileToZone(tileIndex, newTileId);
        int tx = tileIndex % LevelLoader.LEVEL_W;
        int ty = tileIndex / LevelLoader.LEVEL_W;
        int wx = tx * T, wy = ty * T;
        if (ty == 0)                         for (int x = wx; x < wx + T; x++) setZone(x, 0);
        if (ty == LevelLoader.LEVEL_H - 1)   for (int x = wx; x < wx + T; x++) setZone(x, LEVEL_PIX_H - 1);
        if (tx == 0)                         for (int y = wy; y < wy + T; y++) setZone(0, y);
        if (tx == LevelLoader.LEVEL_W  - 1)  for (int y = wy; y < wy + T; y++) setZone(LEVEL_PIX_W - 1, y);
    }

    private void copyTileToZone(int tileIndex, int tileId) {
        int wx   = (tileIndex % LevelLoader.LEVEL_W) * T;
        int wy   = (tileIndex / LevelLoader.LEVEL_W) * T;
        int srcX = (tileId % lmaskCols) * T;
        int srcY = (tileId / lmaskCols) * T;
        for (int py = 0; py < T; py++) {
            for (int px = 0; px < T; px++) {
                if (tileId == 0) {
                    clearZone(wx + px, wy + py);
                } else {
                    int pixel = lmask.getPixel(srcX + px, srcY + py);
                    if ((pixel & 0xFF) > 0) setZone(wx + px, wy + py);
                    else                    clearZone(wx + px, wy + py);
                }
            }
        }
    }

    private void addBorderBarriers() {
        for (int x = 0; x < LEVEL_PIX_W; x++) { setZone(x, 0); setZone(x, LEVEL_PIX_H - 1); }
        for (int y = 0; y < LEVEL_PIX_H; y++) { setZone(0, y); setZone(LEVEL_PIX_W - 1, y); }
    }

    private void setZone(int x, int y) {
        if (x < 0 || y < 0 || x >= LEVEL_PIX_W || y >= LEVEL_PIX_H) return;
        int i = y * LEVEL_PIX_W + x;
        zone[i >> 3] |= (1 << (i & 7));
    }

    private void clearZone(int x, int y) {
        if (x < 0 || y < 0 || x >= LEVEL_PIX_W || y >= LEVEL_PIX_H) return;
        int i = y * LEVEL_PIX_W + x;
        zone[i >> 3] &= ~(1 << (i & 7));
    }

    private boolean getZone(int x, int y) {
        if (x < 0 || y < 0 || x >= LEVEL_PIX_W || y >= LEVEL_PIX_H) return true;
        int i = y * LEVEL_PIX_W + x;
        return (zone[i >> 3] & (1 << (i & 7))) != 0;
    }

    // ========================================================================
    // Sprite mask helpers
    // ========================================================================

    private boolean smaskSolid(int maskId, int px, int py) {
        int sx = (maskId % smaskCols) * T + px;
        int sy = (maskId / smaskCols) * T + py;
        if (sx < 0 || sy < 0 || sx >= smask.getWidth() || sy >= smask.getHeight()) return false;
        return (smask.getPixel(sx, sy) & 0xFF) > 0;
    }

    // ========================================================================
    // Collision queries — mirrors IsCollide* from game.lua
    // ========================================================================

    private boolean vsZone(int maskId, int wx, int wy) {
        for (int py = 0; py < T; py++)
            for (int px = 0; px < T; px++)
                if (smaskSolid(maskId, px, py) && getZone(wx + px, wy + py)) return true;
        return false;
    }

    public boolean spritesOverlap(int maskA, int ax, int ay, int maskB, int bx, int by) {
        int x0 = Math.max(ax, bx), x1 = Math.min(ax + T, bx + T);
        int y0 = Math.max(ay, by), y1 = Math.min(ay + T, by + T);
        if (x0 >= x1 || y0 >= y1) return false;
        for (int y = y0; y < y1; y++)
            for (int x = x0; x < x1; x++)
                if (smaskSolid(maskA, x - ax, y - ay) && smaskSolid(maskB, x - bx, y - by))
                    return true;
        return false;
    }

    private boolean collidePlatform(GameObject src, int dx, int dy) {
        for (int i = 0; i < objects.size(); i++) {
            GameObject t = objects.get(i);
            if ((t.flags & Ofl.BLOCK) == 0 || t == src) continue;
            if (spritesOverlap(MASK_BLOCK, t.x, t.y, src.maskId, src.x + dx, src.y + dy))
                return true;
        }
        return false;
    }

    public boolean isCollideX(GameObject obj, int dx) {
        // Terrain test ALWAYS uses MASK_NORMAL (478), not the object's own mask.
        // BLOCK objects use mask 474 in their footprint (so other objects collide
        // against them as a platform), but their own footprint vs the world zone
        // is mask 478 — otherwise a deployed lift can't ascend through its own
        // cable tiles. Port of game.lua IsCollideY/X/I (lines 2123-2131) which
        // hard-code 478 for the zone test.
        return vsZone(MASK_NORMAL, obj.x + dx, obj.y) || collidePlatform(obj, dx, 0);
    }

    public boolean isCollideY(GameObject obj, int dy) {
        return vsZone(MASK_NORMAL, obj.x, obj.y + dy) || collidePlatform(obj, 0, dy);
    }

    public boolean isCollide(GameObject obj, int dx, int dy) {
        return vsZone(MASK_NORMAL, obj.x + dx, obj.y + dy) || collidePlatform(obj, dx, dy);
    }

    public boolean objectsOverlap(GameObject a, GameObject b) {
        return spritesOverlap(a.sprite, a.x, a.y, b.sprite, b.x, b.y);
    }

    // ========================================================================
    // Position helpers — port of AdjustPos*/MoveOtherObjects in game.lua
    // ========================================================================

    public void adjustPosX(GameObject obj, int dx) {
        physics.setPositionX(obj, obj.x + dx);
        pushOthers(obj, dx, 0);
    }

    public void adjustPosY(GameObject obj, int dy) {
        physics.setPositionY(obj, obj.y + dy);
        pushOthers(obj, 0, dy);
    }

    public void adjustPos(GameObject obj, int dx, int dy) {
        physics.setPosition(obj, obj.x + dx, obj.y + dy);
        pushOthers(obj, dx, dy);
    }

    private void pushOthers(GameObject src, int dx, int dy) {
        if ((src.flags & Ofl.BLOCK) == 0) return;
        for (int i = 0; i < objects.size(); i++) {
            GameObject t = objects.get(i);
            long tf = t.flags;
            if ((tf & Ofl.BLOCK) != 0 || t == src) continue;
            if (t.action == Act.DEATH || t.action == Act.PHASE || t.action == Act.HIDE) continue;
            if (!spritesOverlap(src.sprite, src.x, src.y, MASK_NORMAL, t.x, t.y)) continue;
            if (dy >= 1 && src.fallDistance < 0 && (tf & Ofl.DEVICE) == 0 && t.fallSpeed == 1) {
                // Port of MoveOtherObjects: AdjustObjectHealth(oTarget, oObj.FD, oObj)
                // — damage scales with accumulated fall distance, and the
                // falling object gets the kill attribution.
                if (combat != null) combat.adjustHealth(t, src.fallDistance, src);
                src.fallDistance = -1;
            }
            if (dx != 0) moveX(t, dx);
            if (dy != 0) moveY(t, dy);
            t.fallDistance = 0;
            t.fallSpeed    = 1;
        }
    }

    // ========================================================================
    // Movement — port of MoveX / MoveY in game.lua
    // ========================================================================

    public void moveY(GameObject obj, int dy) {
        if (isCollideY(obj, dy))
            physics.setAction(obj, Act.STOP, Job.KEEP, Dir.KEEP);
        else
            adjustPosY(obj, dy);
    }

    public void moveX(GameObject obj, int dx) {
        if ((obj.flags & Ofl.JUMPFLOAT) != 0) {
            if (!isCollideX(obj, dx)) adjustPosX(obj, dx);
            return;
        }
        if (obj.fallDistance < 0) return;
        if (!isCollide(obj, dx, 2) && isCollide(obj, dx, 3)) { adjustPos(obj, dx, 2); return; }
        if (!isCollide(obj, dx, 1) && isCollide(obj, dx, 2)) { adjustPos(obj, dx, 1); return; }
        if (!isCollideX(obj, dx))                            { adjustPosX(obj, dx);   return; }
        if (!isCollide(obj, dx, -1))                         { adjustPos(obj, dx, -1); return; }
        if (!isCollide(obj, dx, -2))                         { adjustPos(obj, dx, -2); return; }
        int[] blk = AIData.getBlockedAction(obj.job);
        physics.setAction(obj, blk[AIData.T_ACT], blk[AIData.T_JOB], blk[AIData.T_DIR]);
    }

    // ========================================================================
    // Water and jump helpers
    // ========================================================================

    /**
     * Returns true if the tile at (obj.x+offsetX+8, obj.y+offsetY+pixY) has
     * the W (water) flag set. Port of CheckObjectInWater() in game.lua.
     */
    public boolean checkObjectInWater(GameObject obj, int pixY) {
        return checkObjectInWater(obj, 8, pixY);
    }

    /**
     * Variant that takes both X and Y offsets. Port of ObjectInWaterXY()
     * (game.lua ~2412), used by jump-gap logic to test whether a candidate
     * landing tile is water.
     */
    public boolean checkObjectInWater(GameObject obj, int pixX, int pixY) {
        int absX = pixX + obj.x + obj.offsetX;
        int absY = pixY + obj.y + obj.offsetY;
        if (absX < 0 || absX >= LEVEL_PIX_W || absY < 0 || absY >= LEVEL_PIX_H) return false;
        int tileIdx = (absY / T) * LevelLoader.LEVEL_W + (absX / T);
        int tileId  = level.getTileAt(tileIdx) & 0xFFFF;
        return (TileData.flagsOf(tileId) & TileData.W) != 0;
    }

    /**
     * Port of ProcessJumpLogic(). Moves obj in Y by one step from aData[AT].
     * Returns true when the jump phase is complete (AT past data length or
     * movement blocked).
     *
     * @param data  per-frame Y delta array (JUMP_RISE or JUMP_FALL)
     * @param limit terminal step value (−1 for rise, +1 for fall)
     * @param step  iteration step direction (+1 for rise check, −1 for fall check)
     */
    private boolean processJumpLogic(GameObject obj, int[] data, int limit, int step) {
        int at = obj.actionTimer;
        if (at >= data.length) return true;
        int yMove = data[at];
        if (yMove == 0) return false;
        for (int dy = yMove; dy != limit + step; dy += step) {
            if (!isCollideY(obj, dy)) { adjustPosY(obj, dy); return false; }
        }
        return true; // blocked
    }

    // ========================================================================
    // Action helpers
    // ========================================================================

    private void runTick(GameObject obj) {
        // DIGDOWN trigger: once the digger is X-aligned to a tile boundary,
        // hand off from WALK/CREEP to ACT.DIG so actDig() can break the floor.
        // Port of ACTRun() DIGDOWN block in game.lua (~3552).
        if (obj.job == Job.DIGDOWN && obj.x % 16 == 0) {
            physics.setAction(obj, Act.DIG, Job.DIGDOWN, Dir.D);
            return;
        }
        // AT-HOME trigger: walking-home digger arrived → enter trade centre.
        // Port of ACTRun() Job.HOME block in game.lua (~3559).
        if (obj.job == Job.HOME && obj.parent != null
                && obj.x == obj.parent.homeX && obj.y == obj.parent.homeY) {
            if ((obj.flags & Ofl.NOHOME) != 0) {
                physics.setAction(obj, Act.STOP, Job.NONE, Dir.NONE);
            } else if (physics.setAction(obj, Act.PHASE, Job.PHASE, Dir.UL)) {
                // Lock out the other diggers of the same player while this
                // one is in the trade centre (port of SetAllDiggersNoHome).
                for (GameObject d : obj.parent.diggers) {
                    if (d != obj) d.flags |= Ofl.NOHOME;
                }
            }
            return;
        }
        // TRACK trigger: trains (OFL.TRACK) need a track tile under them.
        // Port of ACTRun() TRACK block in game.lua:3569-3586. Looks one tile
        // ahead in the direction of travel; if missing, search-jobs reverse,
        // others stop. The look-ahead offsets are {7,0}/{9,0}/{0,0} for L/R/NONE
        // (port of oTrainMoveData).
        if ((obj.flags & Ofl.TRACK) != 0) {
            int aheadDx = 0, dirStep = 0;
            switch (obj.direction) {
                case Dir.L:    aheadDx = 7;  dirStep = -1; break;
                case Dir.R:    aheadDx = 9;  dirStep = +1; break;
                default: /* NONE / other */               break;
            }
            int ax = obj.x + obj.offsetX + aheadDx;
            int ay = obj.y + obj.offsetY;
            if (ax < 0 || ax >= LEVEL_PIX_W || ay < 0 || ay >= LEVEL_PIX_H) return;
            int loc = (ay / T) * LevelLoader.LEVEL_W + (ax / T);
            int aheadId    = level.getTileAt(loc) & 0xFFFF;
            int aheadFlags = TileData.flagsOf(aheadId);
            if ((aheadFlags & TileData.T) != 0) {
                if (dirStep != 0) moveX(obj, dirStep);
            } else if (obj.job == Job.SEARCH && obj.actionTimer > 0) {
                physics.setAction(obj, Act.KEEP, Job.KEEP, Dir.OPPOSITE);
            } else {
                physics.setAction(obj, Act.STOP, Job.NONE, Dir.NONE);
            }
            return;
        }
        if (obj.actionTimer >= 60 && (obj.flags & Ofl.BUSY) != 0)
            obj.flags &= Ofl.iBUSY;
        switch (obj.direction) {
            case Dir.UL: case Dir.L: case Dir.DL: moveX(obj, -1); break;
            case Dir.UR: case Dir.R: case Dir.DR: moveX(obj, +1); break;
            case Dir.U:  moveY(obj, -1); break;
            case Dir.D:  moveY(obj, +1); break;
            default: break;
        }
    }

    /** Port of ACTDeath(). Returns true when the object should be removed. */
    private boolean actDeath(GameObject obj) {
        if (obj.actionTimer < DEAD_WAIT) return false;
        obj.flaggedForRemoval = true;
        return true;
    }

    /**
     * Port of ACTDying(). Every 6 ticks applies −1 damage. Returns true when
     * the damage kills the object (transitions it to DEATH action).
     */
    private boolean actDying(GameObject obj) {
        if (obj.actionTimer % 6 != 5) return false;
        return combat != null && combat.adjustHealth(obj, -1) == -1;
    }

    /** Port of ACTRest(). Stops resting once at full health. Returns true if done. */
    private boolean actRest(GameObject obj) {
        if (obj.health >= 100) {
            physics.setAction(obj, Act.STOP, Job.NONE, Dir.NONE);
            return true;
        }
        return false;
    }

    /**
     * Port of UnphaseBegin (game.lua:3353): subtract 5 HP unless the digger
     * is a TELEPORT MASTER, then re-emerge with PHASE in the requested dir.
     * If the HP loss puts the digger in danger (≤10 HP), the new PHASE is
     * tagged with Job.INDANGER so the danger sound fires once we're out.
     */
    private void unphaseBegin(GameObject obj, int dirCommand) {
        if (combat == null) {
            physics.setAction(obj, Act.PHASE, Job.NONE, dirCommand);
            return;
        }
        boolean tpMaster = (obj.flags & Ofl.TPMASTER) != 0;
        if (!tpMaster && combat.adjustHealth(obj, -5) == 1) {
            physics.setAction(obj, Act.PHASE, Job.INDANGER, dirCommand);
        } else {
            physics.setAction(obj, Act.PHASE, Job.NONE, dirCommand);
        }
    }

    /**
     * Port of ACTPhase() in game.lua (~3470). Simplified: when actionTimer
     * reaches teleDelay, transition out. The full Lua implementation calls
     * one of 5 direction-keyed phase functions (PhaseHomeOrTelepoleLogic,
     * AIEnterTradeCentreLogic, etc); those depend on InventorySystem +
     * EconomySystem and are deferred to Phase 9.9. The minimum-viable port:
     *  • U + Job.PHASE: teleport to parent's home, re-phase down (re-emerge)
     *  • else: setAction(STOP, NONE, KEEP) so the object becomes interactable
     */
    private boolean actPhase(GameObject obj, long gameTicks) {
        int teleDelay = obj.def.teleDelay;
        if (teleDelay <= 0) teleDelay = 60;
        if (obj.actionTimer < teleDelay) return false;

        obj.actionTimer = 0;
        int dir = obj.direction;

        // Phase finished (job reset to non-PHASE) → re-emerge. Returns false
        // (port of Lua ACTPhase: `return false` — caller continues to
        // SEARCH-pickup / INDANGER / regen on the same tick).
        if (obj.job != Job.PHASE) {
            if (dir == Dir.DR) {
                physics.setAction(obj, Act.EATEN, Job.NONE, Dir.LR);
            } else {
                physics.setAction(obj, Act.STOP, Job.NONE, Dir.KEEP);
            }
            return false;
        }

        // DIR.U → phase home / telepole (Lua PhaseHomeOrTelepoleLogic).
        // The digger keeps its inventory — this is a TELEPORT, not a sale.
        // Port of game.lua:3361: walk the object list looking for a TELEPOLE
        // owned by the same player (or any one if TPMASTER) that the digger
        // hasn't visited yet; teleport there. If none found, fall back to the
        // player's home position. Both paths cost 5 HP unless TPMASTER.
        if (dir == Dir.U && obj.parent != null) {
            boolean tpMaster = (obj.flags & Ofl.TPMASTER) != 0;
            GameObject target = null;
            for (GameObject o : objects) {
                if (o.typeId != com.mhatxotic.diggers.data.Typ.TELEPOLE) continue;
                if (!(o.parent == obj.parent || tpMaster)) continue;
                if (o.action != Act.STOP) continue;
                if (obj.ignoredTeleports.contains(o.uniqueId)) continue;
                target = o;
                break;
            }
            if (target != null) {
                physics.setPosition(obj, target.x, target.y);
                obj.ignoredTeleports.add(target.uniqueId);
                unphaseBegin(obj, Dir.NONE);
            } else {
                obj.ignoredTeleports.clear();
                physics.setPosition(obj, obj.parent.homeX, obj.parent.homeY);
                unphaseBegin(obj, Dir.KEEP);
            }
            return false;
        }

        // DIR.R → AI enters trade centre (sells everything, optionally buys).
        if (dir == Dir.R && ai != null) {
            ai.aiEnterTradeCentreLogic(obj, gameTicks);
            return true;
        }

        // DIR.UL → human player enters trade centre. If a UI callback is
        // wired (GameScreen → BankScreen/ShopScreen), park the digger in
        // HIDE/PHASE/UR (UR direction prevents actHide auto-re-emerge) and
        // invoke the callback. Fall back to the AI auto-sell flow so a
        // standalone CollisionSystem (tests, headless) still earns Zogs.
        if (dir == Dir.UL) {
            if (humanTradeCallback != null) {
                physics.setAction(obj, Act.HIDE, Job.PHASE, Dir.UR);
                humanTradeCallback.onEnter(obj, gameTicks);
            } else if (ai != null) {
                ai.aiEnterTradeCentreLogic(obj, gameTicks);
            }
            return true;
        }

        // DIR.D / DIR.DR → phase to a random PHASETARGET object.
        if (dir == Dir.D || dir == Dir.DR) {
            phaseToRandomTarget(obj);
            return true;
        }

        // Fallback: stop so the object isn't soft-locked in PHASE.
        physics.setAction(obj, Act.STOP, Job.NONE, Dir.KEEP);
        return true;
    }

    /**
     * Port of PhaseRandomTargetLogic() (~game.lua line 3423). Picks a random
     * object with PHASETARGET set and teleports the carrier there. Falls
     * back to home, then to STOP if neither is available.
     */
    private void phaseToRandomTarget(GameObject obj) {
        java.util.List<GameObject> candidates = new java.util.ArrayList<>();
        for (GameObject t : objects) {
            if (t == obj) continue;
            if ((t.flags & Ofl.PHASETARGET) != 0) candidates.add(t);
        }
        if (!candidates.isEmpty()) {
            GameObject pick = candidates.get(Rng.nextInt(candidates.size()));
            physics.setPosition(obj, pick.x, pick.y);
            physics.setAction(obj, Act.PHASE, Job.NONE, Dir.KEEP);
        } else if (obj.parent != null) {
            physics.setPosition(obj, obj.parent.homeX, obj.parent.homeY);
            physics.setAction(obj, Act.PHASE, Job.NONE, Dir.KEEP);
        } else {
            physics.setAction(obj, Act.STOP, Job.NONE, Dir.KEEP);
        }
    }

    /**
     * Port of ACTHide() (~3501). Trade-centre hide: when health restored, the
     * digger re-emerges via PHASE/R. Player digger waits for explicit user exit.
     */
    private boolean actHide(GameObject obj) {
        if (obj.job != Job.PHASE) return false;
        if (obj.health >= 100 && obj.direction != Dir.UR) {
            physics.setAction(obj, Act.PHASE, Job.NONE, Dir.R);
        }
        // Lua: oObj.JT = 0 — keep digger from becoming impatient while hidden
        obj.jobTimer = 0;
        return false;
    }

    /**
     * Port of ACTDeployObject(). Calls the deploy function for the carrier's
     * type; on success, flags the carrier for removal (Lua: DestroyObjectUnknown).
     * No deploy system wired or unknown deploy type → flag for removal anyway
     * to avoid soft-locking in DEPLOY action.
     */
    private boolean actDeploy(GameObject obj) {
        if (deploy != null && deploy.deploy(obj)) {
            obj.flaggedForRemoval = true;
            return true;
        }
        // Lua does not auto-destroy on failure; the digger is left to retry.
        // We mirror that — the AI deploy logic will eventually retrigger.
        return false;
    }

    /**
     * Port of ACTEaten() (game.lua:3513). After 3600 ticks (60 s) the digger
     * has been digested and bursts into a TYP.MUTANT at its position. The
     * mutant gets credit for the kill via adjustHealth(-100, mutant). If
     * spawn fails (object cap hit) the action timer is reset so the next
     * tick will retry. Pre-mutation, 1% chance per tick to lose 1 HP.
     */
    private boolean actEaten(GameObject obj) {
        if (obj.actionTimer < 3600) {
            if (Rng.next() < 0.01 && combat != null) combat.adjustHealth(obj, -1);
            return false;
        }
        GameObject mutant = com.mhatxotic.diggers.game.ObjectFactory.create(
            com.mhatxotic.diggers.data.Typ.MUTANT, obj.x, obj.y, objects);
        if (mutant != null) {
            // Initialise mutant to its def's default action so it has valid
            // actionData / flags / sprite range. Port of Lua CreateObject's
            // tail-call to SetAction. Without this the mutant starts in
            // action=0 with no AI flags, freezing in place.
            physics.setAction(mutant, mutant.def.initAction,
                              mutant.def.initJob, mutant.def.initDir);
            if (combat != null) combat.adjustHealth(obj, -100, mutant);
        } else {
            obj.actionTimer = 0;
        }
        return false;
    }

    /**
     * Port of ACTOpenCloseGate() in game.lua (~lines 788-809).
     *
     * Gate tile transitions:
     *   OPEN:  434 → 438 (dry-gate close → dry-gate open, no flood)
     *          435/436/437 → 439 (water-gate tiles → open water-gate, re-enqueue flood)
     *   CLOSE: 438 → 434, 439 → 437 (both without flood re-enqueue)
     */
    public boolean actOpenCloseGate(GameObject obj, int action) {
        int tileIndex = obj.tileY * LevelLoader.LEVEL_W + obj.tileX;
        int tileId    = level.getTileAt(tileIndex) & 0xFFFF;

        boolean changed = false;
        if (action == Act.OPEN) {
            if (tileId == 434) {
                updateTile(tileIndex, 438);
                changed = true;
            } else if (tileId == 435 || tileId == 436 || tileId == 437) {
                int flags = TileData.flagsOf(tileId);
                updateTile(tileIndex, 439);
                if (flood != null) flood.addFlood(tileIndex, flags);
                changed = true;
            }
        } else { // CLOSE
            if (tileId == 438) {
                updateTile(tileIndex, 434);
                changed = true;
            } else if (tileId == 439) {
                updateTile(tileIndex, 437);
                changed = true;
            }
        }

        if (changed) physics.setAction(obj, Act.STOP, Job.NONE, Dir.NONE);
        return changed;
    }

    /**
     * Dispatch the per-action tick handler. Returns true when the action
     * signalled "done" (skip INDANGER/REGEN checks for this tick).
     */
    private boolean dispatchAction(GameObject obj, long gameTicks) {
        switch (obj.action) {
            case Act.RUN:   runTick(obj);                                  return false;
            case Act.WALK:  if (obj.actionTimer % 2 == 0) runTick(obj);   return false;
            case Act.CREEP: if (obj.actionTimer % 4 == 0) runTick(obj);   return false;
            case Act.DIG:   if (dig != null) dig.actDig(obj, gameTicks);   return false;
            case Act.DEATH: return actDeath(obj);
            case Act.DYING: return actDying(obj);
            case Act.REST:  return actRest(obj);
            case Act.PHASE:  return actPhase(obj, gameTicks);
            case Act.HIDE:   return actHide(obj);
            case Act.EATEN:  return actEaten(obj);
            case Act.DEPLOY: return actDeploy(obj);
            case Act.OPEN:   return actOpenCloseGate(obj, Act.OPEN);
            case Act.CLOSE:  return actOpenCloseGate(obj, Act.CLOSE);
            default:         return false;
        }
    }

    // ========================================================================
    // Fall damage — port of lImpact block in GameProc()
    // ========================================================================

    /** Floor division — same semantics as {@link java.lang.Math#floorDiv(int,int)}
     *  but inlined so the iOS build doesn't trip a NoSuchMethodError (MobiVM's
     *  runtime skips a handful of Java 8 statics including this one). */
    private static int floorDiv(int x, int y) {
        int q = x / y;
        if ((x ^ y) < 0 && q * y != x) q--;
        return q;
    }

    private void applyFallDamage(GameObject obj) {
        obj.fallSpeed = 1;
        int dmg = obj.fallDistance;
        obj.fallDistance = 0;
        if (dmg >= -10) return;
        if ((obj.flags & Ofl.FALL) == 0) return;
        // Lua uses // (floor division). Java / truncates toward zero — for
        // negative dmg that under-counts damage. Need true floor division.
        // Inline because Math.floorDiv() isn't exposed by MobiVM's runtime
        // on iOS — calling it throws NoSuchMethodError mid-frame.
        dmg = floorDiv(dmg, 8);
        if ((obj.flags & Ofl.DELICATE) == 0) dmg = floorDiv(dmg, 2);
        if (combat != null) {
            if (combat.adjustHealth(obj, dmg) == 1)
                physics.setAction(obj, Act.STOP, Job.INDANGER, Dir.NONE);
        }
    }

    // ========================================================================
    // Object collision loop — port of inner collision block in GameProc()
    // ========================================================================

    /** Simple direction: left if target is to the left, right otherwise. */
    private int getTargetDir(GameObject src, GameObject tgt) {
        return tgt.x < src.x ? Dir.L : Dir.R;
    }

    /**
     * Process all object interactions for one object. Port of the inner
     * object collision / combat loop (~lines 3950-4108) in game.lua.
     *
     * Ignored actions (source): PHASE, DEATH (checked by caller).
     * Ignored actions (target): PHASE, HIDE, DEATH, EATEN.
     */
    private void processObjectCollisions(GameObject obj) {
        if (objects.size() <= 1) return;

        for (int i = 0; i < objects.size(); i++) {
            GameObject target = objects.get(i);
            if (target == obj) continue;

            // Target must be a DIGGER that is not water-based
            long tFlags = target.flags;
            if ((tFlags & Ofl.DGRWB) != Ofl.DIGGER) continue;

            // Skip targets in ignored actions
            int tAction = target.action;
            if (tAction == Act.PHASE || tAction == Act.HIDE ||
                tAction == Act.DEATH || tAction == Act.EATEN) continue;

            // Pixel-perfect overlap check (hitbox mask 477)
            if (!spritesOverlap(MASK_HITBOX, obj.x, obj.y, MASK_HITBOX, target.x, target.y))
                continue;

            long flags = obj.flags;

            // CONSUME: kill consumer, eat digger
            if ((flags & Ofl.CONSUME) != 0) {
                if (combat != null) combat.adjustHealth(obj, -100, target);
                physics.setAction(target, Act.EATEN, Job.KEEP, Dir.KEEP);
                continue;
            }

            // PHASEDIGGER: teleport digger away
            if ((flags & Ofl.PHASEDIGGER) != 0) {
                physics.setAction(target, Act.PHASE, Job.PHASE, Dir.D);
                continue;
            }

            // HEALNEARBY: restore +1 health to adjacent digger
            if ((flags & Ofl.HEALNEARBY) != 0) {
                if (combat != null) combat.adjustHealth(target, 1, obj);
                continue;
            }

            // HURTDIGGER: damage digger, possibly pursue/face
            if ((flags & Ofl.HURTDIGGER) != 0) {
                if ((flags & Ofl.STATIONARY) != 0) {
                    physics.setAction(obj, Act.FIGHT, Job.NONE, getTargetDir(obj, target));
                } else if ((flags & Ofl.PURSUEDIGGER) != 0) {
                    physics.setAction(obj, Act.KEEP, Job.KEEP, getTargetDir(obj, target));
                }
                if ((tFlags & Ofl.JUMP) == 0) {
                    if (tAction != Act.RUN)
                        physics.setAction(target, Act.RUN, Job.INDANGER, getTargetDir(obj, target));
                    else
                        physics.setAction(target, Act.RUN, Job.INDANGER, Dir.KEEPMOVE);
                } else {
                    target.job = Job.INDANGER;
                }
                if (combat != null) combat.adjustHealth(target, -1, obj);
                continue;
            }

            // DANGEROUS: flag digger as in-danger
            if ((flags & Ofl.DANGEROUS) != 0) {
                if ((tFlags & Ofl.JUMP) == 0) {
                    if (tAction != Act.RUN)
                        physics.setAction(target, Act.RUN, Job.INDANGER, getTargetDir(obj, target));
                    else
                        physics.setAction(target, Act.RUN, Job.INDANGER, Dir.KEEPMOVE);
                } else {
                    target.job = Job.INDANGER;
                }
                continue;
            }

            // Digger-vs-digger fight
            // Source must be DIGGER without BUSY, not already fighting, different owner,
            // and action timer ≥ 30 (unless already in FIGHT).
            if ((flags & Ofl.DGRBUSY) != Ofl.DIGGER) continue; // not digger or busy
            if ((tFlags & Ofl.BUSY) != 0) continue;             // target busy
            // Lua skips JUMP (mid-air) targets, NOT FIGHT — fighting diggers
            // can be ganged up on. Port of game.lua ~4084.
            if (tAction == Act.JUMP) continue;
            if (obj.fightTarget != null) continue;               // already has a target
            if (obj.parent != null && obj.parent == target.parent) continue; // same owner
            if (obj.action != Act.FIGHT && obj.actionTimer < 30) continue;

            int towardTarget = getTargetDir(obj, target);
            physics.setAction(obj, Act.FIGHT, Job.INDANGER, towardTarget);
            obj.fightTarget = target;

            if (target.fightTarget != null || target.actionTimer < 30) continue;
            physics.setAction(target, Act.FIGHT, Job.INDANGER, getTargetDir(target, obj));
            target.fightTarget = obj;
        }

        // Process fight against current fight target (if any)
        GameObject fightTarget = obj.fightTarget;
        if (fightTarget != null) {
            if (obj.action != Act.FIGHT || obj.sprite == obj.lastHitSprite) {
                obj.fightTarget = null;
                return;
            }
            obj.lastHitSprite = obj.sprite;
            // Fight hits on sprite frames 2 and 4 (mod 5)
            int frame = obj.sprite % 5;
            if (frame != 2 && frame != 4) return;
            if (Rng.next() < 0.25) return; // 25% miss chance
            // Damage: strengthFight − [0..2], doubled if obj smarter than target
            int damage = obj.strengthFight - (int)(Rng.next() * 3);
            if (Rng.next() >= obj.intelligence && Rng.next() < fightTarget.intelligence)
                damage *= 2;
            if (combat == null) return;
            int result = combat.adjustHealth(fightTarget, damage, obj);
            if (result <= 0) return;
            // If target is not scared off, run in opposite direction
            if (Rng.next() >= obj.intelligence) return;
            physics.setAction(obj, Act.RUN, Job.INDANGER, Dir.OPPOSITE);
        } else {
            // Stop fighting if timer ran out
            if (obj.action != Act.FIGHT) return;
            if ((obj.flags & Ofl.DIGGER) == 0 && obj.actionTimer < 360) return;
            physics.setAction(obj, Act.STOP, Job.INDANGER, Dir.KEEP);
        }
    }

    // ========================================================================
    // Water check — port of underwater block in GameProc()
    // ========================================================================

    private void checkWater(GameObject obj) {
        long flags = obj.flags;
        if (!checkObjectInWater(obj, 2)) {
            // Out of water
            if ((flags & Ofl.INWATER) != 0) obj.flags = flags & Ofl.iINWATER;
            if ((flags & Ofl.WATERBASED) == 0) return;
            // Water-based creature out of water: take damage once per LC ticks
            if (obj.actionTimer % obj.lungCapacity == 0 && combat != null)
                combat.adjustHealth(obj, -1);
            return;
        }
        // In water
        if ((flags & Ofl.INWATER) == 0) obj.flags = flags | Ofl.INWATER;
        if ((flags & Ofl.AQUALUNG) != 0) return; // can breathe underwater
        // Digger without aqualung: run away if not already in danger
        if ((flags & Ofl.DIGGER) != 0 && obj.job != Job.INDANGER)
            physics.setAction(obj, Act.RUN, Job.INDANGER, Dir.KEEPMOVE);
        // Damage once per LC ticks
        if (obj.actionTimer % obj.lungCapacity == 0 && combat != null)
            combat.adjustHealth(obj, -1);
    }

    // ========================================================================
    // Per-object tick — mirrors the object-processing loop in GameProc()
    // ========================================================================

    /**
     * Process one game tick for a single object.
     *
     * @param gameTicks current absolute game tick count (for dig timing)
     * @return true if the object is actively falling this tick
     */
    public boolean tickObject(GameObject obj, long gameTicks) {
        // ── AI ────────────────────────────────────────────────────────────
        if (ai != null) ai.tick(obj, gameTicks);

        // ── Floating — port of GameProc() Lua line 3823-3841 ────────────
        // Objects with OFL.FLOAT ride the water surface.
        // If submerged (y+13 in water): set FLOATING, clear FALL, rise 1px.
        // If on surface (y+13 dry but y+14 wet): stay still, skip fall.
        // If no water below (y+14 also dry): clear FLOATING, set FALL normally.
        boolean floatSkipFall = false;
        if ((obj.flags & Ofl.FLOAT) != 0) {
            if (!checkObjectInWater(obj, 13)) {
                if (!checkObjectInWater(obj, 14)) {
                    obj.flags = (obj.flags | Ofl.FALL) & Ofl.iFLOATING;
                } else {
                    floatSkipFall = true; // sitting on water surface
                }
            } else {
                obj.flags = (obj.flags | Ofl.FLOATING) & Ofl.iFALL;
                moveY(obj, -1);
                floatSkipFall = true; // rising through water
            }
        }

        // ── Gravity ──────────────────────────────────────────────────────
        boolean falling = false;
        if (!floatSkipFall && (obj.flags & Ofl.FALL) != 0) {
            for (int dy = obj.fallSpeed; dy >= 1; dy--) {
                if (!isCollideY(obj, dy)) {
                    adjustPosY(obj, dy);
                    if (obj.fallSpeed < 8) obj.fallSpeed++;
                    obj.fallDistance -= obj.fallSpeed;
                    falling = true;
                    break;
                }
            }
        }

        if (!falling) {
            // ── lImpact: fall damage ──────────────────────────────────────
            applyFallDamage(obj);

            // ── Jump rise / fall ──────────────────────────────────────────
            boolean jumping = false;
            if ((obj.flags & Ofl.JUMPRISE) != 0) {
                if (processJumpLogic(obj, GameData.JUMP_RISE, -1, 1)) {
                    obj.flags = (obj.flags | Ofl.JUMPFALL) & Ofl.iJUMPRISE;
                    obj.actionTimer = 0;
                }
                jumping = true;
            } else if ((obj.flags & Ofl.JUMPFALL) != 0) {
                if (processJumpLogic(obj, GameData.JUMP_FALL, 1, -1)) {
                    obj.flags = (obj.flags | Ofl.FALL) & Ofl.iJUMPFALLBUSY;
                    obj.fallSpeed = 2;
                }
                jumping = true;
            }

            if (!jumping) {
                // ── Action dispatch ───────────────────────────────────────
                boolean actionDone = dispatchAction(obj, gameTicks);
                if (obj.flaggedForRemoval) return false;

                if (!actionDone) {
                    // ── SEARCH auto-pickup (every 10 ticks) ───────────────
                    // Port of game.lua line 3926: if oObj.J == iJSearch and
                    // oObj.AT % 10 == 0 then PickupObjects(...). Picks up
                    // gems matching PUMGEMS/PUEGEMS while the digger is in
                    // SEARCH job (set via the right-click context menu).
                    if (inventory != null
                            && obj.job == Job.SEARCH
                            && obj.actionTimer % 10 == 0) {
                        inventory.pickupObjects(obj, Ofl.PUMGEMS, Ofl.PUEGEMS);
                    }
                    // ── INDANGER timeout (600 ticks) ──────────────────────
                    if (obj.job == Job.INDANGER && obj.actionTimer >= DEAD_WAIT) {
                        obj.actionTimer = 0;
                        if (obj.action == Act.RUN)
                            physics.setAction(obj, Act.WALK, Job.NONE, Dir.KEEP);
                        else
                            physics.setAction(obj, Act.KEEP, Job.NONE, Dir.KEEP);
                    }
                    // ── REGENERATE health ─────────────────────────────────
                    if (combat != null && (obj.flags & Ofl.REGENERATE) != 0
                            && obj.stamina > 0
                            && obj.actionTimer % obj.stamina == obj.staminaMinus1) {
                        combat.adjustHealth(obj, 1);
                    }
                    // ── First aid kits auto-heal carrier ──────────────────
                    // Port of game.lua ~4138: iterate inventory, drain 1 HP
                    // from each FIRSTAID, heal 1 HP into the carrier, drop
                    // when depleted. Gated by intelligence so dumb diggers
                    // are slower / leakier with their kits.
                    if (inventory != null && combat != null
                            && !obj.inventory.isEmpty() && obj.health < 100) {
                        for (int k = obj.inventory.size() - 1; k >= 0; k--) {
                            GameObject inv = obj.inventory.get(k);
                            if (inv.typeId != com.mhatxotic.diggers.data.Typ.FIRSTAID) continue;
                            if (Rng.next() < obj.intelligence) continue;
                            combat.adjustHealth(obj, 1, inv);
                            combat.adjustHealth(inv, -1, obj);
                            if (inv.health <= 0) inventory.dropObject(obj, inv);
                            break;  // one heal per tick max
                        }
                    }
                }
            }
        }
        // lFallingDone

        // ── Object collision + water (skipped for PHASE and DEATH) ───────
        if (obj.action != Act.PHASE && obj.action != Act.DEATH) {
            processObjectCollisions(obj);
            checkWater(obj);
        }

        // ── Sprite animation ──────────────────────────────────────────────
        physics.advanceSprite(obj);

        // ── Timers ────────────────────────────────────────────────────────
        obj.actionTimer++;
        obj.jobTimer++;

        return falling;
    }

    /** Tick every live object, then purge objects flagged for removal. */
    public void tickAll(long gameTicks) {
        for (int i = 0; i < objects.size(); i++) {
            GameObject obj = objects.get(i);
            if (!obj.flaggedForRemoval) tickObject(obj, gameTicks);
        }
        // Remove dead objects (reverse iteration avoids index shifts).
        // Port of DestroyObject() in game.lua (~lines 401-433): besides the
        // list removal, drop pursuer/target back-refs and decrement digger
        // count for the parent player.
        for (int i = objects.size() - 1; i >= 0; i--) {
            GameObject dead = objects.get(i);
            if (!dead.flaggedForRemoval) continue;
            destroyObject(dead, i);
        }
    }

    /**
     * Lua port of DestroyObject(). Runs whenever an object is removed from the
     * world. Three paths:
     *   1) RESPAWN flag set → reset health/position/action and KEEP in world
     *   2) Otherwise → remove from world list and drop cross-references
     */
    private void destroyObject(GameObject dead, int worldIdx) {
        // RESPAWN path: critters/fish/etc. resurrect at their spawn pos.
        if ((dead.flags & Ofl.RESPAWN) != 0) {
            dead.health         = 100;
            dead.flaggedForRemoval = false;
            physics.setPosition(dead, dead.startX, dead.startY);
            dead.animTimer      = dead.def.animTimer;
            physics.setAction(dead, dead.def.initAction,
                                    dead.def.initJob, dead.def.initDir);
            return;
        }

        objects.remove(worldIdx);

        // If the dead object was tracking someone, drop me from their pursuers.
        GameObject myTarget = dead.target;
        if (myTarget != null) {
            myTarget.targeters.remove(dead);
            dead.target = null;
        }
        // Anyone tracking me loses their target.
        for (GameObject pursuer : dead.targeters) pursuer.target = null;
        dead.targeters.clear();

        // If this was a player digger, drop it from the player's roster and
        // decrement the digger count (Lua: oPlr.D[iDiggerId] = false).
        PlayerState parent = dead.parent;
        if (parent != null && parent.diggers.remove(dead)) {
            parent.diggerCount = Math.max(0, parent.diggerCount - 1);
        }

        Gdx.app.debug("CollisionSystem", "Object removed: "
            + dead.def.name + "[" + dead.uniqueId + "]");
    }

    // ========================================================================
    // Lifecycle
    // ========================================================================

    public void dispose() {
        smask.dispose();
        lmask.dispose();
    }
}
