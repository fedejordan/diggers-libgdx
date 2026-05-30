package com.mhatxotic.diggers.screen;

import com.mhatxotic.diggers.DiggerGame;
import com.mhatxotic.diggers.engine.BaseScreen;

/** Stub — to be fully implemented in Phase 8. */
public class IntroScreen extends BaseScreen {

    public IntroScreen(DiggerGame game) {
        super(game);
    }

    @Override
    public void show() {
        // Skip straight to title until intro video is implemented
        game.screenManager.replace(new TitleScreen(game));
    }

    @Override
    protected void logic(float delta) {}

    @Override
    protected void render() {}
}
