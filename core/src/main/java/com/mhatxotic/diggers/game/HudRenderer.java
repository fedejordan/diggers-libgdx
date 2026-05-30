package com.mhatxotic.diggers.game;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.glutils.ShapeRenderer;
import com.mhatxotic.diggers.render.BlitHelper;

/**
 * Minimal in-game HUD. Port of RenderInterface() in game.lua (~1480-1610),
 * heavily simplified: shows the 5 digger health bars, the selected-digger
 * indicator, a money progress bar (player money / winLimit), and basic
 * Zogs / digger-count text using the libGDX bundled font.
 *
 * The original engine uses tile-based bitmap fonts in the sprite sheet; we
 * use the libGDX default Arial-like font for now (see BlitHelper.fontTiny).
 */
public final class HudRenderer {

    // Layout constants — match original 320x240 coordinate system.
    private static final int BAR_X      = 4;
    private static final int BAR_W      = 8;
    private static final int BAR_H      = 16;
    private static final int BAR_GAP    = 2;
    /** Lift bottom-HUD elements UP by this many world-pixels on touch
     *  builds — iPhone landscape's home indicator sits behind the bottom
     *  ~12 world px (≈ 21 pt × 3 ppp on a 5.375× FitViewport), which used
     *  to clip the money text and the bottom of the health bars. Desktop
     *  keeps the original Lua-spec placement. */
    private static final int TOUCH_LIFT = 14;
    private final int hudYOffset = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled()
        ? TOUCH_LIFT : 0;
    private final int BAR_Y   = 220 - hudYOffset;
    private final int MONEY_Y = 222 - hudYOffset;
    private final int TEXT_Y  = 232 - hudYOffset;
    private final int INV_Y   = 218 - hudYOffset;
    private static final int MONEY_X    = 80;
    private static final int MONEY_W    = 156;
    private static final int MONEY_H    = 6;
    // MONEY_Y, TEXT_Y, BAR_Y, INV_Y are now instance fields above so they
    // can be shifted up on touch builds to clear the iOS home indicator.

    /**
     * Draw HUD text overlays (money, digger count, etc.). Caller must have
     * the SpriteBatch open before calling this. Port of the textual portions
     * of RenderInterface() in game.lua.
     */
    public void renderText(BlitHelper blit, PlayerState player, int winLimit) {
        if (player == null || blit == null) return;
        // Player Zogs (e.g. "1234 / 17500").
        String moneyStr = (winLimit > 0 && winLimit != Integer.MAX_VALUE)
            ? player.money + " / " + winLimit
            : Integer.toString(player.money);
        blit.print(blit.fontTiny, MONEY_X, TEXT_Y, moneyStr);

        // Stats: gems found + tiles dug — top-right corner so they don't
        // overlap with the money bar at the bottom. The alive-digger count is
        // already conveyed visually by the 5 health bars (dead = red X) so we
        // skip the redundant "alive/total" text overlay that used to sit on
        // top of the first bar.
        blit.print(blit.fontTiny, 235, 4,  "GEMS: " + player.gemsFound);
        blit.print(blit.fontTiny, 235, 14, "DUG:  " + player.dug);
    }

    /**
     * Draw the active digger's inventory as a row of 8×8 mini sprites at the
     * bottom of the screen. Port of game.lua RenderInterface() ~2000-2015:
     * uses each item's def.hudSprite (842=JENNITE, 843=DIAMOND, 844=GOLD,
     * 845=EMERALD, 846=RUBY). Items without a hud sprite fall back to a
     * scaled-down version of the item's own sprite frame.
     */
    public void renderInventory(BlitHelper blit, Texture sprites, GameObject active) {
        if (active == null || sprites == null || blit == null) return;
        if (active.inventoryWeight <= 0) return;
        float x = 61f;
        for (GameObject item : active.inventory) {
            int hud = item.def != null ? item.def.hudSprite : -1;
            if (hud >= 0) {
                blit.blitSLT(sprites, hud, x, INV_Y);
            } else {
                // Scaled fallback for items without a HUD-specific icon.
                // BlitSLTWH at 8×8 — port of Lua BlitSLTWH(texSpr, oObj.S, ...).
                blit.blitSLTWH(sprites, item.sprite, x, INV_Y, 8f, 8f);
            }
            // Highlight selectedItem with a small mark above it.
            if (item == active.selectedItem) {
                blit.blitSLTWH(sprites, 1023, x, INV_Y - 2, 8f, 1f);
            }
            x += 8f;
        }
    }

    /**
     * Draw the HUD overlay on top of the rendered game world. Uses
     * ShapeRenderer; caller must end any active SpriteBatch first.
     */
    /** Stage height — for flipping Y between top-down spec and bottom-up renderer. */
    private static final int STAGE_H = 240;

    /** Top-down Y → bottom-up rectangle origin for ShapeRenderer. */
    private static int flipY(int topY, int height) {
        return STAGE_H - topY - height;
    }

    public void render(ShapeRenderer renderer, PlayerState player,
                       GameObject activeObject, int winLimit) {
        if (player == null) return;
        renderer.begin(ShapeRenderer.ShapeType.Filled);

        // ── 5 digger health bars on the left ──
        // Y coords below are in top-down spec; flipY converts to ShapeRenderer's
        // bottom-up origin.
        int barBottomUpY = flipY(BAR_Y, BAR_H);
        for (int i = 0; i < 5; i++) {
            int x = BAR_X + i * (BAR_W + BAR_GAP);
            // Background
            renderer.setColor(Color.DARK_GRAY);
            renderer.rect(x, barBottomUpY, BAR_W, BAR_H);

            GameObject digger = i < player.diggers.size() ? player.diggers.get(i) : null;
            if (digger == null || digger.flaggedForRemoval) {
                // Slot dead → red X cross (1 row across the middle)
                renderer.setColor(Color.RED);
                renderer.rect(x + 1, flipY(BAR_Y + BAR_H / 2 - 1, 2),
                              BAR_W - 2, 2);
            } else {
                // Health bar (green→red gradient). Geometry:
                //   bar background at libGDX y=[barBottomUpY, barBottomUpY+BAR_H]
                //   fill anchored 1 px above the bar's bottom (libGDX
                //   y=barBottomUpY+1), growing upward by fillH so it stays
                //   inside the 16×8 px bar with 1 px padding on every side.
                float ratio = Math.max(0f, Math.min(1f, digger.health / 100f));
                int fillH = (int)((BAR_H - 2) * ratio);
                renderer.setColor(1f - ratio, ratio, 0f, 1f);
                renderer.rect(x + 1, barBottomUpY + 1, BAR_W - 2, fillH);
                // Selected indicator: 1-px yellow border on top of the bar.
                if (digger == activeObject) {
                    renderer.setColor(Color.YELLOW);
                    renderer.rect(x, flipY(BAR_Y, 1), BAR_W, 1);
                }
            }
        }

        // ── Money progress bar ──
        int moneyBottomUpY = flipY(MONEY_Y, MONEY_H);
        renderer.setColor(Color.DARK_GRAY);
        renderer.rect(MONEY_X, moneyBottomUpY, MONEY_W, MONEY_H);
        if (winLimit > 0 && winLimit != Integer.MAX_VALUE) {
            float pct = Math.min(1f, player.money / (float) winLimit);
            renderer.setColor(Color.GOLD);
            renderer.rect(MONEY_X + 1, flipY(MONEY_Y + MONEY_H - 1, MONEY_H - 2),
                          (int)((MONEY_W - 2) * pct), MONEY_H - 2);
        }

        renderer.end();
    }
}
