package com.mhatxotic.diggers.game;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for ShroudSystem pure-logic methods (no libGDX rendering).
 */
class ShroudSystemTest {

    private ShroudSystem shroud;

    @BeforeEach
    void setUp() {
        shroud = new ShroudSystem();
    }

    @Test
    void freshShroud_allHidden() {
        assertEquals(0, shroud.countRevealed());
        assertFalse(shroud.isVisible(0, 0));
        assertFalse(shroud.isVisible(64, 64));
    }

    @Test
    void revealAll_counts_allTiles() {
        shroud.revealAll();
        int total = LevelLoader.LEVEL_W * LevelLoader.LEVEL_H;
        assertEquals(total, shroud.countRevealed());
    }

    @Test
    void revealAround_center_visibleAtOrigin() {
        shroud.revealAround(64, 64);
        assertTrue(shroud.isVisible(64, 64));
    }

    @Test
    void revealAround_circleRadius8_centerAndNearbyVisible() {
        shroud.revealAround(64, 64);
        // Centre and tiles within radius 8 should be visible.
        assertTrue(shroud.isVisible(64, 64));
        assertTrue(shroud.isVisible(64, 64 + 7));   // 7 tiles below — inside radius
        assertTrue(shroud.isVisible(64 + 7, 64));   // 7 tiles right
    }

    @Test
    void revealAround_tileOutsideRadius_stillHidden() {
        shroud.revealAround(64, 64);
        // Tile at distance > 8*sqrt(2) ≈ 11.3: (64+9, 64+9) → dist² = 162 > 64.
        assertFalse(shroud.isVisible(64 + 9, 64 + 9));
    }

    @Test
    void revealAround_cornerClampedToLevel() {
        // Should not throw for reveals near the (0,0) corner.
        assertDoesNotThrow(() -> shroud.revealAround(0, 0));
        assertTrue(shroud.isVisible(0, 0));
    }

    @Test
    void isVisible_outOfBounds_returnsFalse() {
        shroud.revealAll();
        assertFalse(shroud.isVisible(-1, 0));
        assertFalse(shroud.isVisible(0, -1));
        assertFalse(shroud.isVisible(LevelLoader.LEVEL_W, 0));
        assertFalse(shroud.isVisible(0, LevelLoader.LEVEL_H));
    }

    @Test
    void countRevealed_afterTwoReveals_notDoubled() {
        // Revealing the same area twice should not double-count.
        shroud.revealAround(64, 64);
        int first = shroud.countRevealed();
        shroud.revealAround(64, 64);
        assertEquals(first, shroud.countRevealed());
    }

    @Test
    void countRevealed_twoNonOverlappingAreas_additive() {
        // Two non-overlapping circles: total should be sum of each alone.
        ShroudSystem a = new ShroudSystem();
        ShroudSystem b = new ShroudSystem();
        ShroudSystem both = new ShroudSystem();

        a.revealAround(10, 10);
        b.revealAround(120, 120);  // far apart — no overlap
        both.revealAround(10, 10);
        both.revealAround(120, 120);

        assertEquals(a.countRevealed() + b.countRevealed(), both.countRevealed());
    }
}
