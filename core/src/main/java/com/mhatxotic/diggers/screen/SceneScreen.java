package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.data.LevelInfo;
import com.mhatxotic.diggers.engine.BaseScreen;

/**
 * Zone briefing screen. Port of scene.lua.
 *
 * Two sequential phases, each fade-in → wait → fade-out:
 *
 *   Phase 1 — SCENE (2 s / 120 ticks)
 *     Loads terrain-specific scene image "{terrain}ss.png" + MUS_SELECT.
 *     Renders BlitLT(texScene, 0, 20).
 *
 *   Phase 2 — REQUIRE (5 s / 300 ticks)
 *     Loads scenez.png (pile of zogs).
 *     Renders BlitLT(texRequire, 72, 32) + "RAISE X ZOGS TO WIN" centered
 *     at (160, 192) — "RAISE X ZOGS TO WIN" (implemented).
 *     On completion: stubs to CntrlScreen until GameScreen is implemented.
 *
 * Asset:
 *   scene.png in AssetDescriptors is the SCENEZ texture (pile of zogs), not
 *   the terrain scene. The terrain scene is loaded dynamically.
 */
public class SceneScreen extends BaseScreen {

    private static final int SCENE_WAIT_TICKS   = 120;  // 2 s at 60 fps
    private static final int REQUIRE_WAIT_TICKS = 300;  // 5 s at 60 fps

    private enum State {
        LOADING_SCENE,
        SCENE_FADING_IN,
        SCENE_WAITING,
        SCENE_FADING_OUT,
        LOADING_REQUIRE,
        REQUIRE_FADING_IN,
        REQUIRE_WAITING,
        REQUIRE_FADING_OUT
    }

    private State   state = State.LOADING_SCENE;
    private Texture texScene;    // terrain-specific scene image
    private Texture texRequire;  // scenez (pile of zogs)
    private int     waitTicks;

    // Dynamic descriptor for terrain-specific scene asset
    private com.badlogic.gdx.assets.AssetDescriptor<Texture> sceneTexDesc;

    private final LevelInfo levelInfo;

    public SceneScreen(DiggerGame game) {
        super(game);
        int idx = (game.gameState.selectedLevel != null) ? game.gameState.selectedLevel : 0;
        this.levelInfo = LevelInfo.get(idx);
    }

    @Override
    public void show() {
        state = State.LOADING_SCENE;
        waitTicks = 0;
        sceneTexDesc = new com.badlogic.gdx.assets.AssetDescriptor<>(
            "tex/" + levelInfo.terrain + "ss.png", Texture.class);
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ sceneTexDesc, AssetDescriptors.MUS_SELECT },
            this::onSceneAssetsLoaded
        );
    }

    // -------------------------------------------------------------------------
    // Phase 1 — scene image
    // -------------------------------------------------------------------------

    private void onSceneAssetsLoaded() {
        texScene = game.assetLoader.get(sceneTexDesc);
        Music music = game.assetLoader.get(AssetDescriptors.MUS_SELECT);
        game.audioManager.playMusic(music);
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderScene, () -> {
            state = State.SCENE_WAITING;
            waitTicks = 0;
        });
        state = State.SCENE_FADING_IN;
    }

    private void renderScene() {
        game.blit.blitLT(texScene, 0, 20);
    }

    // -------------------------------------------------------------------------
    // Phase 2 — require (pile of zogs)
    // -------------------------------------------------------------------------

    private void onRequireAssetsLoaded() {
        texRequire = game.assetLoader.get(AssetDescriptors.SCENE);
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderRequire, () -> {
            state = State.REQUIRE_WAITING;
            waitTicks = 0;
        });
        state = State.REQUIRE_FADING_IN;
    }

    private void renderRequire() {
        game.blit.blitLT(texRequire, 72, 32);
        if (levelInfo != null) {
            int target = levelInfo.winReq + game.gameState.capitalCarried;
            game.blit.printC(game.blit.fontLarge, 160f, 192f,
                "RAISE " + target + " ZOGS TO WIN");
        }
    }

    // -------------------------------------------------------------------------
    // BaseScreen overrides
    // -------------------------------------------------------------------------

    @Override
    protected void logic(float delta) {
        switch (state) {
            case SCENE_WAITING:
                if (++waitTicks >= SCENE_WAIT_TICKS) {
                    state = State.SCENE_FADING_OUT;
                    game.fade.start(0.0f, 1.0f, 0.04f, this::renderScene, this::startRequirePhase);
                }
                break;
            case REQUIRE_WAITING:
                if (++waitTicks >= REQUIRE_WAIT_TICKS) {
                    state = State.REQUIRE_FADING_OUT;
                    game.fade.start(0.0f, 1.0f, 0.04f, this::renderRequire, this::onRequireDone, true);
                }
                break;
            default:
                break;
        }
    }

    @Override
    protected void render() {
        if (game.fade.isActive()) {
            game.fade.update();
            return;
        }
        switch (state) {
            case SCENE_WAITING:  renderScene();   break;
            case REQUIRE_WAITING: renderRequire(); break;
            default: break;
        }
    }

    private void startRequirePhase() {
        state = State.LOADING_REQUIRE;
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.SCENE },
            this::onRequireAssetsLoaded
        );
    }

    private void onRequireDone() {
        game.screenManager.replace(new GameScreen(game));
    }

    @Override
    public void dispose() {}
}
