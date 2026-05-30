package com.mhatxotic.diggers.engine;

import com.badlogic.gdx.Screen;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.Gdx;
import com.mhatxotic.diggers.DiggerGame;

/**
 * Base class for all game screens. Mirrors the SetCallbacks(proc, render) pattern
 * from main.lua: each tick calls logic() then render().
 */
public abstract class BaseScreen implements Screen {

    protected final DiggerGame game;

    protected BaseScreen(DiggerGame game) {
        this.game = game;
    }

    /** Logic tick — equivalent to CBProc() in main.lua. */
    protected abstract void logic(float delta);

    /** Render tick — equivalent to CBRender() in main.lua. */
    protected abstract void render();

    @Override
    public final void render(float delta) {
        Gdx.gl.glClearColor(0, 0, 0, 1);
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT);
        game.batch.begin();
        logic(delta);
        render();
        // Draw the in-game cursor sprite on top of everything (Lua RenderCursor).
        if (game.cursorRenderer != null) game.cursorRenderer.render();
        game.batch.end();
        // Touch-only: render any letterbox-band buttons the screen registered
        // (BACK / SETUP / START / etc. moved off the artwork into the side
        // bands). No-op on desktop; cheap when no buttons registered.
        if (game.menuLetterbox != null) {
            game.menuLetterbox.render(delta);
            // Restore the game viewport — menuLetterbox.render applies its
            // own full-screen ScreenViewport, which would otherwise leak
            // into the next screen's first draw call.
            game.viewport.apply();
            game.batch.setProjectionMatrix(game.viewport.getCamera().combined);
        }
    }

    /** Helper so subclasses can clear and rebuild hotspots. */
    protected void clearHotspots() {
        game.inputManager.getHotspotManager().clear();
    }

    @Override public void resize(int width, int height) {}
    @Override public void show() {}

    /** Clear hotspots + any letterbox-band buttons automatically when this
     *  screen is replaced. Subclasses overriding hide() must call super. */
    @Override
    public void hide() {
        game.inputManager.getHotspotManager().clear();
        if (game.menuLetterbox != null) {
            game.menuLetterbox.setActive(false);
            game.menuLetterbox.clearButtons();
        }
    }

    @Override public void pause() {}
    @Override public void resume() {}
    @Override public void dispose() {}
}
