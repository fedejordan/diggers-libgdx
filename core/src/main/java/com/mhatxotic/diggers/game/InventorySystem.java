package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.Act;
import com.mhatxotic.diggers.data.Dir;
import com.mhatxotic.diggers.data.Job;
import com.mhatxotic.diggers.data.Ofl;

import java.util.List;

/**
 * Inventory mechanics: pickup, drop, cycle, weight tracking. Port of
 * AddToInventory / DropObject / PickupObjects / CycleObjInventory in
 * game.lua (~lines 460-570).
 *
 * Pickup uses Lua's flag-mask pattern: pickup matches when
 * {@code (target.flags & andMask) == eqValue}. The constants are exposed
 * via Ofl.PUMANY / PUMGEMS / PUEANY / PUEGEMS so callers don't have to
 * derive them.
 */
public final class InventorySystem {

    @FunctionalInterface
    public interface OverlapChecker {
        boolean check(int maskA, int ax, int ay, int maskB, int bx, int by);
    }

    private final OverlapChecker   overlap;
    private final PhysicsSystem    physics;
    private final List<GameObject> objects;

    public InventorySystem(CollisionSystem collision, PhysicsSystem physics,
                           List<GameObject> objects) {
        this(collision::spritesOverlap, physics, objects);
    }

    InventorySystem(OverlapChecker overlap, PhysicsSystem physics,
                    List<GameObject> objects) {
        this.overlap = overlap;
        this.physics = physics;
        this.objects = objects;
    }

    // ── Pickup ────────────────────────────────────────────────────────────────

    /**
     * Port of PickupObjects() / DoPickupObjects(). Iterates {@code objects} and
     * picks up the first eligible target whose flags match
     * {@code (flags & andMask) == eqValue}, that has empty inventory, that is
     * within carry weight, and whose sprite overlaps {@code obj}.
     *
     * @return true if an item was picked up
     */
    public boolean pickupObjects(GameObject obj, long andMask, long eqValue) {
        int strength = obj.strength;
        for (int i = 0; i < objects.size(); i++) {
            GameObject target = objects.get(i);
            if (target == obj) continue;
            if ((target.flags & andMask) != eqValue) continue;
            if (!target.inventory.isEmpty()) continue;
            if (obj.inventoryWeight + target.weight > strength) continue;
            // Sprite overlap (port of IsSpriteCollide using each sprite's frame)
            if (!overlap.check(
                    obj.sprite,    obj.x    + obj.offsetX,    obj.y    + obj.offsetY,
                    target.sprite, target.x + target.offsetX, target.y + target.offsetY))
                continue;
            addToInventory(obj, target, i);
            return true;
        }
        return false;
    }

    // ── AddToInventory ────────────────────────────────────────────────────────

    /**
     * Port of AddToInventory(). Removes target from world list, attaches it to
     * owner's inventory, updates weight + selectedItem + carriedBy back-ref,
     * and stops the picked-up object so it doesn't move during preview.
     */
    public void addToInventory(GameObject owner, GameObject taken, int worldIdx) {
        if (worldIdx >= 0 && worldIdx < objects.size() && objects.get(worldIdx) == taken)
            objects.remove(worldIdx);
        else
            objects.remove(taken);

        owner.inventory.add(taken);
        owner.inventoryWeight += taken.weight;
        owner.selectedItem    = taken;
        taken.carriedBy       = owner;

        // Stop the taken object so its sprite is static during preview
        physics.setAction(taken, Act.STOP, Job.NONE, Dir.NONE);
    }

    // ── DropObject ────────────────────────────────────────────────────────────

    /**
     * Port of DropObject(). Removes from owner's inventory, places at owner's
     * pixel position, re-adds to world list. Returns true on success.
     */
    public boolean dropObject(GameObject owner, GameObject toDrop) {
        if (toDrop == null) return false;
        int idx = owner.inventory.indexOf(toDrop);
        if (idx < 0) return false;

        owner.inventory.remove(idx);
        physics.setPosition(toDrop, owner.x, owner.y);
        objects.add(toDrop);
        owner.inventoryWeight -= toDrop.weight;

        // Lua: select next item at same index, or fall back to first
        if (idx < owner.inventory.size())      owner.selectedItem = owner.inventory.get(idx);
        else if (!owner.inventory.isEmpty())   owner.selectedItem = owner.inventory.get(0);
        else                                    owner.selectedItem = null;

        toDrop.carriedBy = null;
        return true;
    }

    // ── CycleInventory ────────────────────────────────────────────────────────

    /** Port of CycleObjInventory(). Cycles selectedItem by ±1 with wrap-around. */
    public boolean cycleInventory(GameObject obj, int direction) {
        List<GameObject> inv = obj.inventory;
        if (inv.isEmpty()) return false;
        int idx = inv.indexOf(obj.selectedItem);
        if (idx < 0) return false;
        int newIdx = ((idx + direction) % inv.size() + inv.size()) % inv.size();
        obj.selectedItem = inv.get(newIdx);
        return true;
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Port of ObjectHasValuables(). True if any inventory item is SELLABLE. */
    public boolean objectHasValuables(GameObject obj) {
        for (GameObject item : obj.inventory) {
            if ((item.flags & Ofl.SELLABLE) != 0) return true;
        }
        return false;
    }
}
