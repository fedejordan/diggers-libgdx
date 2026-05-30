package com.mhatxotic.diggers.game;

import com.badlogic.gdx.Gdx;
import com.mhatxotic.diggers.data.ObjectData;
import com.mhatxotic.diggers.data.Typ;

import java.util.List;

/**
 * Creates GameObject instances. Port of CreateObject() in game.lua.
 *
 * Maximum 500 objects may exist simultaneously. Returns null on failure
 * (too many objects, invalid type, or out-of-bounds coordinates).
 */
public final class ObjectFactory {

    /** Hard limit matching the Lua engine. */
    public static final int MAX_OBJECTS = 500;

    /** Pixel width of the level (128 tiles × 16 px). */
    public static final int LEVEL_PIX_W = 128 * 16;
    /** Pixel height of the level (128 tiles × 16 px). */
    public static final int LEVEL_PIX_H = 128 * 16;

    private static int nextUniqueId = 1;

    private ObjectFactory() {}

    /**
     * Creates a new game object and appends it to the given list.
     *
     * @param typeId  Typ.* constant
     * @param x       Pixel X (0..LEVEL_PIX_W-1)
     * @param y       Pixel Y (0..LEVEL_PIX_H-1)
     * @param parent  Owning player, or null
     * @param objects Live object list to append to
     * @return the new object, or null if the limit is reached or type is invalid
     */
    public static GameObject create(int typeId, int x, int y,
                                    PlayerState parent, List<GameObject> objects) {
        if (objects.size() >= MAX_OBJECTS) {
            Gdx.app.log("ObjectFactory", "Too many objects; cannot create type " + typeId);
            return null;
        }
        if (x < 0 || x >= LEVEL_PIX_W || y < 0 || y >= LEVEL_PIX_H) {
            Gdx.app.log("ObjectFactory", "Out-of-bounds position (" + x + "," + y + ")");
            return null;
        }

        ObjectData.Def def = ObjectData.get(typeId);
        if (def == null) {
            Gdx.app.log("ObjectFactory", "No definition for typeId " + typeId);
            return null;
        }

        int uid = nextUniqueId++;
        GameObject obj = new GameObject(typeId, x, y, parent, uid, def);
        setPosition(obj, x, y);
        objects.add(obj);

        Gdx.app.debug("ObjectFactory",
            "Created '" + def.name + "'[" + typeId + "] at (" + x + "," + y + ") uid=" + uid);
        return obj;
    }

    /**
     * Creates an autonomous object (no player owner).
     */
    public static GameObject create(int typeId, int x, int y, List<GameObject> objects) {
        return create(typeId, x, y, null, objects);
    }

    /**
     * Sets the absolute pixel position and derives the tile position.
     * Port of SetPosition() in game.lua.
     */
    public static void setPosition(GameObject obj, int x, int y) {
        obj.x     = x;
        obj.y     = y;
        obj.tileX = x / 16;
        obj.tileY = y / 16;
    }

    /** Resets the unique-id counter (call once per game session). */
    public static void resetIds() {
        nextUniqueId = 1;
    }
}
