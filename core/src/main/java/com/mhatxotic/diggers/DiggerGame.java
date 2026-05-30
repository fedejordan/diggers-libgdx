package com.mhatxotic.diggers;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.viewport.FitViewport;
import com.mhatxotic.diggers.asset.AssetLoader;
import com.mhatxotic.diggers.audio.AudioManager;
import com.mhatxotic.diggers.engine.CvarSystem;
import com.mhatxotic.diggers.engine.GameState;
import com.mhatxotic.diggers.engine.ScreenManager;
import com.mhatxotic.diggers.input.InputManager;
import com.mhatxotic.diggers.render.BlitHelper;
import com.mhatxotic.diggers.render.FadeSystem;

/** Main application entry point. Equivalent to main.lua orchestration. */
public class DiggerGame extends Game {

    public static final int STAGE_W = 320;
    public static final int STAGE_H = 240;

    public SpriteBatch  batch;
    public FitViewport  viewport;
    public BlitHelper   blit;
    public FadeSystem   fade;

    public AssetLoader   assetLoader;
    public AudioManager  audioManager;
    public InputManager  inputManager;
    public CvarSystem    cvarSystem;
    public com.mhatxotic.diggers.engine.SaveSystem saveSystem;
    public ScreenManager screenManager;
    public GameState     gameState;
    public com.mhatxotic.diggers.input.CursorRenderer cursorRenderer;
    /** Non-null only when on-screen controls are enabled (Android/iOS or
     *  -Dtouch=1 on desktop). GameScreen wires button callbacks. */
    public com.mhatxotic.diggers.input.MobileControlsOverlay mobileControls;
    /** Non-null on touch builds. Menu screens push BACK/SETUP/etc. buttons
     *  into the letterbox bands here so they don't overlay the artwork. */
    public com.mhatxotic.diggers.input.MenuLetterboxOverlay menuLetterbox;

    @Override
    public void create() {
        batch      = new SpriteBatch();
        viewport   = new FitViewport(STAGE_W, STAGE_H);
        blit       = new BlitHelper(this);

        cvarSystem    = new CvarSystem();
        saveSystem    = new com.mhatxotic.diggers.engine.SaveSystem(cvarSystem);
        gameState     = new GameState();
        cursorRenderer = new com.mhatxotic.diggers.input.CursorRenderer(this);
        assetLoader   = new AssetLoader(this);
        audioManager  = new AudioManager(this);
        inputManager  = new InputManager(this);
        screenManager = new ScreenManager(this);

        fade = new FadeSystem(this, blit);

        // Apply persisted audio settings (defaults: 10/10 = full volume).
        audioManager.setMusicVolume(
            cvarSystem.getInt(CvarSystem.AUD_MUSIC, 10) / 10f);
        audioManager.setSfxVolume(
            cvarSystem.getInt(CvarSystem.AUD_SFX,   10) / 10f);

        // Apply persisted fullscreen flag.
        if (cvarSystem.getInt(CvarSystem.VID_FS, 0) == 1) {
            Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
        }

        // On touch devices, layer an InputMultiplexer with the touch
        // overlays first so their buttons consume taps before the game's
        // hotspot/world handlers see them. Order: menuLetterbox (menu
        // BACK/SETUP/etc.) → mobileControls (in-game D-pad/DIG/etc.) →
        // inputManager (world hotspots + key events). Desktop stays a
        // plain single processor (no extra stage to ack/draw).
        if (com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled()) {
            mobileControls = new com.mhatxotic.diggers.input.MobileControlsOverlay(this);
            menuLetterbox  = new com.mhatxotic.diggers.input.MenuLetterboxOverlay(this);
            com.badlogic.gdx.InputMultiplexer mux =
                new com.badlogic.gdx.InputMultiplexer(
                    menuLetterbox.getStage(),
                    mobileControls.getStage(),
                    inputManager);
            Gdx.input.setInputProcessor(mux);
        } else {
            Gdx.input.setInputProcessor(inputManager);
        }

        assetLoader.loadBaseAssets(() -> screenManager.startGame());
    }

    @Override
    public void render() {
        assetLoader.update();
        viewport.apply();
        batch.setProjectionMatrix(viewport.getCamera().combined);
        // Fire any pending long-press BEFORE screen render so that the active
        // screen's logic() can consume it via inputManager.consumeLongPress()
        // in the same frame the threshold expires.
        if (inputManager != null) inputManager.tickLongPress();
        super.render();
        // Clear per-frame input state (wheel deltas + virtualKeysJustPressed)
        // so they don't accumulate when an unused screen doesn't read them.
        if (inputManager != null) inputManager.resetFrameState();
    }

    @Override
    public void resize(int width, int height) {
        viewport.update(width, height, true);
        if (screenManager != null) screenManager.resize(width, height);
        if (mobileControls != null) mobileControls.resize(width, height);
        if (menuLetterbox != null) menuLetterbox.resize(width, height);
    }

    @Override
    public void dispose() {
        batch.dispose();
        if (blit != null) blit.dispose();
        assetLoader.dispose();
        audioManager.dispose();
        if (mobileControls != null) mobileControls.dispose();
        if (menuLetterbox != null) menuLetterbox.dispose();
    }
}
