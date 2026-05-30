package com.mhatxotic.diggers.input;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Pure-logic tests for HotspotManager. No Gdx dependencies — exercises the
 * rectangle hit-test, click dispatch and tooltip tracking.
 */
class HotspotManagerTest {

    private HotspotManager hm;

    @BeforeEach
    void setUp() {
        hm = new HotspotManager();
    }

    @Test
    void clickInsideRectangleFiresCallback() {
        AtomicInteger fired = new AtomicInteger(0);
        hm.add(1, 10, 10, 50, 50, btn -> fired.incrementAndGet());
        hm.onClick(20, 20, 0);
        assertEquals(1, fired.get());
    }

    @Test
    void clickOutsideDoesNothing() {
        AtomicInteger fired = new AtomicInteger(0);
        hm.add(1, 10, 10, 50, 50, btn -> fired.incrementAndGet());
        hm.onClick(60, 60, 0);
        assertEquals(0, fired.get());
    }

    @Test
    void containsIsTopExclusive() {
        // Hotspot at (10,10)–(50,50): x2/y2 are exclusive (x < 50, y < 50).
        AtomicInteger fired = new AtomicInteger(0);
        hm.add(1, 10, 10, 50, 50, btn -> fired.incrementAndGet());
        hm.onClick(50, 50, 0);
        assertEquals(0, fired.get(), "x2/y2 are exclusive");
        hm.onClick(49, 49, 0);
        assertEquals(1, fired.get());
        hm.onClick(10, 10, 0);
        assertEquals(2, fired.get(), "x1/y1 are inclusive");
    }

    @Test
    void overlappingHotspotsFireOnlyTopmost() {
        AtomicInteger first  = new AtomicInteger(0);
        AtomicInteger second = new AtomicInteger(0);
        hm.add(1, 0, 0, 100, 100, btn -> first.incrementAndGet());
        hm.add(2, 0, 0, 100, 100, btn -> second.incrementAndGet());
        hm.onClick(50, 50, 0);
        // The "topmost" is the LAST registered — onClick walks from end
        assertEquals(0, first.get());
        assertEquals(1, second.get());
    }

    @Test
    void clearRemovesAllHotspots() {
        AtomicInteger fired = new AtomicInteger(0);
        hm.add(1, 0, 0, 100, 100, btn -> fired.incrementAndGet());
        hm.clear();
        hm.onClick(50, 50, 0);
        assertEquals(0, fired.get());
    }

    @Test
    void onMoveTracksTooltip() {
        hm.add(1, 0, 0, 100, 100, btn -> {}, null, "TIP A");
        hm.add(2, 100, 100, 200, 200, btn -> {}, null, "TIP B");

        hm.onMove(50, 50);
        assertEquals("TIP A", hm.getCurrentTooltip());
        hm.onMove(150, 150);
        assertEquals("TIP B", hm.getCurrentTooltip());
        hm.onMove(300, 300);
        assertNull(hm.getCurrentTooltip());
    }

    @Test
    void isHoveringDetectsAnyOverlap() {
        hm.add(1, 0, 0, 100, 100, btn -> {});
        hm.add(2, 200, 0, 300, 100, btn -> {});

        assertTrue(hm.isHovering(50, 50));
        assertTrue(hm.isHovering(250, 50));
        assertFalse(hm.isHovering(150, 50));
    }

    @Test
    void hoverCallbackFiresOnEnter() {
        AtomicInteger hovers = new AtomicInteger(0);
        hm.add(1, 0, 0, 100, 100, btn -> {}, hovers::incrementAndGet, null);
        hm.onMove(50, 50);
        assertEquals(1, hovers.get());
        hm.onMove(50, 50);
        assertEquals(2, hovers.get(), "Hover fires every move within hotspot");
        hm.onMove(150, 150);
        assertEquals(2, hovers.get(), "Outside hotspot does not fire hover");
    }
}
