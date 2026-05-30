package com.mhatxotic.diggers.render;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Disposable;
import com.mhatxotic.diggers.DiggerGame;

/**
 * Sprite/tile drawing primitives. Direct port of blit.lua.
 *
 * Coordinate system: origin top-left, matching the original engine.
 * All methods operate in 320x240 virtual coordinates.
 *
 * Sprite sheet tile addressing:
 *   BlitSLT(tex, tileId, x, y)  → tile by sequential index (row-major)
 *   BlitLT(tex, x, y)           → full texture at position
 *   BlitSLTRB(tex, id, x1,y1, x2,y2) → tile stretched to LTRB bounds
 *   BlitSLTWH(tex, id, x,y, w,h)     → tile at position with explicit size
 *   BlitSLTWHA(tex, id, x,y, w,h, a) → same with rotation angle
 */
public class BlitHelper implements Disposable {

    private final SpriteBatch batch;
    /** Width of one tile cell in the sprites sheet, in pixels. */
    private static final int TILE_W = 16;
    private static final int TILE_H = 16;

    // ── Fonts (port of fontTiny / fontLittle / fontLarge in blit.lua) ─────────
    // These wrap libGDX's bundled Arial bitmap font at different scales. The
    // original engine uses tile-based bitmap fonts in the sprite sheet; that
    // port is deferred until a glyph atlas is generated from the original assets.
    /** Smallest in-game font (HUD numbers, captions). */
    public final BitmapFont fontTiny;
    /** Default in-game font (most UI text). */
    public final BitmapFont fontLittle;
    /** Large headers and victory text. */
    public final BitmapFont fontLarge;

    private final GlyphLayout layout = new GlyphLayout();

    public BlitHelper(DiggerGame game) {
        this.batch = game.batch;
        // Use the libGDX default font (no asset required). Disabling integer
        // positions is critical for sub-pixel placement at 320×240.
        fontTiny   = new BitmapFont();
        fontLittle = new BitmapFont();
        fontLarge  = new BitmapFont();
        fontTiny.getData().setScale(0.6f);
        fontLittle.getData().setScale(0.8f);
        fontLarge.getData().setScale(1.2f);
        fontTiny.setUseIntegerPositions(false);
        fontLittle.setUseIntegerPositions(false);
        fontLarge.setUseIntegerPositions(false);
    }

    @Override
    public void dispose() {
        fontTiny.dispose();
        fontLittle.dispose();
        fontLarge.dispose();
    }

    // -------------------------------------------------------------------------
    // Full-texture blit
    // -------------------------------------------------------------------------

    /** BlitLT: draw full texture at (x, y). */
    public void blitLT(Texture tex, float x, float y) {
        batch.draw(tex, x, flipY(y, tex.getHeight()), tex.getWidth(), tex.getHeight());
    }

    /** BlitLTRB: draw full texture stretched to bounds (x1,y1)-(x2,y2). */
    public void blitLTRB(Texture tex, float x1, float y1, float x2, float y2) {
        float w = x2 - x1;
        float h = y2 - y1;
        batch.draw(tex, x1, flipY(y1, h), w, h);
    }

    // -------------------------------------------------------------------------
    // Sub-sprite (tile-indexed) blit
    // -------------------------------------------------------------------------

    /**
     * BlitSLT: draw tile by index at (x, y).
     * Tiles are row-major in the sprite sheet with TILE_W×TILE_H cells.
     */
    public void blitSLT(Texture tex, int tileId, float x, float y) {
        TextureRegion region = getTile(tex, tileId);
        batch.draw(region, x, flipY(y, TILE_H), TILE_W, TILE_H);
    }

    /** BlitSLTRB: tile stretched to bounds (x1,y1)-(x2,y2). */
    public void blitSLTRB(Texture tex, int tileId, float x1, float y1, float x2, float y2) {
        TextureRegion region = getTile(tex, tileId);
        float w = Math.abs(x2 - x1);
        float h = Math.abs(y2 - y1);
        batch.draw(region, Math.min(x1, x2), flipY(Math.min(y1, y2), h), w, h);
    }

    /** BlitSLTWH: tile at (x, y) with explicit width and height. */
    public void blitSLTWH(Texture tex, int tileId, float x, float y, float w, float h) {
        TextureRegion region = getTile(tex, tileId);
        batch.draw(region, x, flipY(y, Math.abs(h)), Math.abs(w), Math.abs(h));
    }

    /** BlitSLTWHA: tile at (x, y) with size and rotation angle (degrees). */
    public void blitSLTWHA(Texture tex, int tileId, float x, float y, float w, float h, float angleDeg) {
        TextureRegion region = getTile(tex, tileId);
        float aw = Math.abs(w);
        float ah = Math.abs(h);
        batch.draw(region, x, flipY(y, ah), aw / 2f, ah / 2f, aw, ah, 1f, 1f, angleDeg);
    }

    // -------------------------------------------------------------------------
    // Text rendering — port of Print, PrintR, PrintC from blit.lua
    // -------------------------------------------------------------------------

    /**
     * Print(font, x, y, text) — left-aligned. (x, y) is the top-left of the
     * text in 320×240 stage coordinates (top-down Y), matching the original
     * engine's coordinate system.
     */
    public void print(BitmapFont font, float x, float y, String text) {
        if (text == null || text.isEmpty()) return;
        // libGDX BitmapFont.draw uses bottom-up Y where (x, y) is the
        // top-left corner of the first line in the font's coordinate system,
        // not the baseline. Flip Y so our top-down y becomes the screen-Y top.
        font.draw(batch, text, x, DiggerGame.STAGE_H - y);
    }

    /** PrintR(font, xRight, y, text) — right-aligned to {@code xRight}. */
    public void printR(BitmapFont font, float xRight, float y, String text) {
        if (text == null || text.isEmpty()) return;
        layout.setText(font, text);
        print(font, xRight - layout.width, y, text);
    }

    /** PrintC(font, xCenter, y, text) — centered on {@code xCenter}. */
    public void printC(BitmapFont font, float xCenter, float y, String text) {
        if (text == null || text.isEmpty()) return;
        layout.setText(font, text);
        print(font, xCenter - layout.width / 2f, y, text);
    }

    /**
     * PrintW(font, x, y, maxWidth, text) — word-wrapped left-aligned.
     * Port of PrintW from blit.lua. Wraps text at {@code maxWidth} pixels.
     * {@code x}, {@code y} are top-left in 320×240 stage coordinates.
     */
    public void printW(BitmapFont font, float x, float y, float maxWidth, String text) {
        if (text == null || text.isEmpty()) return;
        font.draw(batch, text, x, DiggerGame.STAGE_H - y, maxWidth, Align.left, true);
    }

    /**
     * Measure word-wrapped text height. Returns height in stage pixels.
     * Equivalent to PrintWS (simulate) from blit.lua.
     */
    public float measureH(BitmapFont font, float maxWidth, String text) {
        if (text == null || text.isEmpty()) return 0f;
        layout.setText(font, text, font.getColor(), maxWidth, Align.left, true);
        return layout.height;
    }

    /**
     * Print with inline color codes. Port of the \rc/\rr markup from the
     * original engine.
     *
     * Format: {@code \rcAARRGGBB} sets the color (8 hex digits, AARRGGBB order),
     *         {@code \rr} resets to white. Converts to libGDX markup [RRGGBBAA]
     *         before drawing. Works with print, printR, printC variants.
     */
    public void printColored(BitmapFont font, float x, float y, String text) {
        if (text == null || text.isEmpty()) return;
        boolean wasMarkup = font.getData().markupEnabled;
        font.getData().markupEnabled = true;
        font.draw(batch, toMarkup(text), x, DiggerGame.STAGE_H - y);
        font.getData().markupEnabled = wasMarkup;
    }

    public void printColoredC(BitmapFont font, float xCenter, float y, String text) {
        if (text == null || text.isEmpty()) return;
        boolean wasMarkup = font.getData().markupEnabled;
        font.getData().markupEnabled = true;
        String m = toMarkup(text);
        layout.setText(font, m);
        font.draw(batch, m, xCenter - layout.width / 2f, DiggerGame.STAGE_H - y);
        font.getData().markupEnabled = wasMarkup;
    }

    /**
     * Convert \rcAARRGGBB/\rr codes to libGDX BitmapFont markup [#RRGGBBAA]/[].
     * '\r' = CR (0x0D). Input uses AARRGGBB hex order; libGDX markup expects
     * RRGGBBAA hex with a leading '#' (without the '#' the bracket is parsed
     * as a NAMED-colour tag and unrecognised names get printed literally).
     */
    public static String toMarkup(String text) {
        if (text.indexOf('\r') < 0) return text;
        StringBuilder sb = new StringBuilder(text.length() + 16);
        int i = 0;
        while (i < text.length()) {
            char c = text.charAt(i);
            if (c == '\r' && i + 1 < text.length()) {
                char next = text.charAt(i + 1);
                if (next == 'c' && i + 10 <= text.length()) {
                    // AARRGGBB → #RRGGBBAA
                    String aa     = text.substring(i + 2, i + 4);
                    String rrggbb = text.substring(i + 4, i + 10);
                    sb.append("[#").append(rrggbb).append(aa).append(']');
                    i += 10;
                    continue;
                } else if (next == 'r') {
                    sb.append("[]");
                    i += 2;
                    continue;
                }
            }
            sb.append(c);
            i++;
        }
        return sb.toString();
    }

    /** Set RGB(A) on a font — port of font:SetCRGB in blit.lua. */
    public void setFontColor(BitmapFont font, float r, float g, float b, float a) {
        font.setColor(r, g, b, a);
    }

    public void resetFontColor(BitmapFont font) {
        font.setColor(Color.WHITE);
    }

    // -------------------------------------------------------------------------
    // Alpha helpers
    // -------------------------------------------------------------------------

    /** Set alpha on the batch color, preserving RGB. */
    public void setAlpha(float alpha) {
        Color c = batch.getColor();
        batch.setColor(c.r, c.g, c.b, alpha);
    }

    /** Set full RGBA on the batch color. */
    public void setColor(float r, float g, float b, float a) {
        batch.setColor(r, g, b, a);
    }

    public void resetColor() {
        batch.setColor(Color.WHITE);
    }

    // -------------------------------------------------------------------------
    // Shadow and fade overlays (RenderShadow / RenderFade from blit.lua)
    // -------------------------------------------------------------------------

    /** RenderFade: draw a solid black overlay with given alpha over the stage. */
    public void renderFade(Texture sprites, float alpha, float l, float t, float r, float b) {
        setAlpha(alpha);
        blitSLTRB(sprites, 1023, l, t, r, b);
        resetColor();
    }

    /**
     * RenderShadow: draw a soft drop-shadow around a rectangle.
     * Tile 1023 in sprites.png is a solid 16×16 white tile used as fill.
     */
    public void renderShadow(Texture sprites, float left, float top, float right, float bottom) {
        setAlpha(0.2f);
        blitSLTRB(sprites, 1023, left + 3, bottom, right,     bottom + 1);
        blitSLTRB(sprites, 1023, right,    top + 3, right + 1, bottom);
        setAlpha(0.1f);
        blitSLTRB(sprites, 1023, left + 4, bottom, right,     bottom + 2);
        blitSLTRB(sprites, 1023, right,    top + 4, right + 2, bottom);
        blitSLTRB(sprites, 1023, right,    bottom,  right + 2, bottom + 1);
        blitSLTRB(sprites, 1023, right,    bottom,  right + 1, bottom + 2);
        setAlpha(0.05f);
        blitSLTRB(sprites, 1023, left + 5, bottom, right,     bottom + 3);
        blitSLTRB(sprites, 1023, right,    top + 5, right + 3, bottom);
        resetColor();
    }

    // -------------------------------------------------------------------------
    // Custom-region blit (for T=10 textures with explicit tile coordinates)
    // -------------------------------------------------------------------------

    /**
     * Draw an arbitrary sub-region of a texture at (dstX, dstY).
     * Used for screens with custom tile layouts (T=10 in asset.lua).
     */
    public void blitRegion(Texture tex, int srcX, int srcY, int srcW, int srcH,
                           float dstX, float dstY) {
        TextureRegion region = new TextureRegion(tex, srcX, srcY, srcW, srcH);
        batch.draw(region, dstX, flipY(dstY, srcH), srcW, srcH);
    }

    /** Draw a custom-region scaled to (dstW, dstH). */
    public void blitRegionScaled(Texture tex, int srcX, int srcY, int srcW, int srcH,
                                 float dstX, float dstY, float dstW, float dstH) {
        TextureRegion region = new TextureRegion(tex, srcX, srcY, srcW, srcH);
        batch.draw(region, dstX, flipY(dstY, dstH), dstW, dstH);
    }

    // -------------------------------------------------------------------------
    // Internal helpers
    // -------------------------------------------------------------------------

    /**
     * Get a TextureRegion for a tile by row-major index.
     * Tiles are 16×16 px in a row-major grid starting from top-left.
     */
    private TextureRegion getTile(Texture tex, int tileId) {
        int cols = tex.getWidth() / TILE_W;
        int col  = tileId % cols;
        int row  = tileId / cols;
        return new TextureRegion(tex, col * TILE_W, row * TILE_H, TILE_W, TILE_H);
    }

    /**
     * LibGDX SpriteBatch uses bottom-left origin; the game uses top-left.
     * Flip Y so that y=0 is the top of the 320×240 stage.
     */
    private float flipY(float y, float h) {
        return DiggerGame.STAGE_H - y - h;
    }
}
