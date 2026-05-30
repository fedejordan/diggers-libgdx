package com.mhatxotic.diggers.engine;

import java.util.Random;

/**
 * Centralised RNG service. Wraps a single {@link Random} instance so tests
 * can seed it for deterministic behaviour. Subsystems should call
 * {@link #next()} / {@link #nextInt(int)} instead of {@code Math.random()}
 * to participate in the seeded stream.
 *
 * In production, the RNG is seeded by the system clock (default
 * {@code java.util.Random()} behaviour). Tests call {@link #seed(long)}
 * before exercising any RNG-driven logic to make assertions repeatable.
 *
 * Thread-safety: not thread-safe by design — Diggers' game loop is
 * single-threaded.
 */
public final class Rng {

    private static Random rng = new Random();

    private Rng() {}

    /** Seed the global RNG. Used by tests to make outputs reproducible. */
    public static void seed(long seed) {
        rng = new Random(seed);
    }

    /** Reset to an unseeded RNG (system-clock seeded). */
    public static void resetToRandom() {
        rng = new Random();
    }

    /** Uniform double in [0.0, 1.0). Replacement for {@code Math.random()}. */
    public static double next() {
        return rng.nextDouble();
    }

    /** Uniform int in [0, n). Throws if {@code n <= 0}. */
    public static int nextInt(int n) {
        return rng.nextInt(n);
    }

    /** Uniform int in [min, max] (inclusive on both ends). */
    public static int range(int min, int max) {
        if (max < min) throw new IllegalArgumentException("max < min");
        return min + rng.nextInt(max - min + 1);
    }

    /** Coin flip: true with 50% probability. */
    public static boolean nextBoolean() {
        return rng.nextBoolean();
    }
}
