package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.data.GameData;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Race selection screen. Port of race.lua.
 *
 * Shows one race at a time: portrait + label + special tile + stat bars.
 * LEFT/RIGHT (or click next arrow) cycle races; ENTER/click portrait accepts; ESC cancels.
 *
 * race.png tile layout (asset.lua T=10):
 *   [0]  (  0,  0,304,200) Background
 *   [1-4] Race portraits: F'Targ, Habbish, Grablin, Quarrior
 *   [5]  (384,128, 64,128) Selected stamp
 *   [6-9] Race labels
 *   [10-13] Special-ability icons
 *
 * Hotspots (from race.lua):
 *   Portrait (172,54,54,128) → accept
 *   Next arrow (248,192,16,16) → next race
 *   Left-edge strip (0,0,8,240) → back to CntrlScreen
 */
public class RaceScreen extends BaseScreen {

    private static final int RACE_COUNT = 4;
    private static final int TILE_PORTRAIT_START = 1;
    private static final int TILE_LABEL_START    = 6;
    private static final int TILE_SPECIAL_START  = 10;

    private static final int[][] RACE_TILES = {
        {  0,   0, 304, 200}, // [0]  background
        {320,   0,  64, 128}, // [1]  F'Targ portrait
        {384,   0,  64, 128}, // [2]  Habbish portrait
        {448,   0,  64, 128}, // [3]  Grablin portrait
        {320, 128,  64, 128}, // [4]  Quarrior portrait
        {384, 128,  64, 128}, // [5]  selected stamp
        {  0, 200, 160,  16}, // [6]  F'Targ label
        {  0, 216, 160,  16}, // [7]  Habbish label
        {  0, 232, 160,  16}, // [8]  Grablin label
        {160, 200, 160,  16}, // [9]  Quarrior label
        {304,   0,  16,  16}, // [10] first-aid special (F'Targ)
        {304,  16,  16,  16}, // [11] digging special (Habbish)
        {304,  32,  16,  16}, // [12] teleport special (Grablin)
        {304,  48,  16,  16}, // [13] strength special (Quarrior)
    };

    private static final float[] STAT_Y = {62f, 82f, 102f, 122f, 142f, 162f};
    private static final float   STAT_X = 115f;
    private static final float   STAT_H = 3f;

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private State   state = State.LOADING;
    private Texture texRace;
    private Texture texZmtc;
    private Texture texSprites;

    private int currentRace;
    private int confirmedRace; // -1 if none confirmed yet

    public RaceScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        Integer prev = game.gameState.selectedRace;
        currentRace   = (prev != null) ? (prev % RACE_COUNT) : 0;
        confirmedRace = (prev != null) ? (prev % RACE_COUNT) : -1;

        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{
                AssetDescriptors.ZMTC,
                AssetDescriptors.RACE
            },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texRace    = game.assetLoader.get(AssetDescriptors.RACE);
        texZmtc    = game.assetLoader.get(AssetDescriptors.ZMTC);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderRace, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // Full-canvas fallback (port of race.lua {0,0,0,240,3}). Disabled
        // on touch — letterbox BACK chip is explicit; a stray tap on the
        // background shouldn't kick the player out.
        if (!touch) {
            hm.add(3, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H,
                btn -> goBack(), null, "BACK (ESC)");
        }
        // Portrait area → accept this race
        hm.add(1, 172, 54, 226, 182, btn -> goAccept(), null, "ACCEPT RACE (ENTER)");
        // Next-race arrow at bottom-right of background
        hm.add(2, 248, 192, 264, 208, btn -> nextRace(), null, "NEXT RACE (RIGHT)");

        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            game.menuLetterbox.addButton("BACK", this::goBack);
            game.menuLetterbox.addButton("ACCEPT", this::goAccept);
            game.menuLetterbox.addButton("▶ NEXT", this::nextRace);
            game.menuLetterbox.addButton("◀ PREV", this::prevRace);
            game.menuLetterbox.setActive(true);
        }
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        if      (Gdx.input.isKeyJustPressed(Input.Keys.LEFT))   prevRace();
        else if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT))  nextRace();
        else if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER))  goAccept();
        else if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) goBack();
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderRace();
        }
    }

    private void renderRace() {
        game.blit.blitLT(texZmtc, -96, 0);
        blit(0, 8, 8);

        blit(TILE_PORTRAIT_START + currentRace, 172, 54);
        blit(TILE_LABEL_START    + currentRace,  80, 24);
        blit(TILE_SPECIAL_START  + currentRace, 114, 175);

        if (currentRace == confirmedRace) {
            blit(5, 132, 80); // selected stamp
        }

        // Stat bars — red, 50% alpha, width = stat value in pixels
        float[] stats = GameData.RACE_STATS[currentRace];
        game.blit.setColor(1f, 0f, 0f, 0.5f);
        for (int i = 0; i < stats.length && i < STAT_Y.length; i++) {
            game.blit.blitSLTWH(texSprites, 1022, STAT_X, STAT_Y[i], stats[i], STAT_H);
        }
        game.blit.resetColor();

        game.blit.renderShadow(texSprites, 8, 8, 312, 208);
    }

    private void blit(int id, float x, float y) {
        int[] t = RACE_TILES[id];
        game.blit.blitRegion(texRace, t[0], t[1], t[2], t[3], x, y);
    }

    private void prevRace() { currentRace = (currentRace + RACE_COUNT - 1) % RACE_COUNT; }
    private void nextRace() { currentRace = (currentRace + 1) % RACE_COUNT; }

    private void goAccept() {
        if (state != State.IDLE) return;
        game.gameState.selectedRace = currentRace;
        confirmedRace = currentRace;
        transition(() -> game.screenManager.replace(new CntrlScreen(game)));
    }

    private void goBack() {
        transition(() -> game.screenManager.replace(new CntrlScreen(game)));
    }

    private void transition(Runnable then) {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderRace, then::run);
    }

    @Override
    public void dispose() {}
}
