package com.mhatxotic.diggers.android;

import android.os.Bundle;

import com.badlogic.gdx.backends.android.AndroidApplication;
import com.badlogic.gdx.backends.android.AndroidApplicationConfiguration;
import com.mhatxotic.diggers.DiggerGame;

/** Entry point for the Android build. Mirrors DesktopLauncher.main. */
public class AndroidLauncher extends AndroidApplication {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // The launcher activity is declared with SplashTheme so the system
        // can paint the splash drawable instantly on cold start. Swap to the
        // real Gdx fullscreen theme before the surface is attached so the
        // splash isn't visible behind GL once the engine starts rendering.
        setTheme(com.mhatxotic.diggers.android.R.style.GdxTheme);
        super.onCreate(savedInstanceState);

        AndroidApplicationConfiguration config = new AndroidApplicationConfiguration();
        // Sensors are unused — disable to skip wakelock/permission churn.
        config.useAccelerometer = false;
        config.useCompass       = false;
        config.useGyroscope     = false;
        // Immersive hides status/nav bars (set via decor flags in onResume too).
        config.useImmersiveMode = true;
        // FitViewport handles letterboxing; tell the surface to keep aspect.
        config.numSamples       = 0;

        initialize(new DiggerGame(), config);
    }
}
