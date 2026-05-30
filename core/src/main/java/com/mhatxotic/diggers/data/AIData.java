package com.mhatxotic.diggers.data;

/**
 * AI behavior lookup tables. Port of aAIChoicesData and aDigBlockData from data.lua.
 *
 * aAIChoicesData — 9 random dig-decision entries used by the AI when a dig
 *   attempt fails. Each entry records which direction failed, plus two
 *   {act, job, dir} triplets: one for when the path is blocked, one for when
 *   it is unblocked.
 *
 * aDigBlockData — per-job fallback action when a digger is horizontally
 *   blocked. Keyed by Job.* constant; returns an {act, job, dir} triplet.
 *
 * aDigTileData — treasure types that can randomly spawn when digging.
 */
public final class AIData {

    private AIData() {}

    // -----------------------------------------------------------------------
    // Action triplet: {act, job, dir}
    // Index constants for the triplet array
    // -----------------------------------------------------------------------
    public static final int T_ACT = 0;
    public static final int T_JOB = 1;
    public static final int T_DIR = 2;

    // -----------------------------------------------------------------------
    // Dig-choice table (aAIChoicesData)
    // Each row: { failedDir, int[3] blocked, int[3] unblocked }
    // -----------------------------------------------------------------------

    /** Index into a Choice entry: the direction that failed. */
    public static final int C_DIR      = 0;
    /** Index into a Choice entry: the blocked response triplet. */
    public static final int C_BLOCKED  = 1;
    /** Index into a Choice entry: the unblocked response triplet. */
    public static final int C_FREE     = 2;

    /**
     * AI dig-choice table. Port of aAIChoicesData.
     * Indexed randomly; each entry is Object[3]:
     *   [0] = Integer (failed direction, Dir.*)
     *   [1] = int[3]  {act, job, dir} when blocked
     *   [2] = int[3]  {act, job, dir} when unblocked
     */
    public static final Object[][] AI_CHOICES = {
        { Dir.L,  new int[]{ Act.WALK, Job.DIGDOWN, Dir.TCTR }, new int[]{ Act.WALK, Job.DIG,     Dir.L    } },
        { Dir.R,  new int[]{ Act.WALK, Job.DIGDOWN, Dir.TCTR }, new int[]{ Act.WALK, Job.DIG,     Dir.R    } },
        { Dir.UL, new int[]{ Act.WALK, Job.DIG,     Dir.L    }, new int[]{ Act.WALK, Job.DIG,     Dir.UL   } },
        { Dir.UR, new int[]{ Act.WALK, Job.DIG,     Dir.R    }, new int[]{ Act.WALK, Job.DIG,     Dir.UR   } },
        { Dir.DL, new int[]{ Act.WALK, Job.DIG,     Dir.L    }, new int[]{ Act.WALK, Job.DIG,     Dir.DL   } },
        { Dir.DR, new int[]{ Act.WALK, Job.DIG,     Dir.R    }, new int[]{ Act.WALK, Job.DIG,     Dir.DR   } },
        { Dir.L,  new int[]{ Act.WALK, Job.DIGDOWN, Dir.TCTR }, new int[]{ Act.WALK, Job.SEARCH,  Dir.L    } },
        { Dir.R,  new int[]{ Act.WALK, Job.DIGDOWN, Dir.TCTR }, new int[]{ Act.WALK, Job.SEARCH,  Dir.R    } },
        { Dir.D,  new int[]{ Act.WALK, Job.DIG,     Dir.LR   }, new int[]{ Act.WALK, Job.DIGDOWN, Dir.TCTR } },
    };

    // -----------------------------------------------------------------------
    // Pre-allocated blocked-action triplets (aDigBlockData)
    // -----------------------------------------------------------------------
    private static final int[] BLK_STOP   = { Act.STOP, Job.NONE,   Dir.NONE     };
    private static final int[] BLK_BOUNCE = { Act.KEEP, Job.BOUNCE, Dir.OPPOSITE };
    private static final int[] BLK_DIG    = { Act.DIG,  Job.DIG,    Dir.KEEP     };
    private static final int[] BLK_SEARCH = { Act.KEEP, Job.SEARCH, Dir.OPPOSITE };

    /**
     * Returns the {act, job, dir} triplet to apply when a digger is
     * horizontally blocked, given its current job. Port of aDigBlockData.
     * Never returns null.
     */
    public static int[] getBlockedAction(int job) {
        if (job == Job.BOUNCE || job == Job.INDANGER) return BLK_BOUNCE;
        if (job == Job.DIG)                           return BLK_DIG;
        if (job == Job.SEARCH)                        return BLK_SEARCH;
        return BLK_STOP; // NONE, DIGDOWN, HOME, PHASE, KEEP, KNDD
    }

    // -----------------------------------------------------------------------
    // Treasure spawn table (aDigTileData)
    // -----------------------------------------------------------------------

    /**
     * Treasure object types that can spawn when a digger digs. Port of
     * aDigTileData. A random element is chosen by CreateDigTreasure().
     */
    public static final int[] DIG_TILES = {
        Typ.EMERALD, Typ.RUBY, Typ.DIAMOND, Typ.GOLD
    };
}
