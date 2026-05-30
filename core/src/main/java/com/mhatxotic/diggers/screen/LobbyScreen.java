package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Lobby screen (closed / pre-game state). Port of lobby.lua RenderClosed.
 *
 * lobbyc.png tile layout (asset.lua T=10):
 *   [0] (  0,  0,304,200) Lobby graphic  — drawn at (8,8)
 *   [1] (  0,200,238, 56) Foliage left   — drawn at (82,184)
 *   [2] (305, 75,207,184) Foliage right  — drawn at (0,56)
 *   [3] (324,  0, 94, 74) Fire B         — drawn at (113,74)
 *   [4] (418,  0, 94, 74) Fire C         — drawn at (113,74)
 *
 * Hotspots (from lobby.lua):
 *   Controller icon (151,124,13,13) → CntrlScreen
 *   Left edge strip (0,0,8,240)     → TitleScreen (if game saved) / start (if ready)
 */
public class LobbyScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private static final int[][] LOBBYC = {
        {  0,   0, 304, 200}, // [0] background
        {  0, 200, 238,  56}, // [1] foliage left
        {305,  75, 207, 184}, // [2] foliage right
        {324,   0,  94,  74}, // [3] fire B
        {418,   0,  94,  74}, // [4] fire C
    };

    private State   state = State.LOADING;
    private Texture texLobby;
    private Texture texZmtc;
    private Texture texSprites;
    private int     ticks = 0;

    public LobbyScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{
                AssetDescriptors.LOBBY_C,
                AssetDescriptors.ZMTC,
                AssetDescriptors.MUS_LOBBY
            },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texLobby   = game.assetLoader.get(AssetDescriptors.LOBBY_C);
        texZmtc    = game.assetLoader.get(AssetDescriptors.ZMTC);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        Music music = game.assetLoader.get(AssetDescriptors.MUS_LOBBY);
        game.audioManager.playMusic(music);
        if (!game.gameState.gameSaved && game.gameState.saveSlot >= 0) {
            game.saveSystem.save(game.gameState.saveSlot, game.gameState);
            game.gameState.gameSaved = true;
        }
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderLobby, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // Full-canvas fallback (port of lobby.lua {0,0,0,240,3} → alignment=3 full stretch).
        // Added FIRST so specific buttons (added later) have higher priority.
        // On touch we skip this — a stray finger anywhere shouldn't eject the
        // player back to title; only the explicit BACK / icons should act.
        if (!touch) {
            if (game.gameState.isReadyToPlay()) {
                hm.add(2, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H,
                    btn -> goStart(), null, "START GAME (SPACE)");
            } else if (game.gameState.gameSaved) {
                hm.add(3, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H,
                    btn -> goTitle(), null, "BACK TO TITLE (ESC)");
            }
        }
        // Controller icon — opens navigation hub. Bigger touch target on
        // mobile (the original Lua icon is 13×13 — too small for a finger).
        if (touch) {
            hm.add(1, 130, 110, 185, 150, btn -> goController(),
                null, "OPEN CONTROLLER (C/ENTER)");
        } else {
            hm.add(1, 151, 124, 164, 137, btn -> goController(),
                null, "OPEN CONTROLLER (C/ENTER)");
        }
        // BANK / SHOP icons (port of lobby.lua L274-275; standalone mode).
        // Same rationale — widened on touch.
        if (touch) {
            hm.add(4,  60, 75, 115, 115, btn -> goBank(), null, "BANK (B)");
            hm.add(5, 205, 75, 260, 115, btn -> goShop(), null, "SHOP (S)");
        } else {
            hm.add(4,  74, 87, 103, 104, btn -> goBank(), null, "BANK (B)");
            hm.add(5, 217, 87, 246, 104, btn -> goShop(), null, "SHOP (S)");
        }
        // Touch-only: START GAME / BACK live in the letterbox bands so they
        // don't sit on top of the lobby art. menuLetterbox is null on
        // desktop builds — keyboard shortcuts (SPACE / ESC) cover the
        // desktop path already.
        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            if (game.gameState.isReadyToPlay()) {
                game.menuLetterbox.addButton("START GAME", this::goStart);
            }
            if (game.gameState.gameSaved) {
                game.menuLetterbox.addButton("BACK TO TITLE", this::goTitle);
            }
            game.menuLetterbox.setActive(true);
        }
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        ticks++;
        if (Gdx.input.isKeyJustPressed(Input.Keys.C) ||
            Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            goController();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE) && game.gameState.isReadyToPlay()) {
            goStart();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) && game.gameState.gameSaved) {
            goTitle();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.B)) goBank();
        if (Gdx.input.isKeyJustPressed(Input.Keys.S)) goShop();
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderLobby();
        }
    }

    private void renderLobby() {
        // Render order from lobby.lua RenderClosed: backdrop → shadow → lobby
        // → fire frames → foliage. Drawing the shadow before the lobby tile
        // keeps foliage on top, matching the Lua layering.
        game.blit.blitLT(texZmtc, -96, 0);
        game.blit.renderShadow(texSprites, 8, 8, 312, 208);
        blit(0, 8, 8);
        int frame = ticks % 9;
        if      (frame >= 6) blit(4, 113, 74);
        else if (frame >= 3) blit(3, 113, 74);
        blit(1, 82, 184);
        blit(2,  0,  56);
        // START GAME and BACK now live in the right letterbox band (see
        // registerHotspots → menuLetterbox); no in-world labels needed.
    }

    private void blit(int id, float x, float y) {
        int[] t = LOBBYC[id];
        game.blit.blitRegion(texLobby, t[0], t[1], t[2], t[3], x, y);
    }

    private void transition(Runnable then) {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderLobby, then::run);
    }

    private void goController() {
        transition(() -> game.screenManager.replace(new CntrlScreen(game)));
    }

    private void goStart() {
        transition(() -> game.screenManager.replace(new SceneScreen(game)));
    }

    private void goBank() {
        transition(() -> game.screenManager.replace(new BankScreen(game)));
    }

    private void goShop() {
        transition(() -> game.screenManager.replace(new ShopScreen(game)));
    }

    private void goTitle() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.gameState.reset();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderLobby,
            () -> game.screenManager.replace(new TitleScreen(game)), true);
    }

    @Override
    public void dispose() {}
}
