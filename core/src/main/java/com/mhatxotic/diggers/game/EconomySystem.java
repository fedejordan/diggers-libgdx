package com.mhatxotic.diggers.game;

import com.badlogic.gdx.Gdx;
import com.mhatxotic.diggers.data.AIData;
import com.mhatxotic.diggers.data.ObjectData;
import com.mhatxotic.diggers.data.Ofl;
import com.mhatxotic.diggers.data.Typ;
import com.mhatxotic.diggers.engine.Rng;

import java.util.List;

/**
 * Sell / buy / win condition. Port of SellItem(), BuyItem(),
 * HaveZogsToWin(), EndConditionsCheck() and the gems-available rotation
 * in game.lua.
 *
 * Three commodities are "active" at any time, plus JENNITE which is always
 * sellable. The active set rotates every 5 minutes (18000 ticks) by moving
 * the first entry to the back, just like Lua line 4234.
 */
public final class EconomySystem {

    /** Tick interval for the gem-available rotation (5 minutes at 60 fps). */
    public static final int GEM_ROTATE_TICKS = 18000;

    /** End condition codes returned by checkEndConditions(). */
    public static final int END_NONE                  = 0;
    public static final int END_PLAYER_WON            = 1;
    public static final int END_OPPONENT_DIGGERS_DEAD = 2;
    public static final int END_OPPONENT_WON          = 3;
    public static final int END_PLAYER_DIGGERS_DEAD   = 4;

    private final InventorySystem  inventory;
    private final List<GameObject> objects;
    private final List<PlayerState> players;
    /**
     * Used to initialise newly-purchased items via setAction(def.initAction…).
     * Port of Lua CreateObject which always calls SetAction at the end so the
     * spawned object has valid actionData/flags/sprite range immediately —
     * without this, freshly-bought devices (BOAT/LIFT/TNT/etc.) sit with
     * action=0 and no flags, leading to wrong HUD sprite and unresponsive
     * physics. Optional for the test-only constructor.
     */
    private PhysicsSystem physics;
    public void setPhysics(PhysicsSystem p) { this.physics = p; }

    /**
     * Three sellable gem types currently active. Rotated every 5 minutes.
     * Cyclic queue: index 0 is the "front" gem; rotation moves front to back.
     */
    private final int[] gemsAvailable = new int[3];

    /** Zogs needed to win the current level. */
    private int winLimit = Integer.MAX_VALUE;

    /** Last gameTicks at which gems were rotated. */
    private long lastRotationTicks = 0;

    public EconomySystem(InventorySystem inventory,
                         List<GameObject> objects,
                         List<PlayerState> players) {
        this.inventory = inventory;
        this.objects   = objects;
        this.players   = players;

        // Lua-style initial rotation: random start point in DIG_TILES (4 entries),
        // pick the first 3 in cyclic order. JENNITE isn't part of the rotation.
        int[] dt = AIData.DIG_TILES;
        int start = (int)(Rng.next() * dt.length);
        for (int i = 0; i < 3; i++) gemsAvailable[i] = dt[(start + i) % dt.length];
    }

    /** Configure the win limit for the current level. */
    public void setWinLimit(int winLimit) { this.winLimit = winLimit; }
    public int  getWinLimit()              { return winLimit;          }

    public int[] getGemsAvailable() { return gemsAvailable; }

    // ── CanSellGem ────────────────────────────────────────────────────────────

    /**
     * Port of CanSellGem(). JENNITE is always sellable; other gems must be in
     * the active gemsAvailable rotation.
     */
    public boolean canSellGem(int typeId) {
        if (typeId == Typ.JENNITE) return true;
        for (int g : gemsAvailable) if (g == typeId) return true;
        return false;
    }

    // ── SellItem ──────────────────────────────────────────────────────────────

    /**
     * Port of SellItem(). Removes item from owner's inventory + world, adds
     * Zogs to owner.parent.money. Treasure pays a time bonus
     * ({@code gameTicks / 18000}). Damaged items pay less.
     *
     * @return true on successful sale
     */
    public boolean sellItem(GameObject owner, GameObject item, long gameTicks) {
        if (owner.parent == null) return false;
        if (!inventory.dropObject(owner, item)) return false;
        // After drop, the item is in `objects`. Remove it (= destroyed).
        objects.remove(item);

        ObjectData.Def od = item.def;
        float baseValue   = od.value / 2.0f;
        float damageRatio = item.health / 100.0f;
        int   value       = (int) Math.floor(baseValue * damageRatio);
        int   penalty     = (int) Math.floor(baseValue) - value;

        PlayerState parent = owner.parent;
        int oldMoney = parent.money;
        int added = 0;
        if ((item.flags & Ofl.TREASURE) != 0) {
            parent.gemsSold++;
            added = (int)(gameTicks / 18000);
            int total = value + added;
            parent.totalIncome += total;
            parent.money       += total;
        } else {
            parent.money += value;
        }

        Gdx.app.log("Economy",
            owner.def.name + " sold " + od.name + " for " + value
            + " Zogs (P:" + penalty + ";A:" + added + ";"
            + oldMoney + ">" + parent.money + ")");
        return true;
    }

    // ── BuyItem ───────────────────────────────────────────────────────────────

    /**
     * Port of BuyItem(). Returns one of:
     *   1 = not enough Zogs
     *   2 = inventory too heavy
     *   3 = create-object failure
     *   4 = success
     */
    public int buyItem(GameObject buyer, int itemTypeId) {
        ObjectData.Def od = ObjectData.get(itemTypeId);
        if (od == null) return 3;
        if (buyer.parent == null) return 3;
        if (od.value > buyer.parent.money) return 1;
        if (buyer.inventoryWeight + od.weight > buyer.strength) return 2;

        GameObject item = ObjectFactory.create(itemTypeId, buyer.x, buyer.y, buyer.parent, objects);
        if (item == null) return 3;

        // Initialise to the def's default action so flags / sprite frame /
        // actionData are populated. Port of CreateObject in game.lua which
        // always calls SetAction(o, def.ACTION, def.JOB, def.DIRECTION) at
        // spawn — without it the HUD shows sprite-0 and the item is inert.
        if (physics != null) {
            physics.setAction(item, item.def.initAction, item.def.initJob, item.def.initDir);
        }

        // The new object got appended to the end of objects; index = size()-1
        inventory.addToInventory(buyer, item, objects.size() - 1);
        int oldMoney = buyer.parent.money;
        buyer.parent.money -= od.value;
        buyer.parent.purchases++;

        Gdx.app.log("Economy",
            buyer.def.name + " bought " + od.name + " for " + od.value
            + " Zogs (" + oldMoney + ">" + buyer.parent.money + ")");
        return 4;
    }

    // ── Gem rotation ──────────────────────────────────────────────────────────

    /** Rotate active gem set every {@link #GEM_ROTATE_TICKS} ticks. */
    public void tickRotation(long gameTicks) {
        if (gameTicks - lastRotationTicks < GEM_ROTATE_TICKS) return;
        lastRotationTicks = gameTicks;
        // Lua: aGemsAvailable[#+1] = aGemsAvailable[1]; remove(aGemsAvailable, 1)
        int front = gemsAvailable[0];
        for (int i = 0; i < gemsAvailable.length - 1; i++)
            gemsAvailable[i] = gemsAvailable[i + 1];
        gemsAvailable[gemsAvailable.length - 1] = front;
    }

    // ── Win / lose check ──────────────────────────────────────────────────────

    /** Port of HaveZogsToWin(). */
    public boolean haveZogsToWin(PlayerState player) {
        return player.money >= winLimit;
    }

    /**
     * Port of EndConditionsCheck(). Returns the end-condition code. Caller
     * (GameScreen) is responsible for transitioning to the appropriate end
     * screen on non-zero results.
     *
     * Player 1 is treated as the active human player; player 2 the opponent.
     */
    public int checkEndConditions() {
        if (players.size() < 2) return END_NONE;
        PlayerState p1 = players.get(0);
        PlayerState p2 = players.get(1);
        if (haveZogsToWin(p1))     return END_PLAYER_WON;
        if (p2.diggerCount <= 0)   return END_OPPONENT_DIGGERS_DEAD;
        if (haveZogsToWin(p2))     return END_OPPONENT_WON;
        if (p1.diggerCount <= 0)   return END_PLAYER_DIGGERS_DEAD;
        return END_NONE;
    }
}
