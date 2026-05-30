package com.mhatxotic.diggers.asset;

import com.badlogic.gdx.assets.AssetDescriptor;
import com.badlogic.gdx.assets.AssetManager;
import com.badlogic.gdx.graphics.Texture;
import com.mhatxotic.diggers.DiggerGame;

import java.util.ArrayDeque;

/**
 * Wraps LibGDX AssetManager with async loading and callbacks.
 * Equivalent to LoadResources(name, list, callback) in main.lua.
 */
public class AssetLoader {

    private final DiggerGame game;
    private final AssetManager manager;
    // Queue of pending callbacks. Several batches may stack if loadGroup() is
    // called before update() drains a previous one — the AssetManager itself
    // tracks tasks globally, so callbacks fire FIFO when the whole queue is
    // idle. Previous impl used a single Runnable that got silently overwritten.
    private final ArrayDeque<Runnable> pendingCallbacks = new ArrayDeque<>();

    public AssetLoader(DiggerGame game) {
        this.game = game;
        this.manager = new AssetManager();
        // Use linear filtering by default; can be overridden via CVar
        manager.setLoader(Texture.class, new com.badlogic.gdx.assets.loaders.TextureLoader(
            manager.getFileHandleResolver()));
    }

    /**
     * Queue base assets required before the first screen can show.
     * Mirrors the OnLoaded() block in main.lua fcbTick().
     */
    public void loadBaseAssets(Runnable onLoaded) {
        manager.load(AssetDescriptors.SPRITES);
        manager.load(AssetDescriptors.FONT16);
        manager.load(AssetDescriptors.FONT8);
        manager.load(AssetDescriptors.FONT5);
        manager.load(AssetDescriptors.FONT10);
        manager.load(AssetDescriptors.SMASK);
        manager.load(AssetDescriptors.LMASK);
        pendingCallbacks.add(onLoaded);
        // Polling is done each frame via update()
    }

    /**
     * Call each frame. Returns true when the queued load batch is finished.
     * All pending callbacks fire in FIFO order once the AssetManager is idle.
     */
    public boolean update() {
        if (manager.update() && !pendingCallbacks.isEmpty()) {
            // Drain into a local list before firing so any callback that
            // queues more work (and adds a new pending callback) doesn't get
            // accidentally fired in the same pass.
            Runnable[] toFire = pendingCallbacks.toArray(new Runnable[0]);
            pendingCallbacks.clear();
            for (Runnable cb : toFire) cb.run();
            return true;
        }
        return false;
    }

    /** Load a named group of assets async, fire callback when done. */
    public void loadGroup(AssetDescriptor<?>[] descriptors, Runnable onLoaded) {
        for (AssetDescriptor<?> d : descriptors) manager.load(d);
        pendingCallbacks.add(onLoaded);
    }

    public <T> T get(AssetDescriptor<T> descriptor) {
        return manager.get(descriptor);
    }

    public float getProgress() {
        return manager.getProgress();
    }

    public void dispose() {
        manager.dispose();
    }
}
