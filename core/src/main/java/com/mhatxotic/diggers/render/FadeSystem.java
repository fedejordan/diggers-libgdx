package com.mhatxotic.diggers.render;

import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.audio.AudioManager;

/**
 * Screen fade transitions. Direct port of Fade() in blit.lua.
 *
 * Usage:
 *   fadeSystem.start(1.0f, 0.0f, 0.04f, renderCb, doneCb);  // fade in
 *   fadeSystem.start(0.0f, 1.0f, 0.04f, renderCb, doneCb);  // fade out
 *
 * Call update(delta) each frame; it draws the overlay and fires doneCb when done.
 */
public class FadeSystem {

    public interface RenderCallback { void render(); }
    public interface DoneCallback   { void done(); }

    private final DiggerGame game;
    private final BlitHelper blit;
    private final AudioManager audio;

    private float current;
    private float target;
    private float step;
    private boolean fadeMusic;

    private RenderCallback renderCb;
    private DoneCallback   doneCb;
    private boolean active = false;

    public FadeSystem(DiggerGame game, BlitHelper blit) {
        this.game   = game;
        this.blit   = blit;
        this.audio  = game.audioManager;
    }

    // Lazy: sprites texture is only available after base assets have loaded
    private Texture getSprites() {
        return game.assetLoader.get(com.mhatxotic.diggers.asset.AssetDescriptors.SPRITES);
    }

    /**
     * Start a fade. Mirrors Fade(nStart, nEnd, nStep, fcbDuring, fcbAfter, bAndMusic).
     *
     * @param from      starting alpha (0=transparent, 1=opaque black)
     * @param to        target alpha
     * @param step      alpha change per frame
     * @param during    render callback called each frame while fading
     * @param after     callback fired once fade reaches target
     * @param fadeMusic also fade music volume alongside the overlay
     */
    public void start(float from, float to, float step,
                      RenderCallback during, DoneCallback after,
                      boolean fadeMusic) {
        this.current   = from;
        this.target    = to;
        this.step      = Math.abs(step);
        this.renderCb  = during;
        this.doneCb    = after;
        this.fadeMusic = fadeMusic;
        this.active    = true;
    }

    public void start(float from, float to, float step,
                      RenderCallback during, DoneCallback after) {
        start(from, to, step, during, after, false);
    }

    /** Call each frame inside the active screen's render(). */
    public void update() {
        if (!active) return;

        if (renderCb != null) renderCb.render();

        // Draw the black overlay at current alpha
        blit.renderFade(getSprites(), current, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H);

        if (fadeMusic) {
            // Music volume scales with overlay opacity (1 - current = visibility
            // of game). Multiply by user preference so we never exceed it.
            // Use setPlaybackMusicVolume so the user's stored volume isn't lost.
            audio.setPlaybackMusicVolume(audio.getMusicVolume() * (1.0f - current));
        }

        // Advance toward target
        if (current < target) {
            current = Math.min(current + step, target);
        } else if (current > target) {
            current = Math.max(current - step, target);
        }

        // Finished?
        if (current == target) {
            active = false;
            DoneCallback cb = doneCb;
            // Null both callbacks so the previous screen (captured in
            // renderCb's closure) can be GC'd. R68-H7.
            doneCb   = null;
            renderCb = null;
            if (cb != null) cb.done();
        }
    }

    public boolean isActive() { return active; }

    public float getCurrent() { return current; }
}
