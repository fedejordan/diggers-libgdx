package com.mhatxotic.diggers.input;

import com.badlogic.gdx.Application;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.graphics.g2d.TextureRegion;
import com.badlogic.gdx.scenes.scene2d.Actor;
import com.badlogic.gdx.scenes.scene2d.InputEvent;
import com.badlogic.gdx.scenes.scene2d.InputListener;
import com.badlogic.gdx.scenes.scene2d.Stage;
import com.badlogic.gdx.scenes.scene2d.utils.TextureRegionDrawable;
import com.badlogic.gdx.utils.Disposable;
import com.badlogic.gdx.utils.viewport.ScreenViewport;
import com.mhatxotic.diggers.DiggerGame;

import java.util.ArrayList;
import java.util.List;

/**
 * On-screen controls for touch devices. Lives on top of the GameScreen as a
 * separate Stage (its own ScreenViewport, screen-pixel coords), positioned in
 * the letterbox bands so it doesn't cover the 320×240 world.
 *
 * <p>Each button synthesizes a virtual key press via
 * {@link InputManager#setVirtualKeyDown}/{@link InputManager#setVirtualKeyUp}.
 * The actual gameplay logic in {@code GameScreen.handlePlayerCommands} is
 * unchanged — it still reads {@code Input.Keys.LEFT/RIGHT/UP/DOWN/A/D/...}
 * via {@code inputManager.isKey(Just)Pressed}.
 *
 * <p>Sub-pad for the DIG button: holding it for >150ms unfolds a fan of 6
 * directional buttons (L, R, DOWN, DOWN-L, DOWN-R, UP). Dragging onto a
 * direction holds its key, releasing fires the action. A quick tap (release
 * before the 150ms threshold) does a one-shot dig in the digger's current
 * facing direction (resolved by GameScreen via the digCallback).
 */
public class MobileControlsOverlay implements Disposable {

    private final DiggerGame  game;
    private final Stage       stage;
    private final BitmapFont  font;
    /** Soft rounded — used by the MINIMAL button style. */
    private final TextureRegion roundedTex;
    /** Near-square 3-px corners — used by PIXEL_ART + ICONS / STONE / NEON
     *  styles for the chunky bevel look. */
    private final TextureRegion squareTex;
    /** Atlas of hand-drawn pixel-art icons used by STYLE_ICONS to replace
     *  the d-pad / jump / pause / menu labels with actual graphics. Built
     *  in the constructor; keyed by label string ("^", "v", "<", ">",
     *  "||", "JUMP", "MENU", "BACK"). Other labels fall back to text. */
    private final java.util.Map<String, TextureRegion> iconAtlas;
    /** Cached UI_TOUCH_STYLE cvar, refreshed in {@link #rebuild()}. */
    private int style = MenuLetterboxOverlay.STYLE_PIXEL_ART;

    // Layout (regenerated on resize)
    private float buttonSize;
    private float dpadCx, dpadCy;       // d-pad cross center
    private float actionsRightX;        // right column x
    private float actionsBottomY;       // first action button y
    private List<ChipButton> chips      = new ArrayList<>();

    // Sub-pad of DIG (lazy positions)
    private boolean digHeld;
    private long    digDownMillis;
    private boolean digSubPadOpen;
    private int     digSubPadHotKey   = -1; // currently held sub-pad key
    private static final long DIG_HOLD_MS = 150;

    // Direction-aware quick dig — GameScreen sets this so a tap resolves to
    // dig-left or dig-right based on the active digger's facing.
    private Runnable digQuickTapCallback = () -> {};

    // Active digger index (highlight on chips); updated each frame.
    private int activeChip = 0;
    private int chipCount  = 5;

    private boolean active;
    /** Global opacity multiplier for all overlay buttons; read each rebuild
     *  from the ui_touch_opacity cvar (0–10 → 0.0–1.0, default 0.9). */
    private float overlayAlphaMul = 0.9f;

    public MobileControlsOverlay(DiggerGame game) {
        this.game      = game;
        this.stage     = new Stage(new ScreenViewport());
        this.font      = new BitmapFont(); // libGDX bundled default font
        this.font.getData().setScale(1.0f);
        this.roundedTex = new TextureRegion(createRoundedRectTexture(96, 22));
        this.squareTex  = new TextureRegion(createRoundedRectTexture(96, 3));
        this.iconAtlas  = buildIconAtlas();
        // Initialise the screen-pixel viewport with the real surface size
        // so rebuild() can compute layout without waiting for the first
        // engine resize() pass.
        stage.getViewport().update(Gdx.graphics.getWidth(),
                                   Gdx.graphics.getHeight(), true);
    }

    /** Enable/disable the overlay. Disabled: no buttons, no input consumed,
     *  no draw — used to hide controls during Pause/Bank/etc. */
    public void setActive(boolean active) {
        if (this.active == active) return;
        this.active = active;
        if (active) {
            rebuild();
        } else {
            stage.clear();
            chips.clear();
            subPadButtons.clear();
            releaseAll();
        }
    }

    public boolean isActive() { return active; }

    /** Re-read cvars (opacity/scale/haptic) and rebuild the layout in place.
     *  Call after the user adjusts touch settings from SetupScreen. */
    public void refresh() {
        if (active) rebuild();
    }

    /** True if controls should render and consume input on the current device. */
    public static boolean isEnabled() {
        return Gdx.app.getType() == Application.ApplicationType.Android
            || Gdx.app.getType() == Application.ApplicationType.iOS
            // QA on desktop: set system property -Dtouch=1
            || "1".equals(System.getProperty("touch"));
    }

    public Stage getStage() { return stage; }

    /** Called from GameScreen to expose digger selection state. */
    public void setActiveChip(int index, int count) {
        this.activeChip = index;
        this.chipCount  = Math.max(1, Math.min(5, count));
        for (int i = 0; i < chips.size(); i++) {
            chips.get(i).setVisible(i < this.chipCount);
            chips.get(i).highlighted = (i == this.activeChip);
        }
    }

    /** GameScreen passes a callback so a quick dig tap resolves direction-aware. */
    public void setDigQuickTapCallback(Runnable r) {
        this.digQuickTapCallback = r != null ? r : () -> {};
    }

    public void render(float delta) {
        if (!active) return;
        // Apply our own (full-screen) viewport before drawing — otherwise the
        // GL viewport is left as the game's letterboxed FitViewport and the
        // buttons get squashed into the world rect instead of the bands.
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
        // All icons share the same underlying texture (drawn into one atlas
        // pixmap). Disposing any one entry disposes the lot.
        if (!iconAtlas.isEmpty()) {
            iconAtlas.values().iterator().next().getTexture().dispose();
        }
    }

    // -----------------------------------------------------------------------
    // Layout
    // -----------------------------------------------------------------------

    private void rebuild() {
        stage.clear();
        chips.clear();

        // Cache style cvar — checked in every button draw() to pick the
        // visual variant. Reading once per rebuild keeps the per-frame
        // draw loop free of cvar lookups.
        style = game.cvarSystem.getInt(
            com.mhatxotic.diggers.engine.CvarSystem.UI_TOUCH_STYLE,
            MenuLetterboxOverlay.STYLE_PIXEL_ART);

        int w = (int) stage.getViewport().getWorldWidth();
        int h = (int) stage.getViewport().getWorldHeight();

        // Safe-area insets (notch / dynamic island / home indicator). On
        // older Androids / desktop these come back as 0 and the layout
        // collapses to the screen edges, which is fine.
        int safeLeft   = Gdx.graphics.getSafeInsetLeft();
        int safeRight  = Gdx.graphics.getSafeInsetRight();
        int safeTop    = Gdx.graphics.getSafeInsetTop();
        int safeBottom = Gdx.graphics.getSafeInsetBottom();

        // Drawable rectangle after subtracting cutouts. Stage Y is bottom-up,
        // so drawY0 is the bottom edge, drawY1 the top.
        int drawX0 = safeLeft;
        int drawX1 = w - safeRight;
        int drawY0 = safeBottom;
        int drawY1 = h - safeTop;

        // 320×240 FitViewport — full height, letterbox bands left/right when
        // the screen is wider than 4:3.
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

        // User-configurable scale (5–15 → 0.5×–1.5×, default 10 = 1×).
        float scale = game.cvarSystem.getInt(
            com.mhatxotic.diggers.engine.CvarSystem.UI_TOUCH_SCALE, 10) / 10f;
        scale = Math.max(0.5f, Math.min(1.5f, scale));
        // User-configurable opacity (0–10 → 0.0–1.0, default 9). Applied as
        // a multiplier on each button's bgColor.a in TouchButton.draw().
        int opacityCvar = game.cvarSystem.getInt(
            com.mhatxotic.diggers.engine.CvarSystem.UI_TOUCH_OPACITY, 9);
        overlayAlphaMul = Math.max(0.2f, Math.min(1.0f, opacityCvar / 10f));

        // Visual breathing room from the world rectangle. Tight margins
        // look chaotic on big screens; 24px is comfortable on a Pro Max
        // and degrades cleanly on narrower bands.
        float worldMargin = 24f;
        float pad         = 14f;

        // Overlay mode: only when the band can't even hold a small D-pad +
        // its worldMargin. Compact D-pad cross needs ~3 * 80 + 2 * 10 = 260
        // plus margins, so anything < ~280 forces overlay.
        float bandMin = 280f;
        boolean overlayMode = leftBand < bandMin || rightBand < bandMin;

        // Master button size — drives JUMP/MENU/DIG/PAUSE. The D-pad now
        // uses its OWN smaller size (computed below) so it can park in the
        // corner without dominating the screen.
        if (overlayMode) {
            buttonSize = Math.max(60f, Math.min(120f, h * 0.14f)) * scale;
        } else {
            // Right-band action buttons size — leave breathing room.
            float rightUsable = rightBand - 2 * worldMargin;
            float bySize = Math.min(140f, rightUsable * 0.65f);
            buttonSize = Math.max(70f, bySize) * scale;
        }

        // ----- LEFT BAND -----
        // Very compact D-pad in the bottom-left CORNER — small enough that
        // the cross doesn't dominate the band yet still tappable. Buttons
        // are intentionally ~half the size of the right action column so
        // the D-pad reads as a navigation accessory rather than a primary
        // interaction surface.
        float dpadBtn;
        float dpadPad = 8f;
        if (overlayMode) {
            dpadBtn = Math.max(55f, Math.min(75f, h * 0.11f)) * scale;
            dpadCx = drawX0 + dpadBtn * 1.2f;
        } else {
            float bandUsable = leftBand - worldMargin - pad;
            dpadBtn = Math.max(55f, Math.min(75f, (bandUsable - 2 * dpadPad) / 4f)) * scale;
            float crossW = 3 * dpadBtn + 2 * dpadPad;
            dpadCx = drawX0 + pad + crossW / 2f;
        }
        // Y: down button just above safe-bottom edge, cross centre one
        // button-row above it.
        dpadCy = drawY0 + pad + dpadBtn * 1.5f + dpadPad;
        addDpadButtonSized(dpadCx - dpadBtn - dpadPad, dpadCy, dpadBtn, "<", Input.Keys.LEFT);
        addDpadButtonSized(dpadCx + dpadBtn + dpadPad, dpadCy, dpadBtn, ">", Input.Keys.RIGHT);
        addDpadButtonSized(dpadCx, dpadCy + dpadBtn + dpadPad, dpadBtn, "^", Input.Keys.UP);
        addDpadButtonSized(dpadCx, dpadCy - dpadBtn - dpadPad, dpadBtn, "v", Input.Keys.DOWN);

        // ----- RIGHT BAND -----
        // Stacked DIG (biggest, bottom), JUMP, MENU. PAUSE sits at the top
        // corner. All clamped to band - 2*worldMargin so they never bleed
        // into the world rectangle.
        float colW, colCx, actionsTopY;
        if (overlayMode) {
            colW  = buttonSize;
            colCx = drawX1 - buttonSize * 1.2f;
        } else {
            float rightUsable = rightBand - 2 * worldMargin;
            colW  = Math.min(buttonSize * 1.2f, rightUsable);
            colCx = worldX1 + worldMargin + rightUsable / 2f;
        }
        actionsRightX  = colCx;
        actionsBottomY = drawY0 + pad;
        actionsTopY    = drawY1 - pad;

        // DIG (bottom — primary action, thumb reach in landscape).
        // Tap = open compass immediately, NO action fires until the finger
        // is over a direction cell. Previous design tried to be clever with
        // a quick-tap "dig forward in facing direction" that ran on touchUp
        // before 150ms — but users perceived it as "DIG started excavating
        // before I chose a direction" since intent was always to pick one
        // from the compass. Now the compass is fully modal: drag to a cell
        // to dig that direction, release to stop.
        TouchButton dig = new TouchButton("DIG", -1);
        float digH = buttonSize * 1.1f;
        dig.setBounds(colCx - colW / 2f, actionsBottomY, colW, digH);
        dig.bgColor = new Color(0.85f, 0.5f, 0.2f, 0.92f);
        dig.addListener(new InputListener() {
            @Override public boolean touchDown(InputEvent e, float x, float y, int pointer, int button) {
                digHeld       = true;
                digDownMillis = com.badlogic.gdx.utils.TimeUtils.millis();
                // Open compass immediately so the user sees their options
                // the moment they touch DIG. No 150ms hold delay.
                digSubPadOpen = true;
                showSubPad(true);
                return true;
            }
            @Override public void touchDragged(InputEvent e, float x, float y, int pointer) {
                if (digSubPadOpen) updateSubPadFromFinger(e.getStageX(), e.getStageY());
            }
            @Override public void touchUp(InputEvent e, float x, float y, int pointer, int button) {
                if (digSubPadHotKey >= 0) {
                    game.inputManager.setVirtualKeyUp(digSubPadHotKey);
                    digSubPadHotKey = -1;
                }
                showSubPad(false);
                digSubPadOpen = false;
                digHeld       = false;
            }
        });
        stage.addActor(dig);

        // JUMP — just above DIG.
        TouchButton jump = new TouchButton("JUMP", Input.Keys.UP);
        jump.setBounds(colCx - colW / 2f, actionsBottomY + digH + pad,
                       colW, buttonSize);
        jump.bgColor = new Color(0.25f, 0.65f, 0.95f, 0.92f);
        stage.addActor(jump);

        // MENU — above JUMP. Fires a synthetic long-press in the world's
        // center; GameScreen.handleRightClick falls back to the active
        // digger when nothing is under the cursor.
        TouchButton menu = new TouchButton("MENU", -1);
        menu.setBounds(colCx - colW / 2f,
                       actionsBottomY + digH + pad + buttonSize + pad,
                       colW, buttonSize);
        menu.bgColor = new Color(0.5f, 0.5f, 0.5f, 0.92f);
        menu.addListener(new InputListener() {
            @Override public boolean touchDown(InputEvent e, float x, float y, int pointer, int button) { return true; }
            @Override public void touchUp(InputEvent e, float x, float y, int pointer, int button) {
                game.inputManager.fireLongPress(160, 120);
            }
        });
        stage.addActor(menu);

        // PAUSE — small square in the top-right corner of the right band.
        float pauseSize = buttonSize * 0.65f;
        TouchButton pause = new TouchButton("||", Input.Keys.ESCAPE);
        pause.setBounds(colCx + colW / 2f - pauseSize,
                        actionsTopY - pauseSize,
                        pauseSize, pauseSize);
        pause.bgColor = new Color(0.45f, 0.45f, 0.5f, 0.9f);
        stage.addActor(pause);

        // ----- CHIPS (digger selectors) -----
        // 5 chips stacked VERTICALLY, centered on the SAME X axis as the
        // D-pad cross below them. That horizontal alignment makes the left
        // band read as one cohesive control column instead of two stray
        // widget clusters. The column also stops before the D-pad UP
        // button so chip #5 never lands on top of the cross.
        float chipPad = 6f;
        float chipsTopY = drawY1 - pad;
        // Top edge of the D-pad UP button + breathing room.
        float dpadTopY = dpadCy + dpadBtn * 1.5f + dpadPad + pad;
        // Space available for 5 chips + 4 gaps.
        float chipColH = chipsTopY - dpadTopY;
        float chipFitMax = (chipColH - 4 * chipPad) / 5f;
        float chipDesired = overlayMode
            ? Math.min(60f, h * 0.10f) * scale
            : Math.min(dpadBtn * 0.75f, leftBand * 0.18f);
        float chipSize = Math.max(28f, Math.min(chipDesired, chipFitMax));
        // Centre under the D-pad axis (or hug the screen edge in overlay mode).
        float chipCx = overlayMode ? drawX0 + chipSize * 0.7f : dpadCx;
        for (int i = 0; i < 5; i++) {
            ChipButton c = new ChipButton(String.valueOf(i + 1), Input.Keys.NUM_1 + i);
            float y = chipsTopY - (i + 1) * chipSize - i * chipPad;
            c.setBounds(chipCx - chipSize / 2f, y, chipSize, chipSize);
            chips.add(c);
            stage.addActor(c);
        }
    }

    private void addDpadButton(float cx, float cy, String label, int key) {
        addDpadButtonSized(cx, cy, buttonSize, label, key);
    }

    /** Variant of {@link #addDpadButton} with an explicit per-button size —
     *  the D-pad cross uses a smaller size than the right column so the
     *  arrow cluster can park in a corner without dominating the screen. */
    private void addDpadButtonSized(float cx, float cy, float size,
                                    String label, int key) {
        TouchButton b = new TouchButton(label, key);
        b.setBounds(cx - size / 2f, cy - size / 2f, size, size);
        b.bgColor = new Color(0.45f, 0.45f, 0.5f, 0.9f);
        stage.addActor(b);
    }

    // -----------------------------------------------------------------------
    // Sub-pad
    // -----------------------------------------------------------------------

    // Layout the sub-pad as 6 buttons around DIG. Each is a small ghost
    // actor we add to the stage; they only listen visually — direction
    // tracking happens by finger position in updateSubPadFromFinger.
    private final List<SubPadButton> subPadButtons = new ArrayList<>();

    private void showSubPad(boolean visible) {
        if (visible) {
            for (SubPadButton b : subPadButtons) b.remove();
            subPadButtons.clear();
            // 3×3 compass laid out ABOVE the DIG button, centered in the
            // right band. Cells map to natural compass directions so the
            // user can drag from DIG in the obvious direction:
            //
            //   [ UL]  [ UP ]  [ UR]    top    (UL=Z, UP=W jump, UR=C)
            //   [ L ]  [  · ]  [ R ]    middle (L=A, R=D)
            //   [ DL]  [  D ]  [ DR]    bottom (DL=Q, D=S, DR=E)
            //
            // Z / C are touch-only key bindings added to GameScreen to
            // expose [MenuData] DIG UP-LEFT / UP-RIGHT (the engine has the
            // Dir.UL/UR actions but the original keyboard layout left them
            // unbound). Center cell is a no-op cancel zone.
            float s   = Math.min(buttonSize, (rightBandUsable() - 2 * subGap()) / 3f);
            s = Math.max(70f, s);
            float gap = subGap();
            float cx  = actionsRightX;          // compass centre = right column centre
            // Bottom of compass sits a `gap` above DIG so the user can drag
            // up out of DIG straight into the bottom row of the compass.
            float compassBottom = actionsBottomY + buttonSize * 1.1f + gap;
            float cyMid = compassBottom + s + gap + s / 2f;  // centre row Y
            // (col, row, label, key) — row 1=top, 0=middle, -1=bottom.
            int[][] grid = {
                {-1,  1, Input.Keys.Z},  // UL
                { 0,  1, Input.Keys.W},  // UP: jump-dig
                { 1,  1, Input.Keys.C},  // UR
                {-1,  0, Input.Keys.A},  // L
                { 0,  0, -2},            // CENTER: no-op marker (cancel zone)
                { 1,  0, Input.Keys.D},  // R
                {-1, -1, Input.Keys.Q},  // DL
                { 0, -1, Input.Keys.S},  // D
                { 1, -1, Input.Keys.E},  // DR
            };
            String[] labels = { "UL", "UP", "UR",
                                "L",  "·",  "R",
                                "DL", "D",  "DR" };
            for (int i = 0; i < grid.length; i++) {
                float bx = cx + grid[i][0] * (s + gap);
                float by = cyMid + grid[i][1] * (s + gap);
                int key  = grid[i][2];
                addSubPadButton(bx, by, s, labels[i], key);
            }
        } else {
            for (SubPadButton b : subPadButtons) b.remove();
            subPadButtons.clear();
        }
    }

    /** Usable horizontal space inside the right band (after world margin). */
    private float rightBandUsable() {
        int w = (int) stage.getViewport().getWorldWidth();
        int safeRight = Gdx.graphics.getSafeInsetRight();
        float worldAspect = 320f / 240f;
        float worldH = stage.getViewport().getWorldHeight();
        float worldW = Math.min(worldH * worldAspect, w);
        float rightBand = Math.max(0, (w - safeRight) - (w + worldW) / 2f);
        return Math.max(0, rightBand - 2 * 24f);
    }

    private float subGap() { return 8f; }

    private void addSubPadButton(float cx, float cy, float s, String label, int key) {
        SubPadButton b = new SubPadButton(label, key);
        b.setBounds(cx - s / 2f, cy - s / 2f, s, s);
        // Disabled (-1) and no-op (-2) cells render in muted grey; active
        // direction cells get the warm DIG-orange.
        if (key < 0) {
            b.bgColor = new Color(0.32f, 0.32f, 0.34f, 0.85f);
            b.disabled = true;
        } else {
            b.bgColor = new Color(0.85f, 0.5f, 0.2f, 0.92f);
        }
        subPadButtons.add(b);
        stage.addActor(b);
    }

    private void updateSubPadFromFinger(float stageX, float stageY) {
        SubPadButton hit = null;
        for (SubPadButton b : subPadButtons) {
            if (stageX >= b.getX() && stageX <= b.getX() + b.getWidth()
             && stageY >= b.getY() && stageY <= b.getY() + b.getHeight()) {
                hit = b;
                break;
            }
        }
        // Disabled cells (empty UL/UR + center cancel) don't fire and don't
        // highlight as the "active" pick. We still highlight them visually
        // so the user gets feedback that their finger is over them — just
        // never bind a key. virtualKey<0 sentinels: -1 = empty, -2 = cancel.
        int wantKey = (hit != null && hit.virtualKey >= 0) ? hit.virtualKey : -1;
        if (wantKey == digSubPadHotKey) {
            for (SubPadButton b : subPadButtons) b.highlighted = (b == hit);
            return;
        }
        if (digSubPadHotKey >= 0) game.inputManager.setVirtualKeyUp(digSubPadHotKey);
        digSubPadHotKey = wantKey;
        if (wantKey >= 0) game.inputManager.setVirtualKeyDown(wantKey);
        for (SubPadButton b : subPadButtons) b.highlighted = (b == hit);
    }

    // -----------------------------------------------------------------------
    // Button actors
    // -----------------------------------------------------------------------

    private class TouchButton extends Actor {
        Color bgColor = new Color(0.2f, 0.2f, 0.2f, 0.8f);
        final String label;
        int virtualKey;
        boolean pressed;

        TouchButton(String label, int virtualKey) {
            this.label = label;
            this.virtualKey = virtualKey;
            if (virtualKey >= 0) {
                addListener(new InputListener() {
                    @Override public boolean touchDown(InputEvent e, float x, float y, int p, int b) {
                        pressed = true;
                        Gdx.app.log("MobileCtrl", "DOWN " + label + " key=" + TouchButton.this.virtualKey);
                        game.inputManager.setVirtualKeyDown(TouchButton.this.virtualKey);
                        triggerHaptic();
                        return true;
                    }
                    @Override public void touchUp(InputEvent e, float x, float y, int p, int b) {
                        pressed = false;
                        Gdx.app.log("MobileCtrl", "UP   " + label + " key=" + TouchButton.this.virtualKey);
                        game.inputManager.setVirtualKeyUp(TouchButton.this.virtualKey);
                    }
                });
            }
        }

        @Override
        public void draw(com.badlogic.gdx.graphics.g2d.Batch batch, float parentAlpha) {
            float r = pressed ? bgColor.r * 1.4f : bgColor.r;
            float g = pressed ? bgColor.g * 1.4f : bgColor.g;
            float bb = pressed ? bgColor.b * 1.4f : bgColor.b;
            drawStyled(this, batch, parentAlpha, r, g, bb, bgColor.a,
                       iconLabel(label), Color.WHITE);
        }
    }

    private class SubPadButton extends TouchButton {
        boolean highlighted;
        /** True for the empty UL/UR cells and the center cancel zone — these
         *  are visually muted and {@link #updateSubPadFromFinger} ignores
         *  them so the user can't accidentally fire a no-op. */
        boolean disabled;
        SubPadButton(String label, int key) {
            super(label, -1);
            // Set after super so the parent doesn't auto-attach a listener;
            // sub-pad buttons are driven by the DIG button's drag handler.
            this.virtualKey = key;
        }
        @Override
        public void draw(com.badlogic.gdx.graphics.g2d.Batch batch, float parentAlpha) {
            float mul   = highlighted ? 1.5f : 1.0f;
            float alpha = disabled ? 0.55f : 1.0f;
            drawStyled(this, batch, parentAlpha * alpha,
                       bgColor.r * mul, bgColor.g * mul, bgColor.b * mul,
                       bgColor.a, label,
                       disabled ? new Color(0.7f, 0.7f, 0.7f, 1f) : Color.WHITE);
        }
    }

    private class ChipButton extends TouchButton {
        boolean highlighted;
        ChipButton(String label, int key) {
            super(label, key);
            bgColor = new Color(0.4f, 0.4f, 0.45f, 0.8f);
        }
        @Override
        public void draw(com.badlogic.gdx.graphics.g2d.Batch batch, float parentAlpha) {
            float mul = highlighted ? 1.6f : 1.0f;
            float bgA = highlighted ? 0.95f : bgColor.a;
            drawStyled(this, batch, parentAlpha,
                       bgColor.r * mul, bgColor.g * mul, bgColor.b * mul,
                       bgA, label,
                       highlighted ? Color.YELLOW : Color.WHITE);
        }
    }

    // -----------------------------------------------------------------------
    // Helpers
    // -----------------------------------------------------------------------

    /** Shared draw path for TouchButton / SubPadButton / ChipButton — picks
     *  the texture + bevel treatment based on the active button style cvar.
     *  Inputs are already alpha-multiplied by overlayAlphaMul where the
     *  caller wants that to apply (we re-apply here uniformly for fill).
     *
     *  - PIXEL_ART / ICONS: square-corner tex + drop shadow + top
     *    highlight + bottom inset shadow → chunky 16-bit-era button.
     *  - MINIMAL: rounded tex, low alpha, no bevel → ghost overlay. */
    private void drawStyled(com.badlogic.gdx.scenes.scene2d.Actor actor,
                            com.badlogic.gdx.graphics.g2d.Batch batch,
                            float parentAlpha,
                            float r, float g, float b, float bgA,
                            String label, Color fontColor) {
        // Detect pressed / highlighted state by checking if the caller
        // already inflated the bg colour. Each button class boosts r/g/b
        // by 1.4-1.6 on press, so anything >1.05 is "active". This lets
        // NEON pump up the glow + border without changing call signatures.
        boolean accent = (r + g + b) > 3.15f
            || r >= 0.99f || g >= 0.99f || b >= 0.99f;

        float x = actor.getX(), y = actor.getY();
        float w = actor.getWidth(), h = actor.getHeight();
        Color saved = batch.getColor();

        // ─── Style-specific background ─────────────────────────────────
        if (style == MenuLetterboxOverlay.STYLE_MINIMAL) {
            batch.setColor(r, g, b, bgA * overlayAlphaMul * parentAlpha * 0.55f);
            batch.draw(roundedTex, x, y, w, h);
            // No bevel, no border — that's the whole point.
        } else if (style == MenuLetterboxOverlay.STYLE_STONE) {
            // Sand-coloured tablet with chiseled brown border. Per-button
            // bgColor is ignored — STONE has a fixed palette. Pressed
            // state darkens slightly so taps still feel responsive.
            float k = (r + g + b) > 3f ? 1.15f : 1.0f;  // pressed buttons trip the brighten branch
            batch.setColor(0.75f * k, 0.62f * k, 0.42f * k, bgA * overlayAlphaMul * parentAlpha);
            batch.draw(squareTex, x, y, w, h);
            // 2-px dark brown border, drawn as four rectangles.
            batch.setColor(0.30f, 0.18f, 0.08f, 0.95f * parentAlpha);
            batch.draw(squareTex, x,         y,         w, 2);     // bottom
            batch.draw(squareTex, x,         y + h - 2, w, 2);     // top
            batch.draw(squareTex, x,         y,         2, h);     // left
            batch.draw(squareTex, x + w - 2, y,         2, h);     // right
            // Subtle chiseled highlight 1-px inside the top edge.
            batch.setColor(1f, 0.96f, 0.85f, 0.45f * parentAlpha);
            batch.draw(squareTex, x + 2, y + h - 4, w - 4, 1);
            fontColor = new Color(0.20f, 0.10f, 0.04f, 1f);
        } else if (style == MenuLetterboxOverlay.STYLE_NEON) {
            // ── NEON v2: chunkier glow, thicker border, pressed expansion,
            //    pixel-art chamfered corners, text rim-glow. bgColor tints
            //    everything so DIG → orange neon, JUMP → blue neon, etc.
            float bright_r = Math.min(1f, r * 1.3f);
            float bright_g = Math.min(1f, g * 1.3f);
            float bright_b = Math.min(1f, b * 1.3f);
            float haloPx    = accent ? 6f : 4f;   // glow radius
            float haloAlpha = accent ? 0.55f : 0.40f;
            int   border   = accent ? 3 : 2;     // outline thickness in px
            float bgInner  = accent ? 0.95f : 0.85f;

            // Outer glow halo — wide soft pad in the tint colour.
            batch.setColor(r, g, b, haloAlpha * parentAlpha);
            batch.draw(squareTex, x - haloPx, y - haloPx,
                                 w + haloPx * 2, h + haloPx * 2);
            // Inner glow ring — narrower & more opaque so the edge reads.
            float haloPx2 = haloPx * 0.5f;
            batch.setColor(bright_r, bright_g, bright_b,
                           (haloAlpha + 0.15f) * parentAlpha);
            batch.draw(squareTex, x - haloPx2, y - haloPx2,
                                 w + haloPx2 * 2, h + haloPx2 * 2);

            // Glass body.
            batch.setColor(0.04f, 0.05f, 0.10f,
                           bgInner * bgA * overlayAlphaMul * parentAlpha);
            batch.draw(squareTex, x, y, w, h);

            // Border (thicker; tinted bright).
            batch.setColor(bright_r, bright_g, bright_b, 0.98f * parentAlpha);
            batch.draw(squareTex, x,             y,             w, border);
            batch.draw(squareTex, x,             y + h - border, w, border);
            batch.draw(squareTex, x,             y,             border, h);
            batch.draw(squareTex, x + w - border, y,             border, h);

            // Pixel-art chamfered corners — single dark pixel cut at each
            // outer corner gives that CRT-rounded silhouette without a
            // texture swap.
            batch.setColor(0f, 0f, 0f, 0.95f * parentAlpha);
            batch.draw(squareTex, x,         y,         1, 1);
            batch.draw(squareTex, x + w - 1, y,         1, 1);
            batch.draw(squareTex, x,         y + h - 1, 1, 1);
            batch.draw(squareTex, x + w - 1, y + h - 1, 1, 1);

            fontColor = new Color(bright_r, bright_g, bright_b, 1f);
        } else {
            // PIXEL_ART + ICONS share the chunky bevel look. ICONS swaps
            // the LABEL out for a glyph below (this block is identical).
            batch.setColor(0f, 0f, 0f, 0.40f * parentAlpha);
            batch.draw(squareTex, x + 2, y - 2, w, h);
            batch.setColor(r, g, b, bgA * overlayAlphaMul * parentAlpha);
            batch.draw(squareTex, x, y, w, h);
            batch.setColor(1f, 1f, 1f, 0.18f * parentAlpha);
            batch.draw(squareTex, x + 2, y + h - 4, w - 4, 2);
            batch.setColor(0f, 0f, 0f, 0.30f * parentAlpha);
            batch.draw(squareTex, x + 2, y + 2, w - 4, 2);
        }
        batch.setColor(saved);

        // ─── Label / icon ───────────────────────────────────────────────
        TextureRegion icon = (style == MenuLetterboxOverlay.STYLE_ICONS)
            ? iconAtlas.get(label) : null;
        if (icon != null) {
            // Centre the icon, sized to ~60 % of the smaller button axis.
            float side = Math.min(w, h) * 0.6f;
            batch.setColor(fontColor.r, fontColor.g, fontColor.b,
                           fontColor.a * parentAlpha);
            batch.draw(icon, x + (w - side) / 2f, y + (h - side) / 2f,
                       side, side);
            batch.setColor(saved);
        } else {
            GlyphLayout gl = new GlyphLayout(font, label);
            float lx = x + (w - gl.width)  / 2f;
            float ly = y + (h + gl.height) / 2f;
            if (style == MenuLetterboxOverlay.STYLE_NEON) {
                // 4-direction soft glow under the label — draw the same
                // string at 1-px offsets in the tint colour at low alpha,
                // then the main label on top at full brightness. Cheap
                // approximation of a real bloom shader.
                font.setColor(fontColor.r, fontColor.g, fontColor.b,
                              0.55f * parentAlpha);
                font.draw(batch, label, lx - 1, ly);
                font.draw(batch, label, lx + 1, ly);
                font.draw(batch, label, lx,     ly - 1);
                font.draw(batch, label, lx,     ly + 1);
            }
            font.setColor(fontColor);
            font.draw(batch, label, lx, ly);
        }
    }

    /** Identity in the styled-draw call — the iconAtlas lookup happens
     *  inside drawStyled now, so the per-style symbol swap is unneeded. */
    private String iconLabel(String label) { return label; }

    /** Generate a small atlas of hand-drawn icon glyphs used by the
     *  STYLE_ICONS button variant. libGDX's bundled lsans font lacks any
     *  Unicode arrow / pause / hamburger glyphs (they fall back to the
     *  empty-box "missing glyph" placeholder), so we draw them ourselves
     *  on a transparent pixmap and bind one TextureRegion per slot. */
    private java.util.Map<String, TextureRegion> buildIconAtlas() {
        final int slot = 32;
        // 8 slots in a row: UP, DOWN, LEFT, RIGHT, PAUSE, MENU, DIG, BACK.
        Pixmap pm = new Pixmap(slot * 8, slot, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        pm.setColor(0f, 0f, 0f, 0f);
        pm.fill();
        pm.setColor(1f, 1f, 1f, 1f);

        // Each draw* helper centres its shape inside the given (cx, cy).
        int cy = slot / 2;
        drawArrowUp   (pm, 0 * slot + slot / 2, cy);
        drawArrowDown (pm, 1 * slot + slot / 2, cy);
        drawArrowLeft (pm, 2 * slot + slot / 2, cy);
        drawArrowRight(pm, 3 * slot + slot / 2, cy);
        drawPause     (pm, 4 * slot + slot / 2, cy);
        drawMenu      (pm, 5 * slot + slot / 2, cy);
        drawPickaxe   (pm, 6 * slot + slot / 2, cy);
        drawArrowLeft (pm, 7 * slot + slot / 2, cy);  // BACK reuses left arrow

        Texture tex = new Texture(pm);
        tex.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();

        java.util.Map<String, TextureRegion> map = new java.util.HashMap<>();
        map.put("^",     new TextureRegion(tex, 0 * slot, 0, slot, slot));
        map.put("v",     new TextureRegion(tex, 1 * slot, 0, slot, slot));
        map.put("<",     new TextureRegion(tex, 2 * slot, 0, slot, slot));
        map.put(">",     new TextureRegion(tex, 3 * slot, 0, slot, slot));
        map.put("||",    new TextureRegion(tex, 4 * slot, 0, slot, slot));
        map.put("MENU",  new TextureRegion(tex, 5 * slot, 0, slot, slot));
        map.put("DIG",   new TextureRegion(tex, 6 * slot, 0, slot, slot));
        map.put("BACK",  new TextureRegion(tex, 7 * slot, 0, slot, slot));
        // JUMP shares the up-arrow glyph; same texture, no extra slot.
        map.put("JUMP",  map.get("^"));
        return map;
    }

    private static void drawArrowUp(Pixmap pm, int cx, int cy) {
        // Triangular head expanding 4 → 16 px wide, then a 6-px stem below.
        pm.fillRectangle(cx - 2, cy - 12, 4, 2);
        pm.fillRectangle(cx - 4, cy - 10, 8, 2);
        pm.fillRectangle(cx - 6, cy -  8, 12, 2);
        pm.fillRectangle(cx - 8, cy -  6, 16, 2);
        pm.fillRectangle(cx - 3, cy -  4, 6, 14);
    }
    private static void drawArrowDown(Pixmap pm, int cx, int cy) {
        pm.fillRectangle(cx - 3, cy - 10, 6, 14);
        pm.fillRectangle(cx - 8, cy +  4, 16, 2);
        pm.fillRectangle(cx - 6, cy +  6, 12, 2);
        pm.fillRectangle(cx - 4, cy +  8, 8, 2);
        pm.fillRectangle(cx - 2, cy + 10, 4, 2);
    }
    private static void drawArrowLeft(Pixmap pm, int cx, int cy) {
        pm.fillRectangle(cx - 12, cy - 2, 2, 4);
        pm.fillRectangle(cx - 10, cy - 4, 2, 8);
        pm.fillRectangle(cx -  8, cy - 6, 2, 12);
        pm.fillRectangle(cx -  6, cy - 8, 2, 16);
        pm.fillRectangle(cx -  4, cy - 3, 14, 6);
    }
    private static void drawArrowRight(Pixmap pm, int cx, int cy) {
        pm.fillRectangle(cx - 10, cy - 3, 14, 6);
        pm.fillRectangle(cx +  4, cy - 8, 2, 16);
        pm.fillRectangle(cx +  6, cy - 6, 2, 12);
        pm.fillRectangle(cx +  8, cy - 4, 2, 8);
        pm.fillRectangle(cx + 10, cy - 2, 2, 4);
    }
    private static void drawPause(Pixmap pm, int cx, int cy) {
        pm.fillRectangle(cx - 7, cy - 10, 4, 20);
        pm.fillRectangle(cx + 3, cy - 10, 4, 20);
    }
    private static void drawMenu(Pixmap pm, int cx, int cy) {
        pm.fillRectangle(cx - 10, cy - 8, 20, 3);
        pm.fillRectangle(cx - 10, cy - 1, 20, 3);
        pm.fillRectangle(cx - 10, cy + 6, 20, 3);
    }
    private static void drawPickaxe(Pixmap pm, int cx, int cy) {
        // Head (curved) — two rows of pixels across the top.
        pm.fillRectangle(cx - 12, cy - 8, 24, 3);
        pm.fillRectangle(cx - 10, cy - 5, 4, 2);
        pm.fillRectangle(cx +  6, cy - 5, 4, 2);
        // Diagonal handle from upper-mid to lower-right.
        pm.fillRectangle(cx - 1, cy - 4, 3, 3);
        pm.fillRectangle(cx + 1, cy - 1, 3, 3);
        pm.fillRectangle(cx + 3, cy + 2, 3, 3);
        pm.fillRectangle(cx + 5, cy + 5, 3, 3);
        pm.fillRectangle(cx + 7, cy + 8, 3, 3);
    }

    /** Draw a rounded rect into a transparent pixmap, return a Texture. */
    private static Texture createRoundedRectTexture(int size, int radius) {
        Pixmap pm = new Pixmap(size, size, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);
        pm.setColor(0, 0, 0, 0);
        pm.fill();
        pm.setColor(1, 1, 1, 1);
        // Horizontal and vertical bars
        pm.fillRectangle(radius, 0, size - 2 * radius, size);
        pm.fillRectangle(0, radius, size, size - 2 * radius);
        // Four rounded corners
        pm.fillCircle(radius, radius, radius);
        pm.fillCircle(size - radius - 1, radius, radius);
        pm.fillCircle(radius, size - radius - 1, radius);
        pm.fillCircle(size - radius - 1, size - radius - 1, radius);
        Texture t = new Texture(pm);
        t.setFilter(Texture.TextureFilter.Linear, Texture.TextureFilter.Linear);
        pm.dispose();
        return t;
    }

    /** Brief vibration on button press — gives the user tactile confirmation
     *  that their touch registered. Configurable via the ui_touch_haptic cvar
     *  (1=on, 0=off; default on). Silent on desktop. Also plays a short
     *  click SFX for audible confirmation. */
    private void triggerHaptic() {
        // Haptic (Android-only motor)
        if (game.cvarSystem.getInt(com.mhatxotic.diggers.engine.CvarSystem.UI_TOUCH_HAPTIC, 1) != 0) {
            try { Gdx.input.vibrate(15); } catch (Throwable t) { /* no haptic motor */ }
        }
        // Click SFX (only when the asset is already loaded — the base assets
        // include it, so this should always be available in gameplay).
        try {
            com.badlogic.gdx.audio.Sound s =
                game.assetLoader.get(com.mhatxotic.diggers.asset.AssetDescriptors.SFX_CLICK);
            if (s != null) game.audioManager.playSound(s);
        } catch (Throwable t) { /* asset not ready yet — silent */ }
    }

    /** Force-release all touch-driven virtual keys (call when leaving the
     *  game screen so a held button doesn't keep firing). */
    public void releaseAll() {
        game.inputManager.clearVirtualKeys();
        digHeld         = false;
        digSubPadOpen   = false;
        digSubPadHotKey = -1;
        showSubPad(false);
    }

    // Suppress unused warnings for fields kept as a refactor anchor.
    @SuppressWarnings("unused")
    private void unused() { SpriteBatch s = null; if (s != null) s.dispose(); }
}
