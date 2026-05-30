package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.data.TileData;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.game.GameObject;
import com.mhatxotic.diggers.game.LevelData;
import com.mhatxotic.diggers.game.LevelLoader;
import com.mhatxotic.diggers.input.HotspotManager;

import java.util.List;

/**
 * In-game minimap overlay. Port of tntmap.lua.
 *
 * Shows tntmap.png UI frame with a dynamically generated 128×128 pixel terrain
 * map. Each page covers half the level (128×64 tiles), each tile rendered as a
 * 1×2 pixel block giving 128×128 total.
 *
 * Tile colours:
 *   Clear  (id=0, no flags) → sky-blue  0x87FACEFF
 *   Water  (W flag)         → green     0x00FF00FF
 *   Indestructible (I flag) → grey      0x7F7F70FF
 *   Solid  (F flag)         → dark-blue 0x001A7FFF
 *   Other                   → black     0x000000FF
 *   Objects (any)           → white     0xFFFFFFFF
 *
 * Two pages (upper/lower half), scrolled by UP/DOWN keys.
 */
public class TNTMapScreen extends BaseScreen {

    // Minimap pixmap is 128×128 (one column per level tile), but it's blitted
    // stretched to 256×128 at (32, 44) to match the Lua layout (tntmap.lua L82:
    // BlitSLTWH(texTerrain, iTerrainPage, 32, 44, 256, 128)).
    private static final float MAP_X = 32f;
    private static final float MAP_Y = 44f;
    private static final float MAP_W = 256f;
    private static final float MAP_H = 128f;

    private static final int LEVEL_W = LevelLoader.LEVEL_W;  // 128
    private static final int ROWS_PER_PAGE = LevelLoader.LEVEL_H / 2; // 64

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private State       state = State.LOADING;
    private Texture     texMap;
    private Texture     texSprites;
    private int         page  = 0;
    private Texture     minimapTex;

    /** GameScreen to resume on exit. Null = fall back to LobbyScreen. */
    private final GameScreen callerGameScreen;

    public TNTMapScreen(DiggerGame game) {
        this(game, null);
    }

    public TNTMapScreen(DiggerGame game, GameScreen callerGameScreen) {
        super(game);
        this.callerGameScreen = callerGameScreen;
    }

    @Override
    public void show() {
        state = State.LOADING;
        page  = 0;
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.TNT_MAP },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texMap     = game.assetLoader.get(AssetDescriptors.TNT_MAP);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        buildMinimap();
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderMap, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    /** Build a 128×128 Pixmap for the current page from live tile + object data. */
    private void buildMinimap() {
        if (minimapTex != null) { minimapTex.dispose(); minimapTex = null; }

        LevelData lvl = callerGameScreen != null ? callerGameScreen.getLevelData() : null;
        Pixmap pm = new Pixmap(128, 128, Pixmap.Format.RGBA8888);
        pm.setBlending(Pixmap.Blending.None);

        int rowStart = page * ROWS_PER_PAGE;

        for (int row = 0; row < ROWS_PER_PAGE; row++) {
            int tileY = rowStart + row;
            int pixY  = row * 2;  // each tile row → 2 pixel rows
            for (int col = 0; col < LEVEL_W; col++) {
                int color = tileColor(lvl, col, tileY);
                pm.drawPixel(col, pixY,     color);
                pm.drawPixel(col, pixY + 1, color);
            }
        }

        // Overlay live object positions. Diggers white, gems colour-coded
        // by type (debugging aid), other objects dim grey.
        if (callerGameScreen != null) {
            List<GameObject> objs = callerGameScreen.getGameObjects();
            for (int i = 0; i < objs.size(); i++) {
                GameObject obj = objs.get(i);
                if (obj.carriedBy != null) continue;   // skip inventory items
                int ox = obj.tileX;
                int oy = obj.tileY - rowStart;
                if (ox < 0 || ox >= 128 || oy < 0 || oy >= ROWS_PER_PAGE) continue;
                int color = objectColor(obj);
                pm.drawPixel(ox, oy * 2, color);
                // Make gems extra-visible: also paint the cell below.
                if (isGem(obj.typeId)) pm.drawPixel(ox, oy * 2 + 1, color);
            }
        }

        minimapTex = new Texture(pm);
        pm.dispose();
    }

    private static int tileColor(LevelData lvl, int x, int y) {
        if (lvl == null) return 0x000000FF;
        short id = lvl.getTile(x, y);
        if (id == 0)                          return 0x87FACEFF; // clear/sky
        if (TileData.isWater(id))             return 0x00FF00FF; // water
        if (TileData.isIndestructible(id))    return 0x7F7F70FF; // grey
        if (TileData.isFirm(id))              return 0x001A7FFF; // dark blue
        return 0x000000FF;                                        // other
    }

    /** Returns true if the typeId is a sellable gem treasure. */
    private static boolean isGem(int typeId) {
        return typeId == com.mhatxotic.diggers.data.Typ.JENNITE
            || typeId == com.mhatxotic.diggers.data.Typ.DIAMOND
            || typeId == com.mhatxotic.diggers.data.Typ.GOLD
            || typeId == com.mhatxotic.diggers.data.Typ.EMERALD
            || typeId == com.mhatxotic.diggers.data.Typ.RUBY;
    }

    /** Minimap colour by object type — diggers white, gems by type. */
    private static int objectColor(GameObject obj) {
        switch (obj.typeId) {
            // Diggers
            case com.mhatxotic.diggers.data.Typ.FTARG:
            case com.mhatxotic.diggers.data.Typ.HABBISH:
            case com.mhatxotic.diggers.data.Typ.GRABLIN:
            case com.mhatxotic.diggers.data.Typ.QUARRIOR:
                return 0xFFFFFFFF;
            // Gems (debug aid — each type its iconic colour)
            case com.mhatxotic.diggers.data.Typ.JENNITE: return 0x00FFFFFF; // cyan
            case com.mhatxotic.diggers.data.Typ.DIAMOND: return 0xCCEEFFFF; // pale blue
            case com.mhatxotic.diggers.data.Typ.GOLD:    return 0xFFD700FF; // gold
            case com.mhatxotic.diggers.data.Typ.EMERALD: return 0x00FF66FF; // emerald
            case com.mhatxotic.diggers.data.Typ.RUBY:    return 0xFF0044FF; // ruby
            default:                                     return 0x7F7F7FFF; // grey
        }
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        hm.add(1, 140, 179, 157, 196, btn -> goUp());
        hm.add(2, 162, 179, 179, 196, btn -> goDown());
        hm.add(3, 8,   8,   312, 208, btn -> {});
        hm.add(4, 0,   0,   DiggerGame.STAGE_W, DiggerGame.STAGE_H, btn -> goExit());
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) goExit();
        if (Gdx.input.isKeyJustPressed(Input.Keys.UP))     goUp();
        if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN))   goDown();
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderMap();
        }
    }

    private void renderMap() {
        game.blit.blitLT(texMap, 8f, 8f);
        if (minimapTex != null) {
            game.blit.blitRegionScaled(minimapTex, 0, 0,
                minimapTex.getWidth(), minimapTex.getHeight(),
                MAP_X, MAP_Y, MAP_W, MAP_H);
        }
        // Disabled-page overlay: red 50% over the button for the page you're
        // already on. Port of tntmap.lua L86 (BlitSLTWH(texSpr, 1022, ...)).
        float fadeX = (page == 0) ? 140f : 162f;
        game.blit.setColor(1f, 0f, 0f, 0.5f);
        game.blit.blitSLTWH(texSprites, 1022, fadeX, 179f, 17f, 17f);
        game.blit.resetColor();
        game.blit.renderShadow(texSprites, 8f, 8f, 312f, 208f);
        game.blit.setFontColor(game.blit.fontTiny, 0.8f, 0.8f, 0.8f, 1f);
        game.blit.printC(game.blit.fontTiny, 160f, 215f, page == 0 ? "UPPER HALF" : "LOWER HALF");
        game.blit.resetFontColor(game.blit.fontTiny);
    }

    private void goUp() {
        if (page != 0) { page = 0; buildMinimap(); }
    }

    private void goDown() {
        if (page != 1) { page = 1; buildMinimap(); }
    }

    private void goExit() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderMap, () -> {
            if (callerGameScreen != null) {
                game.screenManager.replace(callerGameScreen);
            } else {
                game.screenManager.replace(new LobbyScreen(game));
            }
        }, true);
    }

    @Override
    public void hide() {
        // libGDX's Game.setScreen only calls hide(), never dispose() — so
        // we drop the GPU minimap here to avoid VRAM leaks on long sessions.
        super.hide();
        if (minimapTex != null) { minimapTex.dispose(); minimapTex = null; }
    }

    @Override
    public void dispose() {
        if (minimapTex != null) { minimapTex.dispose(); minimapTex = null; }
    }
}
