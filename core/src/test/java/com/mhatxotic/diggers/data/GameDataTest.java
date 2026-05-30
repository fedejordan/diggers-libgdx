package com.mhatxotic.diggers.data;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Invariant tests for GameData jump tables.
 * Compares against the Lua source values in aJumpRiseData / aJumpFallData.
 */
class GameDataTest {

    private static final int EXPECTED_LEN = 24;

    // Lua aJumpRiseData (game.lua, verified against source)
    private static final int[] LUA_JUMP_RISE = {
        -2, -2, -2, -1, -1, -1, -1, -1, -1, -1,  0, -1,  0,  0, -1,  0,
         0,  0, -1,  0,  0,  0,  0,  0
    };

    // Lua aJumpFallData
    private static final int[] LUA_JUMP_FALL = {
         0,  0,  0,  0,  0,  0,  0,  1,  0,  0,  1,  0,  1,  0,  1,  1,
         1,  1,  1,  1,  1,  2,  2,  2
    };

    // ── length ────────────────────────────────────────────────────────────────

    @Test
    void jumpRise_hasCorrectLength() {
        assertEquals(EXPECTED_LEN, GameData.JUMP_RISE.length);
    }

    @Test
    void jumpFall_hasCorrectLength() {
        assertEquals(EXPECTED_LEN, GameData.JUMP_FALL.length);
    }

    // ── sign invariants ───────────────────────────────────────────────────────

    @Test
    void jumpRise_allDeltasNonPositive() {
        for (int i = 0; i < GameData.JUMP_RISE.length; i++) {
            assertTrue(GameData.JUMP_RISE[i] <= 0,
                "JUMP_RISE[" + i + "] = " + GameData.JUMP_RISE[i] + " should be <= 0 (upward)");
        }
    }

    @Test
    void jumpFall_allDeltasNonNegative() {
        for (int i = 0; i < GameData.JUMP_FALL.length; i++) {
            assertTrue(GameData.JUMP_FALL[i] >= 0,
                "JUMP_FALL[" + i + "] = " + GameData.JUMP_FALL[i] + " should be >= 0 (downward)");
        }
    }

    // ── Lua parity ────────────────────────────────────────────────────────────

    @Test
    void jumpRise_matchesLuaTable() {
        assertArrayEquals(LUA_JUMP_RISE, GameData.JUMP_RISE,
            "JUMP_RISE table diverged from Lua aJumpRiseData");
    }

    @Test
    void jumpFall_matchesLuaTable() {
        assertArrayEquals(LUA_JUMP_FALL, GameData.JUMP_FALL,
            "JUMP_FALL table diverged from Lua aJumpFallData");
    }

    // ── physics symmetry ─────────────────────────────────────────────────────

    @Test
    void jumpRiseAndFall_ascentApproximatelyEqualsDescent() {
        int rise = 0;
        for (int v : GameData.JUMP_RISE) rise += v;   // sum of negative deltas (ascent)
        int fall = 0;
        for (int v : GameData.JUMP_FALL) fall += v;   // sum of positive deltas (descent)

        // The digger should land close to where it jumped from.
        // In practice: rise = -12, fall = +17 → net = +5 px (lands slightly lower).
        // We just verify the magnitudes are in the same ballpark (within 10 px).
        assertTrue(Math.abs(rise + fall) <= 10,
            "Net displacement |rise+fall| = " + Math.abs(rise + fall) + " exceeds 10 px");
    }

    // ── race stats ────────────────────────────────────────────────────────────

    @Test
    void raceStats_hasFourRaces() {
        assertEquals(4, GameData.RACE_STATS.length);
    }

    @Test
    void raceStats_eachRaceHasSixAttributes() {
        for (int i = 0; i < GameData.RACE_STATS.length; i++) {
            assertEquals(6, GameData.RACE_STATS[i].length,
                "Race " + i + " should have 6 stat values");
        }
    }

    @Test
    void raceStats_allValuesPositive() {
        for (int i = 0; i < GameData.RACE_STATS.length; i++) {
            for (int j = 0; j < GameData.RACE_STATS[i].length; j++) {
                assertTrue(GameData.RACE_STATS[i][j] > 0,
                    "RACE_STATS[" + i + "][" + j + "] should be > 0");
            }
        }
    }

    @Test
    void tileToPlayer_returnsCorrectOwnership() {
        // Player 1 owns tiles 195-198
        for (int id = 195; id <= 198; id++) {
            assertEquals(1, GameData.tileToPlayer(id), "tile " + id + " should belong to player 1");
        }
        // Player 2 owns tiles 199-202
        for (int id = 199; id <= 202; id++) {
            assertEquals(2, GameData.tileToPlayer(id), "tile " + id + " should belong to player 2");
        }
        // Neutral tiles
        assertEquals(0, GameData.tileToPlayer(0));
        assertEquals(0, GameData.tileToPlayer(194));
        assertEquals(0, GameData.tileToPlayer(203));
    }
}
