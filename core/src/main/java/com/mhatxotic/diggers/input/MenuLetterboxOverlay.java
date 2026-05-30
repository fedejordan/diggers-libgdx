package com.mhatxotic.diggers.input;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.mhatxotic.diggers.DiggerGame;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-menu-screen overlay for buttons rendered in the letterbox bands so
 * they don't sit on top of the screen's artwork. Counterpart to
 * {@link MobileControlsOverlay} (which handles in-game touch controls).
 *
 * <p>Each menu screen rebuilds its button list in {@code show()} via
 * {@link #addButton}, then calls {@link #setActive(boolean)} to switch
 * the overlay on. When the screen is replaced, the next screen clears
 * and rebuilds — the overlay is reused, not recreated.
 *
 * <p>Buttons stack vertically inside the right letterbox band, starting
 * at the top. For typical 4:3 menu screens on a 19.5:9 phone landscape
 * this gives ~540 px of horizontal width and the full screen height to
 * lay out controls without obstructing the game world.
 *
 * <p>Disabled on desktop (no letterbox bands to use; would just clutter
 * the window). Activated on Android/iOS or with {@code -Dtouch=1} for QA.
 */
public class MenuLetterboxOverlay implements Disposable {

    /** Side of the screen to dock the button stack to. */
    public enum Side { LEFT, RIGHT }

    /** Style constants — must match the values cycled by SetupScreen.
     *  Order is part of the wire format (saved as int cvar). */
    public static final int STYLE_PIXEL_ART = 0;
    public static final int STYLE_MINIMAL   = 1;
    public static final int STYLE_ICONS     = 2;
    public static final int STYLE_STONE     = 3;
    public static final int STYLE_NEON      = 4;
    public static final int STYLE_COUNT     = 5;

    /** Human-readable label for SetupScreen cycle. */
    public static String styleName(int s) {
        switch (s) {
            case STYLE_MINIMAL: return "MINIMAL";
            case STYLE_ICONS:   return "ICONS";
            case STYLE_STONE:   return "STONE";
            case STYLE_NEON:    return "NEON";
            default:            return "PIXEL ART";
        }
    }

    private final DiggerGame game;
    private final Stage      stage;
    private final BitmapFont font;
    /** Used by the MINIMAL style — soft 22-px corners. */
    private final TextureRegion roundedTex;
    /** Used by PIXEL_ART / ICONS — near-square 3-px corners for that
     *  chunky retro-console look. */
    private final TextureRegion squareTex;
    /** Current style (cached during rebuild from UI_TOUCH_STYLE cvar). */
    private int style = STYLE_PIXEL_ART;

    private boolean active;
    private final List<PendingButton> pending = new ArrayList<>();

    /** True if this device should render the overlay at all. */
    public static boolean isEnabled() {
        return Gdx.app.getType() == Application.ApplicationType.Android
            || Gdx.app.getType() == Application.ApplicationType.iOS
            || "1".equals(System.getProperty("touch"));
    }

    public MenuLetterboxOverlay(DiggerGame game) {
        this.game      = game;
        this.stage      = new Stage(new ScreenViewport());
        this.font       = new BitmapFont();
        this.font.getData().setScale(1.0f);
        this.roundedTex = new TextureRegion(createRoundedRectTexture(96, 22));
        this.squareTex  = new TextureRegion(createRoundedRectTexture(96, 3));
        stage.getViewport().update(Gdx.graphics.getWidth(),
                                   Gdx.graphics.getHeight(), true);
    }

    public Stage getStage() { return stage; }

    public boolean isActive() { return active; }

    /** Clear any registered buttons. Screens call this in {@code show()}
     *  before declaring their own button set so the previous screen's
     *  buttons don't bleed into this one. */
    public void clearButtons() {
        pending.clear();
        stage.clear();
    }

    /** Declare a button to render in the letterbox. Order of {@code addButton}
     *  calls determines stacking from the top of the band downward. Side
     *  picks which band to dock to (default RIGHT — that's where BACK /
     *  CLOSE / etc. live in the original 320×240 menu layouts). */
    public void addButton(Side side, String label, Runnable onClick) {
        pending.add(new PendingButton(side, label, onClick));
    }

    /** Convenience for the common case. */
    public void addButton(String label, Runnable onClick) {
        addButton(Side.RIGHT, label, onClick);
    }

    public void setActive(boolean active) {
        boolean wasActive = this.active;
        this.active = active;
        if (active) {
            // Always rebuild when activating — screens call clearButtons()
            // + addButton() + setActive(true) every time their button set
            // changes (e.g. BookScreen page nav re-registers BACK/NEXT/PREV
            // on every page turn). Previously this was a no-op when already
            // active, leaving the stage empty after the clearButtons() call
            // and effectively hiding the BACK button mid-screen.
            rebuild();
        } else if (wasActive) {
            stage.clear();
        }
    }

    public void render(float delta) {
        if (!active) return;
        // Apply our own (full-screen) viewport before drawing — the screen
        // beneath uses a 320×240 FitViewport so its GL viewport would
        // letterbox our buttons into the world rect otherwise.
        stage.getViewport().apply();
        stage.act(delta);
        stage.draw();
    }

    public void resize(int width, int height) {
        stage.getViewport().update(width, height, true);
        if (active) rebuild();
    }

    @Override
    public void dispose() {
        stage.dispose();
        font.dispose();
        roundedTex.getTexture().dispose();
        squareTex.getTexture().dispose();
    }

    // -----------------------------------------------------------------------
    // Layout
    // -----------------------------------------------------------------------

    private void rebuild() {
        stage.clear();
        if (pending.isEmpty()) return;
        // Cache style at rebuild time so per-frame draws don't repeatedly
        // hit the cvar lookup. Reset to PIXEL_ART when the cvar is missing.
        style = game.cvarSystem.getInt(
            com.mhatxotic.diggers.engine.CvarSystem.UI_TOUCH_STYLE, STYLE_PIXEL_ART);

        int w = (int) stage.getViewport().getWorldWidth();
        int h = (int) stage.getViewport().getWorldHeight();

        int safeLeft   = Gdx.graphics.getSafeInsetLeft();
        int safeRight  = Gdx.graphics.getSafeInsetRight();
        int safeTop    = Gdx.graphics.getSafeInsetTop();
        int safeBottom = Gdx.graphics.getSafeInsetBottom();

        int drawX0 = safeLeft;
        int drawX1 = w - safeRight;
        int drawY0 = safeBottom;
        int drawY1 = h - safeTop;

        // Match MobileControlsOverlay's letterbox math so the buttons land
        // in the same bands the game-mode controls use.
        float worldAspect = 320f / 240f;
        float worldH = h;
        float worldW = worldH * worldAspect;
        if (worldW > w) {
            worldW = w;
            worldH = worldW / worldAspect;
        }
        float worldX0 = (w - worldW) / 2f;
        float worldX1 = worldX0 + worldW;
        float leftBand  = Math.max(0, worldX0 - drawX0);
        float rightBand = Math.max(0, drawX1 - worldX1);

        float worldMargin = 24f;
        float pad         = 8f;   // tighter stacking — was 14, looked chunky

        // Count per-side so we can stack.
        int leftCount = 0, rightCount = 0;
        for (PendingButton p : pending) {
            if (p.side == Side.LEFT) leftCount++; else rightCount++;
        }

        // Right band layout — compact, narrower than the full band so the
        // buttons feel like a quiet menu strip rather than a wall of UI.
        if (rightCount > 0 && rightBand > 80) {
            float bandUsable = rightBand - 2 * worldMargin;
            float btnW = Math.min(170f, Math.max(120f, bandUsable * 0.55f));
            float btnH = 44f;
            float colCx = worldX1 + worldMargin + bandUsable / 2f;
            float yTop  = drawY1 - pad - btnH;
            int idx = 0;
            for (PendingButton p : pending) {
                if (p.side != Side.RIGHT) continue;
                MenuButton b = new MenuButton(p.label, p.onClick);
                b.setBounds(colCx - btnW / 2f,
                            yTop - idx * (btnH + pad),
                            btnW, btnH);
                stage.addActor(b);
                idx++;
            }
        }

        // Left band layout (mirror image)
        if (leftCount > 0 && leftBand > 80) {
            float bandUsable = leftBand - 2 * worldMargin;
            float btnW = Math.min(170f, Math.max(120f, bandUsable * 0.55f));
            float btnH = 44f;
            float colCx = drawX0 + worldMargin + bandUsable / 2f;
            float yTop  = drawY1 - pad - btnH;
            int idx = 0;
            for (PendingButton p : pending) {
                if (p.side != Side.LEFT) continue;
                MenuButton b = new MenuButton(p.label, p.onClick);
                b.setBounds(colCx - btnW / 2f,
                            yTop - idx * (btnH + pad),
                            btnW, btnH);
                stage.addActor(b);
                idx++;
            }
        }
    }

    // -----------------------------------------------------------------------
    // Actor
    // -----------------------------------------------------------------------

    // BG colours hoisted to outer class — Java 8 disallows static fields
    // on non-static inner classes and MenuButton needs access to outer
    // `font` + `buttonTex`, so we keep it inner and move the constants up.
    private static final Color BTN_BG      = new Color(0.25f, 0.28f, 0.36f, 0.95f);
    private static final Color BTN_BG_DOWN = new Color(0.40f, 0.45f, 0.55f, 0.95f);

    private class MenuButton extends Actor {
        final String label;
        boolean pressed;
        MenuButton(String label, Runnable onClick) {
            this.label = label;
            addListener(new InputListener() {
                @Override public boolean touchDown(InputEvent e, float x, float y, int p, int b) {
                    pressed = true; return true;
                }
                @Override public void touchUp(InputEvent e, float x, float y, int p, int b) {
                    boolean wasInside = x >= 0 && x <= getWidth()
                                     && y >= 0 && y <= getHeight();
                    pressed = false;
                    if (wasInside && onClick != null) onClick.run();
                }
            });
        }
        @Override
        public void draw(com.badlogic.gdx.graphics.g2d.Batch batch, float parentAlpha) {
            Color c = batch.getColor();
            Color bg = pressed ? BTN_BG_DOWN : BTN_BG;
            float x = getX(), y = getY(), w = getWidth(), h = getHeight();

            if (style == STYLE_MINIMAL) {
                // Soft rounded, low alpha — feels like a ghost overlay.
                batch.setColor(bg.r, bg.g, bg.b, 0.40f * parentAlpha);
                batch.draw(roundedTex, x, y, w, h);
                batch.setColor(c);
                font.getData().setScale(0.85f);
                font.setColor(1f, 1f, 1f, 0.85f);
            } else if (style == STYLE_STONE) {
                // Sand tablet with chiseled brown border + dark text.
                batch.setColor(0.75f, 0.62f, 0.42f, parentAlpha);
                batch.draw(squareTex, x, y, w, h);
                batch.setColor(0.30f, 0.18f, 0.08f, 0.95f * parentAlpha);
                batch.draw(squareTex, x,         y,         w, 2);
                batch.draw(squareTex, x,         y + h - 2, w, 2);
                batch.draw(squareTex, x,         y,         2, h);
                batch.draw(squareTex, x + w - 2, y,         2, h);
                batch.setColor(1f, 0.96f, 0.85f, 0.45f * parentAlpha);
                batch.draw(squareTex, x + 2, y + h - 4, w - 4, 1);
                batch.setColor(c);
                font.getData().setScale(1.0f);
                font.setColor(0.20f, 0.10f, 0.04f, 1f);
            } else if (style == STYLE_NEON) {
                // ── NEON v2: chunkier glow + pressed expansion + 2-3 px
                //    border + pixel-art chamfered corners. Tint is always
                //    cyan for menu buttons (categorical hue separation is
                //    handled in MobileControlsOverlay; menus are uniform).
                float haloPx    = pressed ? 6f : 4f;
                float haloAlpha = pressed ? 0.55f : 0.40f;
                int   border    = pressed ? 3 : 2;
                float bgInner   = pressed ? 0.95f : 0.85f;

                // Outer halo.
                batch.setColor(0.0f, 0.85f, 1.0f, haloAlpha * parentAlpha);
                batch.draw(squareTex, x - haloPx, y - haloPx,
                                     w + haloPx * 2, h + haloPx * 2);
                // Inner ring.
                float haloPx2 = haloPx * 0.5f;
                batch.setColor(0.4f, 0.95f, 1.0f, (haloAlpha + 0.15f) * parentAlpha);
                batch.draw(squareTex, x - haloPx2, y - haloPx2,
                                     w + haloPx2 * 2, h + haloPx2 * 2);
                // Glass body.
                batch.setColor(0.04f, 0.05f, 0.10f, bgInner * parentAlpha);
                batch.draw(squareTex, x, y, w, h);
                // Border (thick, bright cyan).
                batch.setColor(0.0f, 0.95f, 1.0f, 0.98f * parentAlpha);
                batch.draw(squareTex, x,              y,              w, border);
                batch.draw(squareTex, x,              y + h - border, w, border);
                batch.draw(squareTex, x,              y,              border, h);
                batch.draw(squareTex, x + w - border, y,              border, h);
                // Pixel-art chamfered corners.
                batch.setColor(0f, 0f, 0f, 0.95f * parentAlpha);
                batch.draw(squareTex, x,         y,         1, 1);
                batch.draw(squareTex, x + w - 1, y,         1, 1);
                batch.draw(squareTex, x,         y + h - 1, 1, 1);
                batch.draw(squareTex, x + w - 1, y + h - 1, 1, 1);
                batch.setColor(c);
                font.getData().setScale(1.0f);
                font.setColor(0.0f, 0.95f, 1.0f, 1f);
            } else {
                // PIXEL_ART + ICONS share the chunky retro look. Drop
                // shadow first (bottom-right offset), then main fill,
                // then a 2-px top highlight + bottom inset shadow to fake
                // a beveled 16-bit-era button.
                batch.setColor(0f, 0f, 0f, 0.45f * parentAlpha);
                batch.draw(squareTex, x + 3, y - 3, w, h);
                batch.setColor(bg.r, bg.g, bg.b, bg.a * parentAlpha);
                batch.draw(squareTex, x, y, w, h);
                batch.setColor(1f, 1f, 1f, 0.18f * parentAlpha);
                batch.draw(squareTex, x + 2, y + h - 4, w - 4, 2);
                batch.setColor(0f, 0f, 0f, 0.30f * parentAlpha);
                batch.draw(squareTex, x + 2, y + 2, w - 4, 2);
                batch.setColor(c);
                font.getData().setScale(1.0f);
                font.setColor(Color.WHITE);
            }

            GlyphLayout gl = new GlyphLayout(font, label);
            float lx = x + (w - gl.width)  / 2f;
            float ly = y + (h + gl.height) / 2f;
            if (style == STYLE_NEON) {
                // 4-direction soft glow under the label — fake bloom.
                font.setColor(0.0f, 0.85f, 1.0f, 0.55f * parentAlpha);
                font.draw(batch, label, lx - 1, ly);
                font.draw(batch, label, lx + 1, ly);
                font.draw(batch, label, lx,     ly - 1);
                font.draw(batch, label, lx,     ly + 1);
                font.setColor(0.0f, 0.95f, 1.0f, 1f);
            }
            font.draw(batch, label, lx, ly);
            // Restore font scale so other actors don't inherit our change.
            font.getData().setScale(1.0f);
        }
    }

    private static class PendingButton {
        final Side     side;
        final String   label;
        final Runnable onClick;
        PendingButton(Side side, String label, Runnable onClick) {
            this.side = side; this.label = label; this.onClick = onClick;
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    private static Texture createRoundedRectTexture(int size, int radius) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        pm.setColor(0, 0, 0, 0);
        pm.fill();
        pm.setColor(1, 1, 1, 1);
        pm.fillRectangle(radius, 0, size - 2 * radius, size);
        pm.fillRectangle(0, radius, size, size - 2 * radius);
        pm.fillCircle(radius, radius, radius);
        pm.fillCircle(size - radius - 1, radius, radius);
        pm.fillCircle(radius, size - radius - 1, radius);
        pm.fillCircle(size - radius - 1, size - radius - 1, radius);
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }
}
