package com.mhatxotic.diggers.screen;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.audio.Music;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.asset.AssetDescriptors;
import com.mhatxotic.diggers.data.BookData;
import com.mhatxotic.diggers.engine.BaseScreen;
import com.mhatxotic.diggers.engine.CvarSystem;
import com.mhatxotic.diggers.input.HotspotManager;

/**
 * System settings screen. Minimal port of setup.lua exposing the settings
 * that actually matter for the LibGDX backend:
 *   • Music volume (0–10 slider)
 *   • SFX volume   (0–10 slider)
 *   • Fullscreen   (toggle)
 *   • Language     (cycles EN/FR/DE/IT)
 *   • Reset to defaults
 *
 * The original {@code setup.lua} enumerates GPU monitors, video modes, audio
 * devices, key rebindings and runtime stats; those depend on engine-specific
 * APIs that LibGDX doesn't expose uniformly. They're left as a TODO.
 *
 * UI conventions:
 *   • ↑/↓ navigate rows; ←/→ adjust value; ENTER/SPACE toggle/cycle.
 *   • Click on the value chip on the right of a row to advance.
 *   • ESC saves and returns to CntrlScreen.
 *
 * Settings persist to CvarSystem and apply immediately so the user hears the
 * change before exiting.
 */
public class SetupScreen extends BaseScreen {

    private enum State { LOADING, FADING_IN, IDLE, FADING_OUT }

    private enum Row {
        MUSIC_VOL  ("MUSIC VOLUME"),
        SFX_VOL    ("SFX VOLUME"),
        FULLSCREEN ("FULLSCREEN"),
        LANGUAGE   ("LANGUAGE"),
        // Touch overlay tweaks — only visible on touch builds, see `rows`.
        TOUCH_OPACITY("TOUCH OPACITY"),
        TOUCH_SCALE  ("TOUCH SCALE"),
        TOUCH_HAPTIC ("TOUCH HAPTIC"),
        TOUCH_STYLE  ("BUTTON STYLE"),
        RESET      ("RESET TO DEFAULTS");

        final String label;
        Row(String label) { this.label = label; }
    }

    private static final float ROW_HEIGHT = 14f;
    private static final float ROWS_TOP   = 50f;
    private static final float LABEL_X    = 40f;
    private static final float VALUE_X    = 220f;

    private State state = State.LOADING;
    private int   selectedRow = 0;
    // Only show touch rows on touch builds — they'd be meaningless noise on
    // a keyboard/mouse desktop session.
    private final Row[] rows = buildRows();

    private static Row[] buildRows() {
        java.util.List<Row> list = new java.util.ArrayList<>();
        list.add(Row.MUSIC_VOL);
        list.add(Row.SFX_VOL);
        list.add(Row.FULLSCREEN);
        list.add(Row.LANGUAGE);
        if (com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled()) {
            list.add(Row.TOUCH_OPACITY);
            list.add(Row.TOUCH_SCALE);
            list.add(Row.TOUCH_HAPTIC);
            list.add(Row.TOUCH_STYLE);
        }
        list.add(Row.RESET);
        return list.toArray(new Row[0]);
    }

    public SetupScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        state = State.LOADING;
        game.assetLoader.loadGroup(
            new com.badlogic.gdx.assets.AssetDescriptor<?>[]{ AssetDescriptors.MUS_SETUP },
            this::onAssetsLoaded
        );
    }

    private void onAssetsLoaded() {
        Music music = game.assetLoader.get(AssetDescriptors.MUS_SETUP);
        game.audioManager.playMusic(music);
        // Once the user enters Setup at least once, suppress auto-launch on next run.
        game.cvarSystem.setInt(CvarSystem.GAM_SETUP, 0);
        game.fade.start(1.0f, 0.0f, 0.04f, this::renderSetup, () -> {
            state = State.IDLE;
            registerHotspots();
        });
        state = State.FADING_IN;
    }

    private void registerHotspots() {
        HotspotManager hm = game.inputManager.getHotspotManager();
        hm.clear();
        boolean touch = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled();
        // Full-canvas fallback (port of setup.lua {0,0,0,240,3}). Disabled
        // on touch — a stray tap on a row gap shouldn't exit the screen.
        if (!touch) {
            hm.add(99, 0, 0, DiggerGame.STAGE_W, DiggerGame.STAGE_H,
                btn -> goExit(), null, "BACK (ESC)");
        }
        // Click on a row label to focus it; click on the value chip to advance.
        for (int i = 0; i < rows.length; i++) {
            final int idx = i;
            int y = (int)(ROWS_TOP + i * ROW_HEIGHT);
            hm.add(i * 2 + 1, 20, y, 200, y + 14,
                btn -> { selectedRow = idx; }, null, rows[idx].label);
            hm.add(i * 2 + 2, 200, y, 300, y + 14,
                btn -> { selectedRow = idx; advance(+1); }, null, "CHANGE");
        }
        if (touch && game.menuLetterbox != null) {
            game.menuLetterbox.clearButtons();
            game.menuLetterbox.addButton("BACK", this::goExit);
            game.menuLetterbox.setActive(true);
        }
    }

    @Override
    protected void logic(float delta) {
        if (state != State.IDLE) return;
        if (Gdx.input.isKeyJustPressed(Input.Keys.ESCAPE)) { goExit(); return; }
        if (Gdx.input.isKeyJustPressed(Input.Keys.UP))    selectedRow = (selectedRow - 1 + rows.length) % rows.length;
        if (Gdx.input.isKeyJustPressed(Input.Keys.DOWN))  selectedRow = (selectedRow + 1) % rows.length;
        if (Gdx.input.isKeyJustPressed(Input.Keys.LEFT))  advance(-1);
        if (Gdx.input.isKeyJustPressed(Input.Keys.RIGHT)) advance(+1);
        if (Gdx.input.isKeyJustPressed(Input.Keys.ENTER)
         || Gdx.input.isKeyJustPressed(Input.Keys.SPACE)) advance(+1);
    }

    @Override
    protected void render() {
        if (state == State.LOADING) return;
        if (game.fade.isActive()) {
            game.fade.update();
        } else {
            renderSetup();
        }
    }

    private void renderSetup() {
        game.blit.printC(game.blit.fontLittle, 160f, 20f, "SETUP");

        for (int i = 0; i < rows.length; i++) {
            float y = ROWS_TOP + i * ROW_HEIGHT;
            boolean focused = (i == selectedRow);
            if (focused) {
                game.blit.setFontColor(game.blit.fontTiny, 1f, 0.9f, 0f, 1f);
            } else {
                game.blit.setFontColor(game.blit.fontTiny, 0.8f, 0.8f, 0.8f, 1f);
            }
            game.blit.print(game.blit.fontTiny, LABEL_X, y, rows[i].label);
            game.blit.print(game.blit.fontTiny, VALUE_X, y, valueOf(rows[i]));
            game.blit.resetFontColor(game.blit.fontTiny);
        }

        game.blit.setFontColor(game.blit.fontTiny, 0.6f, 0.6f, 0.6f, 1f);
        String hint = com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled()
            ? "TAP A ROW TO CYCLE / BACK BUTTON IN SIDE BAR"
            : "ARROWS NAVIGATE / ENTER CHANGE / ESC BACK";
        game.blit.printC(game.blit.fontTiny, 160f, 210f, hint);
        game.blit.resetFontColor(game.blit.fontTiny);
    }

    /** Returns the displayed value string for the given row. */
    private String valueOf(Row r) {
        switch (r) {
            case MUSIC_VOL:    return sliderBar(game.cvarSystem.getInt(CvarSystem.AUD_MUSIC, 10));
            case SFX_VOL:      return sliderBar(game.cvarSystem.getInt(CvarSystem.AUD_SFX,   10));
            case FULLSCREEN:   return game.cvarSystem.getInt(CvarSystem.VID_FS, 0) == 1 ? "ON" : "OFF";
            case LANGUAGE:     return game.cvarSystem.getString(CvarSystem.GAM_LANG, "en").toUpperCase();
            case TOUCH_OPACITY:return sliderBar(game.cvarSystem.getInt(CvarSystem.UI_TOUCH_OPACITY, 9));
            case TOUCH_SCALE:  return sliderBar(game.cvarSystem.getInt(CvarSystem.UI_TOUCH_SCALE,  10));
            case TOUCH_HAPTIC: return game.cvarSystem.getInt(CvarSystem.UI_TOUCH_HAPTIC, 1) == 1 ? "ON" : "OFF";
            case TOUCH_STYLE:  return styleLabel(game.cvarSystem.getInt(CvarSystem.UI_TOUCH_STYLE, 0));
            case RESET:        return com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled()
                                      ? "TAP TO RESET" : "PRESS ENTER";
            default:           return "";
        }
    }

    private String sliderBar(int valueOutOf10) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < 10; i++) sb.append(i < valueOutOf10 ? '#' : '.');
        sb.append("] ").append(valueOutOf10 * 10).append('%');
        return sb.toString();
    }

    /** Advance the focused row's value by {@code delta} (±1 or wrap). */
    private void advance(int delta) {
        Row r = rows[selectedRow];
        switch (r) {
            case MUSIC_VOL:     changeVolume(CvarSystem.AUD_MUSIC, delta, true);  break;
            case SFX_VOL:       changeVolume(CvarSystem.AUD_SFX,   delta, false); break;
            case FULLSCREEN:    toggleFullscreen(); break;
            case LANGUAGE:      cycleLanguage(delta); break;
            case TOUCH_OPACITY: changeTouchSlider(CvarSystem.UI_TOUCH_OPACITY, delta, 0, 10, 9); break;
            case TOUCH_SCALE:   changeTouchSlider(CvarSystem.UI_TOUCH_SCALE,   delta, 5, 15, 10); break;
            case TOUCH_HAPTIC:  toggleTouchHaptic(); break;
            case TOUCH_STYLE:   cycleTouchStyle(delta); break;
            case RESET:         if (delta > 0) resetDefaults(); break;
        }
    }

    /** Cycle through all available button styles (PIXEL/MINIMAL/ICONS/STONE/NEON). */
    private void cycleTouchStyle(int delta) {
        int count = com.mhatxotic.diggers.input.MenuLetterboxOverlay.STYLE_COUNT;
        int cur = game.cvarSystem.getInt(CvarSystem.UI_TOUCH_STYLE, 0);
        int next = ((cur + (delta > 0 ? 1 : -1)) % count + count) % count;
        game.cvarSystem.setInt(CvarSystem.UI_TOUCH_STYLE, next);
        // Rebuild any active overlays so the new style takes effect immediately.
        if (game.mobileControls != null) game.mobileControls.refresh();
        if (game.menuLetterbox != null && game.menuLetterbox.isActive()) {
            game.menuLetterbox.setActive(true);  // forces rebuild
        }
    }

    private static String styleLabel(int style) {
        return com.mhatxotic.diggers.input.MenuLetterboxOverlay.styleName(style);
    }

    private void changeTouchSlider(String key, int delta, int min, int max, int def) {
        int cur  = game.cvarSystem.getInt(key, def);
        int next = Math.max(min, Math.min(max, cur + delta));
        if (next == cur) return;
        game.cvarSystem.setInt(key, next);
        if (game.mobileControls != null) game.mobileControls.refresh();
    }

    private void toggleTouchHaptic() {
        int cur = game.cvarSystem.getInt(CvarSystem.UI_TOUCH_HAPTIC, 1);
        game.cvarSystem.setInt(CvarSystem.UI_TOUCH_HAPTIC, cur == 1 ? 0 : 1);
    }

    private void changeVolume(String key, int delta, boolean music) {
        int cur = game.cvarSystem.getInt(key, 10);
        int next = Math.max(0, Math.min(10, cur + delta));
        if (next == cur) return;
        game.cvarSystem.setInt(key, next);
        float v = next / 10f;
        if (music) game.audioManager.setMusicVolume(v);
        else       game.audioManager.setSfxVolume(v);
    }

    private void toggleFullscreen() {
        int cur = game.cvarSystem.getInt(CvarSystem.VID_FS, 0);
        int next = cur == 1 ? 0 : 1;
        game.cvarSystem.setInt(CvarSystem.VID_FS, next);
        if (next == 1) {
            Gdx.graphics.setFullscreenMode(Gdx.graphics.getDisplayMode());
        } else {
            Gdx.graphics.setWindowedMode(640, 480);
        }
    }

    private void cycleLanguage(int delta) {
        String cur = game.cvarSystem.getString(CvarSystem.GAM_LANG, "en");
        int idx = 0;
        for (int i = 0; i < BookData.LANGUAGES.length; i++) {
            if (BookData.LANGUAGES[i].equalsIgnoreCase(cur)) { idx = i; break; }
        }
        idx = (idx + delta + BookData.LANGUAGES.length) % BookData.LANGUAGES.length;
        game.cvarSystem.setString(CvarSystem.GAM_LANG, BookData.LANGUAGES[idx]);
    }

    private void resetDefaults() {
        game.cvarSystem.setInt(CvarSystem.AUD_MUSIC, 10);
        game.cvarSystem.setInt(CvarSystem.AUD_SFX,   10);
        game.cvarSystem.setInt(CvarSystem.VID_FS,    0);
        game.cvarSystem.setString(CvarSystem.GAM_LANG, "en");
        game.cvarSystem.setInt(CvarSystem.UI_TOUCH_OPACITY, 9);
        game.cvarSystem.setInt(CvarSystem.UI_TOUCH_SCALE,   10);
        game.cvarSystem.setInt(CvarSystem.UI_TOUCH_HAPTIC,  1);
        game.audioManager.setMusicVolume(1f);
        game.audioManager.setSfxVolume(1f);
        if (com.mhatxotic.diggers.input.MobileControlsOverlay.isEnabled()) {
            if (game.mobileControls != null) game.mobileControls.refresh();
        } else {
            Gdx.graphics.setWindowedMode(640, 480);
        }
    }

    private void goExit() {
        if (state != State.IDLE) return;
        state = State.FADING_OUT;
        clearHotspots();
        game.fade.start(0.0f, 1.0f, 0.04f, this::renderSetup,
            () -> game.screenManager.replace(new CntrlScreen(game)), true);
    }

    @Override
    public void dispose() {}
}
