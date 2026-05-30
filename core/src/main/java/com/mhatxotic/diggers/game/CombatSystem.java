package com.mhatxotic.diggers.game;

import com.badlogic.gdx.Gdx;
import com.mhatxotic.diggers.data.Act;
import com.mhatxotic.diggers.data.Dir;
import com.mhatxotic.diggers.data.Job;
import com.mhatxotic.diggers.data.Ofl;

/**
 * Port of AdjustObjectHealth() from game.lua.
 *
 * Returns: -1=dead, 0=safe/healed, 1=in danger (health ≤ 10).
 */
public final class CombatSystem {

    private final PhysicsSystem physics;
    /** Wired post-construction. null = no explosion side-effects on death. */
    private ExplosionSystem explosion;
    /** Wired post-construction. null = inventory not dropped on death. */
    private InventorySystem inventory;

    public CombatSystem(PhysicsSystem physics) {
        this.physics = physics;
    }

    public void setExplosion(ExplosionSystem explosion) { this.explosion = explosion; }
    public void setInventory(InventorySystem inventory) { this.inventory = inventory; }

    public int adjustHealth(GameObject victim, int amount, GameObject cause) {
        int newHealth = victim.health + amount;
        if (newHealth > 0) {
            if (newHealth > 100) {
                amount = 100 - victim.health;
                victim.health = 100;
            } else {
                victim.health = newHealth;
            }
            if (amount < 0 && newHealth <= 10) return 1;
            return 0;
        }

        victim.health = Math.max(0, newHealth);
        long flags = victim.flags;

        physics.setAction(victim, Act.DEATH, Job.INDANGER, Dir.NONE);
        victim.flags &= Ofl.iJUMP; // clear JUMP flags on death

        if (cause != null && cause.parent != null) {
            if ((flags & Ofl.LIVING) != 0)     cause.parent.livingKilled++;
            else if ((flags & Ofl.ENEMY) != 0) cause.parent.enemiesKilled++;
        }

        String name = victim.def.name + "[" + victim.uniqueId + "]";
        if (cause != null) Gdx.app.log("Combat", cause.def.name + " killed " + name);
        else               Gdx.app.log("Combat", name + " died");

        // Explosive on death? Trigger blast (terrain destruction + nearby
        // damage). Mirrors Lua line 1449: oObjVictim.F & OFL.EXPLODE then
        // ProcessExplosion(oObjVictim, oObjCause).
        if (explosion != null && (flags & Ofl.EXPLODE) != 0) {
            explosion.process(victim, cause);
        }
        // Lua line 1452: while oObjVictim.IS do DropObject(...) — empty inv.
        if (inventory != null) {
            while (!victim.inventory.isEmpty()) {
                if (!inventory.dropObject(victim, victim.inventory.get(0))) break;
            }
        }
        return -1;
    }

    public int adjustHealth(GameObject victim, int amount) {
        return adjustHealth(victim, amount, null);
    }
}
