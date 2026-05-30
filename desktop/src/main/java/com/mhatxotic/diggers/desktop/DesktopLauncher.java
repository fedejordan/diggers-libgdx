package com.mhatxotic.diggers.desktop;

import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;
import com.mhatxotic.diggers.DiggerGame;

public class DesktopLauncher {
    public static void main(String[] args) {
        Lwjgl3ApplicationConfiguration config = new Lwjgl3ApplicationConfiguration();
        config.setTitle("Diggers");
        config.setWindowedMode(640, 480);
        config.setWindowSizeLimits(320, 240, -1, -1);
        config.setForegroundFPS(60);
        config.useVsync(true);
        config.setWindowIcon("app/icon.png");
        new Lwjgl3Application(new DiggerGame(), config);
    }
}
