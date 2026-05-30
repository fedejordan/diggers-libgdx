package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.assets.AssetDescriptor;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.engine.GameState;
import com.mhatxotic.diggers.game.LevelLoader;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Post-game overview (post-mortem map). Port of post.lua.
 *
 * Renders the live world the player just played using the real terrain
 * texture + object sprites — scrollable with arrow keys, mouse drag and
 * mouse-edge auto-scroll. Falls back to a blank backdrop with the banner
 * if no snapshot is available (e.g. Q-quit from pause before any level).
 *
 * end.png tile used: [04] (208,232,304,24) — banner drawn at (8,208).
 *
 * Navigation on advance():
 *   bankBalance >= zogsToWin → EndingScreen
 *   all 34 levels completed  → FailScreen
 *   otherwise                → LobbyScreen (mark level complete, clear selection)
 *
 * Music: MUS_WIN (mus/win.ogg = postm asset).
 */
public class PostScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    // Viewport — port of game.lua viewport.
    private static final int TILE_PX     = LevelLoader.TILE_PX;     // 16
    private static final int LEVEL_W     = LevelLoader.LEVEL_W;     // 128
    private static final int LEVEL_H     = LevelLoader.LEVEL_H;     // 128
    private static final int VP_TILES_W  = DiggerGame.STAGE_W / TILE_PX + 1;
    private static final int VP_TILES_H  = DiggerGame.STAGE_H / TILE_PX + 1;
    private static final int MAX_VP_X    = Math.max(0, LEVEL_W - VP_TILES_W + 1);
    private static final int MAX_VP_Y    = Math.max(0, LEVEL_H - VP_TILES_H + 1);

    private State    state = State.LOADING;
    private Texture  texEnd;
    private Texture  texTerrain;
    private Texture  texSprites;

    // Viewport state — pixel-precise scroll so mouse drag feels smooth.
    private int  vpPixX;
    private int  vpPixY;

    // Drag state.
    private boolean dragging;
    private int     dragLastX;
    private int     dragLastY;

    public PostScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        AssetDescriptor<?>[] needed;
        AssetDescriptor<Texture> terrainAsset = terrainDescriptor(game.gameState.lastLevelTerrain);
        if (terrainAsset != null) {
            needed = new AssetDescriptor<?>[]{
                AssetDescriptors.END,
                AssetDescriptors.MUS_WIN,
                AssetDescriptors.SPRITES,
                terrainAsset
            };
        } else {
            needed = new AssetDescriptor<?>[]{
                AssetDescriptors.END,
                AssetDescriptors.MUS_WIN
            };
        }
        game.assetLoader.loadGroup(needed, this::onAssetsLoaded);
    }

    private void onAssetsLoaded() {
        texEnd = game.assetLoader.get(AssetDescriptors.END);
        AssetDescriptor<Texture> terrainAsset = terrainDescriptor(game.gameState.lastLevelTerrain);
        if (terrainAsset != null) {
            texTerrain = game.assetLoader.get(terrainAsset);
            texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        }
        Music music = game.assetLoader.get(AssetDescriptors.MUS_WIN);
        game.audioManager.playMusic(music);

        // Centre viewport on the average object position so the player sees
        // the action zone first. Falls back to top-left if no objects.
        int[][] objs = game.gameState.lastLevelObjects;
        if (objs != null && objs.length > 0) {
            long sumX = 0, sumY = 0;
            for (int[] o : objs) {
                sumX += o[GameState.LO_PIX_X];
                sumY += o[GameState.LO_PIX_Y];
            }
            int avgX = (int)(sumX / objs.length);
            int avgY = (int)(sumY / objs.length);
            vpPixX = clamp(avgX - DiggerGame.STAGE_W / 2, 0, MAX_VP_X * TILE_PX);
            vpPixY = clamp(avgY - DiggerGame.STAGE_H / 2, 0, MAX_VP_Y * TILE_PX);
        }

        game.fade.start(1.0f, 0.0f, 0.04f, this::renderPost, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private AssetDescriptor<Texture> terrainDescriptor(String terrain) {
        if (terrain == null) return null;
        switch (terrain) {
            case "grass":    return AssetDescriptors.GRASS;
            case "islands":  return AssetDescriptors.ISLANDS;
            case "jungle":   return AssetDescriptors.JUNGLE;
            case "mountain": return AssetDescriptors.MOUNTAIN;
            case "rock":     return AssetDescriptors.ROCK;
            case "snow":     return AssetDescriptors.SNOW;
            case "desert":   return AssetDescriptors.DESERT;
            default:         return null;
        }
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        // Full-canvas catch-all for click → advance (port of post.lua bottom
        // edge handler; we collapse the multi-zone scroll-hotspot to a single
        // advance click since arrow keys are already wired in logic()).
        hm.add(1, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> advance());
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;

        // ESC / ENTER → close (port of post.lua GoFinish keybind).
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE) ||
            Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            advance();
            return;
        }

        // Arrow keys — port of post.lua GoScrollUp/Down/Left/Right (16px steps).
        if (Gdx.input.isKeyPressed(Input.Keys.LEFT))  scrollPix(-2, 0);
        if (Gdx.input.isKeyPressed(Input.Keys.RIGHT)) scrollPix(+2, 0);
        if (Gdx.input.isKeyPressed(Input.Keys.UP))    scrollPix(0, -2);
        if (Gdx.input.isKeyPressed(Input.Keys.DOWN))  scrollPix(0, +2);

        // Mouse drag — port of post.lua OnDrag (AdjustViewportNoScroll).
        if (texTerrain != null) {
            handleMouseDrag();
        }
    }

    private void handleMouseDrag() {
        int mx = (int) game.inputManager.getCursorX();
        int my = (int) game.inputManager.getCursorY();
        boolean pressed = Gdx.input.isButtonPressed(Input.Buttons.LEFT);
        if (pressed) {
            if (!dragging) {
                dragging  = true;
                dragLastX = mx;
                dragLastY = my;
            } else {
                int dx = mx - dragLastX;
                int dy = my - dragLastY;
                if (dx != 0 || dy != 0) {
                    scrollPix(-dx, -dy);
                    dragLastX = mx;
                    dragLastY = my;
                }
            }
        } else {
            dragging = false;
        }
    }

    private void scrollPix(int dx, int dy) {
        vpPixX = clamp(vpPixX + dx, 0, MAX_VP_X * TILE_PX);
        vpPixY = clamp(vpPixY + dy, 0, MAX_VP_Y * TILE_PX);
    }

    private static int clamp(int v, int lo, int hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderPost();
        }
    }

    private void renderPost() {
        renderTerrain();
        renderObjects();
        renderBanner();
    }

    /**
     * Port of game.lua RenderTerrain() — parallax backdrop (lower half of
     * the terrain texture, tiled-scaled) plus visible-window tile blits.
     * Mirrors GameScreen.renderTerrain so the post-mortem looks identical
     * to the gameplay view.
     */
    private void renderTerrain() {
        if (texTerrain == null || game.gameState.lastLevelTiles == null) return;
        int vpTileX = vpPixX / TILE_PX;
        int vpTileY = vpPixY / TILE_PX;
        int subX    = vpPixX - vpTileX * TILE_PX;
        int subY    = vpPixY - vpTileY * TILE_PX;

        int texH = texTerrain.getHeight();
        int texW = texTerrain.getWidth();
        int bgX  = -LEVEL_W + (LEVEL_W - vpTileX) * 64 / LEVEL_W;
        int bgY  = -32 + (LEVEL_H - vpTileY) * 32 / LEVEL_H;
        game.blit.blitRegion(texTerrain, 0, texH / 2, texW, texH / 2, bgX, bgY);

        short[] tiles = game.gameState.lastLevelTiles;
        for (int row = 0; row < VP_TILES_H; row++) {
            for (int col = 0; col < VP_TILES_W; col++) {
                int tx = vpTileX + col;
                int ty = vpTileY + row;
                if (tx < 0 || tx >= LEVEL_W || ty < 0 || ty >= LEVEL_H) continue;
                int tileId = tiles[ty * LEVEL_W + tx] & 0xFFFF;
                if (tileId == 0) continue;
                float sx = col * TILE_PX - subX;
                float sy = row * TILE_PX - subY;
                game.blit.blitSLT(texTerrain, tileId, sx, sy);
            }
        }
    }

    /** Port of game.lua RenderObjects() — culled to visible window. */
    private void renderObjects() {
        if (texSprites == null) return;
        int[][] objs = game.gameState.lastLevelObjects;
        if (objs == null) return;
        for (int[] o : objs) {
            int px = o[GameState.LO_PIX_X];
            int py = o[GameState.LO_PIX_Y];
            int sx = px - vpPixX;
            int sy = py - vpPixY;
            if (sx < -TILE_PX || sx >= DiggerGame.STAGE_W + TILE_PX) continue;
            if (sy < -TILE_PX || sy >= DiggerGame.STAGE_H + TILE_PX) continue;
            int sprite = o[GameState.LO_SPRITE];
            if (sprite < 0) continue;
            game.blit.blitSLT(texSprites, sprite, sx, sy);
        }
    }

    private void renderBanner() {
        // Banner: end.png tile [04] at pixel (208,232) size 304×24, drawn at (8,208).
        game.blit.blitRegion(texEnd, 208, 232, 304, 24, 8, 208);
        game.blit.setFontColor(game.blit.fontLittle, 0f, 0f, 0.25f, 1f);
        game.blit.printC(game.blit.fontLittle, 160f, 215f, "MAP POST MORTEM");
        game.blit.resetFontColor(game.blit.fontLittle);
    }

    private void advance() {
        transition(() -> {
            game.gameState.selectedLevel = null;
            if (game.gameState.bankBalance >= GameState.ZOGS_TO_WIN) {
                int raceId = game.gameState.selectedRace != null ? game.gameState.selectedRace : 0;
                game.screenManager.replace(new EndingScreen(game, raceId));
                return;
            }
            int completed = game.gameState.levelsCompleted.size();
            int total     = com.mhatxotic.diggers.data.LevelInfo.LEVELS.length;
            if (completed >= total) {
                game.screenManager.replace(new FailScreen(game));
            } else {
                game.screenManager.replace(new LobbyScreen(game));
            }
        });
    }

    private void transition(Runnable then) {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderPost, then::run, true);
    }

    @Override
    public void hide() {
        super.hide();
        // Terrain/sprite textures are AssetManager-owned (refcount > 0 from
        // other screens); no manual dispose needed here.
    }

    @Override
    public void dispose() {
        // Nothing PostScreen-owned to dispose: all textures live in AssetManager.
    }
}
