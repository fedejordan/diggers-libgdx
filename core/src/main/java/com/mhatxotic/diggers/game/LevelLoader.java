package com.mhatxotic.diggers.game;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.files.FileHandle;
import com.badlogic.gdx.utils.JsonReader;
import com.badlogic.gdx.utils.JsonValue;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Parses the two files that make up each level:
 *
 *   lvl/<name>.dat  — binary 128×128 tile map (32768 bytes, little-endian uint16 per tile)
 *   lvl/<name>.json — initial object placement: JSON array of [type, x, y] triples
 *
 * Usage:
 *   LevelData data = LevelLoader.load("chyeishir");
 */
public final class LevelLoader {

    public static final int LEVEL_W = 128;
    public static final int LEVEL_H = 128;
    public static final int LEVEL_TILES = LEVEL_W * LEVEL_H;  // 16384
    public static final int TILE_PX = 16;

    private LevelLoader() {}

    public static LevelData load(String levelName) {
        short[] tiles   = loadDat(levelName);
        int[][] objects = loadJson(levelName);
        return new LevelData(levelName, tiles, objects);
    }

    // -------------------------------------------------------------------------
    // Binary .dat parser
    // -------------------------------------------------------------------------

    /**
     * Read 128×128 × 2 bytes little-endian into a short[16384].
     * Index = y * 128 + x.
     */
    private static short[] loadDat(String name) {
        FileHandle file = Gdx.files.internal("lvl/" + name + ".dat");
        return parseDat(file.readBytes(), name);
    }

    /**
     * Parse raw .dat bytes into a tile array. Exposed for unit tests.
     * Throws if the buffer is too small to fit a full 128×128 grid.
     */
    static short[] parseDat(byte[] raw, String diagnosticName) {
        if (raw.length < LEVEL_TILES * 2) {
            throw new RuntimeException("Level " + diagnosticName
                + ".dat too small: " + raw.length + " bytes; need at least "
                + (LEVEL_TILES * 2));
        }
        ByteBuffer buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        short[] tiles = new short[LEVEL_TILES];
        for (int i = 0; i < LEVEL_TILES; i++) {
            tiles[i] = buf.getShort();
        }
        return tiles;
    }

    // -------------------------------------------------------------------------
    // JSON .json parser
    // -------------------------------------------------------------------------

    /**
     * Read the JSON array of initial objects.
     * Each entry is [typeId, x, y] in pixel coordinates.
     * Returns int[n][3].
     */
    private static int[][] loadJson(String name) {
        FileHandle file = Gdx.files.internal("lvl/" + name + ".json");
        return parseJson(file.readString());
    }

    /** Parse a JSON object array into int[n][3]. Exposed for unit tests. */
    static int[][] parseJson(String content) {
        JsonValue root = new JsonReader().parse(content);
        int count = root.size;
        int[][] objects = new int[count][3];
        for (int i = 0; i < count; i++) {
            JsonValue entry = root.get(i);
            objects[i][0] = entry.getInt(0); // type
            objects[i][1] = entry.getInt(1); // x (pixels)
            objects[i][2] = entry.getInt(2); // y (pixels)
        }
        return objects;
    }

    // -------------------------------------------------------------------------
    // Coordinate helpers
    // -------------------------------------------------------------------------

    /** Convert tile index to X pixel position (top-left of tile). */
    public static int tileToPixelX(int tileIndex) {
        return (tileIndex % LEVEL_W) * TILE_PX;
    }

    /** Convert tile index to Y pixel position (top-left of tile). */
    public static int tileToPixelY(int tileIndex) {
        return (tileIndex / LEVEL_W) * TILE_PX;
    }

    /** Convert pixel position to tile index. */
    public static int pixelToTile(int pixX, int pixY) {
        int tx = Math.max(0, Math.min(LEVEL_W - 1, pixX / TILE_PX));
        int ty = Math.max(0, Math.min(LEVEL_H - 1, pixY / TILE_PX));
        return ty * LEVEL_W + tx;
    }
}
