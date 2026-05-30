package com.mhatxotic.diggers.data;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for the static ShopData table. Guards against regressions when
 * adding/removing buyable items.
 */
class ShopDataTest {

    @Test
    void shopHasThirteenItems() {
        // Lua data.lua line 135-138 lists exactly 13 buyable items.
        assertEquals(13, ShopData.ITEMS.length);
    }

    @Test
    void shopItemsAreUnique() {
        Set<Integer> seen = new HashSet<>();
        for (int item : ShopData.ITEMS) {
            assertTrue(seen.add(item), "Duplicate item in ShopData: " + item);
        }
    }

    @Test
    void shopItemsHaveValidObjectDefs() {
        for (int item : ShopData.ITEMS) {
            assertNotNull(ObjectData.get(item),
                "ShopData references undefined typeId " + item);
        }
    }

    @Test
    void shopItemsMatchLuaShopData() {
        // Lua data.lua: { GATE, TRAIN, LIFT, TNT, LTUNNEL, CORK, MAP,
        //                 BOAT, BRIDGE, STUNNEL, TRACK, TELEPOLE, FIRSTAID }
        Set<Integer> expected = new HashSet<>();
        expected.add(Typ.GATE);     expected.add(Typ.TRAIN);    expected.add(Typ.LIFT);
        expected.add(Typ.TNT);      expected.add(Typ.LTUNNEL);  expected.add(Typ.CORK);
        expected.add(Typ.MAP);      expected.add(Typ.BOAT);     expected.add(Typ.BRIDGE);
        expected.add(Typ.STUNNEL);  expected.add(Typ.TRACK);    expected.add(Typ.TELEPOLE);
        expected.add(Typ.FIRSTAID);

        Set<Integer> actual = new HashSet<>();
        for (int i : ShopData.ITEMS) actual.add(i);
        assertEquals(expected, actual);
    }
}
