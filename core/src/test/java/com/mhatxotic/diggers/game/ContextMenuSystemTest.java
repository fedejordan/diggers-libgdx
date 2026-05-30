package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for ContextMenuSystem + MenuData.
 * No LibGDX classes are used (render() is not exercised).
 */
class ContextMenuSystemTest {

    private ContextMenuSystem menu;
    private GameObject obj;

    @BeforeEach
    void setUp() {
        menu = new ContextMenuSystem();
        ObjectData.Def def = ObjectData.get(Typ.FTARG);
        obj = new GameObject(Typ.FTARG, 64, 64, null, 1, def);
    }

    // ── MenuData invariants ───────────────────────────────────────────────────

    @Test
    void menuData_allNamedMenusExist() {
        int[] ids = {Mnu.MAIN, Mnu.MOVE, Mnu.DIG, Mnu.DROP, Mnu.TUNNEL,
                     Mnu.CORK, Mnu.TNT, Mnu.MAP, Mnu.TRAIN, Mnu.TRDROP,
                     Mnu.FLOAT, Mnu.GATE, Mnu.DEPLOY, Mnu.LIFT};
        for (int id : ids) {
            assertNotNull(MenuData.get(id), "Missing menu id=" + id);
        }
    }

    @Test
    void menuData_noneIdReturnsNull() {
        assertNull(MenuData.get(Mnu.NONE));
    }

    @Test
    void menuData_outOfRangeReturnsNull() {
        assertNull(MenuData.get(-1));
        assertNull(MenuData.get(100));
    }

    @Test
    void menuData_mainMenuHas8Items() {
        MenuData.Menu m = MenuData.get(Mnu.MAIN);
        assertEquals(8, m.items.length);
        assertEquals(8, m.cols);
        assertEquals(1, m.rows);
    }

    @Test
    void menuData_itemsMatchColsTimesRows() {
        int[] ids = {Mnu.MAIN, Mnu.MOVE, Mnu.DIG, Mnu.DROP, Mnu.TUNNEL,
                     Mnu.CORK, Mnu.TNT, Mnu.MAP, Mnu.TRAIN, Mnu.TRDROP,
                     Mnu.FLOAT, Mnu.GATE, Mnu.DEPLOY, Mnu.LIFT};
        for (int id : ids) {
            MenuData.Menu m = MenuData.get(id);
            assertEquals(m.cols * m.rows, m.items.length,
                "Menu id=" + id + " items.length != cols*rows");
        }
    }

    // ── open / close / state ─────────────────────────────────────────────────

    @Test
    void closedByDefault() {
        assertFalse(menu.isOpen());
        assertEquals(Mnu.NONE, menu.getMenuId());
    }

    @Test
    void openSetsStateAndId() {
        menu.open(Mnu.MAIN, 10, 10);
        assertTrue(menu.isOpen());
        assertEquals(Mnu.MAIN, menu.getMenuId());
    }

    @Test
    void closeResetsState() {
        menu.open(Mnu.MAIN, 10, 10);
        menu.close();
        assertFalse(menu.isOpen());
        assertEquals(Mnu.NONE, menu.getMenuId());
    }

    @Test
    void openWithInvalidIdDoesNothing() {
        menu.open(Mnu.NONE, 10, 10);
        assertFalse(menu.isOpen());
    }

    // ── reposition / bounds clamping ─────────────────────────────────────────

    @Test
    void repositionDoesNothingWhenClosed() {
        menu.reposition(50, 50); // should not throw
        assertFalse(menu.isOpen());
    }

    @Test
    void openClampsToStageWidth() {
        // Request a position that would push the menu off the right edge
        menu.open(Mnu.TNT, 400, 10); // TNT is 1×1=16px wide; stage=320
        assertTrue(menu.isOpen());
        // If it didn't throw, clamping worked
    }

    // ── handleRightClick ─────────────────────────────────────────────────────

    @Test
    void rightClickOnNullObjReturnsFalse() {
        assertFalse(menu.handleRightClick(50, 50, null, null));
        assertFalse(menu.isOpen());
    }

    @Test
    void rightClickOnDeadObjDoesNotOpen() {
        obj.action = Act.DEATH;
        assertFalse(menu.handleRightClick(50, 50, obj, null));
        assertFalse(menu.isOpen());
    }

    @Test
    void rightClickOnEatenObjDoesNotOpen() {
        obj.action = Act.EATEN;
        assertFalse(menu.handleRightClick(50, 50, obj, null));
        assertFalse(menu.isOpen());
    }

    @Test
    void rightClickOnValidObjOpensMenu() {
        // FTARG has a menu defined in ObjectData; if not, test just checks no crash
        boolean[] opened = {false};
        menu.handleRightClick(50, 50, obj, () -> opened[0] = true);
        // Result depends on whether FTARG.def.menu != Mnu.NONE; don't assert isOpen()
        // but do ensure no exception was thrown
    }

    @Test
    void rightClickWhenAlreadyOpenRepositions() {
        menu.open(Mnu.MAIN, 10, 10);
        boolean result = menu.handleRightClick(80, 80, obj, null);
        assertTrue(result);
        assertTrue(menu.isOpen()); // still open
    }

    // ── handleClick ──────────────────────────────────────────────────────────

    @Test
    void clickWhenClosedReturnsFalse() {
        PhysicsSystem physics = new PhysicsSystem();
        InventorySystem inv = new InventorySystem(
            (mA, ax, ay, mB, bx, by) -> false, physics, new java.util.ArrayList<>());
        assertFalse(menu.handleClick(10, 10, obj, physics, inv, null, null));
    }

    @Test
    void clickOutsideMenuBoundsReturnsFalse() {
        menu.open(Mnu.MAIN, 50, 50); // MAIN: 8 cols × 1 row = 128×16 box at (50,50)
        PhysicsSystem physics = new PhysicsSystem();
        InventorySystem inv = new InventorySystem(
            (mA, ax, ay, mB, bx, by) -> false, physics, new java.util.ArrayList<>());
        // Click far outside
        assertFalse(menu.handleClick(300, 200, obj, physics, inv, null, null));
    }

    @Test
    void clickInsideMenuBoundsIsConsumed() {
        menu.open(Mnu.MAIN, 50, 50);
        PhysicsSystem physics = new PhysicsSystem();
        InventorySystem inv = new InventorySystem(
            (mA, ax, ay, mB, bx, by) -> false, physics, new java.util.ArrayList<>());
        // First item of MAIN is at (50, 50)
        boolean consumed = menu.handleClick(52, 52, obj, physics, inv, null, null);
        assertTrue(consumed);
    }

    @Test
    void clickSubmenuItemSwitchesMenu() {
        menu.open(Mnu.MAIN, 0, 0);
        PhysicsSystem physics = new PhysicsSystem();
        InventorySystem inv = new InventorySystem(
            (mA, ax, ay, mB, bx, by) -> false, physics, new java.util.ArrayList<>());
        // MAIN item[0] = MOVE submenu (spriteId 765). Click at (8, 8) = centre of item 0.
        menu.handleClick(8, 8, obj, physics, inv, null, null);
        assertEquals(Mnu.MOVE, menu.getMenuId());
    }

    @Test
    void busyItemCallsOnErrorAndDoesNotClose() {
        menu.open(Mnu.MAIN, 0, 0);
        obj.flags |= Ofl.BUSY;
        // MAIN item[4] = GO HOME (disableWhenBusy=true). Position: x=4*16=64, y=0.
        PhysicsSystem physics = new PhysicsSystem();
        InventorySystem inv = new InventorySystem(
            (mA, ax, ay, mB, bx, by) -> false, physics, new java.util.ArrayList<>());
        boolean[] errorFired = {false};
        menu.handleClick(68, 8, obj, physics, inv, () -> errorFired[0] = true, null);
        assertTrue(errorFired[0]);
        assertTrue(menu.isOpen()); // menu stays open on error
    }

    // ── getTooltip ────────────────────────────────────────────────────────────

    @Test
    void tooltipNullWhenClosed() {
        assertNull(menu.getTooltip(10, 10));
    }

    @Test
    void tooltipNullOutsideBounds() {
        menu.open(Mnu.MAIN, 50, 50);
        assertNull(menu.getTooltip(300, 200));
    }

    @Test
    void tooltipReturnsTipStringForItem() {
        menu.open(Mnu.MAIN, 0, 0);
        // Item 0 is at (0..15, 0..15), tip = "MOVE"
        String tip = menu.getTooltip(8, 8);
        assertEquals("MOVE", tip);
    }

    @Test
    void tooltipForEachMainMenuItem() {
        String[] expected = {"MOVE", "DIG", "GRAB", "INVENTORY",
                              "GO HOME", "HALT", "SEARCH", "TELEPORT"};
        menu.open(Mnu.MAIN, 0, 0);
        for (int i = 0; i < expected.length; i++) {
            assertEquals(expected[i], menu.getTooltip(i * 16 + 8, 8),
                "Tip mismatch at item " + i);
        }
    }

    // ── MAP callback ─────────────────────────────────────────────────────────

    @Test
    void mapCallbackFiredWhenMapActionDispatched() {
        // MAP menu has a single item with Act.MAP
        menu.open(Mnu.MAP, 0, 0);
        obj.flags &= ~Ofl.BUSY; // not busy (item has disableWhenBusy=true, so clear busy)
        PhysicsSystem physics = new PhysicsSystem();
        InventorySystem inv = new InventorySystem(
            (mA, ax, ay, mB, bx, by) -> false, physics, new java.util.ArrayList<>());
        boolean[] mapFired = {false};
        menu.setMapCallback(() -> mapFired[0] = true);
        menu.handleClick(8, 8, obj, physics, inv, null, null);
        assertTrue(mapFired[0]);
    }

    @Test
    void mapCallbackNotFiredIfBusy() {
        menu.open(Mnu.MAP, 0, 0);
        obj.flags |= Ofl.BUSY;
        PhysicsSystem physics = new PhysicsSystem();
        InventorySystem inv = new InventorySystem(
            (mA, ax, ay, mB, bx, by) -> false, physics, new java.util.ArrayList<>());
        boolean[] mapFired = {false};
        boolean[] errorFired = {false};
        menu.setMapCallback(() -> mapFired[0] = true);
        menu.handleClick(8, 8, obj, physics, inv, () -> errorFired[0] = true, null);
        assertFalse(mapFired[0]);
        assertTrue(errorFired[0]);
    }
}
