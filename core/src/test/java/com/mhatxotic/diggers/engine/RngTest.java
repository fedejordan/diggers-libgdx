package com.mhatxotic.diggers.engine;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the deterministic RNG service. Important property: seeded streams
 * are reproducible — that's the whole point.
 */
class RngTest {

    @Test
    void seededStreamIsReproducible() {
        Rng.seed(42L);
        double[] firstRun = { Rng.next(), Rng.next(), Rng.next() };
        Rng.seed(42L);
        double[] secondRun = { Rng.next(), Rng.next(), Rng.next() };
        assertArrayEquals(firstRun, secondRun);
    }

    @Test
    void differentSeedsProduceDifferentStreams() {
        Rng.seed(1L);
        double a = Rng.next();
        Rng.seed(2L);
        double b = Rng.next();
        assertNotEquals(a, b);
    }

    @Test
    void nextIsInUnitInterval() {
        Rng.seed(123L);
        for (int i = 0; i < 1000; i++) {
            double v = Rng.next();
            assertTrue(v >= 0.0 && v < 1.0, "Out of range: " + v);
        }
    }

    @Test
    void nextIntStaysInRange() {
        Rng.seed(123L);
        int n = 7;
        for (int i = 0; i < 1000; i++) {
            int v = Rng.nextInt(n);
            assertTrue(v >= 0 && v < n);
        }
    }

    @Test
    void rangeIsInclusiveBothEnds() {
        Rng.seed(42L);
        // Run enough samples that we expect to see the boundaries.
        boolean sawMin = false, sawMax = false;
        for (int i = 0; i < 200; i++) {
            int v = Rng.range(5, 7);
            assertTrue(v >= 5 && v <= 7);
            if (v == 5) sawMin = true;
            if (v == 7) sawMax = true;
        }
        assertTrue(sawMin);
        assertTrue(sawMax);
    }

    @Test
    void rangeRejectsInvertedBounds() {
        assertThrows(IllegalArgumentException.class, () -> Rng.range(10, 5));
    }
}
