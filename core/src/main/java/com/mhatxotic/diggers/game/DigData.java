package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.Dir;

import java.util.HashMap;
import java.util.Map;

/**
 * Static dig-tile lookup tables. Port of oDigData and oDugRandShaftData from data.lua.
 *
 * Structure per direction:
 *   int[][][] groups — outer: groups, inner[0]: {fromOver}, inner[1..n]: sub-entries
 *
 * Sub-entry format (7 elements):
 *   { matchAbove, matchBelow, matchCentre, setOver, setAbove, setBelow, flags }
 *   Use NO = Integer.MIN_VALUE for nil (no constraint / no change).
 *
 * Special setOver values:
 *   -1 → random horizontal shaft tile (one of RAND_H)
 *   -2 → random vertical shaft tile   (one of RAND_V)
 *
 * DF flags (on success):
 *   DF_OB (0x1) — set BUSY flag
 *   DF_OI (0x2) — clear BUSY flag
 *   DF_OG (0x4) — roll for treasure spawn
 *   DF_OX (0x8) — extension (not in original game)
 */
public final class DigData {

    private DigData() {}

    /** Sentinel: nil in Lua → no match constraint / no tile change. */
    static final int NO = Integer.MIN_VALUE;

    static final int DF_OB = 0x1;
    static final int DF_OI = 0x2;
    static final int DF_OG = 0x4;
    static final int DF_OX = 0x8;

    /** Random horizontal shaft tile IDs (oDugRandShaftData[-1]). */
    static final int[] RAND_H = { 150, 170, 171 };
    /** Random vertical shaft tile IDs (oDugRandShaftData[-2]). */
    static final int[] RAND_V = { 150, 172, 172 };

    private static final Map<Integer, int[][][]> DATA = new HashMap<>();

    static {
        // ── DIR.UL ──────────────────────────────────────────────────────────
        DATA.put(Dir.UL, new int[][][] {
            { {3},
              {3, NO, 12, 208, 207, NO, DF_OB}, {3, NO, NO, 44, NO, NO, DF_OB},
              {7, NO, 12, 208, NO, NO, DF_OB},  {7, NO, NO, 44, NO, NO, DF_OB},
              {95, NO, 12, 208, NO, NO, DF_OB}, {96, NO, NO, 44, NO, NO, DF_OB},
              {150, NO, 12, 208, NO, NO, DF_OB},{150, NO, NO, 44, NO, NO, DF_OB},
              {170, NO, 12, 208, NO, NO, DF_OB},{170, NO, NO, 44, NO, NO, DF_OB},
              {171, NO, 12, 208, NO, NO, DF_OB},{171, NO, NO, 44, NO, NO, DF_OB},
              {172, NO, 12, 208, NO, NO, DF_OB},{172, NO, NO, 44, NO, NO, DF_OB} },
            { {44},
              {3, NO, NO, 203, 45, NO, DF_OB}, {NO, NO, NO, 203, NO, NO, DF_OB} },
            { {203},
              {45, NO, NO, 12, 10, NO, DF_OB}, {NO, NO, NO, 12, NO, NO, DF_OB} },
            { {208},
              {207, NO, NO, 11, 209, NO, DF_OB}, {NO, NO, NO, 11, NO, NO, DF_OI|DF_OG} },
            { {11},
              {NO, NO, 11, NO, 9, NO, DF_OI|DF_OG} },
            { {52}, {NO, NO, NO, 236, NO, NO, DF_OI|DF_OX} },
            { {53}, {NO, NO, NO, 236, NO, NO, DF_OI|DF_OX} },
        });

        // ── DIR.UR ──────────────────────────────────────────────────────────
        DATA.put(Dir.UR, new int[][][] {
            { {3},
              {3, NO, 6, 33, 32, NO, DF_OB},  {3, NO, NO, 26, NO, NO, DF_OB},
              {7, NO, 6, 33, NO, NO, DF_OB},  {7, NO, NO, 26, NO, NO, DF_OB},
              {95, NO, 6, 33, NO, NO, DF_OB}, {96, NO, NO, 26, NO, NO, DF_OB},
              {150, NO, 6, 33, NO, NO, DF_OB},{150, NO, NO, 26, NO, NO, DF_OB},
              {170, NO, 6, 33, NO, NO, DF_OB},{170, NO, NO, 26, NO, NO, DF_OB},
              {171, NO, 6, 33, NO, NO, DF_OB},{171, NO, NO, 26, NO, NO, DF_OB},
              {172, NO, 6, 33, NO, NO, DF_OB},{172, NO, NO, 26, NO, NO, DF_OB} },
            { {26},
              {3, NO, NO, 28, 27, NO, DF_OB}, {NO, NO, NO, 28, NO, NO, DF_OB} },
            { {28},
              {27, NO, NO, 6, 4, NO, DF_OB},  {NO, NO, NO, 6, NO, NO, DF_OB} },
            { {33},
              {32, NO, NO, 8, 34, NO, DF_OB}, {NO, NO, NO, 8, NO, NO, DF_OI|DF_OG} },
            { {8},
              {NO, NO, 8, NO, 5, NO, DF_OI|DF_OG} },
            { {52}, {NO, NO, NO, 235, NO, NO, DF_OI|DF_OX} },
            { {53}, {NO, NO, NO, 235, NO, NO, DF_OI|DF_OX} },
        });

        // ── DIR.L ───────────────────────────────────────────────────────────
        DATA.put(Dir.L, new int[][][] {
            { {3},   {NO, NO, NO, 230, NO, NO, DF_OB} },
            { {4},   {NO, NO, NO, 5,   NO, NO, DF_OB} },
            { {10},  {NO, NO, NO, 9,   NO, NO, DF_OB} },
            { {230}, {NO, NO, NO, 231, NO, NO, DF_OB} },
            { {231}, {NO, NO, NO, 232, NO, NO, DF_OB} },
            { {232}, {NO, NO, NO, -1,  NO, NO, DF_OI|DF_OG} },
            { {8},   {NO, NO, NO, 6,   NO, NO, DF_OB|DF_OG} },
            { {11},  {NO, NO, NO, 12,  NO, NO, DF_OB|DF_OG} },
            { {10},  {NO, NO, NO, 9,   NO, NO, DF_OB|DF_OG} },  // unreachable (dup fromOver)
            { {9},   {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {49},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {50},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {52},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {53},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {55},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {56},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {61},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {6},   {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {173}, {NO, NO, NO, 174, NO, NO, DF_OB} },
            { {174}, {NO, NO, NO, 175, NO, NO, DF_OB} },
            { {175}, {NO, NO, NO, -1,  NO, NO, DF_OI|DF_OG} },
            { {13},  {NO, NO, NO, 5,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {14},  {NO, NO, NO, 6,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {15},  {NO, NO, NO, 12,  NO, NO, DF_OI|DF_OG|DF_OX} },
            { {16},  {NO, NO, NO, 9,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {46},  {NO, NO, NO, 5,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {51},  {NO, NO, NO, 12,  NO, NO, DF_OI|DF_OG|DF_OX} },
            { {54},  {NO, NO, NO, 9,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {57},  {NO, NO, NO, 6,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {235}, {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {227}, {NO, NO, NO, 228, NO, NO, DF_OB|DF_OX} },
            { {228}, {NO, NO, NO, 229, NO, NO, DF_OB|DF_OX} },
            { {229}, {NO, NO, NO, -1,  NO, NO, DF_OI|DF_OG|DF_OX} },
        });

        // ── DIR.R ───────────────────────────────────────────────────────────
        DATA.put(Dir.R, new int[][][] {
            { {3},   {NO, NO, NO, 227, NO, NO, DF_OB} },
            { {4},   {NO, NO, NO, 5,   NO, NO, DF_OB} },
            { {10},  {NO, NO, NO, 9,   NO, NO, DF_OB} },
            { {227}, {NO, NO, NO, 228, NO, NO, DF_OB} },
            { {228}, {NO, NO, NO, 229, NO, NO, DF_OB} },
            { {229}, {NO, NO, NO, -1,  NO, NO, DF_OI|DF_OG} },
            { {8},   {NO, NO, NO, 6,   NO, NO, DF_OB|DF_OG} },
            { {11},  {NO, NO, NO, 12,  NO, NO, DF_OB|DF_OG} },
            { {4},   {NO, NO, NO, 5,   NO, NO, DF_OB|DF_OG} },  // unreachable (dup fromOver)
            { {5},   {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {49},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {50},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {52},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {53},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {55},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {56},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {58},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {12},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {173}, {NO, NO, NO, 174, NO, NO, DF_OB} },
            { {174}, {NO, NO, NO, 175, NO, NO, DF_OB} },
            { {175}, {NO, NO, NO, -1,  NO, NO, DF_OI|DF_OG} },
            { {13},  {NO, NO, NO, 5,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {14},  {NO, NO, NO, 6,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {15},  {NO, NO, NO, 12,  NO, NO, DF_OI|DF_OG|DF_OX} },
            { {16},  {NO, NO, NO, 9,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {46},  {NO, NO, NO, 5,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {51},  {NO, NO, NO, 12,  NO, NO, DF_OI|DF_OG|DF_OX} },
            { {54},  {NO, NO, NO, 9,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {57},  {NO, NO, NO, 6,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {236}, {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {230}, {NO, NO, NO, 231, NO, NO, DF_OB|DF_OX} },
            { {231}, {NO, NO, NO, 232, NO, NO, DF_OB|DF_OX} },
            { {232}, {NO, NO, NO, -1,  NO, NO, DF_OI|DF_OG|DF_OX} },
        });

        // ── DIR.DL ──────────────────────────────────────────────────────────
        DATA.put(Dir.DL, new int[][][] {
            { {3},
              {NO, 3,   5,  23, NO,  24, DF_OB}, {NO, 3,  NO,  17, NO, NO, DF_OB},
              {NO, 7,   5,  23, NO,  NO, DF_OB}, {NO, 7,  NO,  17, NO, NO, DF_OB},
              {NO, 150, 5,  23, NO,  NO, DF_OB}, {NO, 150,NO,  17, NO, NO, DF_OB},
              {NO, 170, 5,  23, NO,  NO, DF_OB}, {NO, 170,NO,  17, NO, NO, DF_OB},
              {NO, 171, 5,  23, NO,  NO, DF_OB}, {NO, 171,NO,  17, NO, NO, DF_OB},
              {NO, 172, 5,  23, NO,  NO, DF_OB}, {NO, 172,NO,  17, NO, NO, DF_OB} },
            { {17},
              {NO, 3,  NO, 18, NO, 19, DF_OB}, {NO, NO, NO, 18, NO, NO, DF_OB} },
            { {18},
              {NO, 19, NO,  5, NO,  8, DF_OB}, {NO, NO, NO,  5, NO, NO, DF_OB} },
            { {23},
              {NO, 24, NO,  4, NO, 25, DF_OB}, {NO, NO, NO,  4, NO, NO, DF_OI|DF_OG} },
            { {4},
              {NO, NO, NO, NO, NO,  6, DF_OI|DF_OG} },
        });

        // ── DIR.D ───────────────────────────────────────────────────────────
        DATA.put(Dir.D, new int[][][] {
            { {3},   {NO, NO, NO, 173, NO, NO, DF_OB} },
            { {173}, {NO, NO, NO, 174, NO, NO, DF_OB} },
            { {174}, {NO, NO, NO, 175, NO, NO, DF_OB} },
            { {175}, {NO, NO, NO, -2,  NO, NO, DF_OI|DF_OG} },
            { {8},   {NO, NO, NO, 6,   NO, NO, DF_OB} },
            { {11},  {NO, NO, NO, 12,  NO, NO, DF_OB} },
            { {4},   {NO, NO, NO, 5,   NO, NO, DF_OB} },
            { {10},  {NO, NO, NO, 9,   NO, NO, DF_OB} },
            { {5},   {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {9},   {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {47},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {48},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {52},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {53},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {12},  {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {6},   {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG} },
            { {13},  {NO, NO, NO, 5,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {14},  {NO, NO, NO, 6,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {15},  {NO, NO, NO, 12,  NO, NO, DF_OI|DF_OG|DF_OX} },
            { {16},  {NO, NO, NO, 9,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {46},  {NO, NO, NO, 5,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {51},  {NO, NO, NO, 12,  NO, NO, DF_OI|DF_OG|DF_OX} },
            { {54},  {NO, NO, NO, 9,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {57},  {NO, NO, NO, 6,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {235}, {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG|DF_OX} },
            { {236}, {NO, NO, NO, 7,   NO, NO, DF_OI|DF_OG|DF_OX} },
        });

        // ── DIR.DR ──────────────────────────────────────────────────────────
        DATA.put(Dir.DR, new int[][][] {
            { {3},
              {NO, 3,   9,  41, NO,  42, DF_OB}, {NO, 3,  NO,  35, NO, NO, DF_OB},
              {NO, 7,   9,  41, NO,  NO, DF_OB}, {NO, 7,  NO,  35, NO, NO, DF_OB},
              {NO, 150, 9,  41, NO,  NO, DF_OB}, {NO, 150,NO,  35, NO, NO, DF_OB},
              {NO, 170, 9,  41, NO,  NO, DF_OB}, {NO, 170,NO,  35, NO, NO, DF_OB},
              {NO, 171, 9,  41, NO,  NO, DF_OB}, {NO, 171,NO,  35, NO, NO, DF_OB},
              {NO, 172, 9,  41, NO,  NO, DF_OB}, {NO, 172,NO,  35, NO, NO, DF_OB} },
            { {35},
              {NO, 3,  NO, 36, NO, 37, DF_OB}, {NO, NO, NO, 36, NO, NO, DF_OB} },
            { {36},
              {NO, 37, NO,  9, NO, 11, DF_OB}, {NO, NO, NO,  9, NO, NO, DF_OB} },
            { {41},
              {NO, 42, NO, 10, NO, 43, DF_OB}, {NO, NO, NO, 10, NO, NO, DF_OI|DF_OG} },
            { {10},
              {NO, NO, NO, NO, NO, 12, DF_OI|DF_OG} },
        });
    }

    /** Returns dig groups for the given direction, or null if none. */
    public static int[][][] groupsFor(int dir) {
        return DATA.get(dir);
    }
}
