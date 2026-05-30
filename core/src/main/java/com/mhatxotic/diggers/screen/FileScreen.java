package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * Save/load file screen. Port of file.lua.
 *
 * file.png and zmtc.png are T=2 (full textures, no tile subdivision).
 *
 * Layout (320×240 virtual coords, from file.lua):
 *   zmtc backdrop at (-96,0)
 *   file.png panel at (8,8)
 *   shadow (8,8,312,208)
 *   5 slot rows at y = 54+i*13   — keys 1–5 or click to select
 *   Label text centered at (160, 43+nY) using fontSpeech
 *   Slot highlight box when selected — renderFade over slot row
 *   Load button hotspot (57,126,117,186)  — key L / Enter
 *   Save button hotspot (201,126,261,186) — key S
 *   Left-edge strip (0,0,8,240) — key ESC → back to controller
 */
public class FileScreen extends BaseScreen {

    private static final int     SLOT_COUNT = 5;
    private static final float[] SLOT_Y     = {54f, 67f, 80f, 93f, 106f};

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private State   state = State.LOADING;
    private Texture texFile;
    private Texture texZmtc;
    private Texture texSprites;
    private Sound   sfxClick;
    private Sound   sfxSelect;

    private int      selectedSlot = -1;   // 0-based; -1 = none
    private String[] slotNames    = new String[SLOT_COUNT];
    /** Status text shown at (160, 31) — port of file.lua sMsg. */
    private String   statusMessage = "SELECT A FILE BELOW";

    public FileScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        loadSlotNames();
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{
                AssetDescriptors.FILE,
                AssetDescriptors.ZMTC,
                AssetDescriptors.SFX_CLICK,
                AssetDescriptors.SFX_SELECT
            },
            this::onAssetsLoaded
        );
    }

    private void loadSlotNames() {
        for (int i = 0; i < SLOT_COUNT; i++) {
            String raw = game.cvarSystem.getString("gam_data" + (i + 1), "");
            slotNames[i] = raw.isEmpty() ? "EMPTY SLOT " + (i + 1) : "SLOT " + (i + 1) + " (SAVED)";
        }
    }

    private void onAssetsLoaded() {
        texFile    = game.assetLoader.get(AssetDescriptors.FILE);
        texZmtc    = game.assetLoader.get(AssetDescriptors.ZMTC);
        texSprites = game.assetLoader.get(AssetDescriptors.SPRITES);
        sfxClick   = game.assetLoader.get(AssetDescriptors.SFX_CLICK);
        sfxSelect  = game.assetLoader.get(AssetDescriptors.SFX_SELECT);
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderFile, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // Full-canvas fallback (port of file.lua {0,0,0,240,3}). Added FIRST so
        // specific buttons (added later) win via reverse iteration. Disabled
        // on touch — a stray finger anywhere shouldn't fire BACK; the
        // letterbox BACK chip handles that explicitly.
        if (!touch) {
            hm.add(8, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H,
                btn -> goBack(), null, "BACK (ESC)");
        }
        for (int i = 0; i < SLOT_COUNT; i++) {
            final int slot = i;
            int y = (int) SLOT_Y[i];
            hm.add(i + 1, 35, y, 285, y + 13,
                btn -> selectSlot(slot), null, "SLOT " + (i + 1) + " (" + (i + 1) + ")");
        }
        hm.add(6, 57,  126, 117, 186, btn -> goLoad(), null, "LOAD GAME (L/ENTER)");
        hm.add(7, 201, 126, 261, 186, btn -> goSave(), null, "SAVE GAME (S)");

        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            game.menuLetterbox.addButton("BACK", this::goBack);
            game.menuLetterbox.setActive(true);
        }
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        if      (Gdx.input.isKeyJustPressed(Input.Keys.NUM_1)) selectSlot(0);
        else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_2)) selectSlot(1);
        else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_3)) selectSlot(2);
        else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_4)) selectSlot(3);
        else if (Gdx.input.isKeyJustPressed(Input.Keys.NUM_5)) selectSlot(4);
        if (Gdx.input.isKeyJustPressed(Input.Keys.L) ||
            (Gdx.input.isKeyJustPressed(Input.Keys.ENTER) && selectedSlot >= 0)) {
            goLoad();
        }
        if (Gdx.input.isKeyJustPressed(Input.Keys.S)) goSave();
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) goBack();
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderFile();
        }
    }

    private void renderFile() {
        game.blit.blitLT(texZmtc, -96, 0);
        game.blit.blitLT(texFile, 8, 8);
        game.blit.renderShadow(texSprites, 8, 8, 312, 208);

        if (selectedSlot >= 0) {
            float sy = SLOT_Y[selectedSlot];
            game.blit.renderFade(texSprites, 0.4f, 35, sy, 285, sy + 13);
        }
        // Status / title text — port of file.lua L181:
        // PrintC(fontSpeech, 160.0, 31.0, sMsg).
        game.blit.printC(game.blit.fontLittle, 160f, 31f, statusMessage);
        // Slot name text centered at x=160 — port of file.lua L194
        // PrintC(fontSpeech, 160.0, 43.0 + nY, aNameData[iFileId]).
        for (int i = 0; i < SLOT_COUNT; i++) {
            game.blit.printC(game.blit.fontTiny, 160f, SLOT_Y[i] + 1, slotNames[i]);
        }
        // Touch builds: explicit LOAD / SAVE captions above the button icons.
        // The desktop UI relied on hover tooltips to disambiguate the two
        // identical-looking discs; on touch there's no hover and the player
        // would fire one without knowing which is which.
        if (com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled()) {
            game.blit.printC(game.blit.fontLittle,  87f, 117f, "LOAD");
            game.blit.printC(game.blit.fontLittle, 231f, 117f, "SAVE");
        }
    }

    private void selectSlot(int slot) {
        if (state != State.IDLE) return;
        selectedSlot = slot;
        if (sfxClick != null) game.audioManager.playSound(sfxClick);
        // Port of file.lua Select(): set status to current slot name.
        statusMessage = slotNames[slot];
    }

    private void goLoad() {
        if (state != State.IDLE || selectedSlot < 0) return;
        // Phase 10: SaveSystem reads slot data into the live GameState. Empty
        // slots reset to a clean state.
        if (sfxSelect != null) game.audioManager.playSound(sfxSelect);
        if (!game.saveSystem.load(selectedSlot, game.gameState)) {
            game.gameState.reset();
        }
        game.gameState.saveSlot = selectedSlot;
        statusMessage = "FILE " + (selectedSlot + 1) + " LOADED SUCCESSFULLY!";
        transition(() -> game.screenManager.replace(new CntrlScreen(game)));
    }

    private void goSave() {
        if (state != State.IDLE || selectedSlot < 0) return;
        if (sfxSelect != null) game.audioManager.playSound(sfxSelect);
        game.saveSystem.save(selectedSlot, game.gameState);
        game.gameState.saveSlot = selectedSlot;
        game.gameState.gameSaved = true;
        loadSlotNames();  // refresh labels so "(SAVED)" appears
        // Port of file.lua sMsg = format("FILE %d SAVED SUCCESSFULLY!", iSelected).
        statusMessage = "FILE " + (selectedSlot + 1) + " SAVED SUCCESSFULLY!";
    }

    private void goBack() {
        transition(() -> game.screenManager.replace(new CntrlScreen(game)));
    }

    private void transition(Runnable then) {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderFile, then::run);
    }

    @Override
    public void dispose() {}
}
