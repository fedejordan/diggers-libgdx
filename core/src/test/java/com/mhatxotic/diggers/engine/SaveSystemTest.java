package com.mhatxotic.diggers.engine;

import com.badlogic.gdx.Preferences;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Round-trip tests for SaveSystem. Uses an in-memory Preferences mock so the
 * tests don't need a LibGDX HeadlessApplication.
 */
class SaveSystemTest {

    @Test
    void roundTripPreservesAllFields() {
        SaveSystem save = new SaveSystem(new CvarSystem(new InMemoryPrefs()));

        GameState src = new GameState();
        src.bankBalance      = 12345;
        src.capitalCarried   = 250;
        src.percentCompleted = 47;
        src.totalDug         = 9999;
        src.totalGemsFound   = 42;
        src.totalGemsSold    = 30;
        src.totalIncome      = 99000;
        src.totalEnemyKills  = 7;
        src.totalPurchases   = 5;
        src.totalHomicides   = 1;
        src.totalTimeTaken   = 7200;
        src.totalCapital     = 50000;
        src.totalDeaths      = 3;
        src.totalExploration = 70;
        src.newGame          = false;
        src.selectedRace     = 5;
        src.levelsCompleted  = new HashSet<>();
        src.levelsCompleted.add(0);
        src.levelsCompleted.add(3);
        src.levelsCompleted.add(7);
        src.levelsCompleted.add(15);

        save.save(0, src);
        assertTrue(save.isOccupied(0));

        GameState dst = new GameState();
        assertTrue(save.load(0, dst));

        assertEquals(src.bankBalance,      dst.bankBalance);
        assertEquals(src.capitalCarried,   dst.capitalCarried);
        assertEquals(src.percentCompleted, dst.percentCompleted);
        assertEquals(src.totalDug,         dst.totalDug);
        assertEquals(src.totalGemsFound,   dst.totalGemsFound);
        assertEquals(src.totalGemsSold,    dst.totalGemsSold);
        assertEquals(src.totalIncome,      dst.totalIncome);
        assertEquals(src.totalEnemyKills,  dst.totalEnemyKills);
        assertEquals(src.totalPurchases,   dst.totalPurchases);
        assertEquals(src.totalHomicides,   dst.totalHomicides);
        assertEquals(src.totalTimeTaken,   dst.totalTimeTaken);
        assertEquals(src.totalCapital,     dst.totalCapital);
        assertEquals(src.totalDeaths,      dst.totalDeaths);
        assertEquals(src.totalExploration, dst.totalExploration);
        assertEquals(src.newGame,          dst.newGame);
        assertEquals(src.selectedRace,     dst.selectedRace);
        assertEquals(src.levelsCompleted,  dst.levelsCompleted);
    }

    @Test
    void emptySlotLoadReturnsFalse() {
        SaveSystem save = new SaveSystem(new CvarSystem(new InMemoryPrefs()));
        GameState dst = new GameState();
        assertFalse(save.load(2, dst));
    }

    @Test
    void eraseClearsSlot() {
        SaveSystem save = new SaveSystem(new CvarSystem(new InMemoryPrefs()));
        GameState src = new GameState();
        src.bankBalance = 999;
        save.save(1, src);
        assertTrue(save.isOccupied(1));
        save.erase(1);
        assertFalse(save.isOccupied(1));
    }

    @Test
    void independentSlotsDoNotCollide() {
        SaveSystem save = new SaveSystem(new CvarSystem(new InMemoryPrefs()));
        GameState a = new GameState(); a.bankBalance = 100;
        GameState b = new GameState(); b.bankBalance = 200;
        save.save(0, a);
        save.save(3, b);

        GameState la = new GameState(); save.load(0, la);
        GameState lb = new GameState(); save.load(3, lb);
        assertEquals(100, la.bankBalance);
        assertEquals(200, lb.bankBalance);
    }

    // ── In-memory Preferences impl ────────────────────────────────────────────

    private static final class InMemoryPrefs implements Preferences {
        private final Map<String, Object> data = new HashMap<>();

        public Preferences putBoolean(String key, boolean v) { data.put(key, v); return this; }
        public Preferences putInteger(String key, int v)     { data.put(key, v); return this; }
        public Preferences putLong(String key, long v)       { data.put(key, v); return this; }
        public Preferences putFloat(String key, float v)     { data.put(key, v); return this; }
        public Preferences putString(String key, String v)   { data.put(key, v); return this; }
        public Preferences put(Map<String, ?> vals)          { data.putAll(vals); return this; }

        public boolean getBoolean(String key)                       { Object v = data.get(key); return v instanceof Boolean ? (Boolean) v : false; }
        public int     getInteger(String key)                        { Object v = data.get(key); return v instanceof Integer ? (Integer) v : 0; }
        public long    getLong(String key)                           { Object v = data.get(key); return v instanceof Long ? (Long) v : 0L; }
        public float   getFloat(String key)                          { Object v = data.get(key); return v instanceof Float ? (Float) v : 0f; }
        public String  getString(String key)                         { Object v = data.get(key); return v instanceof String ? (String) v : ""; }

        public boolean getBoolean(String key, boolean dflt) { return data.containsKey(key) ? getBoolean(key) : dflt; }
        public int     getInteger(String key, int dflt)     { return data.containsKey(key) ? getInteger(key) : dflt; }
        public long    getLong(String key, long dflt)       { return data.containsKey(key) ? getLong(key)    : dflt; }
        public float   getFloat(String key, float dflt)     { return data.containsKey(key) ? getFloat(key)   : dflt; }
        public String  getString(String key, String dflt)   { return data.containsKey(key) ? getString(key)  : dflt; }

        public Map<String, ?> get()                                  { return new HashMap<>(data); }
        public boolean         contains(String key)                   { return data.containsKey(key); }
        public void            clear()                                 { data.clear(); }
        public void            remove(String key)                      { data.remove(key); }
        public void            flush()                                 { /* no-op */ }
    }
}
