package com.mhatxotic.diggers.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;

/**
 * Fog-of-war / shroud. Simplified port of UpdateShroud + RenderShroud in
 * game.lua + aShroudCircle in data.lua.
 *
 * The original encodes each tile's shroud as a 4-bit corner-blend mask + a
 * tile lookup table for blended edges. This port stores a single boolean per
 * tile (visible / hidden) and reveals tiles within a circular radius around
 * any object with {@code autoUnshroud == true}. Once revealed, tiles stay
 * visible (no fog re-fill) — same as the original.
 *
 * Render uses a black filled rectangle with semi-transparency over hidden
 * tiles. Blended-edge tiles from the original engine are TODO.
 */
public final class ShroudSystem {

    private static final int W      = LevelLoader.LEVEL_W;
    private static final int H      = LevelLoader.LEVEL_H;
    private static final int TILES  = LevelLoader.LEVEL_TILES;
    private static final int T      = LevelLoader.TILE_PX;
    /** Reveal radius (tiles). Approximation of aShroudCircle's ~8-tile radius. */
    private static final int RADIUS_SQ = 8 * 8;

    /** True = tile visible (unshrouded). Index = y * W + x. */
    private final boolean[] visible = new boolean[TILES];

    /**
     * Mark all tiles within RADIUS of (tileX, tileY) as visible.
     * Port of UpdateShroud(iOX, iOY) — simplified.
     */
    public void revealAround(int tileX, int tileY) {
        for (int dy = -8; dy <= 8; dy++) {
            int ty = tileY + dy;
            if (ty < 0 || ty >= H) continue;
            for (int dx = -8; dx <= 8; dx++) {
                int tx = tileX + dx;
                if (tx < 0 || tx >= W) continue;
                if (dx * dx + dy * dy > RADIUS_SQ) continue;
                visible[ty * W + tx] = true;
            }
        }
    }

    /** True if the given tile is currently revealed. */
    public boolean isVisible(int tileX, int tileY) {
        if (tileX < 0 || tileX >= W || tileY < 0 || tileY >= H) return false;
        return visible[tileY * W + tileX];
    }

    /**
     * Render an opaque overlay over all hidden tiles inside the visible
     * viewport. The viewport is given in tile coordinates (top-left).
     */
    public void render(ShapeRenderer renderer, int vpTileX, int vpTileY,
                       int vpTilesW, int vpTilesH) {
        renderer.begin(ShapeRenderer.ShapeType.Filled);
        renderer.setColor(Color.BLACK);
        for (int row = 0; row < vpTilesH; row++) {
            int ty = vpTileY + row;
            if (ty < 0 || ty >= H) continue;
            for (int col = 0; col < vpTilesW; col++) {
                int tx = vpTileX + col;
                if (tx < 0 || tx >= W) continue;
                if (visible[ty * W + tx]) continue;
                renderer.rect(col * T, row * T, T, T);
            }
        }
        renderer.end();
    }

    /** Reveal every tile (for debug / AI-vs-AI mode). */
    public void revealAll() {
        java.util.Arrays.fill(visible, true);
    }

    /** Count revealed tiles (port of GetExploration in end.lua). */
    public int countRevealed() {
        int count = 0;
        for (boolean v : visible) if (v) count++;
        return count;
    }

    /** Update visibility around every object with autoUnshroud set. */
    public void tick(java.util.List<GameObject> objects) {
        for (int i = 0; i < objects.size(); i++) {
            GameObject obj = objects.get(i);
            if (obj.autoUnshroud) revealAround(obj.tileX, obj.tileY);
        }
    }
}
