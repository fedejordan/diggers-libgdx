package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.data.ObjectData;
import com.mhatxotic.diggers.data.ShopData;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.game.EconomySystem;
import com.mhatxotic.diggers.game.GameObject;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Item shop screen. Port of shop.lua.
 *
 * Has two phases:
 *   CLOSED — initial state, player clicks the open-shop button (or presses
 *            SPACE) to enter OPEN mode.
 *   OPEN   — shows current item with name/price/description, with prev/next
 *            arrows to cycle through ShopData.ITEMS, and a purchase button.
 *
 * As with BankScreen, the screen runs in two modes:
 *   • Embedded: called from GameScreen with active digger + economy.
 *     Purchases mutate the digger's inventory and the player's Zogs.
 *   • Standalone: opened from LobbyScreen with no references; UI works
 *     but purchase button shows "NO GAME IN PROGRESS".
 *
 * Hotspot rectangles (Lua x,y,w,h → x1,y1,x2,y2):
 *   Open shop   (94,130,153,206)
 *   Prev item   (31,59,47,74)
 *   Next item   (110,59,126,74)
 *   Purchase    (197,88,261,152)
 *   Left strip  (0,0,8,240) → goBack
 */
public class ShopScreen extends BaseScreen {

    private enum State    { LOADING, FADING_IN, IDLE, FADING_OUT }
    private enum Mode     { CLOSED, OPEN }

    /** Purchase result messages keyed by EconomySystem.buyItem return code. */
    private static final String[] BUY_RESULT_MSG = {
        "",
        "I AM SOLD OUT OF ZOGS!",  // 1
        "YOU HAVE TOO MUCH STUFF!",// 2
        "OUT OF STOCK!",           // 3
        "SOLD TO YOU NOW!",        // 4
    };

    private static final int SPEECH_DURATION = 120;

    // ── References (mode-dependent) ─────────────────────────────────────────
    private final GameScreen    callerGameScreen;
    private final GameObject    activeDigger;
    private final EconomySystem economy;

    // ── Runtime state ───────────────────────────────────────────────────────
    private State   state = State.LOADING;
    private Mode    mode  = Mode.CLOSED;
    private Texture texShop;
    private Texture texSprites;
    private int     ticks = 0;
    private int     itemIdx = 0;
    private int     holoAnim = 13;
    private int     holoAnimMod = 1;
    private String  speechMsg = null;
    private int     speechTicks = 0;

    public ShopScreen(DiggerGame game) {
        this(game, null, null, null);
    }

    public ShopScreen(DiggerGame game,
                      GameScreen callerGameScreen,
                      GameObject activeDigger,
                      EconomySystem economy) {
        super(game);
        this.callerGameScreen = callerGameScreen;
        this.activeDigger     = activeDigger;
        this.economy          = economy;
    }

    @Override
    public void show() {
        state = State.LOADING;
        ticks = 0;
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{
                AssetDescriptors.SHOP, AssetDescriptors.MUS_SHOP
            },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texShop    = game.assetLoader.get(AssetDescriptors.SHOP);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        Music music = game.assetLoader.get(AssetDescriptors.MUS_SHOP);
        game.audioManager.playMusic(music);
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderShop, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // Full-canvas fallback (port of shop.lua {0,0,0,240,3}). Disabled on
        // touch — stray fingers shouldn't fire BACK; letterbox handles it.
        if (!touch) {
            hm.add(5, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H,
                btn -> goBack(), null, "BACK (ESC)");
        }
        if (mode == Mode.CLOSED) {
            hm.add(1, 94, 130, 153, 206, btn -> goOpen(), null, "OPEN SHOP (SPACE)");
        } else {
            hm.add(2,  31, 59,  47, 74, btn -> adjustItem(-1), null, "PREVIOUS ITEM");
            hm.add(3, 110, 59, 126, 74, btn -> adjustItem(+1), null, "NEXT ITEM");
            hm.add(4, 197, 88, 261, 152, btn -> goBuy(),       null, "PURCHASE");
        }
        hm.add(6, 280, 0, 312, 24, btn -> goBank(), null, "GO TO BANK (B)");

        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            game.menuLetterbox.addButton("BACK", this::goBack);
            game.menuLetterbox.addButton("BANK", this::goBank);
            if (mode == Mode.CLOSED) {
                game.menuLetterbox.addButton("OPEN", this::goOpen);
            } else {
                game.menuLetterbox.addButton("BUY", this::goBuy);
            }
            game.menuLetterbox.setActive(true);
        }
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        ticks++;

        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) { goBack(); return; }
        if (Gdx.input.isKeyJustPressed(Input.Keys.B))      { goBank(); return; }
        if (mode == Mode.CLOSED) {
            if (Gdx.input.isKeyJustPressed(Input.Keys.SPACE)
             || Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) goOpen();
        } else {
            if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT))  adjustItem(-1);
            if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)) adjustItem(+1);
            if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
             || Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) goBuy();
        }

        // Holo emitter animation (Lua: every 4 ticks).
        if (ticks % 4 == 0) {
            holoAnim += holoAnimMod;
            if (holoAnim >= 19)      holoAnimMod = -1;
            else if (holoAnim <= 15) holoAnimMod =  1;
        }
        if (speechTicks > 0) speechTicks--;
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderShop();
        }
    }

    private void renderShop() {
        if (texShop == null || texSprites == null) return;
        // Background scene (tile [20] = 304×200 at 8,8)
        game.blit.blitRegion(texShop, 208, 312, 304, 200, 8, 8);
        // Floor lights (tiles [28-30] cycle every 10 ticks)
        int floorSrcX = 345 + ((ticks / 10) % 3) * 56;
        game.blit.blitRegion(texShop, floorSrcX, 282, 55, 28, 9, 174);

        if (mode == Mode.OPEN) renderOpenOverlay();

        renderSpeech();

        // Top-right hint that "B" jumps to the bank.
        game.blit.setFontColor(game.blit.fontTiny, 1f, 0.9f, 0f, 1f);
        game.blit.print(game.blit.fontTiny, 284f, 10f, "B>BANK");
        game.blit.resetFontColor(game.blit.fontTiny);

        game.blit.renderShadow(texSprites, 8, 8, 312, 208);
    }

    /** Render the holographic product preview + name/price/desc overlay. */
    private void renderOpenOverlay() {
        if (itemIdx < 0 || itemIdx >= ShopData.ITEMS.length) return;
        int typeId = ShopData.ITEMS[itemIdx];
        ObjectData.Def def = ObjectData.get(typeId);
        if (def == null) return;

        // Holographic product display (tiles [0..12]) at (197,88)
        int holoTile = itemIdx;  // 0..12
        blitShopTile(holoTile, 197, 88);
        // Holo emitter animation (tiles [13..19]) at (197,88)
        blitShopTile(holoAnim, 197, 88);
        // Holo emitter light (tile [27]) at (200,168)
        blitShopTile(27, 200, 168);
        // Product info background (tile [26]) at (16,16)
        blitShopTile(26, 16, 16);

        // Item name (green)
        game.blit.setFontColor(game.blit.fontLittle, 0.5f, 1f, 0.5f, 1f);
        game.blit.printC(game.blit.fontLittle, 80f, 31f, def.name);
        game.blit.resetFontColor(game.blit.fontLittle);
        // Price + carryable count (yellow)
        String priceStr = "$" + def.value;
        if (activeDigger != null && def.weight > 0) {
            int capacity = (activeDigger.strength - activeDigger.inventoryWeight)
                         / def.weight;
            priceStr += " (" + Math.max(0, capacity) + ")";
        }
        game.blit.setFontColor(game.blit.fontLittle, 1f, 1f, 0f, 1f);
        game.blit.printC(game.blit.fontLittle, 80f, 63f, priceStr);
        game.blit.resetFontColor(game.blit.fontLittle);
        // Description (olive)
        if (def.desc != null) {
            game.blit.setFontColor(game.blit.fontTiny, 0.5f, 0.75f, 0f, 1f);
            game.blit.printC(game.blit.fontTiny, 80f, 43f, def.desc);
            game.blit.resetFontColor(game.blit.fontTiny);
        }
    }

    private void renderSpeech() {
        if (speechTicks <= 0 || speechMsg == null) return;
        // Shopkeeper talking frames (tiles [22..25]) at (112, 127) — 4 frames
        int talkTile = 22 + ((ticks / 10) % 4);
        blitShopTile(talkTile, 112, 127);
        // Speech bubble (tile [21]) at (0, 160)
        blitShopTile(21, 0, 160);
        game.blit.setFontColor(game.blit.fontTiny, 0f, 0f, 0.25f, 1f);
        game.blit.printC(game.blit.fontTiny, 56f, 167f, speechMsg);
        game.blit.resetFontColor(game.blit.fontTiny);
    }

    /**
     * Tiles are documented in {@link ShopScreen} class javadoc, but shop.png
     * is loaded as a single Texture; we resolve tile IDs via raw rect data
     * from the asset spec. For now, since {@code blitSLT} works against a
     * 16-pixel grid not the shop.png custom layout, we fall back to known
     * regions for the tile IDs we actually use.
     */
    private void blitShopTile(int tileId, float x, float y) {
        int[] r = SHOP_TILE_RECTS[tileId];
        if (r == null) return;
        game.blit.blitRegion(texShop, r[0], r[1], r[2], r[3], x, y);
    }

    /**
     * Source rects (srcX, srcY, w, h) per shop tile id. Layout from asset.lua
     * shop entry (T=10 custom grid). Texture is 512×512.
     */
    private static final int[][] SHOP_TILE_RECTS = new int[57][];
    static {
        // [0..6]  row 0: 7 holo product previews, 65×65 each at y=0
        // [7..12] row 1 partial: 6 holo product previews at y=66
        // [13..19] row 2: 7 holo emitter anim frames at y=132
        // Lua spec: stride 66, but tile size 65.
        for (int i = 0; i < 7;  i++) SHOP_TILE_RECTS[i]      = new int[]{ i * 66, 0,   65, 65 };
        for (int i = 0; i < 6;  i++) SHOP_TILE_RECTS[7 + i]  = new int[]{ i * 66, 66,  65, 65 };
        for (int i = 0; i < 7;  i++) SHOP_TILE_RECTS[13 + i] = new int[]{ i * 66, 132, 65, 65 };
        SHOP_TILE_RECTS[20] = new int[]{ 208, 312, 304, 200 };
        SHOP_TILE_RECTS[21] = new int[]{   0, 418, 112,  23 };
        // [22..25] shopkeeper talking, 48×48 with stride 49
        SHOP_TILE_RECTS[22] = new int[]{   0, 264, 48, 48 };
        SHOP_TILE_RECTS[23] = new int[]{  49, 264, 48, 48 };
        SHOP_TILE_RECTS[24] = new int[]{  98, 264, 48, 48 };
        SHOP_TILE_RECTS[25] = new int[]{ 147, 264, 48, 48 };
        SHOP_TILE_RECTS[26] = new int[]{   0, 442, 128, 70 };
        SHOP_TILE_RECTS[27] = new int[]{ 196, 264,  54, 39 };
        // Floor lights [28..30] — drawn inline via direct blitRegion
    }

    // ── Actions ─────────────────────────────────────────────────────────────

    private void goOpen() {
        if (state != State.IDLE || mode == Mode.OPEN) return;
        mode = Mode.OPEN;
        itemIdx = 0;
        holoAnim = 13;
        holoAnimMod = 1;
        registerHotspots();
    }

    private void adjustItem(int delta) {
        if (state != State.IDLE || mode != Mode.OPEN) return;
        int n = ShopData.ITEMS.length;
        itemIdx = ((itemIdx + delta) % n + n) % n;
        holoAnim = 13;
        holoAnimMod = 1;
    }

    private void goBuy() {
        if (state != State.IDLE || mode != Mode.OPEN) return;
        if (economy == null || activeDigger == null) {
            setSpeech("NO GAME IN PROGRESS");
            return;
        }
        int typeId = ShopData.ITEMS[itemIdx];
        int code   = economy.buyItem(activeDigger, typeId);
        if (code >= 1 && code < BUY_RESULT_MSG.length) {
            setSpeech(BUY_RESULT_MSG[code]);
        }
    }

    private void setSpeech(String msg) {
        speechMsg   = msg;
        speechTicks = SPEECH_DURATION;
        Gdx.app.log("ShopScreen", msg);
    }

    /**
     * Cross-nav to the Bank, carrying the same caller / active digger /
     * economy so the player can sell without re-entering the trade centre.
     */
    private void goBank() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderShop,
            () -> game.screenManager.replace(
                new BankScreen(game, callerGameScreen, activeDigger, economy)));
    }

    private void goBack() {
        transition(() -> {
            if (callerGameScreen != null) {
                game.screenManager.replace(callerGameScreen);
            } else {
                game.screenManager.replace(new LobbyScreen(game));
            }
        });
    }

    private void transition(Runnable then) {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderShop, then::run);
    }

    @Override
    public void dispose() {}
}
