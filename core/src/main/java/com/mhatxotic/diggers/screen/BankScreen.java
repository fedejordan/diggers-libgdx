package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.data.ObjectData;
import com.mhatxotic.diggers.data.Typ;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.game.EconomySystem;
import com.mhatxotic.diggers.game.GameObject;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Zargon bank screen. Port of bank.lua.
 *
 * The screen exposes three banker slots, one per gem type currently
 * available in the {@link EconomySystem} rotation. Click on the gem row
 * (lower hotspot) to sell every matching item in the active digger's
 * inventory. JENNITE (universal) is always sold first if any is held.
 * Click on the small price chip (upper hotspot) to ask the banker for
 * the current price.
 *
 * BankScreen can run in two modes:
 *   • Embedded: opened from {@link GameScreen} via right-click on a
 *     trade-centre object. Receives the GameScreen and an "active
 *     digger" so it can mutate inventory + money.
 *   • Standalone: opened from {@link LobbyScreen} as a stub when no
 *     game is in progress (just shows the UI).
 *
 * Hotspot rectangles (Lua x,y,w,h → x1,y1,x2,y2):
 *   Sell 1 (25,113,87,183)  | Sell 2 (129,95,191,184)  | Sell 3 (234,97,295,184)
 *   Price 1 (40,24,73,41)   | Price 2 (144,24,177,41)  | Price 3 (248,24,281,41)
 *   Left strip (0,0,8,240)  → goBack
 *
 * Music: MUS_BANK
 */
public class BankScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private static final int[][] SELL_HOTSPOTS = {
        { 25, 113,  87, 183},
        {129,  95, 191, 184},
        {234,  97, 295, 184},
    };
    private static final int[][] PRICE_HOTSPOTS = {
        { 40, 24,  73, 41},
        {144, 24, 177, 41},
        {248, 24, 281, 41},
    };

    /** GemX, GemY in screen coords (Lua aBankerStaticData[i][1..2]). */
    private static final float[][] GEM_POS = {
        { 49f, 21f},
        {153f, 21f},
        {257f, 21f},
    };

    /** Speech bubble position per banker (Lua aBankerStaticData[i][3][3..4]). */
    private static final float[][] BUBBLE_POS = {
        {  0f, 62f},
        {104f, 62f},
        {208f, 62f},
    };

    /** Speech text position per banker (Lua aBankerStaticData[i][3][5..6]). */
    private static final float[][] TEXT_POS = {
        { 56f, 69f},
        {160f, 69f},
        {264f, 69f},
    };

    /** How long a speech message stays on screen (60 ticks ≈ 1 s). */
    private static final int SPEECH_DURATION = 60;

    // ── References (mode-dependent) ─────────────────────────────────────────
    /** GameScreen to resume on exit, or null = lobby fallback. */
    private final GameScreen   callerGameScreen;
    /** Active digger used for sell operations, or null = read-only stub. */
    private final GameObject   activeDigger;
    /** Live economy system used to read gem rotation, or null = lobby stub. */
    private final EconomySystem economy;

    // ── Runtime state ───────────────────────────────────────────────────────
    private State   state = State.LOADING;
    private Texture texBank;
    private Texture texSprites;

    /** Speech bubble (one at a time, like Lua). −1 when no banker speaking. */
    private int     speechBankerId = -1;
    private String  speechMsg      = null;
    private int     speechTicks    = 0;
    /** Has the banker already said "YOU'VE WON"? Latched so it only fires once. */
    private boolean wonSpeechShown = false;

    public BankScreen(DiggerGame game) {
        this(game, null, null, null);
    }

    public BankScreen(DiggerGame game,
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
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{
                AssetDescriptors.BANK, AssetDescriptors.MUS_BANK
            },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texBank    = game.assetLoader.get(AssetDescriptors.BANK);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        Music music = game.assetLoader.get(AssetDescriptors.MUS_BANK);
        game.audioManager.playMusic(music);
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderBank, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // Full-canvas fallback (port of bank.lua {0,0,0,240,3}). Disabled on
        // touch — a stray finger anywhere shouldn't fire BACK; the letterbox
        // BACK chip handles that explicitly.
        if (!touch) {
            hm.add(7, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H,
                btn -> goBack(), null, "BACK (ESC)");
        }
        for (int i = 0; i < 3; i++) {
            final int idx = i;
            int[] s = SELL_HOTSPOTS[i];
            int[] p = PRICE_HOTSPOTS[i];
            hm.add(i + 1, s[0], s[1], s[2], s[3],
                btn -> sell(idx), null, "SELL");
            hm.add(i + 4, p[0], p[1], p[2], p[3],
                btn -> checkPrice(idx), null, "PRICE");
        }
        // Top-right SHOP nav strip — same active-digger session continues at ShopScreen.
        hm.add(8, 280, 0, 312, 24, btn -> goShop(), null, "GO TO SHOP (S)");

        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            game.menuLetterbox.addButton("BACK", this::goBack);
            game.menuLetterbox.addButton("SHOP", this::goShop);
            game.menuLetterbox.setActive(true);
        }
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) { goBack(); return; }
        // Number-key shortcuts for sell (8/9/0 in Lua, but 1/2/3 here for ease).
        if      (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) sell(0);
        else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) sell(1);
        else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_3)) sell(2);
        if (Gdx.input.isKeyJustPressed(Input.Keys.S)) goShop();
        if (speechTicks > 0) speechTicks--;
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderBank();
        }
    }

    private void renderBank() {
        // Background scene
        game.blit.blitRegion(texBank, 0, 0, 304, 200, 8, 8);

        // Gem icons for the three active gems (skip if no economy linked)
        int[] gems = (economy != null) ? economy.getGemsAvailable() : null;
        for (int i = 0; i < 3; i++) {
            if (gems != null) drawGemIcon(gems[i], GEM_POS[i][0], GEM_POS[i][1]);
        }

        // Speech bubble + message (one at a time, like Lua)
        if (speechBankerId >= 0 && speechTicks > 0 && speechMsg != null) {
            // tile [01] = (0,200,112,23) Banker speech bubble
            game.blit.blitRegion(texBank, 0, 200, 112, 23,
                BUBBLE_POS[speechBankerId][0], BUBBLE_POS[speechBankerId][1]);
            game.blit.setFontColor(game.blit.fontTiny, 0f, 0f, 0.25f, 1f);
            game.blit.printC(game.blit.fontTiny,
                TEXT_POS[speechBankerId][0], TEXT_POS[speechBankerId][1], speechMsg);
            game.blit.resetFontColor(game.blit.fontTiny);
        }

        // Small top-right hint that "S" jumps to the shop.
        game.blit.setFontColor(game.blit.fontTiny, 1f, 0.9f, 0f, 1f);
        game.blit.print(game.blit.fontTiny, 284f, 10f, "S>SHOP");
        game.blit.resetFontColor(game.blit.fontTiny);

        game.blit.renderShadow(texSprites, 8, 8, 312, 208);
    }

    private void drawGemIcon(int typeId, float x, float y) {
        ObjectData.Def def = ObjectData.get(typeId);
        if (def == null) return;
        ObjectData.ActData stop = def.actData(com.mhatxotic.diggers.data.Act.STOP);
        if (stop == null) return;
        int[] frames = stop.framesFor(com.mhatxotic.diggers.data.Dir.NONE);
        if (frames == null) return;
        game.blit.blitSLT(texSprites, frames[0], x, y);
    }

    // ── Actions ─────────────────────────────────────────────────────────────

    /** Sell every inventory item of the banker's gem type (with JENNITE first). */
    private void sell(int bankerIdx) {
        if (state != State.IDLE) return;
        if (economy == null || activeDigger == null) {
            // Standalone stub: just show a hint message.
            setSpeech(bankerIdx, "NO GAME IN PROGRESS");
            return;
        }
        int[] gems = economy.getGemsAvailable();
        if (bankerIdx >= gems.length) return;
        int gemType = gems[bankerIdx];

        int sold;
        String soldName;
        // Try JENNITE first (universally accepted).
        sold = sellSpecifiedItems(activeDigger, Typ.JENNITE);
        if (sold > 0) {
            soldName = nameOf(Typ.JENNITE);
        } else {
            sold = sellSpecifiedItems(activeDigger, gemType);
            soldName = (sold > 0) ? nameOf(gemType) : null;
        }
        if (soldName != null) {
            // Win-condition check (port of HasBeatenGame in bank.lua:124).
            // If this sale just pushed the player past the win limit, the
            // banker celebrates instead of just saying "X SOLD" — but only
            // the first time per session.
            if (!wonSpeechShown && activeDigger.parent != null
                    && economy.haveZogsToWin(activeDigger.parent)) {
                setSpeech(bankerIdx, "YOU'VE WON THIS ZONE!");
                wonSpeechShown = true;
            } else {
                setSpeech(bankerIdx, soldName + " SOLD");
            }
        } else {
            setSpeech(bankerIdx, "YOU HAVE NONE OF THESE!");
        }
    }

    private void checkPrice(int bankerIdx) {
        if (state != State.IDLE) return;
        if (economy == null) {
            setSpeech(bankerIdx, "NO GAME IN PROGRESS");
            return;
        }
        int[] gems = economy.getGemsAvailable();
        if (bankerIdx >= gems.length) return;
        int gemType = gems[bankerIdx];
        ObjectData.Def def = ObjectData.get(gemType);
        if (def == null) return;
        int price = def.value / 2;
        setSpeech(bankerIdx, def.name + " FETCHES $" + price);
    }

    private void setSpeech(int bankerIdx, String msg) {
        speechBankerId = bankerIdx;
        speechMsg      = msg;
        speechTicks    = SPEECH_DURATION;
        Gdx.app.log("BankScreen", "Banker " + bankerIdx + ": " + msg);
    }

    private String nameOf(int typeId) {
        ObjectData.Def def = ObjectData.get(typeId);
        return def != null ? def.name : "ITEM";
    }

    /**
     * Sell every item of `typeId` in {@code owner}'s inventory. Iterates over
     * a snapshot to avoid concurrent-modification on EconomySystem.sellItem.
     * Returns the number of items sold.
     */
    private int sellSpecifiedItems(GameObject owner, int typeId) {
        if (owner == null || economy == null) return 0;
        long ticks = (callerGameScreen != null) ? callerGameScreen.getGameTicks() : 0L;
        java.util.List<GameObject> snapshot =
            new java.util.ArrayList<>(owner.inventory);
        int sold = 0;
        for (GameObject item : snapshot) {
            if (item.typeId != typeId) continue;
            if (economy.sellItem(owner, item, ticks)) sold++;
        }
        return sold;
    }

    // ── Navigation ──────────────────────────────────────────────────────────

    /**
     * Cross-nav to the Shop, carrying the same caller / active digger /
     * economy so the player can buy without re-entering the trade centre.
     */
    private void goShop() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderBank,
            () -> game.screenManager.replace(
                new ShopScreen(game, callerGameScreen, activeDigger, economy)));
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
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderBank, then::run);
    }

    @Override
    public void dispose() {}
}
