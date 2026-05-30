package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.Act;
import com.mhatxotic.diggers.data.AIData;
import com.mhatxotic.diggers.data.Dir;
import com.mhatxotic.diggers.data.GameData;
import com.mhatxotic.diggers.data.Job;
import com.mhatxotic.diggers.data.ObjectData;
import com.mhatxotic.diggers.data.Ofl;
import com.mhatxotic.diggers.engine.Rng;

import java.util.ArrayList;
import java.util.List;

/**
 * Per-object AI dispatch. Port of AI* functions + aAIFuncs table in
 * game.lua (~lines 2287-2956).
 *
 * tick() is called once per game tick per object, before physics. It
 * dispatches to the correct AI function based on obj.aiType. The patience
 * logic (AIPatienceLogic) is also exposed so CollisionSystem can trigger it
 * when obj.jobTimer reaches obj.patienceLimit.
 */
public final class AISystem {

    private final CollisionSystem   collision;
    private final PhysicsSystem     physics;
    private final List<GameObject>  objects;
    private final List<PlayerState> players;
    /** Wired post-construction (Phase 9.9). null = use stub pickup behaviour. */
    private InventorySystem inventory;
    /** Wired post-construction (Phase 9.9). null = trade-centre logic skipped. */
    private EconomySystem   economy;

    public AISystem(CollisionSystem collision, PhysicsSystem physics,
                    List<GameObject> objects, List<PlayerState> players) {
        this.collision = collision;
        this.physics   = physics;
        this.objects   = objects;
        this.players   = players;
    }

    public void setInventory(InventorySystem inventory) { this.inventory = inventory; }
    public void setEconomy(EconomySystem economy)        { this.economy   = economy;   }

    // ── Entry point ──────────────────────────────────────────────────────────

    /** Port of oObj.AIF(oObj). Dispatches per-type AI each tick. */
    public void tick(GameObject obj, long gameTicks) {
        if ((obj.flags & Ofl.NOAIBUSY) != 0) return;
        // Human-owned non-digger devices have no AI in the original engine —
        // they obey the player exclusively. Lua's CreateObject (game.lua:3029)
        // sets AIDF = BlankFunction when `parent` is a human player. We do the
        // same: keep AI_PATIENCE (the human-digger impatience timer) but skip
        // every other AI type for human-owned objects so the boat / tunneler /
        // lift / train / etc. don't wander on their own.
        if (obj.parent != null && !obj.parent.isAI
                && obj.aiType != ObjectData.AI_PATIENCE) return;
        switch (obj.aiType) {
            case ObjectData.AI_DIGGER:      aiDiggerLogic(obj, gameTicks); break;
            case ObjectData.AI_PATIENCE:    patienceLogic(obj);            break;
            case ObjectData.AI_CRITTER:     aiRoamNormal(obj);             break;
            case ObjectData.AI_CRITTERSLOW: aiRoamSlow(obj);               break;
            case ObjectData.AI_FIND:        aiFindTarget(obj);             break;
            case ObjectData.AI_FINDSLOW:    aiFindTargetSlow(obj);         break;
            case ObjectData.AI_RANDOM:      aiRandomLogic(obj);            break;
            case ObjectData.AI_TROLL:       aiTroll(obj, gameTicks);       break;
            case ObjectData.AI_TUNNELER:    aiTunneller(obj);              break;
            case ObjectData.AI_CORKSCREW:   aiCorkscrew(obj);              break;
            case ObjectData.AI_EXPLODER:    aiExploder(obj);               break;
            case ObjectData.AI_TRAIN:       aiTrain(obj);                  break;
            case ObjectData.AI_LIFT:        aiLift(obj);                   break;
            case ObjectData.AI_BOAT:        aiBoat(obj);                   break;
            case ObjectData.AI_DEPLOY:      aiDeploy(obj);                 break;
            case ObjectData.AI_GATE:        aiGate(obj);                   break;
            case ObjectData.AI_FISH:        aiFish(obj);                   break;
            case ObjectData.AI_CREEPSTOP:   aiCreepStop(obj);              break;
            default:                                                        break;
        }
    }

    // ── Patience (human-controlled diggers) ──────────────────────────────────

    /**
     * Port of AIPatienceLogic(). Used for human player diggers (AI_PATIENCE).
     * When jobTimer reaches patienceLimit, either rest or pick a random job.
     */
    public void patienceLogic(GameObject obj) {
        if (obj.jobTimer < obj.patienceLimit) return;
        if (obj.def.actData(Act.REST) != null && Rng.next() < 0.25) {
            physics.setAction(obj, Act.REST, Job.NONE, Dir.NONE);
            return;
        }
        setRandomJob(obj, true);
    }

    // ── SetRandomJob ──────────────────────────────────────────────────────────

    /** Port of SetRandomJob(oObj, false). */
    public void setRandomJob(GameObject obj) { setRandomJob(obj, false); }

    /**
     * Port of SetRandomJob(). Picks a random AI_CHOICES entry; uses the
     * blocked triplet if the entry's direction matches lastFailedDigDir,
     * otherwise uses the free triplet.
     */
    public void setRandomJob(GameObject obj, boolean resetTimer) {
        int idx = (int)(Rng.next() * AIData.AI_CHOICES.length);
        Object[] choice = AIData.AI_CHOICES[idx];
        int[] triplet = ((int) choice[AIData.C_DIR] == obj.lastFailedDigDir)
            ? (int[]) choice[AIData.C_BLOCKED]
            : (int[]) choice[AIData.C_FREE];
        physics.setAction(obj, triplet[AIData.T_ACT], triplet[AIData.T_JOB], triplet[AIData.T_DIR]);
        if (resetTimer) obj.jobTimer = 0;
    }

    // ── Digger AI (main player digger AI) ────────────────────────────────────

    /**
     * Port of AIDiggerLogic(). Complex decision-making for digger objects:
     * phase home, heal, pick up treasure, spontaneous job changes.
     */
    private void aiDiggerLogic(GameObject obj, long gameTicks) {
        // Only run when FALL flag is set and not currently in freefall
        if ((obj.flags & Ofl.FALL) == 0 || obj.fallDistance < 0) return;

        // Phase home when carrying cargo / low health while at home point
        if (objectIsAtHome(obj) &&
            (obj.inventoryWeight > 0 || obj.health < 75) &&
            obj.action == Act.STOP &&
            obj.direction != Dir.R) {
            physics.setAction(obj, Act.PHASE, Job.PHASE, Dir.R);
            return;
        }

        // Look ahead for obstacles or gaps that warrant a jump (or anti-wiggle
        // teleport). If objectJumped commits an action, skip the rest of the
        // AI tick.
        if (objectJumped(obj, gameTicks)) return;

        double nRandom = Rng.next();

        // Stop and heal at critically low health
        if (nRandom < 0.001 && obj.health <= 25 &&
            obj.action != Act.STOP && obj.job != Job.INDANGER) {
            if (obj.def.actData(Act.REST) != null && nRandom >= obj.intelligence) {
                physics.setAction(obj, Act.REST, Job.NONE, Dir.NONE);
            } else {
                physics.setAction(obj, Act.STOP, Job.NONE, Dir.NONE);
            }
            return;
        }

        // Phase home in critical situations (in danger, full inventory, idle too long)
        boolean phaseHome =
            (((nRandom <= 0.01  && obj.health <  50) ||
              (nRandom <= 0.001 && obj.health >= 50)) &&
             obj.job == Job.INDANGER && obj.action != Act.STOP) ||
            (nRandom <= 0.001 &&
             obj.inventoryWeight >= obj.maxInventory &&
             objectHasValuables(obj)) ||
            (nRandom <= 0.01 &&
             (gameTicks - obj.lastDigTime) >= 7200 &&
             obj.action == Act.STOP);
        if (phaseHome) {
            phaseHome(obj, gameTicks);
            return;
        }

        // Return: below half health + stopped, or pickup logic triggered
        if ((obj.health < 50 && obj.action == Act.STOP && nRandom > 0.001) ||
            (obj.job != Job.SEARCH && obj.actionTimer % 10 == 1 &&
             nRandom >= obj.intelligence && aiPickupOrDrop(obj))) {
            return;
        }

        // Spontaneous job change based on probability table
        double chance = getAiChance(obj.action, obj.job, obj.direction);
        if (chance <= 0.0 || nRandom >= chance) return;
        setRandomJob(obj);
    }

    // ── Roam ──────────────────────────────────────────────────────────────────

    /** Port of AIRoam(). Move in current direction; reverse when blocked. */
    private void aiRoam(GameObject obj) {
        int adjX = (obj.direction == Dir.L) ? -1 : 1;
        if (!collision.isCollideX(obj, adjX) && Rng.next() > 0.0025) {
            collision.adjustPosX(obj, adjX);
            return;
        }
        physics.setAction(obj, Act.KEEP, Job.KEEP, Dir.OPPOSITE);
    }

    /** Port of AIRoamNormal(). Roam every other frame. */
    private void aiRoamNormal(GameObject obj) {
        if (obj.actionTimer % 2 == 0) aiRoam(obj);
    }

    /** Port of AIRoamSlow(). Roam every 4th frame. */
    private void aiRoamSlow(GameObject obj) {
        if (obj.actionTimer % 4 == 0) aiRoam(obj);
    }

    // ── Fish ──────────────────────────────────────────────────────────────────

    /** Port of AIFish(). Horizontal roam + sinusoidal vertical bobbing in water. */
    private void aiFish(GameObject obj) {
        if (obj.actionTimer % 4 != 0) return;
        aiRoam(obj);
        int adjY = (int) Math.max(-2, Math.min(2,
            Math.floor(Math.sin(obj.actionTimer * 0.1) * 2 + 0.5)));
        // Port of: if IsCollideY(...) then return end
        if (collision.isCollideY(obj, adjY)) return;
        // Only move vertically if the destination tile is water
        if (collision.checkObjectInWater(obj, 14 + adjY))
            collision.adjustPosY(obj, adjY);
        if (Rng.next() < 0.01) obj.actionTimer = (int)(Rng.next() * 100);
    }

    // ── Troll ─────────────────────────────────────────────────────────────────

    private static final int[][] TROLL_ACTIONS = {
        { Act.WALK,  Job.BOUNCE, Dir.LR   },
        { Act.RUN,   Job.BOUNCE, Dir.LR   },
        { Act.PHASE, Job.PHASE,  Dir.D    },
        { Act.STOP,  Job.NONE,   Dir.NONE },
    };

    /** Port of AITroll(). Random movement/actions + periodic gem pickup. */
    private void aiTroll(GameObject obj, long gameTicks) {
        if ((obj.flags & Ofl.FALL) == 0 || obj.fallDistance < 0) return;
        if (objectJumped(obj, gameTicks)) return;
        if (gameTicks % 60 == 0 && Rng.next() < 0.25 &&
            aiPickupOrDrop(obj, Ofl.TREASURE)) return;
        if (Rng.next() > 0.001) return;
        int[] a = TROLL_ACTIONS[(int)(Rng.next() * TROLL_ACTIONS.length)];
        physics.setAction(obj, a[0], a[1], a[2]);
    }

    // ── Random directional logic ──────────────────────────────────────────────

    private static final int[] RANDOM_INIT_DIRS = { Dir.U, Dir.D, Dir.L, Dir.R };

    /**
     * Port of AIRandomLogic(). 4-directional pathfinding: try primary moves
     * in the current direction, then collect unblocked alternatives.
     */
    private void aiRandomLogic(GameObject obj) {
        int dir = obj.direction;
        if (dir == Dir.NONE) {
            physics.setAction(obj, Act.KEEP, Job.KEEP,
                RANDOM_INIT_DIRS[(int)(Rng.next() * 4)]);
            return;
        }
        switch (dir) {
            case Dir.U:
                aiRandomMove(obj,
                    new int[][]{{0,-2},{0,-1}},
                    new int[][]{{-1,-1,Dir.UL},{1,-1,Dir.UR},{-1,0,Dir.L},{1,0,Dir.R},{0,1,Dir.D}});
                break;
            case Dir.D:
                aiRandomMove(obj,
                    new int[][]{{0,2},{0,1}},
                    new int[][]{{0,1,Dir.D},{-1,1,Dir.DL},{1,1,Dir.DR},{-1,0,Dir.L},{1,0,Dir.R},{0,-1,Dir.U}});
                break;
            case Dir.L:
                aiRandomMove(obj,
                    new int[][]{{-2,0},{-1,0}},
                    new int[][]{{-1,0,Dir.L},{-1,-1,Dir.L},{-1,1,Dir.L},{0,-1,Dir.U},{0,1,Dir.D},{1,0,Dir.R}});
                break;
            case Dir.R:
                aiRandomMove(obj,
                    new int[][]{{2,0},{1,0}},
                    new int[][]{{1,0,Dir.R},{1,-1,Dir.R},{1,1,Dir.R},{0,-1,Dir.U},{0,1,Dir.D},{-1,0,Dir.L}});
                break;
            default: break;
        }
    }

    private void aiRandomMove(GameObject obj, int[][] primary, int[][] alts) {
        for (int[] p : primary) {
            if (!collision.isCollide(obj, p[0], p[1])) {
                collision.adjustPos(obj, p[0], p[1]);
                return;
            }
        }
        List<Integer> eligible = new ArrayList<>();
        for (int i = 0; i < alts.length - 1; i++) {
            if (!collision.isCollide(obj, alts[i][0], alts[i][1]))
                eligible.add(alts[i][2]);
        }
        int newDir;
        if (!eligible.isEmpty()) {
            newDir = eligible.get((int)(Rng.next() * eligible.size()));
        } else {
            int[] last = alts[alts.length - 1];
            newDir = !collision.isCollide(obj, last[0], last[1]) ? last[2] : Dir.NONE;
        }
        physics.setAction(obj, Act.KEEP, Job.KEEP, newDir);
    }

    // ── Find target ───────────────────────────────────────────────────────────

    // Direction lookup: [ySign+1][xSign+1], matching aFindTargetData in Lua
    private static final int[][] FIND_DIR_TABLE = {
        { Dir.UL, Dir.U,    Dir.UR },
        { Dir.L,  Dir.NONE, Dir.R  },
        { Dir.DL, Dir.D,    Dir.DR },
    };

    /** Port of AIFindTarget(). Homes in on a PHASETARGET digger. */
    private void aiFindTarget(GameObject obj) {
        GameObject target = obj.target;
        if (target != null) {
            boolean expired = obj.actionTimer >= 1800 + (int)(Rng.next() * 1800);
            boolean gone    = (target.flags & Ofl.PHASETARGET) == 0;
            if (expired || gone) {
                obj.actionTimer = 0;
                GameObject newTarget = pickNewTarget(obj);
                if (newTarget != null) {
                    target.targeters.remove(obj);
                    newTarget.targeters.add(obj);
                    obj.target = newTarget;
                    target = newTarget;
                } else {
                    return;
                }
            }
        } else {
            target = pickNewTarget(obj);
            if (target != null) {
                target.targeters.add(obj);
            } else {
                return;
            }
        }

        int xSign = Integer.signum(target.x - obj.x);
        int ySign = Integer.signum(target.y - obj.y);
        if (xSign != 0 && !collision.isCollideX(obj, xSign)) collision.adjustPosX(obj, xSign);
        if (ySign != 0 && !collision.isCollideY(obj, ySign)) collision.adjustPosY(obj, ySign);

        int newDir = FIND_DIR_TABLE[ySign + 1][xSign + 1];
        if (newDir == Dir.NONE || obj.direction == newDir) return;
        physics.setAction(obj, Act.KEEP, Job.KEEP, newDir);
    }

    /** Port of AIFindTargetSlow(). Homes in every 2nd frame. */
    private void aiFindTargetSlow(GameObject obj) {
        if (obj.actionTimer % 2 == 0) aiFindTarget(obj);
    }

    // ── Corkscrew ─────────────────────────────────────────────────────────────

    /**
     * Returns {probability, act, job, dir} entries for corkscrew AI based on
     * current (action, job). Port of oAICorkscrewActions table.
     */
    private double[][] corkscrewEntries(int action, int job) {
        if (action == Act.STOP  && job == Job.NONE)
            return new double[][] {
                { 0.001, Act.CREEP, Job.NONE,    Dir.LR   },
                { 0.001, Act.CREEP, Job.DIGDOWN, Dir.TCTR },
            };
        if (action == Act.DIG   && job == Job.DIGDOWN)
            return new double[][] {
                { 0.01,  Act.STOP,  Job.NONE,    Dir.NONE },
                { 0.001, Act.CREEP, Job.NONE,    Dir.LR   },
            };
        if (action == Act.CREEP && job == Job.NONE)
            return new double[][] {
                { 0.001, Act.STOP,  Job.NONE,    Dir.LR   },
                { 0.001, Act.CREEP, Job.DIGDOWN, Dir.TCTR },
            };
        return null;
    }

    /** Port of AICorkscrew(). Probabilistic creep / dig-down actions. */
    private void aiCorkscrew(GameObject obj) {
        double[][] entries = corkscrewEntries(obj.action, obj.job);
        if (entries == null) return;
        for (double[] e : entries) {
            if (Rng.next() < e[0]) {
                physics.setAction(obj, (int)e[1], (int)e[2], (int)e[3]);
                return;
            }
        }
    }

    // ── Exploder ──────────────────────────────────────────────────────────────

    /** Port of AIExploder(). Triggers DYING when an enemy digger is within 16px. */
    private void aiExploder(GameObject obj) {
        if (Rng.next() > 0.001 || obj.parent == null) return;
        for (GameObject t : objects) {
            if (t == obj || t.parent == obj.parent) continue;
            if (Math.abs(t.x - obj.x) < 16 && Math.abs(t.y - obj.y) < 16) {
                physics.setAction(obj, Act.DYING, Job.NONE, Dir.NONE);
                return;
            }
        }
    }

    // ── Simple-choice AIs ─────────────────────────────────────────────────────

    private static final int[][] TUNNELLER_CHOICES = {
        { Act.WALK, Job.DIG,    Dir.LR   },
        { Act.STOP, Job.NONE,   Dir.NONE },
    };
    private static final int[][] TRAIN_CHOICES = {
        { Act.WALK, Job.SEARCH, Dir.LR   },
        { Act.STOP, Job.NONE,   Dir.NONE },
    };
    private static final int[][] LIFT_CHOICES = {
        { Act.CREEP, Job.NONE,  Dir.UD   },
        { Act.STOP,  Job.NONE,  Dir.NONE },
    };
    private static final int[][] BOAT_CHOICES = {
        { Act.CREEP, Job.NONE,  Dir.LR   },
        { Act.STOP,  Job.NONE,  Dir.NONE },
    };

    private void aiChoice(GameObject obj, double chance, int[][] choices) {
        if (Rng.next() > chance) return;
        int[] a = choices[(int)(Rng.next() * choices.length)];
        physics.setAction(obj, a[0], a[1], a[2]);
    }

    /** Port of AITunneller(). */
    private void aiTunneller(GameObject obj) { aiChoice(obj, 0.001, TUNNELLER_CHOICES); }
    /** Port of AITrain(). */
    private void aiTrain(GameObject obj)     { aiChoice(obj, 0.001, TRAIN_CHOICES);     }
    /** Port of AILift(). */
    private void aiLift(GameObject obj)      { aiChoice(obj, 0.001, LIFT_CHOICES);      }
    /** Port of AIBoat(). */
    private void aiBoat(GameObject obj)      { aiChoice(obj, 0.001, BOAT_CHOICES);      }

    /** Port of AIDeploy(). */
    private void aiDeploy(GameObject obj) {
        if (Rng.next() > 0.001) return;
        physics.setAction(obj, Act.DEPLOY, Job.NONE, Dir.NONE);
    }

    /** Port of AIGate(). */
    private void aiGate(GameObject obj) {
        if (Rng.next() > 0.00001) return;
        physics.setAction(obj,
            Rng.next() < 0.5 ? Act.OPEN : Act.CLOSE, Job.NONE, Dir.NONE);
    }

    // ── CreepStop ─────────────────────────────────────────────────────────────

    /** Port of AICreepStop(). Probabilistically pauses and resumes creeping. */
    private void aiCreepStop(GameObject obj) {
        if (obj.action == Act.CREEP) {
            if (Rng.next() < 0.005)
                physics.setAction(obj, Act.STOP,  Job.KEEP, Dir.KEEP);
        } else if (obj.action == Act.STOP) {
            if (Rng.next() < 0.025)
                physics.setAction(obj, Act.CREEP, Job.KEEP, Dir.LR);
        }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    /** Port of ObjectIsAtHome(). True when object is at parent's home pixel. */
    private boolean objectIsAtHome(GameObject obj) {
        return obj.parent != null &&
               obj.x == obj.parent.homeX && obj.y == obj.parent.homeY;
    }

    /** Port of PhaseHome(). Teleports digger up toward home. */
    private void phaseHome(GameObject obj, long gameTicks) {
        obj.lastDigTime = gameTicks;
        physics.setAction(obj, Act.PHASE, Job.PHASE, Dir.U);
    }

    /**
     * Port of AIEnterTradeCentreLogic() in game.lua (~3308). Called when a
     * digger phases into the trade centre (PHASE/Dir.R end of phase). Hides
     * the digger, optionally buys a random item if the parent player is far
     * ahead in money, then sells everything sellable from inventory.
     *
     * @param gameTicks current absolute tick count (for SellItem time bonus)
     * @return true if any sale ended the level (caller should not continue tick)
     */
    public boolean aiEnterTradeCentreLogic(GameObject obj, long gameTicks) {
        if (economy == null || inventory == null) return false;
        physics.setAction(obj, Act.HIDE, Job.PHASE, Dir.R);

        PlayerState parent = obj.parent;
        if (parent == null) return false;

        // Find the lowest-money opponent
        PlayerState opponent = null;
        int lowest = Integer.MAX_VALUE;
        for (PlayerState p : players) {
            if (p == null || p == parent) continue;
            if (p.money < lowest) { opponent = p; lowest = p.money; }
        }

        // Spend-to-balance: if we have substantially more money, buy something
        if (opponent != null && economy.getWinLimit() > 0
                && economy.getWinLimit() != Integer.MAX_VALUE
                && Rng.next() >= obj.intelligence
                && Rng.next() < (parent.money - opponent.money)
                                / (double) economy.getWinLimit() / 4.0) {
            int item = com.mhatxotic.diggers.data.ShopData.ITEMS[
                Rng.nextInt(com.mhatxotic.diggers.data.ShopData.ITEMS.length)];
            economy.buyItem(obj, item);
        }

        // Sell loop: walk inventory, sell sellable gems and items belonging
        // to other players. Don't increment iObjId on a sale (the next item
        // shifts into the same slot), matching the Lua repeat...until idiom.
        java.util.List<GameObject> inv = obj.inventory;
        if (inv.isEmpty()) return false;
        int itemsSold = 0;
        int idx = 0;
        while (idx < inv.size()) {
            GameObject item = inv.get(idx);
            boolean sellable = economy.canSellGem(item.typeId)
                            || (item.parent != null && item.parent != parent);
            if (sellable && economy.sellItem(obj, item, gameTicks)) {
                itemsSold++;
            } else {
                idx++;
            }
        }
        if (itemsSold > 0 && economy.checkEndConditions() != EconomySystem.END_NONE) {
            return true;  // signal level-end to caller
        }
        return false;
    }

    /** Port of ObjectHasValuables(). True if any inventory item is SELLABLE. */
    private boolean objectHasValuables(GameObject obj) {
        for (GameObject item : obj.inventory) {
            if ((item.flags & Ofl.SELLABLE) != 0) return true;
        }
        return false;
    }

    // ── Jump-gap logic (port of game.lua ~2380-2570) ─────────────────────────

    /** Per-(action,dir) jump tuning: { animAmount, adjX, adjXWaterCenter }. */
    private static final int[] WALK_JUMP_LEFT  = { 2, -1, 7 };
    private static final int[] WALK_JUMP_RIGHT = { 2,  1, 8 };
    private static final int[] RUN_JUMP_LEFT   = { 1, -1, 7 };
    private static final int[] RUN_JUMP_RIGHT  = { 1,  1, 8 };
    /** Anti-wiggle window in ticks (Lua: 300 = 5 s). */
    private static final int ANTI_WIGGLE_WINDOW = 300;
    /** Wiggle threshold before forcing teleport (Lua: 10). */
    private static final int ANTI_WIGGLE_LIMIT  = 10;

    /** Lookup of (action, dir) → jump tuning. Returns null if no jump applies. */
    private int[] jumpGapData(int action, int dir) {
        if (action == Act.WALK) {
            if (dir == Dir.UL || dir == Dir.L  || dir == Dir.DL) return WALK_JUMP_LEFT;
            if (dir == Dir.UR || dir == Dir.R  || dir == Dir.DR) return WALK_JUMP_RIGHT;
        } else if (action == Act.RUN) {
            if (dir == Dir.UL || dir == Dir.L  || dir == Dir.DL) return RUN_JUMP_LEFT;
            if (dir == Dir.UR || dir == Dir.R  || dir == Dir.DR) return RUN_JUMP_RIGHT;
        }
        return null;
    }

    /**
     * Port of SimulateJumpLogic(). Mutates obj.y temporarily; the caller is
     * responsible for restoring its original position. Steps through
     * {@code data} (JUMP_RISE or JUMP_FALL), shifting obj down/up and
     * advancing X every {@code animAmount} steps.
     */
    private void simulateJumpLogic(GameObject obj, int adjX, int animAmount,
                                   int[] data, int step) {
        int actionTimer = obj.actionTimer;
        for (int frame = 0; frame < data.length; frame++) {
            int yMove = data[frame];
            boolean moved = false;
            if (yMove != 0) {
                while (yMove != 0) {
                    if (!collision.isCollideY(obj, yMove)) {
                        obj.y += yMove;
                        moved  = true;
                        break;
                    }
                    yMove += step;
                }
                if (!moved) {
                    if (actionTimer % animAmount == 0 && !collision.isCollideX(obj, adjX))
                        obj.x += adjX;
                    return;  // jump aborted
                }
            }
            if (actionTimer % animAmount == 0 && !collision.isCollideX(obj, adjX))
                obj.x += adjX;
            actionTimer++;
        }
    }

    /**
     * Port of TryJumpGap(). Returns Boolean.TRUE if the jump should commit,
     * Boolean.FALSE if intelligence rolled too low, null if indecisive.
     */
    private Boolean tryJumpGap(GameObject obj, int adjX, int adjXWater,
                               int animAmount, double healthLimit,
                               int oldX, int oldY, boolean gapIsWater) {
        int yGap = obj.y - oldY;
        obj.x = oldX; obj.y = oldY;
        if (yGap < 14) return null;
        if (Rng.next() < obj.intelligence) return Boolean.FALSE;

        simulateJumpLogic(obj, adjX, animAmount, GameData.JUMP_RISE,  1);
        simulateJumpLogic(obj, adjX, animAmount, GameData.JUMP_FALL, -1);

        while ((obj.y - oldY) / 8 < healthLimit) {
            if (collision.checkObjectInWater(obj, adjXWater, 14)) break;
            if (collision.isCollideY(obj, 14)) {
                while (!collision.isCollideY(obj, 1)) obj.y++;
                if (obj.y > oldY && !gapIsWater) {
                    int gapBottom = oldY + yGap;
                    if (obj.y >= gapBottom || gapBottom - obj.y <= 8) break;
                }
                obj.x = oldX; obj.y = oldY;
                physics.setAction(obj, Act.JUMP, Job.KEEP, Dir.KEEP);
                return Boolean.TRUE;
            }
            obj.y += 14;
        }
        obj.x = oldX; obj.y = oldY;
        return null;
    }

    /**
     * Port of ObjectJumped(). Two paths:
     *   1) Obstacle ahead → simulate rise+fall; commit JUMP if landing higher.
     *   2) Forward clear → simulate fall; if hits ground, try jump-gap.
     * Anti-wiggle teleports home if the digger has reversed direction too
     * many times within {@link #ANTI_WIGGLE_WINDOW} ticks.
     *
     * @return true when this method consumed the AI tick (transition fired).
     */
    private boolean objectJumped(GameObject obj, long gameTicks) {
        int[] jdata = jumpGapData(obj.action, obj.direction);
        if (jdata == null) return false;
        int animAmount = jdata[0];
        int adjX       = jdata[1];
        int adjXWater  = jdata[2];

        double healthLimit = obj.health - 10.0;
        if ((obj.flags & Ofl.DELICATE) == 0) healthLimit *= 2.0;

        int oldX = obj.x, oldY = obj.y;

        boolean obstacleAhead =
            (collision.isCollide(obj, adjX, -1) && collision.isCollide(obj, adjX, 0)) ||
            (collision.isCollide(obj, adjX, -2) &&
             !collision.isCollide(obj, 0, -2) &&
             !collision.isCollide(obj, adjX, -16));
        if (obstacleAhead) {
            if (obj.health < 10.0
                    || Rng.next() < obj.intelligence
                    || obj.job == Job.DIG) return false;
            simulateJumpLogic(obj, adjX, animAmount, GameData.JUMP_RISE,  1);
            simulateJumpLogic(obj, adjX, animAmount, GameData.JUMP_FALL, -1);
            while ((obj.y - oldY) / 8 < healthLimit) {
                if (collision.checkObjectInWater(obj, adjXWater, 14)) break;
                if (collision.isCollideY(obj, 14)) {
                    while (!collision.isCollideY(obj, 1)) obj.y++;
                    if (obj.y < oldY || obj.x != oldX) {
                        obj.x = oldX; obj.y = oldY;
                        physics.setAction(obj, Act.JUMP, Job.KEEP, Dir.KEEP);
                        return true;
                    }
                    break;
                }
                obj.y += 14;
            }
            obj.x = oldX; obj.y = oldY;
            return true;
        }

        while ((obj.y - oldY) / 8 < healthLimit) {
            if (collision.isCollide(obj, adjX, 14)) {
                while (!collision.isCollide(obj, adjX, 1)) obj.y++;
                boolean inWater    = (obj.flags & Ofl.INWATER) != 0;
                boolean gapIsWater = inWater
                    || collision.checkObjectInWater(obj, adjXWater, 2);
                Boolean res = tryJumpGap(obj, adjX, adjXWater, animAmount,
                    healthLimit, oldX, oldY, gapIsWater);
                if (Boolean.TRUE.equals(res)) return true;
                if ((gapIsWater && !inWater) ||
                    (Boolean.FALSE.equals(res) && Rng.next() >= obj.intelligence))
                    break;
                obj.x = oldX; obj.y = oldY;
                return false;
            }
            obj.y += 14;
        }
        obj.x = oldX; obj.y = oldY;

        if (gameTicks < obj.antiWiggle) {
            int remain = obj.antiWiggleRemain + 1;
            if (remain >= ANTI_WIGGLE_LIMIT) {
                obj.antiWiggle       = (int)(gameTicks + ANTI_WIGGLE_WINDOW);
                obj.antiWiggleRemain = 0;
                if (obj.parent != null) {
                    phaseHome(obj, gameTicks);
                    return true;
                }
                physics.setAction(obj, Act.PHASE, Job.PHASE, Dir.D);
                return true;
            }
            obj.antiWiggleRemain = remain;
        } else {
            obj.antiWiggle       = (int)(gameTicks + ANTI_WIGGLE_WINDOW);
            obj.antiWiggleRemain = 0;
        }

        physics.setAction(obj, Act.KEEP, Job.KEEP, Dir.OPPOSITE);
        return true;
    }

    /**
     * Port of AIPickupOrDrop() in game.lua (~line 2607). 95% of the time picks
     * up gems only (PUMGEMS / PUEGEMS); 5% picks up anything (PUMANY / PUEANY)
     * and may also drop a non-treasure item to make room.
     *
     * @param treasureMatch flags value used by the equality test (Lua iEqual):
     *                      0 = drop non-treasure, Ofl.TREASURE = drop treasure.
     *                      The Lua call site for diggers always uses 0.
     */
    private boolean aiPickupOrDrop(GameObject obj, long treasureMatch) {
        if (inventory == null) return false;
        if (Rng.next() >= 0.05)
            return inventory.pickupObjects(obj, Ofl.PUMGEMS, Ofl.PUEGEMS);
        if (inventory.pickupObjects(obj, Ofl.PUMANY, Ofl.PUEANY)) return true;
        // Try to drop a random inventory item whose treasure flag matches.
        if (obj.inventory.isEmpty()) return false;
        GameObject candidate = obj.inventory.get((int)(Rng.next() * obj.inventory.size()));
        if ((candidate.flags & Ofl.TREASURE) == treasureMatch)
            return inventory.dropObject(obj, candidate);
        return false;
    }

    /** Convenience overload used by aiDiggerLogic (always drops non-treasure). */
    private boolean aiPickupOrDrop(GameObject obj) {
        return aiPickupOrDrop(obj, 0);
    }

    /**
     * Port of PickNewTarget(). Finds a random PHASETARGET digger from the
     * players list. Sets obj.target and starts moving toward it.
     */
    private GameObject pickNewTarget(GameObject obj) {
        List<GameObject> candidates = new ArrayList<>();
        for (PlayerState p : players) {
            // Skip diggers belonging to my own parent — FIND-AI shouldn't
            // target friendlies (M4 from concerns).
            if (p == obj.parent) continue;
            for (GameObject d : p.diggers) {
                if (d != null && (d.flags & Ofl.PHASETARGET) != 0)
                    candidates.add(d);
            }
        }
        if (candidates.isEmpty()) return null;
        GameObject t = candidates.get((int)(Rng.next() * candidates.size()));
        obj.target = t;
        physics.setAction(obj, Act.KEEP, Job.KEEP, t.x < obj.x ? Dir.L : Dir.R);
        return t;
    }

    /**
     * Returns the probability that a digger AI changes its job this frame,
     * given its current (action, job, direction). Port of oAIData table inside
     * AIDiggerLogic() in game.lua.
     */
    private double getAiChance(int action, int job, int dir) {
        switch (action) {
            case Act.STOP:
                if (job == Job.NONE || job == Job.DIG) return 0.01;
                break;
            case Act.WALK:
                switch (job) {
                    case Job.BOUNCE:
                        if (dir != Dir.U && dir != Dir.NONE) return 0.001;
                        break;
                    case Job.DIG:
                        // Lua table has UL/UR/L/R/DL/DR entries; DL/DR at
                        // 0.05, others at 0.001. D and U are NOT keys (no
                        // value → 0 chance), so don't fall through with the
                        // catch-all `dir != U && dir != NONE` check.
                        if (dir == Dir.DL || dir == Dir.DR) return 0.05;
                        if (dir == Dir.UL || dir == Dir.UR
                         || dir == Dir.L  || dir == Dir.R)  return 0.001;
                        break;
                    case Job.DIGDOWN:
                        if (dir == Dir.D) return 0.95;
                        break;
                    case Job.SEARCH:
                        if (dir != Dir.U && dir != Dir.NONE) return 0.002;
                        break;
                }
                break;
            case Act.RUN:
                switch (job) {
                    case Job.BOUNCE:
                        if (dir != Dir.U && dir != Dir.NONE) return 0.01;
                        break;
                    case Job.INDANGER:
                        if (dir != Dir.U && dir != Dir.NONE) return 0.002;
                        break;
                }
                break;
        }
        return 0.0;
    }
}
