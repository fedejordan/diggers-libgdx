package com.mhatxotic.diggers.engine;

import java.util.HashSet;
import java.util.Set;

/**
 * Global mutable game state shared across screens.
 * Mirrors oGlobalData from file.lua.
 */
public class GameState {

    public static final int ZOGS_TO_WIN = 17500;

    public int     bankBalance       = 0;
    public int     capitalCarried    = 0;
    public boolean gameSaved         = true;
    /** Slot index chosen in FileScreen (-1 = not set, no auto-save). */
    public int     saveSlot          = -1;
    public Set<Integer> levelsCompleted = new HashSet<>();
    public boolean newGame           = true;
    public int     percentCompleted  = 0;
    public Integer selectedLevel     = null;
    public Integer selectedRace      = null;
    public int     totalCapital      = 0;
    public int     totalExploration  = 0;
    public int     totalDeaths       = 0;
    public int     totalDug          = 0;
    public int     totalGemsFound    = 0;
    public int     totalGemsSold     = 0;
    public int     totalIncome       = 0;
    public int     totalEnemyKills   = 0;
    public int     totalPurchases    = 0;
    public int     totalHomicides    = 0;
    public int     totalTimeTaken    = 0;

    // Per-level end stats — populated by GameScreen before transitioning to EndScreen.
    public int     lastLevelGameTimeMins  = 0;
    public int     lastLevelOpponentMoney = 0;
    public int     lastLevelSalary        = 0;
    public int     lastLevelDeadCost      = 0;

    /**
     * Snapshot of the final level state used by PostScreen to render the
     * post-mortem world map (port of RenderTerrain + RenderObjects in
     * post.lua). Populated by GameScreen.handleEndCondition before the
     * screen transition.
     *
     * <p>{@code lastLevelTiles}: 16-bit tile ids (LEVEL_W × LEVEL_H = 16384).
     * <p>{@code lastLevelObjects}: per-object snapshot tuple {typeId, pixX,
     * pixY, sprite, dir, health}. Six ints per row.
     * <p>{@code lastLevelTerrain}: terrain asset key (grass/desert/...).
     * Null when no snapshot is available (e.g. rage-quit before any level).
     */
    public short[] lastLevelTiles   = null;
    public int[][] lastLevelObjects = null;
    public String  lastLevelTerrain = null;

    // Object snapshot tuple indices (lastLevelObjects[i][N]).
    public static final int LO_TYP    = 0;
    public static final int LO_PIX_X  = 1;
    public static final int LO_PIX_Y  = 2;
    public static final int LO_SPRITE = 3;
    public static final int LO_DIR    = 4;
    public static final int LO_HEALTH = 5;
    public static final int LO_WIDTH  = 6;

    public void reset() {
        bankBalance      = 0;
        capitalCarried   = 0;
        gameSaved        = true;
        saveSlot         = -1;
        levelsCompleted  = new HashSet<>();
        newGame          = true;
        percentCompleted = 0;
        selectedLevel    = null;
        selectedRace     = null;
        totalCapital     = 0;
        totalExploration = 0;
        totalDeaths      = 0;
        totalDug         = 0;
        totalGemsFound   = 0;
        totalGemsSold    = 0;
        totalIncome      = 0;
        totalEnemyKills  = 0;
        totalPurchases   = 0;
        totalHomicides   = 0;
        totalTimeTaken   = 0;
        // Clear last-level snapshot so PostScreen doesn't render stale data
        // after a fresh game start (R68-H3).
        lastLevelGameTimeMins  = 0;
        lastLevelOpponentMoney = 0;
        lastLevelSalary        = 0;
        lastLevelDeadCost      = 0;
        lastLevelTiles         = null;
        lastLevelObjects       = null;
        lastLevelTerrain       = null;
    }

    public boolean isReadyToPlay() {
        return selectedLevel != null && selectedRace != null;
    }
}
