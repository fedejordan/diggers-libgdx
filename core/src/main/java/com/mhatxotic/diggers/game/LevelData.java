package com.mhatxotic.diggers.game;

/**
 * Runtime representation of a loaded level.
 * Tile data is mutable (diggers modify terrain during play).
 */
public class LevelData {

    public final String name;

    /** Tile IDs, row-major. Index = y * 128 + x. Mutable during gameplay. */
    public final short[] tiles;

    /** Initial object placements: int[n][3] = [typeId, pixelX, pixelY]. */
    public final int[][] initialObjects;

    public LevelData(String name, short[] tiles, int[][] initialObjects) {
        this.name           = name;
        this.tiles          = tiles;
        this.initialObjects = initialObjects;
    }

    public short getTile(int x, int y) {
        return tiles[y * LevelLoader.LEVEL_W + x];
    }

    public void setTile(int x, int y, short tileId) {
        tiles[y * LevelLoader.LEVEL_W + x] = tileId;
    }

    public short getTileAt(int tileIndex) {
        return tiles[tileIndex];
    }

    public void setTileAt(int tileIndex, short tileId) {
        tiles[tileIndex] = tileId;
    }

    public boolean inBounds(int x, int y) {
        return x >= 0 && y >= 0 && x < LevelLoader.LEVEL_W && y < LevelLoader.LEVEL_H;
    }
}
