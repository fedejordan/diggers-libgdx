package com.mhatxotic.diggers.data;

/**
 * Static metadata for each of the 34 playable zones. Port of aLevelsData from data.lua.
 *
 * Fields mirror the Lua record: n (name), f (level filename), t.f (terrain prefix),
 * w.r (Zogs required to win). Indices are 0-based (Lua used 1-based).
 *
 * Terrain prefixes map to scene images: "{terrain}ss.png" (e.g. "rockss.png").
 * Win requirements come from aSkillLevels: 600 / 1000 / 1300 / 1500 / 2100.
 */
public final class LevelInfo {

    public final int    index;
    public final String name;
    public final String filename;   // level file base name (e.g. "azerg")
    public final String terrain;    // terrain file prefix  (e.g. "rock")
    public final int    winReq;     // Zogs required to win this zone

    private LevelInfo(int index, String name, String filename, String terrain, int winReq) {
        this.index    = index;
        this.name     = name;
        this.filename = filename;
        this.terrain  = terrain;
        this.winReq   = winReq;
    }

    // -------------------------------------------------------------------------
    // 34 zones — order matches aLevelsData in data.lua (0-based)
    // -------------------------------------------------------------------------
    public static final LevelInfo[] LEVELS = {
        new LevelInfo( 0, "AZERG",     "azerg",     "rock",      600),
        new LevelInfo( 1, "DHOBBS",    "dhobbs",    "grass",     600),
        new LevelInfo( 2, "ELEEVATE",  "eleevate",  "grass",     600),
        new LevelInfo( 3, "DEENA",     "deena",     "grass",     600),
        new LevelInfo( 4, "JUHSTYN",   "juhstyn",   "islands",   600),
        new LevelInfo( 5, "FUJALE",    "fujale",    "grass",    1000),
        new LevelInfo( 6, "HAEWOULD",  "haewould",  "grass",     600),
        new LevelInfo( 7, "SAIRRUHR",  "sairruhr",  "jungle",   1000),
        new LevelInfo( 8, "TRARGHE",   "trarghe",   "jungle",    600),
        new LevelInfo( 9, "KURVELYNN", "kurvelynn", "mountain", 1300),
        new LevelInfo(10, "SQUEEK",    "squeek",    "jungle",   1300),
        new LevelInfo(11, "MYKEBORL",  "mykeborl",  "desert",   1300),
        new LevelInfo(12, "ZORLYACK",  "zorlyack",  "rock",     1300),
        new LevelInfo(13, "FTARGUS",   "ftargus",   "rock",     1300),
        new LevelInfo(14, "TRAISA",    "traisa",    "desert",   1300),
        new LevelInfo(15, "KLINDYKE",  "klindyke",  "mountain", 1300),
        new LevelInfo(16, "EEANZONE",  "eeanzone",  "grass",    1300),
        new LevelInfo(17, "CHYEISHIR", "chyeishir", "grass",    1300),
        new LevelInfo(18, "DJENNEEE",  "djenneee",  "snow",     1300),
        new LevelInfo(19, "DWINDERA",  "dwindera",  "snow",     1300),
        new LevelInfo(20, "TWANG",     "twang",     "jungle",   1300),
        new LevelInfo(21, "HABBARD",   "habbard",   "mountain", 1300),
        new LevelInfo(22, "BENJAR",    "benjar",    "desert",   1300),
        new LevelInfo(23, "SHRUBREE",  "shrubree",  "jungle",   1500),
        new LevelInfo(24, "BAROK",     "barok",     "islands",  1500),
        new LevelInfo(25, "MUHLAHRD",  "muhlahrd",  "desert",   1500),
        new LevelInfo(26, "CHONSKEE",  "chonskee",  "rock",     1500),
        new LevelInfo(27, "PURTH",     "purth",     "mountain", 1500),
        new LevelInfo(28, "ANKH",      "ankh",      "snow",     1500),
        new LevelInfo(29, "ZELIOS",    "zelios",    "snow",     2100),
        new LevelInfo(30, "FRUER",     "fruer",     "islands",  2100),
        new LevelInfo(31, "KLARSH",    "klarsh",    "jungle",   2100),
        new LevelInfo(32, "SUHMNER",   "suhmner",   "islands",  2100),
        new LevelInfo(33, "SIMTOB",    "simtob",    "jungle",   2100),
    };

    public static LevelInfo get(int zeroBasedIndex) {
        return LEVELS[zeroBasedIndex];
    }
}
