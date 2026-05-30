package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.Dir;
import com.mhatxotic.diggers.data.ObjectData;

import java.util.ArrayList;
import java.util.List;

/**
 * A game entity (digger, enemy, item, device). Port of the oObj table built
 * by CreateObject() in game.lua.
 *
 * Field names mirror the Lua two-letter keys for easy cross-reference.
 * Systems read and mutate fields directly; no accessors needed.
 */
public final class GameObject {

    // -----------------------------------------------------------------------
    // Identity
    // -----------------------------------------------------------------------
    /** Unique ID assigned at creation (monotonically increasing). */
    public int    uniqueId;          // U
    /** Object type (Typ.*). */
    public int    typeId;            // ID
    /** Definition snapshot from ObjectData.OBJECTS[typeId]. */
    public ObjectData.Def def;       // OD
    /** Parent player state, or null for autonomous objects. */
    public PlayerState parent;       // P

    // -----------------------------------------------------------------------
    // Position
    // -----------------------------------------------------------------------
    /** Absolute pixel X position. */
    public int    x;                 // X
    /** Absolute pixel Y position. */
    public int    y;                 // Y
    /** Tile column (x / 16). */
    public int    tileX;             // AX
    /** Tile row (y / 16). */
    public int    tileY;             // AY
    /** Spawn pixel X. */
    public int    startX;            // SX
    /** Spawn pixel Y. */
    public int    startY;            // SY

    // -----------------------------------------------------------------------
    // Action / direction state
    // -----------------------------------------------------------------------
    /** Current action (Act.*). 0 = not set. */
    public int    action;            // A
    /** Current direction (Dir.*). */
    public int    direction;         // D
    /** Current job (Job.*). 0 = not set. */
    public int    job;               // J
    /** Active action data snapshot (set by SetAction). */
    public ObjectData.ActData actionData;   // AD
    /** Active attachment action data snapshot, or null. */
    public ObjectData.ActData attachActionData; // AA
    /** Active attachment direction data, or null. */
    public int[]  attachDirData;     // DA

    // -----------------------------------------------------------------------
    // Animation
    // -----------------------------------------------------------------------
    /** Base animation timer from def (ticks per frame). */
    public int    animTimer;         // ANT
    /** Sprite animation tick counter. */
    public int    spriteAnimTimer;   // ST
    /** Current sprite frame index. */
    public int    sprite;            // S
    /** Current attachment sprite frame index. */
    public int    spriteAttach;      // SA
    /** Start sprite frame. */
    public int    spriteStart;       // S1
    /** End sprite frame. */
    public int    spriteEnd;         // S2
    /** Start attachment sprite frame. */
    public int    spriteStartAttach; // S1A
    /** End attachment sprite frame. */
    public int    spriteEndAttach;   // S2A
    /** Drawing X offset (set from frame data). */
    public int    offsetX;           // OFX
    /** Drawing Y offset (set from frame data). */
    public int    offsetY;           // OFY
    /** Attachment drawing X offset. */
    public int    attachOffsetX;     // OFXA
    /** Attachment drawing Y offset. */
    public int    attachOffsetY;     // OFYA

    // -----------------------------------------------------------------------
    // Timers
    // -----------------------------------------------------------------------
    /** Action tick counter (resets when SetAction changes state). */
    public int    actionTimer;       // AT
    /** Job tick counter. */
    public int    jobTimer;          // JT

    // -----------------------------------------------------------------------
    // Physics
    // -----------------------------------------------------------------------
    /** Object flags bitmask (Ofl.*). */
    public long   flags;             // F
    /** Distance fallen so far (pixels). */
    public int    fallDistance;      // FD
    /** Current fall speed (pixels/tick). Starts at 1. */
    public int    fallSpeed;         // FS
    /** Last direction in which a dig failed. */
    public int    lastFailedDigDir;  // FDD — initialised to Dir.NONE

    // -----------------------------------------------------------------------
    // AI
    // -----------------------------------------------------------------------
    /** AI type (ObjectData.AI_*). */
    public int    aiType;            // AI
    /** Whether auto-unshroud is active (set when parent is active player). */
    public boolean autoUnshroud;     // US
    /** Anti-wiggle timeout (prevents oscillation). */
    public int    antiWiggle;        // AW
    /** Anti-wiggle remain counter. */
    public int    antiWiggleRemain;  // AWR
    /** Patience warning counter. */
    public int    patienceWarning;   // PW
    /** Patience limit counter. */
    public int    patienceLimit;     // PL

    // -----------------------------------------------------------------------
    // Stats (copied from def at creation, may be modified at runtime)
    // -----------------------------------------------------------------------
    /** Object strength (carry capacity / combat). */
    public int    strength;          // STR
    /** Fighting randomisation offset (-(strength - 2)). */
    public int    strengthFight;     // STRF
    /** Current stamina value (false = no stamina in Lua → 0 here). */
    public int    stamina;           // SM
    /** Stamina-minus-1 cached value. */
    public int    staminaMinus1;     // SMM1
    /** Lung capacity (water survival). */
    public int    lungCapacity;      // LC
    /** Intelligence value (0..1 float range). */
    public double intelligence;      // IN
    /** Ticks between digs. */
    public int    digDelay;          // DID
    /** Weight (carry requirement / capacity). */
    public int    weight;            // W

    // -----------------------------------------------------------------------
    // Combat / stats
    // -----------------------------------------------------------------------
    /** Current health (0–100). */
    public int    health;            // H
    /** Animated health display value (only for active-player diggers). */
    public int    healthAnimated;    // HA
    /** Gems found during this level. */
    public int    gemsFound;         // GEM
    /** Successful dig count. */
    public int    dug;               // DUG
    /** Enemies (OFL.ENEMY) killed. */
    public int    enemiesKilled;     // EK
    /** Living things (OFL.LIVING) killed. */
    public int    livingKilled;      // LK
    /** Game tick of last successful dig. */
    public long   lastDigTime;       // LDT

    // -----------------------------------------------------------------------
    // Inventory / carrying
    // -----------------------------------------------------------------------
    /** Objects carried by this object. */
    public final List<GameObject> inventory = new ArrayList<>();  // I
    /** Selected inventory item, or null. */
    public GameObject selectedItem;   // IS
    /** Total weight of inventory. */
    public int    inventoryWeight;    // IW
    /** The object that is carrying this one, or null. */
    public GameObject carriedBy;      // IP

    // -----------------------------------------------------------------------
    // Dig state
    // -----------------------------------------------------------------------
    /** Action to resume after a DIG action completes (0 = none). Port of oObj.LA. */
    public int    lastAction;         // LA

    // -----------------------------------------------------------------------
    // AI runtime state
    // -----------------------------------------------------------------------
    /** Current AI pursuit target (for FIND / FINDSLOW types). Port of oObj.T. */
    public GameObject target;         // T
    /** Max inventory weight the AI will carry before heading home. Port of oObj.MI. */
    public int    maxInventory;       // MI

    // -----------------------------------------------------------------------
    // Combat state
    // -----------------------------------------------------------------------
    /** Current fight opponent, or null. Port of oObj.FT. */
    public GameObject fightTarget;    // FT
    /** Sprite frame index when the last fight hit was delivered. Port of oObj.FN. */
    public int    lastHitSprite;      // FN

    // -----------------------------------------------------------------------
    // Lifecycle
    // -----------------------------------------------------------------------
    /** Marked for removal at end of the current tick. Port of oObj.K. */
    public boolean flaggedForRemoval; // K

    // -----------------------------------------------------------------------
    // Misc
    // -----------------------------------------------------------------------
    /** Object attachment type id (Typ.*), or -1 = no attachment. */
    public int    attachmentTypeId;   // STA
    /** Can this object perform a STOP action? */
    public boolean canStop;           // CS
    /** Collision mask id (set when object is on a platform). */
    public int    maskId;             // M
    /** Teleport destinations already visited (tile indices). */
    public final List<Integer> ignoredTeleports = new ArrayList<>();  // TD
    /** Objects currently targeting this one. */
    public final List<GameObject> targeters = new ArrayList<>();      // TL
    /** Index of this digger within parent.diggers (-1 if not a digger). Port of oObj.DI. */
    public int    diggerIndex = -1;                                   // DI

    // -----------------------------------------------------------------------
    // Constructor
    // -----------------------------------------------------------------------
    public GameObject(int typeId, int x, int y, PlayerState parent,
                      int uniqueId, ObjectData.Def def) {
        this.typeId          = typeId;
        this.startX          = x;
        this.startY          = y;
        this.parent          = parent;
        this.uniqueId        = uniqueId;
        this.def             = def;

        // Copy initial values from definition
        this.aiType          = def.aiType;
        this.animTimer       = def.animTimer;
        this.digDelay        = def.digDelay;
        this.flags           = def.flags;
        this.intelligence    = def.intelligence;
        this.lungCapacity    = Math.max(1, def.lungs);
        this.strength        = def.strength;
        this.stamina         = def.stamina;
        this.weight          = def.weight;
        this.attachmentTypeId = def.attachment;

        // Physics defaults
        this.fallSpeed       = 1;
        this.lastFailedDigDir = Dir.NONE;

        // Health
        this.health          = 100;

        // Shroud: unshroud if the parent is the active (human-controlled) player
        this.autoUnshroud    = parent != null && parent.autoUnshroud;

        // canStop: true if the def has a STOP action defined
        this.canStop         = def.actData(com.mhatxotic.diggers.data.Act.STOP) != null;
    }
}
