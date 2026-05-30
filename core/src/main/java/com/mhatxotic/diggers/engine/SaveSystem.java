package com.mhatxotic.diggers.engine;

import java.util.HashSet;
import java.util.Set;

/**
 * Save/load to one of 4 slots, persisted via CvarSystem under keys
 * {@code gam_data1} - {@code gam_data4}. Mirrors the slot system from FileScreen
 * in the original Lua engine; the save format is a flat semicolon-delimited
 * key=value string (no JSON dependency required for desktop or mobile builds).
 *
 * Format example:
 * {@code bank=42;cap=100;lvls=1,3,5;dug=120;...}
 *
 * Backwards compatibility: missing keys fall back to default values via the
 * loadInt/loadString helpers, so adding new fields won't break old saves.
 */
public final class SaveSystem {

    /** Number of save slots — must stay in sync with {@code FileScreen}. */
    public static final int SLOT_COUNT = 5;
    private static final String CVAR_PREFIX = "gam_data";

    private final CvarSystem cvar;

    public SaveSystem(CvarSystem cvar) { this.cvar = cvar; }

    // ── Save ──────────────────────────────────────────────────────────────────

    /** Returns true if the slot already has data. */
    public boolean isOccupied(int slotZeroBased) {
        return !cvar.getString(key(slotZeroBased), "").isEmpty();
    }

    /** Persists {@code state} into the given slot. */
    public void save(int slotZeroBased, GameState state) {
        StringBuilder sb = new StringBuilder(256);
        appendInt(sb, "bank",    state.bankBalance);
        appendInt(sb, "cap",     state.capitalCarried);
        appendInt(sb, "pct",     state.percentCompleted);
        appendInt(sb, "tcap",    state.totalCapital);
        appendInt(sb, "texp",    state.totalExploration);
        appendInt(sb, "tdth",    state.totalDeaths);
        appendInt(sb, "tdug",    state.totalDug);
        appendInt(sb, "tgf",     state.totalGemsFound);
        appendInt(sb, "tgs",     state.totalGemsSold);
        appendInt(sb, "tinc",    state.totalIncome);
        appendInt(sb, "tek",     state.totalEnemyKills);
        appendInt(sb, "tpur",    state.totalPurchases);
        appendInt(sb, "thom",    state.totalHomicides);
        appendInt(sb, "ttim",    state.totalTimeTaken);
        appendInt(sb, "ng",      state.newGame ? 1 : 0);
        if (state.selectedRace != null) appendInt(sb, "race", state.selectedRace);
        appendIntSet(sb, "lvls", state.levelsCompleted);
        cvar.setString(key(slotZeroBased), sb.toString());
        state.gameSaved = true;
    }

    // ── Load ──────────────────────────────────────────────────────────────────

    /**
     * Reads slot data into {@code state}. Returns true on success; false if
     * the slot is empty (state is left untouched in that case).
     */
    public boolean load(int slotZeroBased, GameState state) {
        String raw = cvar.getString(key(slotZeroBased), "");
        if (raw.isEmpty()) return false;

        java.util.Map<String, String> kv = parse(raw);
        state.bankBalance      = intOf(kv, "bank", 0);
        state.capitalCarried   = intOf(kv, "cap",  0);
        state.percentCompleted = intOf(kv, "pct",  0);
        state.totalCapital     = intOf(kv, "tcap", 0);
        state.totalExploration = intOf(kv, "texp", 0);
        state.totalDeaths      = intOf(kv, "tdth", 0);
        state.totalDug         = intOf(kv, "tdug", 0);
        state.totalGemsFound   = intOf(kv, "tgf",  0);
        state.totalGemsSold    = intOf(kv, "tgs",  0);
        state.totalIncome      = intOf(kv, "tinc", 0);
        state.totalEnemyKills  = intOf(kv, "tek",  0);
        state.totalPurchases   = intOf(kv, "tpur", 0);
        state.totalHomicides   = intOf(kv, "thom", 0);
        state.totalTimeTaken   = intOf(kv, "ttim", 0);
        state.newGame          = intOf(kv, "ng",   0) != 0;
        if (kv.containsKey("race")) state.selectedRace = intOf(kv, "race", 0);
        state.levelsCompleted  = intSetOf(kv, "lvls");
        state.gameSaved        = true;
        return true;
    }

    /** Wipes a slot. */
    public void erase(int slotZeroBased) {
        cvar.setString(key(slotZeroBased), "");
    }

    // ── Internals ─────────────────────────────────────────────────────────────

    private static String key(int slotZeroBased) { return CVAR_PREFIX + (slotZeroBased + 1); }

    private static void appendInt(StringBuilder sb, String key, int value) {
        if (sb.length() > 0) sb.append(';');
        sb.append(key).append('=').append(value);
    }

    private static void appendIntSet(StringBuilder sb, String key, Set<Integer> set) {
        if (sb.length() > 0) sb.append(';');
        sb.append(key).append('=');
        boolean first = true;
        for (Integer v : set) {
            if (!first) sb.append(',');
            sb.append(v);
            first = false;
        }
    }

    private static java.util.Map<String, String> parse(String raw) {
        java.util.Map<String, String> kv = new java.util.HashMap<>();
        for (String pair : raw.split(";")) {
            int eq = pair.indexOf('=');
            if (eq <= 0) continue;
            kv.put(pair.substring(0, eq), pair.substring(eq + 1));
        }
        return kv;
    }

    private static int intOf(java.util.Map<String, String> kv, String key, int dflt) {
        String v = kv.get(key);
        if (v == null || v.isEmpty()) return dflt;
        try { return Integer.parseInt(v); } catch (NumberFormatException e) { return dflt; }
    }

    private static Set<Integer> intSetOf(java.util.Map<String, String> kv, String key) {
        Set<Integer> set = new HashSet<>();
        String v = kv.get(key);
        if (v == null || v.isEmpty()) return set;
        for (String s : v.split(",")) {
            if (s.isEmpty()) continue;
            try { set.add(Integer.parseInt(s)); } catch (NumberFormatException ignore) {}
        }
        return set;
    }
}
