package com.mhatxotic.diggers.engine;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Screen;
import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.screen.IntroScreen;
import com.mhatxotic.diggers.screen.SetupScreen;
import com.mhatxotic.diggers.screen.TitleScreen;

/**
 * Central screen coordinator. Equivalent to SetCallbacks() in main.lua.
 * Screens call push/replace to transition; fade is handled by FadeSystem.
 */
public class ScreenManager {

    private final DiggerGame game;

    public ScreenManager(DiggerGame game) {
        this.game = game;
    }

    /** Called once base assets are loaded. Mirrors the startup flow in main.lua. */
    public void startGame() {
        // First-boot path: if the user hasn't dismissed Setup yet, show it
        // before TitleScreen (port of intro.lua OnFadeInGoSetup → InitSetup(1)).
        // SetupScreen sets GAM_SETUP=0 on load so subsequent boots skip it.
        if (game.cvarSystem.getInt(CvarSystem.GAM_SETUP, 1) == 1) {
            replace(new SetupScreen(game));
            return;
        }
        boolean skipIntro = game.cvarSystem.getInt("gam_intro", 1) == 0;
        if (skipIntro) {
            replace(new TitleScreen(game));
        } else {
            replace(new IntroScreen(game));
        }
    }

    /** Replace current screen (no back-stack). */
    public void replace(Screen screen) {
        Gdx.app.log("Screen", "→ " + screen.getClass().getSimpleName());
        game.setScreen(screen);
    }

    public void resize(int width, int height) {
        if (game.getScreen() != null) game.getScreen().resize(width, height);
    }
}
