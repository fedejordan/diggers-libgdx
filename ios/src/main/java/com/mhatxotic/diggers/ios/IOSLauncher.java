package com.mhatxotic.diggers.ios;

import org.robovm.apple.foundation.NSAutoreleasePool;
import org.robovm.apple.uikit.UIApplication;

import com.badlogic.gdx.backends.iosrobovm.IOSApplication;
import com.badlogic.gdx.backends.iosrobovm.IOSApplicationConfiguration;
import com.mhatxotic.diggers.DiggerGame;

/** Entry point for the iOS build. Mirrors AndroidLauncher / DesktopLauncher. */
public class IOSLauncher extends IOSApplication.Delegate {

    @Override
    protected IOSApplication createApplication() {
        IOSApplicationConfiguration config = new IOSApplicationConfiguration();
        // Sensors unused — skip the wakelock/setup churn (matches Android).
        config.useAccelerometer = false;
        config.useCompass       = false;
        // Hide the iOS status bar so the FitViewport letterbox lines up cleanly
        // against the notch / dynamic island insets.
        config.statusBarVisible = false;
        // Force landscape — orientation is also locked in Info.plist.xml.
        config.orientationLandscape = true;
        config.orientationPortrait  = false;
        // Auto-dim the home indicator (the white line at the bottom that
        // pulses on swipe-up). iOS doesn't let apps fully hide it, but
        // setting hideHomeIndicator=true makes it fade out after a couple
        // seconds of inactivity until the user touches the bottom edge.
        // The "swipe up twice to dismiss" behaviour
        // (preferredScreenEdgesDeferringSystemGestures) isn't exposed by
        // libGDX 1.12.1's IOSApplicationConfiguration — it would need a
        // UIViewController subclass; deferred until that bites somebody.
        config.hideHomeIndicator = true;
        return new IOSApplication(new DiggerGame(), config);
    }

    public static void main(String[] argv) {
        NSAutoreleasePool pool = new NSAutoreleasePool();
        UIApplication.main(argv, null, IOSLauncher.class);
        pool.close();
    }
}
