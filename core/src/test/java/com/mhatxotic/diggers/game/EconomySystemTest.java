package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.Typ;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-logic tests for EconomySystem (no Gdx dependencies). Covers gem
 * rotation, win condition, end-condition codes and CanSellGem.
 */
class EconomySystemTest {

    private List<GameObject>  objects;
    private List<PlayerState> players;
    private PlayerState p1, p2;
    private EconomySystem economy;

    @BeforeEach
    void setUp() {
        objects = new ArrayList<>();
        p1 = new PlayerState(1, Typ.FTARG,    null, false, 0, 0);
        p2 = new PlayerState(2, Typ.HABBISH,  null, true,  0, 0);
        players = Arrays.asList(p1, p2);
        // inventory is null — only used by sell/buyItem which we don't test here.
        economy = new EconomySystem(null, objects, players);
    }

    // ── canSellGem ────────────────────────────────────────────────────────────

    @Test
    void jenniteAlwaysSellable() {
        assertTrue(economy.canSellGem(Typ.JENNITE),
            "JENNITE should always be sellable regardless of rotation");
    }

    @Test
    void onlyActiveGemsSellable() {
        int[] gems = economy.getGemsAvailable();
        // Each rotated gem should be sellable
        for (int g : gems) assertTrue(economy.canSellGem(g));
        // Pick a Typ value that isn't a gem (e.g. FTARG = race) — not sellable.
        assertFalse(economy.canSellGem(Typ.FTARG));
    }

    // ── tickRotation ──────────────────────────────────────────────────────────

    @Test
    void noRotationBeforeInterval() {
        int[] before = economy.getGemsAvailable().clone();
        economy.tickRotation(1);
        economy.tickRotation(EconomySystem.GEM_ROTATE_TICKS - 1);
        assertArrayEquals(before, economy.getGemsAvailable(),
            "Rotation must not happen before GEM_ROTATE_TICKS");
    }

    @Test
    void rotationMovesFrontToBack() {
        int[] before = economy.getGemsAvailable().clone();
        economy.tickRotation(EconomySystem.GEM_ROTATE_TICKS);
        int[] after = economy.getGemsAvailable();
        assertEquals(before[1], after[0], "[1]→[0]");
        assertEquals(before[2], after[1], "[2]→[1]");
        assertEquals(before[0], after[2], "[0]→[2] (wrap)");
    }

    @Test
    void multipleRotationsCompose() {
        int[] before = economy.getGemsAvailable().clone();
        // Two full rotations: each entry shifts by 2 (mod 3)
        economy.tickRotation(EconomySystem.GEM_ROTATE_TICKS);
        economy.tickRotation(2 * EconomySystem.GEM_ROTATE_TICKS);
        int[] after = economy.getGemsAvailable();
        assertEquals(before[2], after[0]);
        assertEquals(before[0], after[1]);
        assertEquals(before[1], after[2]);
    }

    // ── Win / lose detection ──────────────────────────────────────────────────

    @Test
    void haveZogsToWinThreshold() {
        economy.setWinLimit(1000);
        p1.money = 999;  assertFalse(economy.haveZogsToWin(p1));
        p1.money = 1000; assertTrue (economy.haveZogsToWin(p1));
        p1.money = 5000; assertTrue (economy.haveZogsToWin(p1));
    }

    @Test
    void endConditionPlayerWinsByMoney() {
        economy.setWinLimit(1000);
        p1.money = 1500;
        assertEquals(EconomySystem.END_PLAYER_WON, economy.checkEndConditions());
    }

    @Test
    void endConditionOpponentDiggersDead() {
        economy.setWinLimit(1000);
        p2.diggerCount = 0;
        assertEquals(EconomySystem.END_OPPONENT_DIGGERS_DEAD,
            economy.checkEndConditions());
    }

    @Test
    void endConditionOpponentWinsByMoney() {
        economy.setWinLimit(1000);
        p1.diggerCount = 5;
        p2.diggerCount = 5;
        p2.money = 1500;
        assertEquals(EconomySystem.END_OPPONENT_WON, economy.checkEndConditions());
    }

    @Test
    void endConditionPlayerDiggersDead() {
        economy.setWinLimit(1000);
        p1.diggerCount = 0;
        p2.diggerCount = 5;
        assertEquals(EconomySystem.END_PLAYER_DIGGERS_DEAD,
            economy.checkEndConditions());
    }

    @Test
    void endConditionNoneByDefault() {
        economy.setWinLimit(1000);
        p1.diggerCount = 5;
        p2.diggerCount = 5;
        assertEquals(EconomySystem.END_NONE, economy.checkEndConditions());
    }

    @Test
    void endConditionPlayerMoneyTakesPrecedenceOverOpponentMoney() {
        // Both qualify simultaneously; player 1 wins by precedence.
        economy.setWinLimit(1000);
        p1.money = 2000;
        p2.money = 2000;
        assertEquals(EconomySystem.END_PLAYER_WON, economy.checkEndConditions());
    }
}
