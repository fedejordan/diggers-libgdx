package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Tests for PhysicsSystem: setPosition helpers and pre-transition action hooks.
 *
 * The hooks (JUMP / DIG / DEATH / EATEN / PHASE) are inlined in setAction()
 * Phase 1 and run before the actData lookup, so they can be verified even when
 * the digger's def does not define the target action.
 */
class PhysicsSystemTest {

    private PhysicsSystem physics;

    @BeforeEach
    void setUp() {
        physics = new PhysicsSystem();
    }

    private GameObject makeDigger() {
        ObjectData.Def def = ObjectData.get(Typ.FTARG);
        assertNotNull(def, "ObjectData must define Typ.FTARG");
        return new GameObject(Typ.FTARG, 32, 48, null, 1, def);
    }

    // ── setPosition ──────────────────────────────────────────────────────────

    @Test
    void setPositionX_setsPixelAndTileX() {
        GameObject obj = makeDigger();
        physics.setPositionX(obj, 48);
        assertEquals(48, obj.x);
        assertEquals(3,  obj.tileX);   // 48 / 16 = 3
    }

    @Test
    void setPositionY_setsPixelAndTileY() {
        GameObject obj = makeDigger();
        physics.setPositionY(obj, 80);
        assertEquals(80, obj.y);
        assertEquals(5,  obj.tileY);   // 80 / 16 = 5
    }

    @Test
    void setPosition_setsBothAxes() {
        GameObject obj = makeDigger();
        physics.setPosition(obj, 32, 64);
        assertEquals(32, obj.x);
        assertEquals(64, obj.y);
        assertEquals(2,  obj.tileX);   // 32 / 16
        assertEquals(4,  obj.tileY);   // 64 / 16
    }

    @Test
    void setPosition_zeroAlignsTileToZero() {
        GameObject obj = makeDigger();
        physics.setPosition(obj, 0, 0);
        assertEquals(0, obj.tileX);
        assertEquals(0, obj.tileY);
    }

    @Test
    void setPositionX_subTilePixelsTruncateToSameTile() {
        GameObject obj = makeDigger();
        physics.setPositionX(obj, 17);  // pixel 17 → tile 1 (17/16=1)
        assertEquals(1, obj.tileX);
        physics.setPositionX(obj, 31);  // pixel 31 → tile 1 (31/16=1)
        assertEquals(1, obj.tileX);
    }

    // ── JUMP hook ────────────────────────────────────────────────────────────

    // Blocked-JUMP cases return false (action consumed but not transitioned)
    // — port of Lua oActions[ACT.JUMP] returning (true, false) for refusals.

    @Test
    void jump_refusedWhenFighting() {
        GameObject obj = makeDigger();
        obj.action    = Act.FIGHT;
        obj.fallSpeed = 1;
        assertFalse(physics.setAction(obj, Act.JUMP, Job.NONE, Dir.L));
        assertEquals(Act.FIGHT, obj.action);   // state unchanged
    }

    @Test
    void jump_refusedWhenJumpBusy() {
        GameObject obj = makeDigger();
        obj.fallSpeed = 1;
        obj.flags |= Ofl.JUMPBUSY;
        assertFalse(physics.setAction(obj, Act.JUMP, Job.NONE, Dir.L));
        assertEquals(0L, obj.flags & Ofl.JUMPRISEBUSY & ~Ofl.JUMPBUSY);
    }

    @Test
    void jump_refusedWhenFallSpeedNotOne() {
        GameObject obj = makeDigger();
        obj.fallSpeed = 2;
        assertFalse(physics.setAction(obj, Act.JUMP, Job.NONE, Dir.L));
        assertEquals(0L, obj.flags & Ofl.JUMPRISE);
    }

    @Test
    void jump_refusedWhenFallingDown() {
        GameObject obj = makeDigger();
        obj.fallSpeed    = 1;
        obj.fallDistance = -5;
        assertFalse(physics.setAction(obj, Act.JUMP, Job.NONE, Dir.L));
        assertEquals(0L, obj.flags & Ofl.JUMPRISE);
    }

    @Test
    void jump_setsJumpRiseBusyClearsFallResetsTimer() {
        GameObject obj = makeDigger();
        obj.fallSpeed    = 1;
        obj.fallDistance = 0;
        obj.flags       |= Ofl.FALL;
        obj.actionTimer  = 99;
        assertTrue(physics.setAction(obj, Act.JUMP, Job.NONE, Dir.L));
        assertNotEquals(0L, obj.flags & Ofl.JUMPRISEBUSY);
        assertEquals(0L, obj.flags & Ofl.FALL);
        assertEquals(0, obj.actionTimer);
    }

    // ── DIG hook ─────────────────────────────────────────────────────────────

    @Test
    void dig_savesCurrentActionInLastAction() {
        GameObject obj = makeDigger();
        // Put the digger into WALK first
        physics.setAction(obj, Act.WALK, Job.NONE, Dir.L);
        int prevAction = obj.action;  // should be WALK (if defined for FTARG)

        // Override lastAction so we can detect the DIG hook ran
        obj.lastAction = Act.STOP;
        physics.setAction(obj, Act.DIG, Job.NONE, Dir.L);
        assertEquals(prevAction, obj.lastAction);
    }

    // ── DEATH / EATEN hooks ──────────────────────────────────────────────────

    @Test
    void death_clearsJumpFlagsAndResetsAnimTimer() {
        GameObject obj = makeDigger();
        obj.flags    |= Ofl.JUMPRISE | Ofl.JUMPFALL | Ofl.BUSY;
        obj.animTimer = 999;

        physics.setAction(obj, Act.DEATH, Job.NONE, Dir.NONE);

        assertEquals(0L, obj.flags & Ofl.JUMPRISE);
        assertEquals(0L, obj.flags & Ofl.JUMPFALL);
        assertEquals(ObjectData.ANIM_NORMAL, obj.animTimer);
    }

    @Test
    void eaten_clearsJumpFlagsAndResetsAnimTimer() {
        GameObject obj = makeDigger();
        obj.flags    |= Ofl.JUMPRISE;
        obj.animTimer = 42;

        physics.setAction(obj, Act.EATEN, Job.NONE, Dir.NONE);

        assertEquals(0L, obj.flags & Ofl.JUMPRISE);
        assertEquals(ObjectData.ANIM_NORMAL, obj.animTimer);
    }

    // ── PHASE hook ───────────────────────────────────────────────────────────

    @Test
    void phase_blocksPhaseHomeWhenHealthAtOrBelowFive() {
        GameObject obj = makeDigger();
        obj.health = 5;

        boolean result = physics.setAction(obj, Act.PHASE, Job.PHASE, Dir.U);

        // Lua ACTPhase returns (true, false): consumed but failed — setAction
        // propagates `false` to the caller (R67-M5 convention, see R69).
        assertFalse(result);
        assertNotEquals(Act.PHASE, obj.action);
    }

    @Test
    void phase_blocksPhaseHomeAtHealthOne() {
        GameObject obj = makeDigger();
        obj.health = 1;
        // Same as above — blocked phase-home returns false.
        assertFalse(physics.setAction(obj, Act.PHASE, Job.PHASE, Dir.U));
    }

    @Test
    void phase_allowsPhaseHomeWhenTPMASTER() {
        GameObject obj = makeDigger();
        obj.health = 5;
        obj.flags |= Ofl.TPMASTER;
        obj.flags |= Ofl.JUMPRISE;

        physics.setAction(obj, Act.PHASE, Job.PHASE, Dir.U);

        // JUMP flags must have been cleared (hook ran and did not block early)
        assertEquals(0L, obj.flags & Ofl.JUMPRISE);
    }

    @Test
    void phase_allowsPhaseHomeWhenHealthAboveFive() {
        GameObject obj = makeDigger();
        obj.health = 6;
        obj.flags |= Ofl.JUMPRISE;

        physics.setAction(obj, Act.PHASE, Job.PHASE, Dir.U);

        assertEquals(0L, obj.flags & Ofl.JUMPRISE);
    }

    @Test
    void phase_nonHomeDirectionDoesNotBlock() {
        // Phase with Dir.UL (trade centre) is not blocked by the health check
        GameObject obj = makeDigger();
        obj.health = 1;
        obj.flags |= Ofl.JUMPRISE;

        physics.setAction(obj, Act.PHASE, Job.PHASE, Dir.UL);

        assertEquals(0L, obj.flags & Ofl.JUMPRISE);
    }

    // ── direction resolution ─────────────────────────────────────────────────

    @Test
    void dirKeep_preservesCurrentDirection() {
        GameObject obj = makeDigger();
        physics.setAction(obj, Act.WALK, Job.NONE, Dir.R);
        int setDir = obj.direction;

        // WALK again with KEEP — direction must stay the same
        physics.setAction(obj, Act.WALK, Job.NONE, Dir.KEEP);
        assertEquals(setDir, obj.direction);
    }

    @Test
    void dirLR_resolvesToLOrR() {
        boolean gotL = false, gotR = false;
        for (int i = 0; i < 200 && !(gotL && gotR); i++) {
            GameObject obj = makeDigger();
            physics.setAction(obj, Act.WALK, Job.NONE, Dir.LR);
            if (obj.direction == Dir.L) gotL = true;
            if (obj.direction == Dir.R) gotR = true;
        }
        assertTrue(gotL, "Dir.LR should resolve to L at least once in 200 tries");
        assertTrue(gotR, "Dir.LR should resolve to R at least once in 200 tries");
    }

    @Test
    void dirOpposite_invertsLeftToRight() {
        GameObject obj = makeDigger();
        physics.setAction(obj, Act.WALK, Job.NONE, Dir.L);
        assertEquals(Dir.L, obj.direction);

        physics.setAction(obj, Act.WALK, Job.NONE, Dir.OPPOSITE);
        assertEquals(Dir.R, obj.direction);
    }

    @Test
    void dirOpposite_invertsRightToLeft() {
        GameObject obj = makeDigger();
        physics.setAction(obj, Act.WALK, Job.NONE, Dir.R);
        physics.setAction(obj, Act.WALK, Job.NONE, Dir.OPPOSITE);
        assertEquals(Dir.L, obj.direction);
    }
}
