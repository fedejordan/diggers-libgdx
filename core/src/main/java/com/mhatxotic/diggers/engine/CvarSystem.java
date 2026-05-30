package com.mhatxotic.diggers.engine;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;

/**
 * Persistent configuration variables. Equivalent to Variable.Register() in main.lua.
 * Backed by LibGDX Preferences (platform-specific persistent storage).
 */
public class CvarSystem {

    private static final String PREFS_NAME = "Mhatxotic Design/Diggers";
    // Android's SharedPreferences rejects path separators in the file name
    // (ContextImpl.makeFilename throws IllegalArgumentException). Desktop's
    // file backing accepts the original form. iOS writes the name as a path
    // segment under Library/, and the intermediate "Mhatxotic Design" dir
    // doesn't exist by default — the flush silently fails, so settings
    // (including GAM_SETUP=0) never persist and the user is stuck on
    // SetupScreen every launch. Both mobile targets use the sanitized name.
    private static final String PREFS_NAME_MOBILE = "MhatxoticDesign-Diggers";

    // CVar keys (mirror main.lua / game.lua VariableRegister calls).
    /** Save slots 1–5 (string payload, semicolon-delimited). */
    public static final String GAM_DATA_PREFIX = "gam_data";  // gam_data1..gam_data5
    /** UI language code: "", "en", "fr", "de", "it" ("" = auto-detect). */
    public static final String GAM_LANG     = "gam_lang";
    /** Intro video flag: 1 = play on next launch, 0 = skip. */
    public static final String GAM_INTRO    = "gam_intro";
    /** Setup screen flag: 1 = show on next launch, 0 = skip. */
    public static final String GAM_SETUP    = "gam_setup";
    /** Frame slowdown factor: 1 = full speed, >1 = slower. */
    public static final String GAM_SLOWDOWN = "gam_slowdown";
    /** Music volume in tenths (0–10), maps to AudioManager volume 0.0–1.0. */
    public static final String AUD_MUSIC    = "aud_music";
    /** SFX volume in tenths (0–10), maps to AudioManager volume 0.0–1.0. */
    public static final String AUD_SFX      = "aud_sfx";
    /** Fullscreen flag: 1 = fullscreen, 0 = windowed. */
    public static final String VID_FS       = "vid_fs";
    /** Touch overlay haptic feedback: 1 = vibrate on button press, 0 = silent. */
    public static final String UI_TOUCH_HAPTIC  = "ui_touch_haptic";
    /** Touch overlay opacity: 0–10 (default 9). Maps to alpha 0.0–1.0. */
    public static final String UI_TOUCH_OPACITY = "ui_touch_opacity";
    /** Touch overlay scale: 5–15 (default 10). Maps to scale 0.5×–1.5×. */
    public static final String UI_TOUCH_SCALE   = "ui_touch_scale";
    /** Touch button visual style: 0 = pixel-art chunky (default), 1 = minimal
     *  ghost, 2 = icons. Lets the player pick the look that matches their
     *  taste without changing the cvar API. */
    public static final String UI_TOUCH_STYLE   = "ui_touch_style";

    private final Preferences prefs;

    public CvarSystem() {
        this(Gdx.app.getPreferences(isMobile() ? PREFS_NAME_MOBILE : PREFS_NAME));
    }

    private static boolean isMobile() {
        com.badlogic.gdx.Application.ApplicationType t = Gdx.app.getType();
        return t == com.badlogic.gdx.Application.ApplicationType.Android
            || t == com.badlogic.gdx.Application.ApplicationType.iOS;
    }

    /** Test-friendly constructor: accept any Preferences (mock or real). */
    public CvarSystem(Preferences prefs) {
        this.prefs = prefs;
    }

    public int getInt(String key, int defaultValue) {
        return prefs.getInteger(key, defaultValue);
    }

    public void setInt(String key, int value) {
        prefs.putInteger(key, value);
        prefs.flush();
    }

    public String getString(String key, String defaultValue) {
        return prefs.getString(key, defaultValue);
    }

    public void setString(String key, String value) {
        prefs.putString(key, value);
        prefs.flush();
    }

    public boolean getBoolean(String key, boolean defaultValue) {
        return prefs.getBoolean(key, defaultValue);
    }

    public void setBoolean(String key, boolean value) {
        prefs.putBoolean(key, value);
        prefs.flush();
    }

    public void resetToDefaults() {
        prefs.clear();
        prefs.flush();
    }
}
