package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * "No zones left" game-over screen. Port of fail.lua.
 *
 * No texture — shows fontLarge text centred at (160, 50):
 *   "NO ZONES LEFT TO MINE!\n\nX IN BANK\nY SHORT\n\nYOUR MISSION HAS\nFAILED!"
 *   where X = bankBalance and Y = (zogsToWin - bankBalance).
 *
 * Full text rendering requires Phase 4 font system.
 *
 * Navigation: any click / ESC → ScoreScreen
 * Music: MUS_LOSE (mus/lose.ogg = losem asset)
 */
public class FailScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private State state = State.LOADING;

    public FailScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.MUS_LOSE },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        Music music = game.assetLoader.get(AssetDescriptors.MUS_LOSE);
        game.audioManager.playMusic(music);
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderFail, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        hm.add(1, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> advance());
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)
         || Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
         || Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) advance();
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderFail();
        }
    }

    private void renderFail() {
        int bank   = game.gameState.bankBalance;
        int short_ = com.mhatxotic.diggers.engine.GameState.ZOGS_TO_WIN - bank;
        float cx = DiggerGame.STAGE_W / 2f;
        // Red tint (port of fail.lua L27: fontLarge:SetCRGB(1.0, 0.25, 0.25)).
        game.blit.setFontColor(game.blit.fontLarge, 1f, 0.25f, 0.25f, 1f);
        // Lines start at y=50 with the line/blank spacing of the Lua \n\z block.
        game.blit.printC(game.blit.fontLarge, cx,  50f, "NO ZONES LEFT TO MINE!");
        game.blit.printC(game.blit.fontLarge, cx,  80f, bank   + " IN BANK");
        game.blit.printC(game.blit.fontLarge, cx,  96f, short_ + " SHORT");
        game.blit.printC(game.blit.fontLarge, cx, 126f, "YOUR MISSION HAS");
        game.blit.printC(game.blit.fontLarge, cx, 142f, "FAILED!");
        game.blit.resetFontColor(game.blit.fontLarge);
    }

    private void advance() {
        transition(() -> game.screenManager.replace(new ScoreScreen(game)));
    }

    private void transition(Runnable then) {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderFail, then::run, true);
    }

    @Override
    public void dispose() {}
}
