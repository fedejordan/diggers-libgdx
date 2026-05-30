package com.mhatxotic.diggers.game;

import org.junit.jupiter.api.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for LevelLoader: coordinate helpers and the .dat / .json parsers.
 * The parsers operate on raw byte[] / String inputs so they can be tested
 * without Gdx.files.
 */
class LevelLoaderTest {

    @Test
    void tileToPixelRoundTrip() {
        // Pick a few representative tile indices around boundaries and middle.
        int[] indices = { 0, 1, LevelLoader.LEVEL_W - 1, LevelLoader.LEVEL_W,
                          LevelLoader.LEVEL_TILES - 1, 1234, 8000 };
        for (int idx : indices) {
            int px = LevelLoader.tileToPixelX(idx);
            int py = LevelLoader.tileToPixelY(idx);
            int back = LevelLoader.pixelToTile(px, py);
            assertEquals(idx, back, "Round-trip failed for index " + idx);
        }
    }

    @Test
    void pixelToTileClampsAtNegative() {
        int idx = LevelLoader.pixelToTile(-100, -100);
        assertEquals(0, idx, "Negative pixels should clamp to (0,0) → index 0");
    }

    @Test
    void pixelToTileClampsAtMax() {
        int huge = LevelLoader.LEVEL_W * LevelLoader.TILE_PX * 10;
        int idx  = LevelLoader.pixelToTile(huge, huge);
        // Last valid tile index = LEVEL_TILES - 1
        assertEquals(LevelLoader.LEVEL_TILES - 1, idx);
    }

    @Test
    void pixelToTileSubTilePixelsRoundDown() {
        // Inside tile (0,0): any 0..15 px maps to index 0
        for (int px = 0; px < 16; px++)
            for (int py = 0; py < 16; py++)
                assertEquals(0, LevelLoader.pixelToTile(px, py));
        // Inside tile (1,0): px 16..31, py 0..15
        assertEquals(1, LevelLoader.pixelToTile(16, 0));
        assertEquals(1, LevelLoader.pixelToTile(31, 15));
        assertEquals(2, LevelLoader.pixelToTile(32, 0));
        // Inside tile (0,1): py 16..31, px 0..15
        assertEquals(LevelLoader.LEVEL_W,     LevelLoader.pixelToTile(0,  16));
        assertEquals(LevelLoader.LEVEL_W + 1, LevelLoader.pixelToTile(16, 16));
    }

    @Test
    void levelDimensionsConstantsAreCanon() {
        // Original Diggers: 128×128 tiles × 16 px = 2048×2048 pixels.
        assertEquals(128, LevelLoader.LEVEL_W);
        assertEquals(128, LevelLoader.LEVEL_H);
        assertEquals(16,  LevelLoader.TILE_PX);
        assertEquals(16384, LevelLoader.LEVEL_TILES);
    }

    // ── .dat parser ─────────────────────────────────────────────────────────

    /** Build a synthetic 32768-byte .dat where tile i = (i * 7 + 13) & 0xFFFF. */
    private static byte[] buildDat() {
        ByteBuffer buf = ByteBuffer.allocate(LevelLoader.LEVEL_TILES * 2)
            .order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < LevelLoader.LEVEL_TILES; i++) {
            buf.putShort((short)((i * 7 + 13) & 0xFFFF));
        }
        return buf.array();
    }

    @Test
    void parseDatHappyPath() {
        byte[] raw = buildDat();
        short[] tiles = LevelLoader.parseDat(raw, "test");
        assertEquals(LevelLoader.LEVEL_TILES, tiles.length);
        for (int i = 0; i < tiles.length; i++) {
            assertEquals((short)((i * 7 + 13) & 0xFFFF), tiles[i],
                "tile mismatch at " + i);
        }
    }

    @Test
    void parseDatLittleEndianOrdering() {
        // Build 1 tile of 0xBEEF + padding zeros for the rest.
        byte[] raw = new byte[LevelLoader.LEVEL_TILES * 2];
        raw[0] = (byte)0xEF;   // little-endian: low byte first
        raw[1] = (byte)0xBE;
        short[] tiles = LevelLoader.parseDat(raw, "endian");
        assertEquals((short)0xBEEF, tiles[0]);
        assertEquals((short)0, tiles[1]);
    }

    @Test
    void parseDatRejectsTruncatedFile() {
        byte[] tooSmall = new byte[LevelLoader.LEVEL_TILES * 2 - 1];
        RuntimeException ex = assertThrows(RuntimeException.class,
            () -> LevelLoader.parseDat(tooSmall, "trunc"));
        assertTrue(ex.getMessage().contains("trunc"),
            "Message should include diagnostic name: " + ex.getMessage());
        assertTrue(ex.getMessage().contains("too small"),
            "Message should mention size issue: " + ex.getMessage());
    }

    @Test
    void parseDatIgnoresExtraTrailingBytes() {
        // A .dat with extra trailing bytes still parses the first 32768 bytes.
        byte[] padded = new byte[LevelLoader.LEVEL_TILES * 2 + 100];
        ByteBuffer buf = ByteBuffer.wrap(padded).order(ByteOrder.LITTLE_ENDIAN);
        for (int i = 0; i < LevelLoader.LEVEL_TILES; i++) buf.putShort((short)i);
        short[] tiles = LevelLoader.parseDat(padded, "padded");
        assertEquals(LevelLoader.LEVEL_TILES, tiles.length);
        assertEquals(0, tiles[0]);
        assertEquals(LevelLoader.LEVEL_TILES - 1,
            tiles[LevelLoader.LEVEL_TILES - 1] & 0xFFFF);
    }

    // ── .json parser ────────────────────────────────────────────────────────

    @Test
    void parseJsonHappyPath() {
        // 3 entries: FTARG@(16,32), TNT@(48,64), GOLD@(80,96)
        String json = "[[0,16,32],[32,48,64],[6,80,96]]";
        int[][] objs = LevelLoader.parseJson(json);
        assertEquals(3, objs.length);
        assertArrayEquals(new int[]{ 0, 16, 32}, objs[0]);
        assertArrayEquals(new int[]{32, 48, 64}, objs[1]);
        assertArrayEquals(new int[]{ 6, 80, 96}, objs[2]);
    }

    @Test
    void parseJsonEmptyArray() {
        int[][] objs = LevelLoader.parseJson("[]");
        assertEquals(0, objs.length);
    }

    @Test
    void parseJsonIgnoresExtraFields() {
        // Only the first 3 elements per entry are read; extras are skipped.
        String json = "[[5,16,32,99,\"extra\"]]";
        int[][] objs = LevelLoader.parseJson(json);
        assertEquals(1, objs.length);
        assertArrayEquals(new int[]{5, 16, 32}, objs[0]);
    }
}
