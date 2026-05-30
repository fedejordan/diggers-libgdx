package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Controller screen — pre-game navigation hub. Port of cntrl.lua.
 *
 * cntrl.png tile layout (asset.lua T=10):
 *   [0]  (  0,  0,304,200) Background (controller 1/4 + fish 1/5 baked in)
 *   [1]  (164,200,156, 23) Speech bubble
 *   [2..4]  Controller talking frames 2-4
 *   [5..8]  Fish swimming frames 2-5
 *   [9]  (311,  0, 45, 40) Map flash 2/2
 *   [10] (356,  0, 20, 44) Race flash 2/2
 *   [11] ( 90,200, 74, 31) Book flash 2/2
 *   [12] (  0,200, 90, 26) File flash 2/2
 *
 * Hotspots (from cntrl.lua):
 *   Map  (9,9,48,52)     → MapScreen  — key Z
 *   Book (9,176,67,31)   → BookScreen — key B (stub)
 *   File (76,182,87,25)  → FileScreen — key F
 *   Race (243,160,18,44) → RaceScreen — key R (new game only)
 *   Left edge (0,0,8,240)→ LobbyScreen — key ESC
 */
public class CntrlScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private static final int[][] CNTRL = {
        {  0,   0, 304, 200}, // [0]  background
        {164, 200, 156,  23}, // [1]  speech bubble
        {376,   0, 136,  82}, // [2]  talking 2/4
        {376,  82, 136,  82}, // [3]  talking 3/4
        {376, 164, 136,  82}, // [4]  talking 4/4
        {304,  44,  28,  18}, // [5]  fish 2/5
        {332,  44,  28,  18}, // [6]  fish 3/5
        {304,  62,  28,  18}, // [7]  fish 4/5
        {332,  62,  28,  18}, // [8]  fish 5/5
        {311,   0,  45,  40}, // [9]  map flash 2/2
        {356,   0,  20,  44}, // [10] race flash 2/2
        { 90, 200,  74,  31}, // [11] book flash 2/2
        {  0, 200,  90,  26}, // [12] file flash 2/2
    };

    private State   state = State.LOADING;
    private Texture texCon;
    private Texture texZmtc;
    private Texture texSprites;
    private int     ticks = 0;

    // Speech bubble cycling. Port of cntrl.lua aSpeechList / iSpeechIndex /
    // iSpeechTimer. Each message shows for 300 ticks; messages are spaced
    // 900 ticks apart starting at tick 60 (Lua: iSpeechListCount starts at 60).
    private static final int SPEECH_DURATION = 300;
    private static final int SPEECH_SPACING  = 900;
    private static final int SPEECH_FIRST    = 60;
    private String[] speechList   = new String[0];
    private int      speechIndex  = 0;
    private int      speechTimer  = 0;
    private String   speechMsg    = null;

    public CntrlScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{
                AssetDescriptors.CNTRL,
                AssetDescriptors.ZMTC
            },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        texCon     = game.assetLoader.get(AssetDescriptors.CNTRL);
        texZmtc    = game.assetLoader.get(AssetDescriptors.ZMTC);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        buildSpeechList();
        Gdx.app.log("CntrlScreen",
            "Loaded. newGame=" + game.gameState.newGame
            + ", selectedRace=" + game.gameState.selectedRace
            + ", selectedLevel=" + game.gameState.selectedLevel);
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderCntrl, () -> {
            state = State.IDLE;
            registerHotspots();
            Gdx.app.log("CntrlScreen", "IDLE — hotspots registered");
        }, true);
        state = State.FADING_IN;
    }

    /**
     * Build the speech list based on game state. Port of cntrl.lua
     * AddSpeechItem block at OnAssetsLoaded (~line 130-180).
     */
    private void buildSpeechList() {
        java.util.List<String> list = new java.util.ArrayList<>(4);
        if (!game.gameState.newGame) {
            if (game.gameState.selectedLevel == null) {
                list.add("WELCOME BACK, MASTER MINER");
                list.add("PLEASE PICK YOUR NEXT ZONE");
            } else {
                list.add("NOW YOU'RE DONE, BE GONE");
            }
            list.add("RECORDED YOUR PROGRESS?");
            list.add("WHAT!? YOU'RE STILL HERE?");
        } else {
            if (game.gameState.selectedRace == null) {
                if (game.gameState.selectedLevel == null) {
                    list.add("WELCOME, MASTER MINER");
                    list.add("YOU'LL NEED TO PICK DIGGERS");
                    list.add("YOU'LL WANT TO PICK A ZONE");
                } else {
                    list.add("NOW YOU MUST PICK DIGGERS");
                }
                list.add("PAST RECORDS ARE HERE");
            } else if (game.gameState.selectedLevel == null) {
                list.add("NOW YOU NEED A ZONE");
                list.add("PAST RECORDS ARE HERE");
            } else {
                list.add("READY TO MINE, MASTER MINER");
            }
        }
        speechList  = list.toArray(new String[0]);
        speechIndex = 0;
        speechTimer = 0;
        speechMsg   = null;
    }

    private void tickSpeech() {
        if (speechList.length == 0) return;
        // Each message slot is SPEECH_SPACING ticks long; the message appears
        // at offset SPEECH_FIRST within each slot and stays for SPEECH_DURATION.
        int slotLen  = SPEECH_SPACING;
        int cycleLen = speechList.length * slotLen;
        int t = speechIndex % cycleLen;
        int slot      = t / slotLen;
        int slotOff   = t % slotLen;
        if (slotOff == SPEECH_FIRST) {
            speechMsg   = speechList[slot];
            speechTimer = SPEECH_DURATION;
        }
        if (speechTimer > 0) speechTimer--;
        speechIndex++;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // Full-canvas fallback (port of cntrl.lua {0,0,0,240,3}). Added FIRST so
        // specific buttons (added later) have higher priority via reverse iteration.
        // On touch we suppress it — a stray finger anywhere shouldn't return
        // to Lobby; the explicit BACK chip handles that.
        if (!touch) {
            hm.add(5, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H,
                btn -> goLobby(), null, "GO TO LOBBY (ESC)");
        }
        hm.add(1, 9,   9,  57,  61, btn -> goMap(),  null, "SELECT ZONE (Z)");
        hm.add(2, 9, 176,  76, 207, btn -> goBook(), null, "READ THE BOOK (B)");
        hm.add(3, 76, 182, 163, 207, btn -> goFile(), null, "LOAD/SAVE (F)");
        // Touch builds: BACK / SETUP move out of the world art and into
        // the right letterbox band so they don't sit on top of the screen.
        // The book + file + map hotspots stay inside the world (they ARE
        // the screen's main affordances — the player taps the artwork).
        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            game.menuLetterbox.addButton("BACK", this::goLobby);
            game.menuLetterbox.addButton("SETUP", this::goSetup);
            game.menuLetterbox.setActive(true);
        }
        if (game.gameState.newGame) {
            // Generous hotspot around the small race portrait so the flash
            // hint is easier to click than the original 18×44 region.
            hm.add(4, 230, 150, 275, 210, btn -> goRace(), null, "SELECT RACE (R)");
        }
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        ticks++;
        tickSpeech();
        if      (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) goLobby();
        else if (Gdx.input.isKeyJustPressed(Input.Keys.F))      goFile();
        else if (Gdx.input.isKeyJustPressed(Input.Keys.R) && game.gameState.newGame) goRace();
        else if (Gdx.input.isKeyJustPressed(Input.Keys.Z))      goMap();
        else if (Gdx.input.isKeyJustPressed(Input.Keys.B))      goBook();
        else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_0))  goSetup();
        // Forgiving fallback: ENTER goes to whichever step is next required
        // (race first if not picked, then level). Useful when the small
        // hotspots are hard to click.
        else if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)) {
            if (game.gameState.newGame && game.gameState.selectedRace == null) goRace();
            else if (game.gameState.selectedLevel == null) goMap();
        }
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderCntrl();
        }
    }

    private void renderCntrl() {
        game.blit.blitLT(texZmtc, -96, 0);
        blit(0, 8, 8);

        // Fish animation at (19,135); frame 0 is baked into tile[0]
        int fishFrame = (ticks / 10) % 5;
        if (fishFrame > 0) blit(4 + fishFrame, 19, 135);

        // Controller talking at (100,36); frame 0 baked into tile[0]
        int talkFrame = (ticks / 10) % 4;
        if (talkFrame > 0) blit(1 + talkFrame, 100, 36);

        // Flash hint: alternate every 10 ticks
        if ((ticks / 10) % 2 == 1) {
            if (game.gameState.newGame && game.gameState.selectedRace == null) {
                blit(10, 242, 160); // race flash
            } else if (game.gameState.selectedLevel == null) {
                blit(9,   9,   9); // map flash
            }
        }

        // Speech bubble + text. Port of cntrl.lua ProcRender lines 70-72.
        if (speechTimer > 0 && speechMsg != null) {
            blit(1, 147, 139);
            game.blit.printC(game.blit.fontTiny, 225f, 146f, speechMsg);
        }
        // BACK / SETUP are now real buttons in the right letterbox band —
        // no in-world labels needed. (Old text hints were placeholders for
        // the invisible top-right hotspots, removed with that hotspot pair.)

        game.blit.renderShadow(texSprites, 8, 8, 312, 208);
    }

    private void blit(int id, float x, float y) {
        int[] t = CNTRL[id];
        game.blit.blitRegion(texCon, t[0], t[1], t[2], t[3], x, y);
    }

    private void transition(Runnable then) {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderCntrl, then::run);
    }

    private void goLobby() { transition(() -> game.screenManager.replace(new LobbyScreen(game))); }
    private void goFile()  { transition(() -> game.screenManager.replace(new FileScreen(game))); }
    private void goRace()  { transition(() -> game.screenManager.replace(new RaceScreen(game))); }
    private void goMap()   { transition(() -> game.screenManager.replace(new MapScreen(game))); }
    private void goBook()  { transition(() -> game.screenManager.replace(new BookScreen(game))); }
    private void goSetup() { transition(() -> game.screenManager.replace(new SetupScreen(game))); }

    @Override
    public void dispose() {}
}
