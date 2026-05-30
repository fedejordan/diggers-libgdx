package com.mhatxotic.diggers.data;

/** Static game tables that don't belong to a specific enum. Port of data.lua constants. */
public final class GameData {
    private GameData() {}

    /** Y pixel delta per frame while a digger is jumping (rising). Port of aJumpRiseData. */
    public static final int[] JUMP_RISE = {
        -2, -2, -2, -1,  -1, -1, -1, -1,  -1, -1,  0, -1,   0,  0, -1,  0,
         0,  0, -1,  0,   0,  0,  0,  0
    };

    /** Y pixel delta per frame while a digger is falling. Port of aJumpFallData. */
    public static final int[] JUMP_FALL = {
         0,  0,  0,  0,   0,  0,  0,  1,   0,  0,  1,  0,   1,  0,  1,  1,
         1,  1,  1,  1,   1,  2,  2,  2
    };

    /** Race stats [STR, STA, DIG, PAT, ATP, INT] indexed by Typ.RACES order. */
    public static final float[][] RACE_STATS = {
        // FTARG
        { 25f, 50f, 37f, 32f, 35f, 42f },
        // HABBISH
        { 42f, 45f, 27f, 25f, 42f, 50f },
        // GRABLIN
        { 37f, 35f, 50f, 35f, 27f, 38f },
        // QUARRIOR
        { 50f, 27f, 20f, 50f, 48f, 25f }
    };

    /** Tile IDs that map to player ownership (195-198 = player 1, 199-202 = player 2). */
    public static int tileToPlayer(int tileId) {
        if (tileId >= 195 && tileId <= 198) return 1;
        if (tileId >= 199 && tileId <= 202) return 2;
        return 0;
    }
}
