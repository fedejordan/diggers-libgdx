package com.mhatxotic.diggers.data;

import com.mhatxotic.diggers.game.DigData;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Static invariants on data tables — run cheap, no Gdx dependency.
 * These guard against regressions when DigData / AIData / Ofl are edited.
 */
class DataInvariantTest {

    // ── DigData ───────────────────────────────────────────────────────────────

    @Test
    void digDataHasGroupsForEachDirection() {
        for (int dir : new int[]{ Dir.UL, Dir.U, Dir.UR, Dir.L, Dir.R, Dir.DL, Dir.D, Dir.DR }) {
            int[][][] groups = DigData.groupsFor(dir);
            if (dir == Dir.U) {
                assertNull(groups, "Dir.U should not be a dig direction");
            } else {
                assertNotNull(groups, "Direction " + dir + " missing dig groups");
                assertTrue(groups.length > 0, "Direction " + dir + " has empty groups");
            }
        }
    }

    @Test
    void digDataSubEntriesAreSevenWide() {
        int[][][] g = DigData.groupsFor(Dir.L);
        for (int[][] group : g) {
            for (int i = 1; i < group.length; i++) {
                int[] sub = group[i];
                assertEquals(7, sub.length,
                    "Sub-entry must be {matchA, matchB, matchC, setOver, setAbove, setBelow, flags}");
            }
        }
    }

    // ── AIData ────────────────────────────────────────────────────────────────

    @Test
    void aiChoicesHave3Slots() {
        for (Object[] row : AIData.AI_CHOICES) {
            assertEquals(3, row.length, "Each AI_CHOICES row is {dir, blocked, free}");
            assertTrue(row[AIData.C_DIR] instanceof Integer);
            assertTrue(row[AIData.C_BLOCKED] instanceof int[]);
            assertTrue(row[AIData.C_FREE]    instanceof int[]);
            assertEquals(3, ((int[]) row[AIData.C_BLOCKED]).length);
            assertEquals(3, ((int[]) row[AIData.C_FREE]).length);
        }
    }

    @Test
    void blockedActionFallbackForUnknownJob() {
        int[] result = AIData.getBlockedAction(0xDEADBEEF);
        assertNotNull(result);
        assertEquals(3, result.length);
        // Fallback is STOP/NONE/NONE
        assertEquals(Act.STOP, result[AIData.T_ACT]);
        assertEquals(Job.NONE, result[AIData.T_JOB]);
        assertEquals(Dir.NONE, result[AIData.T_DIR]);
    }

    @Test
    void treasureTypesContainExpectedGems() {
        // Lua line 247: { TYP.EMERALD, TYP.RUBY, TYP.DIAMOND, TYP.GOLD }
        java.util.Set<Integer> expected = new java.util.HashSet<>(java.util.Arrays.asList(
            Typ.EMERALD, Typ.RUBY, Typ.DIAMOND, Typ.GOLD));
        java.util.Set<Integer> actual = new java.util.HashSet<>();
        for (int t : AIData.DIG_TILES) actual.add(t);
        assertEquals(expected, actual);
    }

    // ── Ofl ───────────────────────────────────────────────────────────────────

    @Test
    void oflFlagsAreUnique() {
        // No two single-bit flags should share the same bit position.
        long[] flags = {
            Ofl.NOAI, Ofl.BUSY, Ofl.FALL, Ofl.LIVING, Ofl.ENEMY, Ofl.DELICATE,
            Ofl.INWATER, Ofl.PHASETARGET, Ofl.SOUNDLOOP, Ofl.NOANIMLOOP,
            Ofl.DIGGER, Ofl.REGENERATE, Ofl.JUMPRISE, Ofl.JUMPFALL,
            Ofl.FLOAT, Ofl.FLOATING, Ofl.HURTDIGGER, Ofl.PHASEDIGGER,
            Ofl.PICKUP, Ofl.PURSUEDIGGER, Ofl.SELLABLE, Ofl.TRACK,
            Ofl.TREASURE, Ofl.DANGEROUS, Ofl.WATERBASED, Ofl.BLOCK,
            Ofl.DEVICE, Ofl.CONSUME, Ofl.NOHOME, Ofl.STAMINABOOST,
            Ofl.TPMASTER
        };
        long combined = 0;
        for (long f : flags) {
            assertEquals(0, combined & f, "Duplicate Ofl bit detected: " + Long.toHexString(f));
            combined |= f;
        }
    }

    @Test
    void inverseFlagsMatchOriginals() {
        assertEquals(~Ofl.BUSY,    Ofl.iBUSY);
        assertEquals(~Ofl.FALL,    Ofl.iFALL);
        assertEquals(~Ofl.JUMP,    Ofl.iJUMP);
        assertEquals(~Ofl.INWATER, Ofl.iINWATER);
    }

    // ── LevelInfo ─────────────────────────────────────────────────────────────

    @Test
    void allThirtyFourLevelsExist() {
        assertEquals(34, LevelInfo.LEVELS.length, "Diggers has 34 zones");
        for (int i = 0; i < LevelInfo.LEVELS.length; i++) {
            LevelInfo li = LevelInfo.LEVELS[i];
            assertNotNull(li, "Level " + i + " missing");
            assertEquals(i, li.index, "Level index mismatch at " + i);
            assertNotNull(li.name);
            assertNotNull(li.filename);
            assertNotNull(li.terrain);
        }
    }
}
