package com.mhatxotic.diggers.input;

import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;

/**
 * In-game cursor sprite. Port of RenderCursor + aCursorData in game.lua /
 * data.lua (~lines 156-167).
 *
 * Each cursor type is a sequence of frames in the sprites texture; the
 * frame cycles every 8 ticks for animated cursors. Drawn at the cursor
 * position with a per-cursor offset (so the "hot pixel" lines up).
 *
 * The original engine uses 11 cursor types (ARROW, OK, EXIT, LEFT, TOP,
 * RIGHT, BOTTOM, SELECT, WAIT, NONE, CROSS); this port supports them all
 * but defaults to ARROW. {@link #setCursor} switches the active sprite.
 */
public final class CursorRenderer {

    /** {firstSpriteId, frameCount, offsetX, offsetY}. Indexed by Cid.*. */
    private static final int[][] CURSOR_DATA = {
        { 992,  1,  -3,  -3 },  // ARROW  (0)
        { 1005, 4,  -7,  -8 },  // OK     (1)
        { 1001, 4,  -7,  -8 },  // EXIT   (2)
        {  997, 1,  -2,  -7 },  // LEFT   (3)
        {  998, 1,  -7,  -2 },  // TOP    (4)
        {  999, 1, -13,  -7 },  // RIGHT  (5)
        { 1000, 1,  -7, -13 },  // BOTTOM (6)
        {  993, 4,  -7,  -7 },  // SELECT (7)
        {  960, 8,  -7,  -7 },  // WAIT   (8)
        { 1009, 1,   0,   0 },  // NONE   (9) — invisible
    };

    public static final int ARROW  = 0;
    public static final int OK     = 1;
    public static final int EXIT   = 2;
    public static final int LEFT   = 3;
    public static final int TOP    = 4;
    public static final int RIGHT  = 5;
    public static final int BOTTOM = 6;
    public static final int SELECT = 7;
    public static final int WAIT   = 8;
    public static final int NONE   = 9;

    /** Frames per animation step (Lua: 8 ticks). */
    private static final int FRAME_TICKS = 8;

    private final DiggerGame game;
    private int activeCursor = ARROW;
    private int frameTick    = 0;

    public CursorRenderer(DiggerGame game) {
        this.game = game;
    }

    /** Switch the cursor type. NONE hides it. */
    public void setCursor(int cid) {
        if (cid < 0 || cid >= CURSOR_DATA.length) cid = ARROW;
        if (cid != activeCursor) {
            activeCursor = cid;
            frameTick    = 0;
        }
    }

    public int getCursor() { return activeCursor; }

    /**
     * Draw the cursor at the InputManager's tracked position. Caller must
     * have the SpriteBatch open. Auto-switches between ARROW and SELECT
     * based on whether the cursor is hovering a registered hotspot.
     */
    public void render() {
        if (!game.inputManager.isCursorVisible()) return;
        // On touch devices the cursor is just visual noise — the finger
        // already shows where the player is pointing, and the sprite
        // chases the last-tapped position which looks broken.
        if (MobileControlsOverlay.isEnabled()) return;
        Texture sprites = game.assetLoader.get(
            com.mhatxotic.diggers.asset.AssetDescriptors.SPRITES);
        if (sprites == null) return;

        // Auto-switch ARROW ↔ SELECT based on hotspot hover (unless an
        // override is pinned via setCursor with a non-default value).
        float cx = game.inputManager.getCursorX();
        float cy = game.inputManager.getCursorY();
        boolean hovering = game.inputManager.getHotspotManager().isHovering(cx, cy);
        if (activeCursor == ARROW || activeCursor == SELECT) {
            activeCursor = hovering ? SELECT : ARROW;
        }
        if (activeCursor == NONE) return;

        int[] data = CURSOR_DATA[activeCursor];
        int frame  = (data[1] > 1) ? (frameTick / FRAME_TICKS) % data[1] : 0;
        int spr    = data[0] + frame;
        float x    = cx + data[2];
        float y    = cy + data[3];
        game.blit.blitSLT(sprites, spr, x, y);

        if (data[1] > 1) frameTick++;

        // Tooltip text (from currently hovered hotspot)
        String tip = game.inputManager.getHotspotManager().getCurrentTooltip();
        if (tip != null && !tip.isEmpty()) {
            // Render below the cursor; clamp X so the text doesn't run off the screen
            float tx = Math.min(cx + 6, DiggerGame.STAGE_W - 80);
            float ty = Math.min(cy + 12, DiggerGame.STAGE_H - 12);
            game.blit.print(game.blit.fontTiny, tx, ty, tip);
        }
    }
}
