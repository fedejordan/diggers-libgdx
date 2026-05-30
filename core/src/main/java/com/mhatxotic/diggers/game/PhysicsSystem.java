package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.Act;
import com.mhatxotic.diggers.data.Dir;
import com.mhatxotic.diggers.data.Job;
import com.mhatxotic.diggers.data.ObjectData;
import com.mhatxotic.diggers.data.Ofl;

/**
 * Core physics and action-state machine. Port of InitSetAction() and
 * SetPosition* functions in game.lua.
 *
 * SetAction is the single point-of-entry for every state transition in the
 * game. It resolves command-direction values (DIR.LR, DIR.OPPOSITE, etc.),
 * applies job callbacks, then commits the new (action, job, dir) triplet and
 * updates all dependent sprite/offset/flag fields.
 *
 * Pre-transition hooks for JUMP, DIG, DEATH/EATEN and PHASE are inlined
 * directly in setAction() (Phase 1 block).
 */
public final class PhysicsSystem {

    // -----------------------------------------------------------------------
    // Opposite-direction lookup
    // -----------------------------------------------------------------------
    private static int opposite(int dir) {
        switch (dir) {
            case Dir.UL: return Dir.UR;
            case Dir.L:  return Dir.R;
            case Dir.DL: return Dir.DR;
            case Dir.UR: return Dir.UL;
            case Dir.R:  return Dir.L;
            case Dir.DR: return Dir.DL;
            default:     return Dir.R;
        }
    }

    private static boolean isMovingDir(int dir) {
        return dir == Dir.UL || dir == Dir.L  || dir == Dir.DL ||
               dir == Dir.UR || dir == Dir.R  || dir == Dir.DR;
    }

    // -----------------------------------------------------------------------
    // Fields
    // -----------------------------------------------------------------------

    /** The currently active (human-selected) game object, used by scroll logic. */
    public GameObject activeObject;

    /**
     * One-shot action handler used for DEPLOY/OPEN/CLOSE. These three Lua
     * actions don't transition state — they fire immediately inside SetAction
     * and return without committing (port of {@code ACTDeployObject /
     * ACTOpenCloseGate} in game.lua). The action+target are looked up by the
     * caller; the handler returns true if the action was consumed (in which
     * case setAction returns without committing the new state).
     */
    public interface DeviceActionHandler {
        /** @return true if {@code action} was handled (one-shot), false otherwise */
        boolean onDeviceAction(GameObject obj, int action);
    }
    private DeviceActionHandler deviceHandler;
    public void setDeviceHandler(DeviceActionHandler h) { this.deviceHandler = h; }

    public PhysicsSystem() {}

    // -----------------------------------------------------------------------
    // SetPosition
    // -----------------------------------------------------------------------

    /** Sets absolute pixel X position and updates tile column. */
    public void setPositionX(GameObject obj, int x) {
        obj.x     = x;
        obj.tileX = x / 16;
    }

    /** Sets absolute pixel Y position and updates tile row. */
    public void setPositionY(GameObject obj, int y) {
        obj.y     = y;
        obj.tileY = y / 16;
    }

    /** Sets absolute pixel position and derives tile position. */
    public void setPosition(GameObject obj, int x, int y) {
        obj.x     = x;
        obj.y     = y;
        obj.tileX = x / 16;
        obj.tileY = y / 16;
    }

    // -----------------------------------------------------------------------
    // SetAction
    // -----------------------------------------------------------------------

    /**
     * Transitions an object to a new (action, job, direction) state.
     * Port of SetAction() in game.lua (InitSetAction closure).
     *
     * @return true on success; false if blocked
     */
    public boolean setAction(GameObject obj, int action, int job, int dir) {
        return setAction(obj, action, job, dir, false);
    }

    public boolean setAction(GameObject obj, int action, int job, int dir,
                              boolean resetJobTimer) {
        // ----------------------------------------------------------------
        // Phase 1: pre-transition hooks (port of ACTJump/Dig/Death/Phase)
        // ----------------------------------------------------------------
        switch (action) {
            case Act.JUMP:
                // Refuse if fighting, already jumping/busy, mid-fall, or rising.
                // Lua returns (true, false) to signal action consumed but failed.
                if (obj.action == Act.FIGHT)              return false;
                if ((obj.flags & Ofl.JUMPBUSY) != 0)      return false;
                if (obj.fallSpeed != 1)                   return false;
                if (obj.fallDistance < 0)                 return false;
                obj.flags = (obj.flags | Ofl.JUMPRISEBUSY) & Ofl.iFALL;
                obj.actionTimer = 0;
                return true;
            case Act.DIG:
                // Save current action so actDig can resume it after digging.
                obj.lastAction = obj.action;
                break;
            case Act.DEATH:
            case Act.EATEN:
                obj.flags    &= Ofl.iJUMP;
                obj.animTimer = ObjectData.ANIM_NORMAL;
                break;
            case Act.PHASE:
                // Block phase-home (J=PHASE, D=U) when health is critically low.
                // Lua ACTPhase returns (true, false): consumed but failed, so
                // setAction propagates `false` to the caller (R67-M5 convention).
                if (job == Job.PHASE && dir == Dir.U && obj.health <= 5
                        && (obj.flags & Ofl.TPMASTER) == 0) return false;
                obj.flags &= Ofl.iJUMP;
                break;
            case Act.DEPLOY:
            case Act.OPEN:
            case Act.CLOSE:
                // One-shot device actions — fire the handler and bail. Port
                // of ACTDeployObject / ACTOpenCloseGate in game.lua: these
                // never transition action state, they just run a callback.
                // Propagate the handler's success bit (Lua returns
                // (true, deploySuccess) / (true, gateSuccess)).
                return deviceHandler != null && deviceHandler.onDeviceAction(obj, action);
        }

        // ----------------------------------------------------------------
        // Phase 2: direction resolution
        // ----------------------------------------------------------------
        switch (dir) {
            case Dir.LR:
                dir = com.mhatxotic.diggers.engine.Rng.nextBoolean() ? Dir.L : Dir.R;
                break;
            case Dir.UD:
                dir = com.mhatxotic.diggers.engine.Rng.nextBoolean() ? Dir.U : Dir.D;
                break;
            case Dir.TCTR:
                // Move toward the center of the current tile
                dir = ((obj.x % 16) - 8 < 0) ? Dir.L : Dir.R;
                break;
            case Dir.HOME: {
                // Move toward the parent's home X position
                if (job == Job.HOME && (obj.flags & Ofl.NOHOME) != 0) job = Job.NONE;
                // If action is not walking/running, force walk
                if (action != Act.WALK && action != Act.RUN && action != Act.KEEP)
                    action = Act.WALK;
                else if (action == Act.KEEP &&
                         obj.action != Act.WALK && obj.action != Act.RUN)
                    action = Act.WALK;
                if (obj.parent != null) {
                    int hx = obj.parent.homeX;
                    if (obj.x < hx) {
                        dir = Dir.R;
                    } else if (obj.x > hx) {
                        dir = Dir.L;
                    } else {
                        // At home
                        if ((obj.flags & Ofl.NOHOME) != 0) {
                            return setAction(obj, Act.STOP, Job.NONE, Dir.NONE);
                        }
                        // Lock out the other diggers (port of Lua
                        // SetAllDiggersNoHome at game.lua:885) so only one
                        // digger at a time can be in the trade centre.
                        for (GameObject d : obj.parent.diggers) {
                            if (d != obj) d.flags |= Ofl.NOHOME;
                        }
                        return setAction(obj, Act.PHASE, Job.PHASE, Dir.UL);
                    }
                }
                break;
            }
            case Dir.KEEP:
                dir = obj.direction;
                break;
            case Dir.KEEPMOVE:
                if (isMovingDir(obj.direction)) dir = obj.direction;
                else dir = com.mhatxotic.diggers.engine.Rng.nextBoolean() ? Dir.L : Dir.R;
                break;
            case Dir.OPPOSITE:
                dir = opposite(obj.direction);
                break;
        }

        // ----------------------------------------------------------------
        // Phase 3: job callbacks
        // ----------------------------------------------------------------
        if (job == Job.INDANGER) {
            // Remove BUSY unless dying or phasing
            if (obj.action != Act.DEATH && obj.action != Act.PHASE)
                obj.flags &= Ofl.iBUSY;
        } else if (job == Job.KNDD) {
            // Keep current job but not DIGDOWN
            job = obj.job;
            if (job == Job.DIGDOWN) job = Job.NONE;
        } else if (job == Job.KEEP) {
            job = obj.job;
        }

        // ----------------------------------------------------------------
        // Phase 4: STOP / KEEP action resolution
        // ----------------------------------------------------------------
        if (action == Act.STOP) {
            if (action != obj.action) obj.actionTimer = 0;
            if (obj.canStop) {
                obj.flags &= Ofl.iBUSY;
            } else {
                return setAction(obj, obj.def.initAction, Job.KEEP, Dir.OPPOSITE);
            }
        } else if (action == Act.KEEP) {
            action = obj.action;
        }

        // ----------------------------------------------------------------
        // Phase 5: Early-out if nothing changed
        // ----------------------------------------------------------------
        if (action == obj.action) {
            if (job == obj.job && dir == obj.direction) {
                if (resetJobTimer) obj.jobTimer = 0;
                return true;
            }
        } else {
            obj.actionTimer = 0;
        }

        // ----------------------------------------------------------------
        // Phase 6: Validate, then commit new state atomically.
        //
        // The Lua original errors out if actData is missing (game.lua:1003)
        // because KEYS-based filtering in GenericAction prevents invalid
        // combinations from ever reaching SetAction. The Java port routes
        // player input straight to setAction, so an unsupported (action, dir)
        // such as WALK+L on a LIFTB has to be rejected silently — but the
        // rejection must happen BEFORE we mutate obj.action / obj.direction /
        // obj.flags. Otherwise the object lands in a half-transitioned state
        // (e.g. action=WALK, BLOCK flag cleared) and the next dispatchAction
        // tick walks it sideways.
        // ----------------------------------------------------------------
        ObjectData.ActData actData = obj.def.actData(action);
        if (actData == null) return false; // action not defined for this object
        int[] frames = actData.framesFor(dir);
        if (frames == null) return false; // direction not defined for this action

        // All validation passed — commit. Capture the OLD action's flags
        // before they're cleared (Lua's patience check at game.lua:999 reads
        // iDirFlags from the previous action so the JT bump fires when LEAVING
        // an IMPATIENT action like REST).
        long oldActFlags = (obj.actionData != null) ? obj.actionData.flags : 0L;
        obj.action    = action;
        obj.job       = job;
        obj.direction = dir;

        // Remove old direction flags, then attach new actionData.
        ObjectData.ActData oldActData = obj.actionData;
        if (oldActData != null) obj.flags &= ~oldActData.flags;
        obj.actionData = actData;

        // Re-apply action flags
        obj.flags |= actData.flags;

        // Platform mask
        obj.maskId = ((obj.flags & Ofl.BLOCK) != 0) ? 474 : 478;

        int sf = frames[0];
        int ef = frames[1];
        obj.spriteStart = sf;
        obj.spriteEnd   = ef;
        obj.offsetX     = (frames.length > 2) ? frames[2] : 0;
        obj.offsetY     = (frames.length > 3) ? frames[3] : 0;

        // Random sprite position
        if ((obj.flags & Ofl.RNGSPRITE) != 0) {
            int range = ef - sf;
            int rng   = (range > 0)
                ? com.mhatxotic.diggers.engine.Rng.nextInt(range)
                : 0;
            obj.sprite          = sf + rng;
            obj.spriteAnimTimer = rng;
        } else {
            if (obj.sprite < sf || obj.sprite > ef) {
                obj.sprite          = sf;
                obj.spriteAnimTimer = 0;
            }
        }

        // Attachment
        if (obj.attachmentTypeId >= 0) {
            ObjectData.Def attDef = ObjectData.get(obj.attachmentTypeId);
            if (attDef != null) {
                ObjectData.ActData attAct = attDef.actData(action);
                if (attAct != null) {
                    obj.attachActionData = attAct;
                    int[] af = attAct.framesFor(dir);
                    if (af != null) {
                        obj.spriteStartAttach = af[0];
                        obj.spriteEndAttach   = af[1];
                        obj.attachOffsetX     = (af.length > 2) ? af[2] : 0;
                        obj.attachOffsetY     = (af.length > 3) ? af[3] : 0;
                        if (obj.spriteAttach < af[0] || obj.spriteAttach > af[1])
                            obj.spriteAttach = af[0];
                    }
                }
            }
        }

        // ----------------------------------------------------------------
        // Stamina — Lua sets AIF/AIDF here but Java dispatches via aiType
        // enum in AISystem.tick(); only stamina state is computed here.
        // ----------------------------------------------------------------
        // Stamina (STAMINABOOST doubles regen rate)
        int stamBase = obj.def.stamina;
        if ((obj.flags & Ofl.STAMINABOOST) != 0) stamBase = stamBase / 8;
        obj.stamina      = stamBase;
        obj.staminaMinus1 = Math.max(0, stamBase - 1);

        // ----------------------------------------------------------------
        // Phase 8: Patience timer — uses OLD action's flags (port of Lua
        // game.lua:999 iDirFlags), so REST → WALK bumps JT to PW.
        // ----------------------------------------------------------------
        if (obj.patienceWarning != 0) {
            if ((oldActFlags & Ofl.IMPATIENT) != 0) {
                obj.jobTimer = obj.patienceWarning;
            } else if (resetJobTimer) {
                obj.jobTimer = 0;
            }
        } else {
            obj.jobTimer = 0;
        }

        return true;
    }

    // -----------------------------------------------------------------------
    // Sprite animation advance
    // -----------------------------------------------------------------------

    /**
     * Advances the sprite animation counter by one tick. Port of the
     * per-object animation step in the main game loop (game.lua).
     */
    public void advanceSprite(GameObject obj) {
        // Lua compares ST < ANT first then increments — so a frame stays on
        // screen for ANT+1 ticks, not ANT ticks. Match that cadence.
        if (obj.spriteAnimTimer < obj.animTimer) {
            obj.spriteAnimTimer++;
            return;
        }
        obj.spriteAnimTimer = 0;
        obj.sprite++;
        // Attachment shares the same advance cadence (only ticks when main
        // sprite ticks). Port of `oObj.S, oObj.SA = oObj.S + 1, oObj.SA + 1`
        // in game.lua ~4177.
        boolean hasAttach = obj.attachmentTypeId >= 0 && obj.spriteEndAttach > 0;
        if (hasAttach) obj.spriteAttach++;

        // NOANIMLOOP: hold on the last frame instead of wrapping back to start.
        // Port of game.lua ~4181-4184.
        if (obj.sprite > obj.spriteEnd) {
            if ((obj.flags & Ofl.NOANIMLOOP) != 0) {
                obj.sprite = obj.spriteEnd;
                if (hasAttach) obj.spriteAttach = obj.spriteEndAttach;
            } else {
                obj.sprite = obj.spriteStart;
                if (hasAttach) obj.spriteAttach = obj.spriteStartAttach;
            }
        } else if (hasAttach && obj.spriteAttach > obj.spriteEndAttach) {
            obj.spriteAttach = obj.spriteStartAttach;
        }
    }
}
