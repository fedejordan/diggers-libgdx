package com.mhatxotic.diggers.input;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.math.MathUtils;
import com.mhatxotic.diggers.DiggerGame;

import java.util.HashSet;
import java.util.Set;

/**
 * Central input handler. Port of input.lua.
 *
 * Screens register key handlers and hotspots via this class instead of
 * global callbacks. The hotspot manager fires click actions when the user
 * clicks inside a registered rectangle.
 *
 * <p>Also keeps a <b>virtual key state</b> on top of the real Gdx.input key
 * state — touch buttons (D-pad, on-screen buttons) call
 * {@link #setVirtualKeyDown}/{@link #setVirtualKeyUp} to inject key events
 * that screens consume via {@link #isKeyPressed} / {@link #isKeyJustPressed}.
 * Desktop is unaffected; its real keyboard goes through the same OR-ed
 * helpers and ends up at the same screen logic.
 */
public class InputManager extends InputAdapter {

    private final DiggerGame game;

    // Cursor position in 320x240 virtual coordinates
    private float cursorX;
    private float cursorY;

    // Mouse wheel deltas (reset each frame)
    private float wheelX;
    private float wheelY;

    // Active key handler stack — screens push/pop handlers
    private KeyHandler activeKeyHandler;
    private final java.util.Deque<KeyHandler> keyHandlerStack = new java.util.ArrayDeque<>();

    // Hotspot manager
    private final HotspotManager hotspotManager;

    // Whether the cursor graphic should be visible
    private boolean cursorVisible = true;

    // Virtual key state — driven by on-screen buttons.
    private final Set<Integer> virtualKeysDown        = new HashSet<>();
    private final Set<Integer> virtualKeysJustPressed = new HashSet<>();

    // Synthetic "right click" / long-press flag — fired by the touch tracker
    // below, consumed once per frame by GameScreen as a context-menu trigger.
    private boolean longPressPending;
    private float   longPressX;
    private float   longPressY;
    private boolean longPressEnabled = true;
    // Touch tracking for long-press: only the primary pointer counts, and we
    // cancel if the finger drifts past a small threshold or a second finger
    // joins (so two-finger pan doesn't pop the menu).
    private int    primaryPointer       = -1;
    private long   primaryDownTime;
    private float  primaryDownScreenX;
    private float  primaryDownScreenY;
    private float  primaryDownCursorX;
    private float  primaryDownCursorY;
    private boolean primaryConsumed;
    private static final long  LONG_PRESS_MS    = 400;
    private static final float LONG_PRESS_SLOP  = 16f; // screen pixels

    // Two-finger pan tracking. Each non-button touch (pointer that wasn't
    // consumed by the Stage) is recorded here as virtual coords. When ≥2
    // pointers are active we accumulate the delta of their average position
    // into panAccumX/Y for GameScreen to consume as viewport scroll.
    private final java.util.HashMap<Integer, float[]> worldPointers = new java.util.HashMap<>();
    private boolean panActive;
    private float   lastAvgX, lastAvgY;
    private float   panAccumX, panAccumY;

    public InputManager(DiggerGame game) {
        this.game = game;
        this.hotspotManager = new HotspotManager();
    }

    // -------------------------------------------------------------------------
    // Key handler stack (SetKeys / DisableKeyHandlers / RestoreKeyHandlers)
    // -------------------------------------------------------------------------

    public void setKeyHandler(KeyHandler handler) {
        this.activeKeyHandler = handler;
    }

    public void clearKeyHandler() {
        this.activeKeyHandler = null;
    }

    /** Push current handler onto stack and activate the new one (SetKeys). */
    public void pushKeyHandler(KeyHandler handler) {
        if (activeKeyHandler != null) keyHandlerStack.push(activeKeyHandler);
        activeKeyHandler = handler;
    }

    /** Restore previous handler from stack (RestoreKeyHandlers). */
    public void popKeyHandler() {
        activeKeyHandler = keyHandlerStack.isEmpty() ? null : keyHandlerStack.pop();
    }

    /** Push a no-op handler to block all key input (DisableKeyHandlers). */
    public void disableKeyHandlers() {
        pushKeyHandler(new KeyHandler() {
            public void onKeyDown(int k) {}
            public void onKeyUp(int k) {}
        });
    }

    /** Alias for popKeyHandler — restores handler before disableKeyHandlers. */
    public void restoreKeyHandlers() {
        popKeyHandler();
    }

    // -------------------------------------------------------------------------
    // Virtual key state (on-screen buttons → key events)
    // -------------------------------------------------------------------------

    /** Press a virtual key. Fires both "down" and "just pressed" flags. */
    public void setVirtualKeyDown(int keycode) {
        if (virtualKeysDown.add(keycode)) {
            virtualKeysJustPressed.add(keycode);
            if (activeKeyHandler != null) activeKeyHandler.onKeyDown(keycode);
        }
    }

    /** Release a virtual key. */
    public void setVirtualKeyUp(int keycode) {
        if (virtualKeysDown.remove(keycode)) {
            if (activeKeyHandler != null) activeKeyHandler.onKeyUp(keycode);
        }
    }

    /** True if the real keyboard OR an on-screen button is holding this key. */
    public boolean isKeyPressed(int keycode) {
        return Gdx.input.isKeyPressed(keycode) || virtualKeysDown.contains(keycode);
    }

    /**
     * True if the key transitioned to pressed this frame, on the keyboard OR
     * via a virtual press. Cleared in {@link #resetFrameState}.
     */
    public boolean isKeyJustPressed(int keycode) {
        return Gdx.input.isKeyJustPressed(keycode)
            || virtualKeysJustPressed.contains(keycode);
    }

    /** Drop any held virtual keys — call when leaving a screen so touches
     *  don't leak across context switches. */
    public void clearVirtualKeys() {
        virtualKeysDown.clear();
        virtualKeysJustPressed.clear();
    }

    // -------------------------------------------------------------------------
    // Long-press → synthetic right-click
    // -------------------------------------------------------------------------

    /** Fire a long-press at the given virtual-space point. Consumed once. */
    public void fireLongPress(float x, float y) {
        longPressPending = true;
        longPressX = x;
        longPressY = y;
    }

    /** True if a long-press fired this frame; reads as right-click for GameScreen. */
    public boolean consumeLongPress() {
        if (!longPressPending) return false;
        longPressPending = false;
        return true;
    }

    public float getLongPressX() { return longPressX; }
    public float getLongPressY() { return longPressY; }

    // -------------------------------------------------------------------------
    // LibGDX InputAdapter callbacks
    // -------------------------------------------------------------------------

    @Override
    public boolean keyDown(int keycode) {
        if (activeKeyHandler != null) activeKeyHandler.onKeyDown(keycode);
        return false;
    }

    @Override
    public boolean keyUp(int keycode) {
        if (activeKeyHandler != null) activeKeyHandler.onKeyUp(keycode);
        return false;
    }

    @Override
    public boolean touchDown(int screenX, int screenY, int pointer, int button) {
        updateCursor(screenX, screenY);
        Gdx.app.log("InputMgr", "touchDown screen=" + screenX + "," + screenY
            + " virt=" + (int)cursorX + "," + (int)cursorY
            + " p=" + pointer);
        hotspotManager.onClick(cursorX, cursorY, button);
        // Record this as a world pointer (the Stage already consumed any
        // touchDown that hit a button before reaching us). Once we see two
        // world pointers we kick into pan mode.
        worldPointers.put(pointer, new float[]{cursorX, cursorY});
        if (worldPointers.size() >= 2 && !panActive) {
            panActive = true;
            recomputeAvgFromPointers();
            panAccumX = 0;
            panAccumY = 0;
            // Cancel long-press: two fingers is a gesture, not a menu poke.
            primaryConsumed = true;
        }
        // Start long-press tracking on the first pointer down; a second
        // pointer cancels it (two-finger gestures shouldn't pop the menu).
        if (primaryPointer < 0) {
            primaryPointer     = pointer;
            primaryDownTime    = com.badlogic.gdx.utils.TimeUtils.millis();
            primaryDownScreenX = screenX;
            primaryDownScreenY = screenY;
            primaryDownCursorX = cursorX;
            primaryDownCursorY = cursorY;
            primaryConsumed    = false;
        } else if (pointer != primaryPointer) {
            primaryConsumed = true; // second finger: kill the pending long-press
        }
        return false;
    }

    @Override
    public boolean touchUp(int screenX, int screenY, int pointer, int button) {
        worldPointers.remove(pointer);
        if (worldPointers.size() < 2) panActive = false;
        if (pointer == primaryPointer) {
            primaryPointer  = -1;
            primaryConsumed = false;
        }
        return false;
    }

    @Override
    public boolean mouseMoved(int screenX, int screenY) {
        updateCursor(screenX, screenY);
        hotspotManager.onMove(cursorX, cursorY);
        return false;
    }

    @Override
    public boolean touchDragged(int screenX, int screenY, int pointer) {
        // On touch devices the cursor follows the finger; without this the
        // first finger movement after touchDown would leave the cursor stuck
        // at the press point. mouseMoved isn't fired on Android.
        updateCursor(screenX, screenY);
        hotspotManager.onMove(cursorX, cursorY);
        // Update this world pointer's stored virtual coords, then accumulate
        // pan delta from the average of all active world pointers.
        if (worldPointers.containsKey(pointer)) {
            worldPointers.put(pointer, new float[]{cursorX, cursorY});
            if (panActive && worldPointers.size() >= 2) {
                float ax = 0, ay = 0;
                int n = 0;
                for (float[] p : worldPointers.values()) {
                    ax += p[0]; ay += p[1]; n++;
                }
                if (n > 0) {
                    float avgX = ax / n, avgY = ay / n;
                    panAccumX += avgX - lastAvgX;
                    panAccumY += avgY - lastAvgY;
                    lastAvgX = avgX;
                    lastAvgY = avgY;
                }
            }
        }
        // Drift past the slop cancels the long-press (treat it as a scroll).
        if (pointer == primaryPointer && !primaryConsumed) {
            float dx = screenX - primaryDownScreenX;
            float dy = screenY - primaryDownScreenY;
            if (dx * dx + dy * dy > LONG_PRESS_SLOP * LONG_PRESS_SLOP) {
                primaryConsumed = true;
            }
        }
        return false;
    }

    private void recomputeAvgFromPointers() {
        float ax = 0, ay = 0;
        int n = 0;
        for (float[] p : worldPointers.values()) {
            ax += p[0]; ay += p[1]; n++;
        }
        lastAvgX = n > 0 ? ax / n : 0;
        lastAvgY = n > 0 ? ay / n : 0;
    }

    /** True while two or more fingers are dragging the world. GameScreen
     *  uses this to suppress auto-follow during a pan. */
    public boolean isPanActive() { return panActive; }

    /** Pan delta in virtual pixels, consumed once. Positive X means fingers
     *  moved right → viewport should scroll LEFT (subtract from vpTileX). */
    public float consumePanX() { float v = panAccumX; panAccumX = 0; return v; }
    public float consumePanY() { float v = panAccumY; panAccumY = 0; return v; }

    /**
     * Poll once per frame to fire pending long-presses. Must be called from
     * the engine's render loop (DiggerGame.render) before screens read input
     * so {@link #consumeLongPress} returns true in the same frame.
     */
    public void tickLongPress() {
        if (!longPressEnabled) return;
        if (primaryPointer < 0 || primaryConsumed) return;
        if (com.badlogic.gdx.utils.TimeUtils.timeSinceMillis(primaryDownTime) < LONG_PRESS_MS) return;
        primaryConsumed = true;
        fireLongPress(primaryDownCursorX, primaryDownCursorY);
    }

    /** Globally enable/disable long-press (e.g. on screens where it's
     *  meaningless and shouldn't pop a menu). */
    public void setLongPressEnabled(boolean enabled) {
        this.longPressEnabled = enabled;
        if (!enabled) primaryConsumed = true;
    }

    @Override
    public boolean scrolled(float amountX, float amountY) {
        wheelX += amountX;
        wheelY += amountY;
        return false;
    }

    // -------------------------------------------------------------------------
    // Coordinate mapping: screen pixels → virtual 320x240
    // -------------------------------------------------------------------------

    private void updateCursor(int screenX, int screenY) {
        // Map window pixels → virtual 320×240, top-down (Y=0 at top).
        // LibGDX's touchDown reports screenY top-down already, so a single
        // linear scale into virtual coords is enough — both render code
        // (BlitHelper.flipY) and hotspot rects use the same top-down convention.
        float vpX  = game.viewport.getWorldWidth();
        float vpY  = game.viewport.getWorldHeight();
        float winW = game.viewport.getScreenWidth();
        float winH = game.viewport.getScreenHeight();
        float offX = game.viewport.getScreenX();
        float offY = game.viewport.getScreenY();

        cursorX = MathUtils.clamp((screenX - offX) / winW * vpX, 0, vpX - 1);
        cursorY = MathUtils.clamp((screenY - offY) / winH * vpY, 0, vpY - 1);
    }

    // -------------------------------------------------------------------------
    // Public accessors (IsMouseInBounds equivalents)
    // -------------------------------------------------------------------------

    public float getCursorX() { return cursorX; }
    public float getCursorY() { return cursorY; }

    public boolean isInBounds(float x1, float y1, float x2, float y2) {
        return cursorX >= x1 && cursorY >= y1 && cursorX < x2 && cursorY < y2;
    }

    public float consumeWheelY() {
        float v = wheelY;
        wheelY = 0;
        return v;
    }

    public float consumeWheelX() {
        float v = wheelX;
        wheelX = 0;
        return v;
    }

    public HotspotManager getHotspotManager() { return hotspotManager; }

    public boolean isCursorVisible() { return cursorVisible; }
    public void setCursorVisible(boolean visible) { this.cursorVisible = visible; }

    /** Reset wheel + per-frame virtual key state. Call from DiggerGame.render(). */
    public void resetFrameState() {
        wheelX = 0;
        wheelY = 0;
        virtualKeysJustPressed.clear();
        // Drop any long-press that no screen consumed this frame so the flag
        // can't leak into the next screen (would otherwise open the context
        // menu the moment the player enters GameScreen).
        longPressPending = false;
    }
}
