package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.Ofl;
import com.mhatxotic.diggers.data.TileData;

import java.util.List;

/**
 * Explosive death effect. Port of {@code ProcessExplosion} +
 * {@code DestroyTerrain} + {@code KillObjects} in {@code game.lua}
 * (~lines 1208-1380).
 *
 * Triggered by {@link CombatSystem#adjustHealth} when a victim with
 * {@link Ofl#EXPLODE} dies. Damages a 5-tile + pattern: up, left, center,
 * right, down. For each tile we (a) damage any object overlapping the tile
 * to death, and (b) if the tile is destructable, replace it with cleared
 * dirt (id 7) or watered dirt (id 247) and queue a flood check.
 *
 * Simplifications vs original:
 *  - No spawning of secondary TNT animation sprites at each blast tile.
 *  - No lift-shaft cascade destruction (will be added later).
 *  - No automatic gate removal above firm tiles.
 */
public final class ExplosionSystem {

    /**
     * 5-direction blast pattern: {dx, dy, floodTestFlags}. Order matches
     * Lua aExplodeDirData (game.lua:1208): up, left, centre, right, down.
     * The third element is the (W | edge) flag combo to test against the
     * neighbour at that direction — only matching tiles re-trigger flood.
     */
    private static final int[][] BLAST_DIRS = {
        { 0, -1, TileData.W | TileData.EB }, // Up   — flood if above is water + bottom exposed
        { -1, 0, TileData.W | TileData.ER }, // Left — flood if left is water + right exposed
        { 0,  0, TileData.W               }, // Centre — flood test is "is it water"
        { 1,  0, TileData.W | TileData.EL }, // Right — flood if right is water + left exposed
        { 0,  1, TileData.W | TileData.ET }, // Down — flood if below is water + top exposed
    };

    /** Sprite mask id used for pixel-perfect explosion damage overlap (Lua 476). */
    private static final int BLAST_MASK = 476;

    /** Cleared / dug dirt tile id (Lua 7). */
    private static final int CLEARED_DIRT  = 7;
    /** Watered cleared tile id (Lua 247). */
    private static final int WATERED_DIRT  = 247;
    /** All-edges-exposed flag value used when queueing flood on a water tile. */
    private static final int EXPOSED_ALL =
        TileData.EL | TileData.ET | TileData.ER | TileData.EB;

    private final LevelData        level;
    private final CollisionSystem  collision;
    private final CombatSystem     combat;
    private final FloodSystem      flood;
    private final List<GameObject> objects;

    public ExplosionSystem(LevelData level, CollisionSystem collision,
                           CombatSystem combat, FloodSystem flood,
                           List<GameObject> objects) {
        this.level     = level;
        this.collision = collision;
        this.combat    = combat;
        this.flood     = flood;
        this.objects   = objects;
    }

    /**
     * Detonate the victim. Damages tiles + objects in the 5-cell + pattern.
     * Caller (CombatSystem) is responsible for the EXPLODE-flag check.
     *
     * @param victim object whose death triggered the explosion
     * @param cause  attacker that caused the death (may be null)
     */
    public void process(GameObject victim, GameObject cause) {
        int cx = (victim.x + 8) / 16;
        int cy = (victim.y + 8) / 16;
        for (int[] d : BLAST_DIRS) {
            int tx = cx + d[0];
            int ty = cy + d[1];
            if (tx < 0 || ty < 0
                    || tx >= LevelLoader.LEVEL_W
                    || ty >= LevelLoader.LEVEL_H) continue;
            int tileIdx = ty * LevelLoader.LEVEL_W + tx;

            damageObjectsAt(victim, cause, tx * 16, ty * 16);
            destroyTerrainAt(victim, tileIdx);
        }
    }

    /**
     * Lethally damage every non-victim object whose sprite footprint overlaps
     * the explosion mask (sprite 476) centred on ({@code px}, {@code py}).
     * Port of {@code KillObjects} in game.lua:1189: pixel-perfect overlap via
     * IsSpriteCollide, with PHASE/DEATH targets skipped.
     */
    private void damageObjectsAt(GameObject victim, GameObject cause,
                                 int px, int py) {
        for (int i = 0; i < objects.size(); i++) {
            GameObject t = objects.get(i);
            if (t == victim) continue;
            // Targets already dying / phasing don't take blast damage.
            int act = t.action;
            if (act == com.mhatxotic.diggers.data.Act.DEATH ||
                act == com.mhatxotic.diggers.data.Act.PHASE) continue;
            if (!collision.spritesOverlap(BLAST_MASK, px, py,
                    t.sprite, t.x + t.offsetX, t.y + t.offsetY)) continue;
            combat.adjustHealth(t, -100, cause);
        }
    }

    /**
     * Replace one tile if destructable. Port of {@code DestroyTerrain} in
     * game.lua, simplified — no lift-shaft cascade, no gate-above-removal.
     * On a successful clear, runs {@link #checkSurroundingFlooding} to seed
     * water from any adjacent water tile whose facing edge is now exposed.
     */
    private void destroyTerrainAt(GameObject victim, int tileIdx) {
        int   id    = level.getTileAt(tileIdx) & 0xFFFF;
        int   flags = TileData.flagsOf(id);
        if ((flags & TileData.I)  != 0) return;          // indestructible
        if ((flags & TileData.D)  == 0) return;          // not destructable
        if ((flags & TileData.AD) != 0) return;          // already dug

        // Bonus stats for the cause's parent (digger) — same as digging.
        if (victim.parent != null) victim.parent.dug++;

        if ((flags & TileData.W) != 0) {
            // Watered tile → set cleared+watered and re-queue flood with all
            // edges exposed (Lua game.lua:1324). Don't run the surrounding
            // scan, the all-edges flood from this very tile handles it.
            collision.updateTile(tileIdx, WATERED_DIRT);
            if (flood != null) flood.addFlood(tileIdx, EXPOSED_ALL);
        } else {
            collision.updateTile(tileIdx, CLEARED_DIRT);
            checkSurroundingFlooding(tileIdx);
        }
    }

    /**
     * Port of {@code CheckSurroundingFlooding} (game.lua:1217). For each of
     * the 5 blast cells centred on {@code tileIdx}, look at the neighbour at
     * that cell and queue a flood if it's water with the matching exposure
     * edge facing the cleared cell. Without this, blasting next to a body
     * of water doesn't drain it.
     */
    private void checkSurroundingFlooding(int tileIdx) {
        if (flood == null) return;
        int cx = tileIdx % LevelLoader.LEVEL_W;
        int cy = tileIdx / LevelLoader.LEVEL_W;
        for (int[] d : BLAST_DIRS) {
            int nx = cx + d[0];
            int ny = cy + d[1];
            int test = d[2];
            if (nx < 0 || ny < 0
                    || nx >= LevelLoader.LEVEL_W
                    || ny >= LevelLoader.LEVEL_H) continue;
            int ntIdx  = ny * LevelLoader.LEVEL_W + nx;
            int nid    = level.getTileAt(ntIdx) & 0xFFFF;
            int nflags = TileData.flagsOf(nid);
            if ((nflags & test) == test) {
                flood.addFlood(ntIdx, test);
            }
        }
    }
}
