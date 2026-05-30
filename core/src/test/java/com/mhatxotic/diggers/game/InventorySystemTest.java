package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.ObjectData;
import com.mhatxotic.diggers.data.Ofl;
import com.mhatxotic.diggers.data.Typ;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for InventorySystem.
 *
 * Uses the package-private InventorySystem(OverlapChecker, PhysicsSystem, objects)
 * constructor to inject overlap and physics without LibGDX.
 */
class InventorySystemTest {

    private java.util.List<GameObject> world;
    private InventorySystem inv;
    private GameObject owner;

    // Overlap stub: always true (used by pickup tests that expect a hit)
    private static final InventorySystem.OverlapChecker ALWAYS_OVERLAP =
        (mA, ax, ay, mB, bx, by) -> true;

    // Overlap stub: always false (used by tests that expect a miss)
    private static final InventorySystem.OverlapChecker NEVER_OVERLAP =
        (mA, ax, ay, mB, bx, by) -> false;

    @BeforeEach
    void setUp() {
        world = new java.util.ArrayList<>();
        inv   = new InventorySystem(ALWAYS_OVERLAP, new PhysicsSystem(), world);
        owner = makeObject(Typ.FTARG, 0, 0);
    }

    private GameObject makeObject(int typeId, int x, int y) {
        ObjectData.Def def = ObjectData.get(typeId);
        return new GameObject(typeId, x, y, null, 1, def);
    }

    // ── objectHasValuables ────────────────────────────────────────────────────

    @Test
    void emptyInventoryHasNoValuables() {
        assertFalse(inv.objectHasValuables(owner));
    }

    @Test
    void inventoryWithOnlyNonSellableHasNoValuables() {
        // TNT has SELLABLE in its def, so use a non-sellable like FTARG itself
        // (digger objects don't carry SELLABLE flag).
        GameObject nonSellable = makeObject(Typ.FTARG, 0, 0);
        nonSellable.flags &= ~Ofl.SELLABLE;
        owner.inventory.add(nonSellable);
        assertFalse(inv.objectHasValuables(owner));
    }

    @Test
    void inventoryWithSellableGemReturnsTrue() {
        GameObject gem = makeObject(Typ.JENNITE, 0, 0);
        // JENNITE def already has SELLABLE flag; verify and add.
        assertTrue((gem.flags & Ofl.SELLABLE) != 0,
            "JENNITE should have SELLABLE in its def");
        owner.inventory.add(gem);
        assertTrue(inv.objectHasValuables(owner));
    }

    @Test
    void mixedInventoryReturnsTrueWhenAnySellable() {
        GameObject nonSellable = makeObject(Typ.FTARG, 0, 0);
        nonSellable.flags &= ~Ofl.SELLABLE;
        GameObject gem = makeObject(Typ.JENNITE, 0, 0);
        owner.inventory.add(nonSellable);
        owner.inventory.add(gem);
        assertTrue(inv.objectHasValuables(owner));
    }

    // ── cycleInventory ────────────────────────────────────────────────────────

    @Test
    void cycleEmptyInventoryReturnsFalse() {
        assertFalse(inv.cycleInventory(owner, 1));
        assertFalse(inv.cycleInventory(owner, -1));
    }

    @Test
    void cycleNoSelectedItemReturnsFalse() {
        owner.inventory.add(makeObject(Typ.JENNITE, 0, 0));
        owner.selectedItem = null;
        assertFalse(inv.cycleInventory(owner, 1));
    }

    @Test
    void cycleForwardAdvancesSelection() {
        GameObject a = makeObject(Typ.JENNITE, 0, 0);
        GameObject b = makeObject(Typ.DIAMOND, 0, 0);
        GameObject c = makeObject(Typ.RUBY,    0, 0);
        owner.inventory.add(a);
        owner.inventory.add(b);
        owner.inventory.add(c);
        owner.selectedItem = a;

        assertTrue(inv.cycleInventory(owner, 1));
        assertSame(b, owner.selectedItem);
        assertTrue(inv.cycleInventory(owner, 1));
        assertSame(c, owner.selectedItem);
    }

    @Test
    void cycleForwardWrapsAround() {
        GameObject a = makeObject(Typ.JENNITE, 0, 0);
        GameObject b = makeObject(Typ.DIAMOND, 0, 0);
        owner.inventory.add(a);
        owner.inventory.add(b);
        owner.selectedItem = b;
        assertTrue(inv.cycleInventory(owner, 1));
        assertSame(a, owner.selectedItem, "Cycle past last → first");
    }

    @Test
    void cycleBackwardWrapsAround() {
        GameObject a = makeObject(Typ.JENNITE, 0, 0);
        GameObject b = makeObject(Typ.DIAMOND, 0, 0);
        owner.inventory.add(a);
        owner.inventory.add(b);
        owner.selectedItem = a;
        assertTrue(inv.cycleInventory(owner, -1));
        assertSame(b, owner.selectedItem, "Cycle past first → last");
    }

    @Test
    void cycleSingleItemStaysOnSameItem() {
        GameObject only = makeObject(Typ.JENNITE, 0, 0);
        owner.inventory.add(only);
        owner.selectedItem = only;
        assertTrue(inv.cycleInventory(owner, 1));
        assertSame(only, owner.selectedItem);
        assertTrue(inv.cycleInventory(owner, -1));
        assertSame(only, owner.selectedItem);
    }

    // ── addToInventory ────────────────────────────────────────────────────────

    @Test
    void addToInventory_removesTargetFromWorldAndAttachesToOwner() {
        GameObject gem = makeObject(Typ.JENNITE, 0, 0);
        world.add(owner);
        world.add(gem);

        inv.addToInventory(owner, gem, 1);

        assertFalse(world.contains(gem), "gem must be removed from world");
        assertTrue(owner.inventory.contains(gem));
        assertSame(gem, owner.selectedItem);
        assertSame(owner, gem.carriedBy);
    }

    @Test
    void addToInventory_updatesInventoryWeight() {
        GameObject gem = makeObject(Typ.JENNITE, 0, 0);
        int before = owner.inventoryWeight;

        inv.addToInventory(owner, gem, -1); // worldIdx=-1 → remove by ref

        assertEquals(before + gem.weight, owner.inventoryWeight);
    }

    // ── dropObject ────────────────────────────────────────────────────────────

    @Test
    void dropObject_returnsFalseForNullItem() {
        assertFalse(inv.dropObject(owner, null));
    }

    @Test
    void dropObject_returnsFalseIfNotInInventory() {
        GameObject gem = makeObject(Typ.JENNITE, 0, 0);
        assertFalse(inv.dropObject(owner, gem));
    }

    @Test
    void dropObject_placesAtOwnerPositionAndRestoresWeight() {
        GameObject gem = makeObject(Typ.JENNITE, 32, 48);
        inv.addToInventory(owner, gem, -1);
        new PhysicsSystem().setPosition(owner, 64, 80);

        assertTrue(inv.dropObject(owner, gem));

        assertEquals(64, gem.x);
        assertEquals(80, gem.y);
        assertNull(gem.carriedBy);
        assertTrue(world.contains(gem));
        assertEquals(0, owner.inventoryWeight);
    }

    @Test
    void dropObject_cyclesSelectedItemToNextOrNull() {
        GameObject a = makeObject(Typ.JENNITE, 0, 0);
        GameObject b = makeObject(Typ.DIAMOND, 0, 0);
        inv.addToInventory(owner, a, -1);
        inv.addToInventory(owner, b, -1);
        owner.selectedItem = a; // drop the first one

        inv.dropObject(owner, a);

        // After dropping index 0, idx < size → selectedItem becomes b
        assertSame(b, owner.selectedItem);
    }

    // ── pickupObjects ─────────────────────────────────────────────────────────

    @Test
    void pickupObjects_picksUpMatchingOverlappingTarget() {
        GameObject gem = makeObject(Typ.JENNITE, 0, 0);
        gem.flags |= Ofl.PICKUP;
        owner.strength = 100;
        world.add(owner);
        world.add(gem);

        // PUEANY = andMask=PICKUP, eqValue=PICKUP
        boolean picked = inv.pickupObjects(owner, Ofl.PUEANY, Ofl.PUEANY);

        assertTrue(picked);
        assertTrue(owner.inventory.contains(gem));
        assertFalse(world.contains(gem));
    }

    @Test
    void pickupObjects_returnsFalseWhenOverlapFails() {
        InventorySystem noOverlapInv =
            new InventorySystem(NEVER_OVERLAP, new PhysicsSystem(), world);

        GameObject gem = makeObject(Typ.JENNITE, 0, 0);
        gem.flags |= Ofl.PICKUP;
        owner.strength = 100;
        world.add(owner);
        world.add(gem);

        assertFalse(noOverlapInv.pickupObjects(owner, Ofl.PUEANY, Ofl.PUEANY));
        assertFalse(owner.inventory.contains(gem));
    }

    @Test
    void pickupObjects_skipsIfFlagsMismatch() {
        GameObject target = makeObject(Typ.FTARG, 0, 0);
        target.flags &= ~Ofl.PICKUP; // no PICKUP flag
        owner.strength = 100;
        world.add(owner);
        world.add(target);

        assertFalse(inv.pickupObjects(owner, Ofl.PUEANY, Ofl.PUEANY));
    }

    @Test
    void pickupObjects_skipsIfOverweight() {
        GameObject gem = makeObject(Typ.JENNITE, 0, 0);
        gem.flags  |= Ofl.PICKUP;
        gem.weight  = 99;
        owner.strength = 1; // can't carry 99

        world.add(owner);
        world.add(gem);

        assertFalse(inv.pickupObjects(owner, Ofl.PUEANY, Ofl.PUEANY));
    }

    @Test
    void pickupObjects_skipsTargetWithNonEmptyInventory() {
        GameObject carrier = makeObject(Typ.FTARG, 0, 0);
        carrier.flags |= Ofl.PICKUP;
        carrier.inventory.add(makeObject(Typ.JENNITE, 0, 0)); // already carrying
        owner.strength = 100;
        world.add(owner);
        world.add(carrier);

        assertFalse(inv.pickupObjects(owner, Ofl.PUEANY, Ofl.PUEANY));
    }
}
