package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.ObjectData;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-player runtime state. Port of the oPlr table built by CreatePlayer()
 * in game.lua.
 *
 * Two instances are created per game: player 1 (human or AI) and player 2
 * (always AI). The active player is tracked by GameScreen.
 */
public final class PlayerState {

    // -----------------------------------------------------------------------
    // Identity
    // -----------------------------------------------------------------------
    /** 1-based player index (1 = active/human, 2 = opponent). */
    public int    index;             // I
    /** Race type (Typ.*). */
    public int    raceId;            // R
    /** Race object definition snapshot. */
    public ObjectData.Def raceDef;   // RD
    /** True if this player is AI-controlled. */
    public boolean isAI;             // AI

    // -----------------------------------------------------------------------
    // Diggers
    // -----------------------------------------------------------------------
    /** The 5 diggers belonging to this player. */
    public final List<GameObject> diggers = new ArrayList<>(5);  // D
    /** Number of diggers still alive. */
    public int    diggerCount;       // DC

    // -----------------------------------------------------------------------
    // Economy
    // -----------------------------------------------------------------------
    /** Current Zargon balance. */
    public int    money;             // M
    /** Gems sold this level. */
    public int    gemsSold;          // GS
    /** Purchases made this level. */
    public int    purchases;         // PUR
    /** Total income received. */
    public int    totalIncome;       // GI

    // -----------------------------------------------------------------------
    // Stats
    // -----------------------------------------------------------------------
    /** Dirt tiles dug. */
    public int    dug;               // DUG
    /** Gems found. */
    public int    gemsFound;         // GEM
    /** Enemies (OFL.ENEMY) killed. */
    public int    enemiesKilled;     // EK
    /** Lifeforms (OFL.LIVING) killed. */
    public int    livingKilled;      // LK

    // -----------------------------------------------------------------------
    // Home / spawn position
    // -----------------------------------------------------------------------
    /** Home point X pixel. */
    public int    homeX;             // HX
    /** Home point Y pixel. */
    public int    homeY;             // HY
    /** Screen-scroll start X pixel. */
    public int    scrollX;           // SX
    /** Screen-scroll start Y pixel. */
    public int    scrollY;           // SY

    // -----------------------------------------------------------------------
    // Shroud
    // -----------------------------------------------------------------------
    /** Whether diggers belonging to this player auto-unshroud the map. */
    public boolean autoUnshroud;     // US

    // -----------------------------------------------------------------------
    // Constructor
    // -----------------------------------------------------------------------
    public PlayerState(int index, int raceId, ObjectData.Def raceDef,
                       boolean isAI, int homeX, int homeY) {
        this.index       = index;
        this.raceId      = raceId;
        this.raceDef     = raceDef;
        this.isAI        = isAI;
        this.homeX       = homeX;
        this.homeY       = homeY;
        this.diggerCount = 5;
        this.money       = 100;
    }
}
