package com.mhatxotic.diggers.data;

import static com.mhatxotic.diggers.data.Act.*;

/**
 * Object definitions table. Port of oObjectData in data.lua.
 *
 * Indexed by Typ.* constants (0-44, plus Typ.TEST=254).
 * Each Def holds per-action/direction sprite frame ranges and all metadata.
 *
 * AI type IDs (AI in data.lua) and SFX IDs (oSfxData in data.lua) are
 * provided as AI_* and SFX_* constants.
 */
public final class ObjectData {
    private ObjectData() {}

    // AI type IDs
    public static final int AI_NONE        = 0x00;
    public static final int AI_DIGGER      = 0x01;
    public static final int AI_PATIENCE    = 0x02;
    public static final int AI_CRITTER     = 0x03;
    public static final int AI_CRITTERSLOW = 0x04;
    public static final int AI_FIND        = 0x05;
    public static final int AI_FINDSLOW    = 0x06;
    public static final int AI_RANDOM      = 0x07;
    public static final int AI_TROLL       = 0x08;
    public static final int AI_TUNNELER    = 0x09;
    public static final int AI_CORKSCREW   = 0x0A;
    public static final int AI_EXPLODER    = 0x0B;
    public static final int AI_TRAIN       = 0x0C;
    public static final int AI_LIFT        = 0x0D;
    public static final int AI_BOAT        = 0x0E;
    public static final int AI_DEPLOY      = 0x0F;
    public static final int AI_GATE        = 0x10;
    public static final int AI_FISH        = 0x11;
    public static final int AI_CREEPSTOP   = 0x12;

    // SFX IDs
    public static final int SFX_CLICK   = 0x01;
    public static final int SFX_DIEFTAR = 0x02;
    public static final int SFX_DIEGRAB = 0x03;
    public static final int SFX_DIEHABB = 0x04;
    public static final int SFX_DIEQUAR = 0x05;
    public static final int SFX_DIG     = 0x06;
    public static final int SFX_ERROR   = 0x07;
    public static final int SFX_EXPLODE = 0x08;
    public static final int SFX_FIND    = 0x09;
    public static final int SFX_GCLOSE  = 0x0A;
    public static final int SFX_GOPEN   = 0x0B;
    public static final int SFX_JUMP    = 0x0C;
    public static final int SFX_KICK    = 0x0D;
    public static final int SFX_PHASE   = 0x0E;
    public static final int SFX_PUNCH   = 0x0F;
    public static final int SFX_SELECT  = 0x10;
    public static final int SFX_TRADE   = 0x11;
    public static final int SFX_SOPEN   = 0x12;
    public static final int SFX_HOLOHUM = 0x13;
    public static final int SFX_SSELECT = 0x14;

    // Animation timer presets
    public static final int ANIM_NORMAL = 8;
    public static final int ANIM_FAST   = 2;

    // Dir aliases for F()/F4() helpers (avoids ambiguity with Act/Ofl imports)
    private static final int dUL = Dir.UL, dU  = Dir.U,    dUR = Dir.UR;
    private static final int dL  = Dir.L,  dNo = Dir.NONE, dR  = Dir.R;
    private static final int dDL = Dir.DL, dD  = Dir.D,    dDR = Dir.DR;

    // -----------------------------------------------------------------------
    // ActData: per-action sprite and flag data
    // -----------------------------------------------------------------------
    public static final class ActData {
        /** frames[dir] = {sf, ef} or {sf, ef, ofx, ofy}; null = dir not defined. */
        public final int[][] frames;
        /** Flags applied while this action is active. */
        public final long   flags;
        /** SFX played once on action start; 0 = none. */
        public final int    sound;
        /** SFX repeated every animation cycle; 0 = none. */
        public final int    soundRp;

        public ActData(int[][] frames, long flags, int sound, int soundRp) {
            this.frames  = frames;
            this.flags   = flags;
            this.sound   = sound;
            this.soundRp = soundRp;
        }

        /** Sprite frame entry for the given direction, or null. */
        public int[] framesFor(int dir) {
            if (dir < 1 || dir > 9 || frames == null) return null;
            return frames[dir];
        }
    }

    // -----------------------------------------------------------------------
    // Def: complete object definition
    // -----------------------------------------------------------------------
    public static final class Def {
        public final String   name;
        public final String   longName;
        public final String   desc;
        public final int      aiType;
        public final int      initAction;
        public final int      initJob;
        public final int      initDir;
        public final long     flags;
        public final int      animTimer;
        public final int      strength;
        public final int      stamina;
        public final int      patience;
        public final double   intelligence;
        public final int      lungs;
        public final int      digDelay;
        public final int      teleDelay;
        public final int      value;
        public final int      weight;
        public final int      hudSprite;
        public final int      menu;
        /** Typ id of attached object, or -1. */
        public final int      attachment;
        /** acts[actId] for Act.HIDE(1)..Act.REST(13); null = not defined. */
        public final ActData[] acts;

        public Def(String name, String longName, String desc,
                   int aiType, int initAction, int initJob, int initDir,
                   long flags, int animTimer, int strength, int stamina,
                   int patience, double intelligence, int lungs,
                   int digDelay, int teleDelay, int value, int weight,
                   int hudSprite, int menu, int attachment, ActData[] acts) {
            this.name         = name;       this.longName     = longName;
            this.desc         = desc;       this.aiType       = aiType;
            this.initAction   = initAction; this.initJob      = initJob;
            this.initDir      = initDir;    this.flags        = flags;
            this.animTimer    = animTimer;  this.strength     = strength;
            this.stamina      = stamina;    this.patience     = patience;
            this.intelligence = intelligence; this.lungs      = lungs;
            this.digDelay     = digDelay;   this.teleDelay    = teleDelay;
            this.value        = value;      this.weight       = weight;
            this.hudSprite    = hudSprite;  this.menu         = menu;
            this.attachment   = attachment; this.acts         = acts;
        }

        public ActData actData(int actId) {
            if (actId < 1 || actId >= acts.length) return null;
            return acts[actId];
        }
    }

    // -----------------------------------------------------------------------
    // Frame-array helpers
    // -----------------------------------------------------------------------

    /** Build frames from {dir,sf,ef, dir,sf,ef, ...} triples. */
    private static int[][] F(int... v) {
        int[][] d = new int[10][];
        for (int i = 0; i < v.length; i += 3) d[v[i]] = new int[]{v[i+1], v[i+2]};
        return d;
    }

    /** Build frames from {dir,sf,ef,ofx,ofy, ...} 5-tuples. */
    private static int[][] F4(int... v) {
        int[][] d = new int[10][];
        for (int i = 0; i < v.length; i += 5)
            d[v[i]] = new int[]{v[i+1], v[i+2], v[i+3], v[i+4]};
        return d;
    }

    /** All 9 dirs → same {sf, ef}. */
    private static int[][] allDirs(int sf, int ef) {
        return F(dUL,sf,ef, dU,sf,ef, dUR,sf,ef, dL,sf,ef, dNo,sf,ef,
                 dR,sf,ef,  dDL,sf,ef, dD,sf,ef, dDR,sf,ef);
    }

    /** Walk-style: left-group (UL,U,L,NONE,DL,D) vs right-group (UR,R,DR). */
    private static int[][] walkDirs(int lsf, int lef, int rsf, int ref) {
        return F(dUL,lsf,lef, dU,lsf,lef, dUR,rsf,ref,
                 dL,lsf,lef,  dNo,lsf,lef, dR,rsf,ref,
                 dDL,lsf,lef, dD,lsf,lef,  dDR,rsf,ref);
    }

    /** Dig-style: left-group (UL,U,L,NONE,DL) vs right-group (UR,R,DR) vs D separate. */
    private static int[][] digDirs(int lsf, int lef, int rsf, int ref, int dsf, int def_) {
        return F(dUL,lsf,lef, dU,lsf,lef, dUR,rsf,ref,
                 dL,lsf,lef,  dNo,lsf,lef, dR,rsf,ref,
                 dDL,lsf,lef, dD,dsf,def_, dDR,rsf,ref);
    }

    /** DIR.NONE only. */
    private static int[][] noneDir(int sf, int ef) { return F(dNo, sf, ef); }

    /** DIR.L and DIR.R only. */
    private static int[][] lrDirs(int lsf, int lef, int rsf, int ref) {
        return F(dL, lsf, lef, dR, rsf, ref);
    }

    // -----------------------------------------------------------------------
    // ActData factories
    // -----------------------------------------------------------------------
    private static ActData A(int[][] f, long fl)            { return new ActData(f, fl, 0, 0); }
    private static ActData AS(int[][] f, long fl, int snd)  { return new ActData(f, fl, snd, 0); }
    private static ActData AR(int[][] f, long fl, int snrp) { return new ActData(f, fl, 0, snrp); }

    // -----------------------------------------------------------------------
    // Shared ActData constants
    // -----------------------------------------------------------------------

    private static final ActData HIDE_DGR = A(
        allDirs(95, 95),
        Ofl.BUSY|Ofl.STAMINABOOST|Ofl.REGENERATE);

    private static final ActData PHASE_DGR = AS(
        allDirs(106, 109),
        Ofl.BUSY|Ofl.NOAI, SFX_PHASE);

    private static final ActData PHASE_TRS = AS(
        F4(dNo, 106, 109, 0, 7),
        Ofl.FALL|Ofl.PICKUP|Ofl.NOAI|Ofl.BUSY, SFX_FIND);

    private static final ActData DEATH_GEN = A(
        noneDir(451, 454),
        Ofl.BUSY|Ofl.NOAI);

    // -----------------------------------------------------------------------
    // Digger factory (mirrors MakeDiggerObject() in data.lua)
    // -----------------------------------------------------------------------
    private static Def makeDigger(
            int sb,  int se,
            int wlb, int wle, int wrb, int wre,
            int rlb, int rle, int rrb, int rre,
            int dlb, int dle, int drb, int dre, int ddb, int dde,
            int flb, int fle, int frb, int fre,
            int elb, int ele, int erb, int ere,
            int rb,  int re,
            int sfxDeath, int digDelay, double intel, int patience,
            int lungs, int stamina, int strength, int teleDelay,
            long xfl, String name, String longName) {
        long fl = xfl | Ofl.DIGGER | Ofl.LIVING;
        if (longName == null) longName = name;
        ActData[] acts = new ActData[14];
        acts[HIDE]  = HIDE_DGR;
        acts[PHASE] = PHASE_DGR;
        acts[DEATH] = AS(noneDir(451, 454), Ofl.BUSY|Ofl.NOAI, sfxDeath);
        acts[STOP]  = A(allDirs(sb, se),
                        Ofl.FALL|Ofl.REGENERATE|Ofl.PHASETARGET);
        acts[WALK]  = A(walkDirs(wlb,wle,wrb,wre),
                        Ofl.FALL|Ofl.PHASETARGET);
        acts[RUN]   = A(walkDirs(rlb,rle,rrb,rre),
                        Ofl.FALL|Ofl.PHASETARGET);
        acts[DIG]   = AR(digDirs(dlb,dle,drb,dre,ddb,dde),
                         Ofl.FALL|Ofl.SOUNDLOOP|Ofl.PHASETARGET|Ofl.NOAI, SFX_DIG);
        acts[FIGHT] = A(walkDirs(flb,fle,frb,fre),
                        Ofl.FALL|Ofl.RNGSPRITE|Ofl.PHASETARGET);
        acts[EATEN] = A(walkDirs(elb,ele,erb,ere),
                        Ofl.FALL|Ofl.NOANIMLOOP|Ofl.BUSY|Ofl.PHASETARGET|Ofl.NOAI);
        if (rb != 0 || re != 0)
            acts[REST] = A(noneDir(rb, re),
                           Ofl.BUSY|Ofl.IMPATIENT|Ofl.PHASETARGET|Ofl.REGENERATE|
                           Ofl.STAMINABOOST|Ofl.FALL|Ofl.NOAI);
        return new Def(name, longName, null,
                AI_DIGGER, STOP, Job.NONE, Dir.NONE,
                fl, ANIM_NORMAL, strength, stamina, patience, intel,
                lungs, digDelay, teleDelay, 1000, 0, 0, Mnu.MAIN, -1, acts);
    }

    // -----------------------------------------------------------------------
    // Treasure factory (mirrors MakeTreasureObject() in data.lua)
    // -----------------------------------------------------------------------
    private static Def makeTreasure(int ab, int ae, int hs, int value, String name) {
        ActData[] acts = new ActData[14];
        acts[DEATH] = DEATH_GEN;
        acts[PHASE] = PHASE_TRS;
        acts[STOP]  = A(noneDir(ab, ae), Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
        return new Def(name, name, null,
                AI_NONE, PHASE, Job.NONE, Dir.NONE,
                Ofl.SELLABLE|Ofl.TREASURE|Ofl.AQUALUNG, ANIM_NORMAL, 0, -1, 0, 0.0,
                0, 0, 60, value, 1, hs, Mnu.NONE, -1, acts);
    }

    // -----------------------------------------------------------------------
    // Object table (size 255 to accommodate Typ.TEST=254)
    // -----------------------------------------------------------------------
    public static final Def[] OBJECTS = new Def[255];

    static {
        // --- Digger races ---------------------------------------------------
        OBJECTS[Typ.FTARG] = makeDigger(
            138, 140,
            12, 15, 8, 11,
            20, 23, 16, 19,
            63, 65, 60, 62, 86, 88,
            245, 249, 240, 244,
            77, 79, 74, 76,
            0, 0,
            SFX_DIEFTAR, 60, 0.7, 9600, 4, 60, 3, 120,
            Ofl.DELICATE, "FTARG", "F'TARG");

        OBJECTS[Typ.HABBISH] = makeDigger(
            135, 137,
            120, 123, 116, 119,
            128, 131, 124, 127,
            228, 230, 225, 227, 237, 239,
            255, 259, 250, 254,
            151, 153, 141, 143,
            132, 132,
            SFX_DIEHABB, 70, 0.6, 7500, 12, 120, 5, 60,
            Ofl.DELICATE|Ofl.TPMASTER, "HABBISH", null);

        OBJECTS[Typ.GRABLIN] = makeDigger(
            222, 224,
            204, 207, 200, 203,
            212, 215, 208, 211,
            83, 85, 80, 82, 89, 91,
            275, 279, 270, 274,
            219, 221, 216, 218,
            0, 0,
            SFX_DIEGRAB, 50, 0.8, 10500, 8, 120, 4, 120,
            Ofl.DELICATE, "GRABLIN", null);

        OBJECTS[Typ.QUARRIOR] = makeDigger(
            178, 180,
            160, 163, 156, 159,
            168, 171, 164, 167,
            234, 236, 231, 233, 92, 94,
            265, 269, 260, 264,
            175, 177, 172, 174,
            0, 0,
            SFX_DIEQUAR, 80, 0.9, 15000, 16, 120, 6, 180,
            Ofl.NONE, "QUARRIOR", null);

        // --- Treasures ------------------------------------------------------
        OBJECTS[Typ.JENNITE] = makeTreasure(315, 318, 842, 280, "JENNITE");
        OBJECTS[Typ.DIAMOND] = makeTreasure(428, 431, 843, 100, "DIAMOND");
        OBJECTS[Typ.GOLD]    = makeTreasure( 96,  99, 844,  80, "GOLD");
        OBJECTS[Typ.EMERALD] = makeTreasure(432, 435, 845,  60, "EMERALD");
        OBJECTS[Typ.RUBY]    = makeTreasure(436, 439, 846,  40, "RUBY");

        // --- PHANTOM --------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dU,442,445, dL,442,445, dNo,446,449, dR,446,449, dD,446,449),
                       Ofl.HURTDIGGER);
          OBJECTS[Typ.PHANTOM] = new Def("PHANTOM","PHANTOM",null,
              AI_RANDOM, STOP, Job.NONE, Dir.NONE,
              Ofl.AQUALUNG|Ofl.ENEMY, ANIM_FAST, 0,-1,0,0.0, 0,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- SKELETON -------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dUL,409,412, dU,413,416, dUR,413,416,
                         dL,409,412,  dNo,413,416, dR,413,416,
                         dDL,409,412, dD,413,416,  dDR,413,416),
                       Ofl.HURTDIGGER);
          OBJECTS[Typ.SKELETON] = new Def("SKELETON","SKELETON",null,
              AI_FINDSLOW, STOP, Job.NONE, Dir.NONE,
              Ofl.AQUALUNG|Ofl.ENEMY, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- ZOMBIE ---------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dUL,147,148, dU,149,150, dUR,149,150,
                         dL,147,148,  dNo,149,150, dR,149,150,
                         dDL,147,148, dD,149,150,  dDR,149,150),
                       Ofl.HURTDIGGER);
          OBJECTS[Typ.ZOMBIE] = new Def("ZOMBIE","ZOMBIE",null,
              AI_FIND, STOP, Job.NONE, Dir.NONE,
              Ofl.AQUALUNG|Ofl.ENEMY, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- GHOST ----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dUL,360,360, dU,361,361, dUR,361,361,
                         dL,360,360,  dNo,361,361, dR,361,361,
                         dDL,360,360, dD,361,361,  dDR,361,361),
                       Ofl.HURTDIGGER);
          OBJECTS[Typ.GHOST] = new Def("GHOST","GHOST",null,
              AI_FINDSLOW, STOP, Job.NONE, Dir.NONE,
              Ofl.AQUALUNG|Ofl.ENEMY, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- ZIPPER ---------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(allDirs(371, 374), Ofl.PHASEDIGGER);
          OBJECTS[Typ.ZIPPER] = new Def("ZIPPER","ZIPPER",null,
              AI_FINDSLOW, STOP, Job.NONE, Dir.NONE,
              Ofl.AQUALUNG|Ofl.ENEMY, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- SWRLYPRT -------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(allDirs(417, 427), Ofl.PHASEDIGGER);
          OBJECTS[Typ.SWRLYPRT] = new Def("SWRLYPRT","SWIRLYPORT",null,
              AI_FIND, STOP, Job.NONE, Dir.NONE,
              Ofl.AQUALUNG|Ofl.ENEMY, ANIM_FAST, 0,-1,0,0.0, 0,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- PIRANA ---------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dL,388,388, dNo,393,393, dR,393,393),
                       Ofl.FALL|Ofl.HURTDIGGER|Ofl.PHASETARGET);
          a[FIGHT] = A(F(dL,389,392, dR,394,397),
                       Ofl.FALL|Ofl.HURTDIGGER|Ofl.PHASETARGET);
          OBJECTS[Typ.PIRANA] = new Def("PIRANA","PIRANA PLANT",null,
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.STATIONARY|Ofl.LIVING, ANIM_NORMAL, 0,-1,0,0.0, 128,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- FUNGUS ---------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dL,398,401, dNo,398,401, dR,398,401),
                       Ofl.FALL|Ofl.HURTDIGGER|Ofl.PHASETARGET);
          a[FIGHT] = A(F(dL,402,408, dNo,402,408, dR,402,408),
                       Ofl.FALL|Ofl.HURTDIGGER|Ofl.PHASETARGET);
          OBJECTS[Typ.FUNGUS] = new Def("FUNGUS","FUNGUS",null,
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.STATIONARY|Ofl.AQUALUNG|Ofl.LIVING, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- MUTANT ---------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[RUN]   = A(F(dL,102,105, dNo,112,115, dR,112,115),
                       Ofl.FALL|Ofl.HURTDIGGER|Ofl.PHASETARGET);
          OBJECTS[Typ.MUTANT] = new Def("MUTANT","MUTANT",null,
              AI_NONE, RUN, Job.BOUNCE, Dir.LR,
              Ofl.ENEMY, ANIM_NORMAL, 0,-1,0,0.0, 32,0,20, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- EGG ------------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[STOP]  = A(noneDir(71, 71), Ofl.FALL|Ofl.CONSUME|Ofl.PHASETARGET);
          a[PHASE] = A(noneDir(68, 68), Ofl.FALL|Ofl.PHASETARGET|Ofl.NOAI);
          a[DEATH] = A(noneDir(375, 378), Ofl.FALL|Ofl.NOANIMLOOP|Ofl.BUSY|Ofl.NOAI);
          OBJECTS[Typ.EGG] = new Def("EGG","MYSTERIOUS EGG",null,
              AI_NONE, PHASE, Job.NONE, Dir.NONE,
              Ofl.ENEMY, ANIM_NORMAL, 0,-1,0,0.0, 128,0,3600, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- BIRD -----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(lrDirs(297,301, 302,306), 0L);
          OBJECTS[Typ.BIRD] = new Def("BIRD","BIRD",null,
              AI_CRITTER, STOP, Job.BOUNCE, Dir.LR,
              Ofl.LIVING, ANIM_NORMAL, 0,-1,0,0.0, 2,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- FISH -----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(lrDirs(58,59, 56,57), 0L);
          OBJECTS[Typ.FISH] = new Def("FISH","GOLDFISH",null,
              AI_FISH, STOP, Job.BOUNCE, Dir.LR,
              Ofl.AQUALUNG|Ofl.WATERBASED|Ofl.LIVING, ANIM_NORMAL, 0,-1,0,0.0, 2,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- RAPTOR ---------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[RUN]   = A(lrDirs(362,365, 366,369),
                       Ofl.FALL|Ofl.HURTDIGGER|Ofl.PURSUEDIGGER|Ofl.PHASETARGET);
          OBJECTS[Typ.RAPTOR] = new Def("VRAPTOR","VELOCIRAPTOR",null,
              AI_NONE, RUN, Job.BOUNCE, Dir.LR,
              Ofl.LIVING, ANIM_NORMAL, 0,-1,0,0.0, 16,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- ROTARY ---------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[WALK]  = A(lrDirs(380,383, 384,387),
                       Ofl.FALL|Ofl.HURTDIGGER|Ofl.PURSUEDIGGER|Ofl.PHASETARGET);
          OBJECTS[Typ.ROTARY] = new Def("RTRYSRUS","ROTARYSAURUS",null,
              AI_NONE, WALK, Job.BOUNCE, Dir.LR,
              Ofl.LIVING, ANIM_NORMAL, 0,-1,0,0.0, 16,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- STEGO ----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F4(dL,33,35,-3,0, dR,47,49,-3,0),
                       Ofl.FALL|Ofl.HURTDIGGER|Ofl.PURSUEDIGGER|Ofl.PHASETARGET);
          a[CREEP] = A(F4(dL,29,32,3,0,  dR,39,42,-3,0),
                       Ofl.FALL|Ofl.HURTDIGGER|Ofl.PURSUEDIGGER|Ofl.PHASETARGET);
          OBJECTS[Typ.STEGO] = new Def("STEGSAUR","STEGOSAURUS",null,
              AI_CREEPSTOP, CREEP, Job.BOUNCE, Dir.LR,
              Ofl.LIVING, ANIM_NORMAL, 0,-1,0,0.0, 16,0,200, 0,0,
              -1,Mnu.NONE, Typ.STEGOB, a); }

        // --- STEGOB (attached head) -----------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = A(F4(dNo,451,454,-16,0), Ofl.BUSY);
          a[CREEP] = A(F4(dL,25,28,-16,0, dR,43,46,16,0), 0L);
          a[STOP]  = A(F4(dL,36,38,16,0,  dR,50,52,16,0), 0L);
          OBJECTS[Typ.STEGOB] = new Def("STEGOB","STEGOB",null,
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.NONE, ANIM_NORMAL, 0,-1,0,0.0, 0,0,0, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- TURTLE ---------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(lrDirs(307,310, 311,314), 0L);
          OBJECTS[Typ.TURTLE] = new Def("TURTLE","TURTLE",null,
              AI_CRITTER, STOP, Job.BOUNCE, Dir.LR,
              Ofl.AQUALUNG|Ofl.WATERBASED|Ofl.LIVING, ANIM_NORMAL, 0,-1,0,0.0, 60,0,200, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- TROLL ----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[PHASE] = PHASE_DGR;
          a[HIDE]  = HIDE_DGR;
          a[STOP]  = A(allDirs(329, 331),
                       Ofl.FALL|Ofl.REGENERATE|Ofl.PHASETARGET|Ofl.DANGEROUS);
          a[WALK]  = A(walkDirs(321,324, 325,328),
                       Ofl.FALL|Ofl.REGENERATE|Ofl.PHASETARGET|Ofl.DANGEROUS);
          a[RUN]   = A(walkDirs(321,324, 325,328),
                       Ofl.FALL|Ofl.REGENERATE|Ofl.PHASETARGET|Ofl.DANGEROUS);
          OBJECTS[Typ.TROLL] = new Def("TROLL","TROLL",null,
              AI_TROLL, STOP, Job.BOUNCE, Dir.LR,
              Ofl.AQUALUNG|Ofl.LIVING|Ofl.TPMASTER, ANIM_NORMAL, 100,60,0,0.5, 0,0,100, 0,100,
              -1,Mnu.NONE,-1, a); }

        // --- STUNNEL --------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dL,284,284, dNo,280,280, dR,280,280),
                       Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          a[WALK]  = A(F(dL,284,287, dNo,280,283, dR,280,283),
                       Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          a[DIG]   = AR(F(dL,284,287, dNo,280,283, dR,280,283),
                        Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET|Ofl.NOAI, SFX_DIG);
          OBJECTS[Typ.STUNNEL] = new Def("SMALLTUN","SMALL TUNNELER",
              "A MECHANICAL DIGGER\nTHAT DIGS HORIZONTALLY",
              AI_TUNNELER, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.EXPLODE, ANIM_NORMAL, 0,-1,0,0.0, 1,30,200, 150,2,
              -1,Mnu.TUNNEL,-1, a); }

        // --- LTUNNEL --------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dL,185,185, dNo,189,189, dR,189,189),
                       Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          a[WALK]  = A(lrDirs(185,188, 189,192), Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          a[DIG]   = AR(lrDirs(185,188, 189,192),
                        Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET|Ofl.NOAI, SFX_DIG);
          OBJECTS[Typ.LTUNNEL] = new Def("LARGETUN","LARGE TUNNELER",
              "A FAST MECHANICAL DIGGER\nTHAT DIGS HORIZONTALLY",
              AI_TUNNELER, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.EXPLODE, ANIM_NORMAL, 0,-1,0,0.0, 1,10,200, 230,3,
              -1,Mnu.TUNNEL, Typ.LTUNNELB, a); }

        // --- LTUNNELB (attached tail) ---------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = A(F4(dNo,451,454,-16,0), Ofl.BUSY);
          a[STOP]  = A(F4(dL,181,181,-16,0, dNo,193,193,16,0, dR,193,193,16,0), 0L);
          a[WALK]  = A(F4(dL,181,184,-16,0, dNo,193,196,16,0, dR,193,196,16,0), 0L);
          a[DIG]   = A(F4(dL,181,184,-16,0, dNo,193,196,16,0, dR,193,196,16,0), 0L);
          OBJECTS[Typ.LTUNNELB] = new Def("LTUNNELB","LTUNNELB",null,
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.NONE, ANIM_NORMAL, 0,-1,0,0.0, 0,0,0, 0,0,
              -1,Mnu.NONE,-1, a); }

        // --- CORK -----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dL,288,288, dNo,288,288, dR,288,288, dD,288,288),
                       Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          a[CREEP] = A(F(dL,288,290, dR,288,290, dD,288,290),
                       Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          a[DIG]   = AR(F(dD, 288, 290),
                        Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET|Ofl.NOAI, SFX_DIG);
          OBJECTS[Typ.CORK] = new Def("CORKSCRW","CORKSCREW",
              "A MECHANICAL DIGGER\nTHAT DIGS VERTICALLY DOWN",
              AI_CORKSCREW, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.EXPLODE, ANIM_NORMAL, 0,-1,0,0.0, 1,20,200, 170,3,
              -1,Mnu.CORK,-1, a); }

        // --- TELEPOLE -------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(66, 67), Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          OBJECTS[Typ.TELEPOLE] = new Def("TELEPOLE","TELEPOLE",
              "SERVES AS A TELEPORT\nPOINT FOR YOUR DIGGERS",
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.EXPLODE, ANIM_NORMAL, 0,-1,0,0.0, 1,0,200, 260,2,
              -1,Mnu.NONE,-1, a); }

        // --- TNT ------------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[STOP]  = A(noneDir(24, 24), Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          a[DYING] = A(noneDir(53, 55),
                       Ofl.FALL|Ofl.PICKUP|Ofl.DANGEROUS|Ofl.BUSY|Ofl.PHASETARGET|Ofl.NOAI);
          a[DEATH] = AS(noneDir(291, 296), Ofl.BUSY|Ofl.NOAI|Ofl.HURTDIGGER, SFX_EXPLODE);
          OBJECTS[Typ.TNT] = new Def("TNT","EXPLOSIVES",
              "QUICK DESTRUCTION\nOF TERRAIN",
              AI_EXPLODER, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.AQUALUNG|Ofl.EXPLODE, ANIM_NORMAL, 0,-1,0,0.0, 0,0,600, 20,1,
              -1,Mnu.TNT,-1, a); }

        // --- FIRSTAID -------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(450, 450), Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          OBJECTS[Typ.FIRSTAID] = new Def("FIRSTAID","FIRST AID KIT",
              "COMPULSORY ACCESSORY\nFOR ALL DIGGERS",
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE, ANIM_NORMAL, 0,-1,0,0.0, 2,0,200, 60,2,
              -1,Mnu.NONE,-1, a); }

        // --- MAP ------------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(370, 370), Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          OBJECTS[Typ.MAP] = new Def("MAP","TNT MAP",
              "VIEW THE ENTIRE ZONE\nLAYOUT WITH THIS MAP",
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE, ANIM_NORMAL, 0,-1,0,0.0, 32,0,200, 215,3,
              -1,Mnu.MAP,-1, a); }

        // --- TRACK ----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(441, 441), Ofl.FALL|Ofl.PICKUP|Ofl.PHASETARGET);
          OBJECTS[Typ.TRACK] = new Def("TRACK","TRACK FOR TRAIN",
              "CARRYS A TRAIN\nWITH VALUABLE CARGO",
              AI_DEPLOY, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.AQUALUNG, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 10,1,
              -1,Mnu.DEPLOY,-1, a); }

        // --- TRAIN ----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dL,4,4, dNo,4,4, dR,4,4), Ofl.PICKUP|Ofl.FALL|Ofl.PHASETARGET);
          a[WALK]  = A(F(dL,4,7, dNo,4,7, dR,4,7), Ofl.PICKUP|Ofl.FALL|Ofl.PHASETARGET);
          OBJECTS[Typ.TRAIN] = new Def("TRAIN","TRAIN FOR RAILS",
              "CARRY OBJECTS ALONG A MINE\nNEEDS TRAIN TRACKS",
              AI_TRAIN, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.TRACK|Ofl.DEVICE|Ofl.EXPLODE, ANIM_NORMAL, 20,-1,0,0.0, 1,0,200, 100,3,
              -1,Mnu.TRAIN,-1, a); }

        // --- BRIDGE ---------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(146, 146), Ofl.PICKUP|Ofl.FALL|Ofl.FLOAT|Ofl.BLOCK|Ofl.PHASETARGET);
          OBJECTS[Typ.BRIDGE] = new Def("BRIDGE","BRIDGE PIECE",
              "A PLATFORM FOR GAPS\nFOR HARD TO REACH PLACES",
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.AQUALUNG, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 25,1,
              -1,Mnu.NONE,-1, a); }

        // --- BOAT -----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dL,154,155, dNo,154,155, dR,154,155),
                       Ofl.PICKUP|Ofl.FALL|Ofl.FLOAT|Ofl.BLOCK|Ofl.PHASETARGET);
          a[CREEP] = A(F(dL,154,155, dNo,154,155, dR,154,155),
                       Ofl.PICKUP|Ofl.FALL|Ofl.FLOAT|Ofl.BLOCK|Ofl.PHASETARGET);
          OBJECTS[Typ.BOAT] = new Def("BOAT","INFLATABLE BOAT",
              "TRAVEL OVER WATERS\nTO DISTANT LOCATIONS",
              AI_BOAT, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.AQUALUNG, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 60,2,
              -1,Mnu.FLOAT,-1, a); }

        // --- GATE -----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(440, 440), Ofl.PICKUP|Ofl.FALL|Ofl.PHASETARGET);
          OBJECTS[Typ.GATE] = new Def("GATE","FLOOD GATE",
              "PROTECT FROM DANGERS\nAND FLOODING",
              AI_DEPLOY, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.AQUALUNG, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 80,2,
              -1,Mnu.DEPLOY,-1, a); }

        // --- GATEB (deployed gate) ------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(475, 475), 0L);
          OBJECTS[Typ.GATEB] = new Def("GATE","FLOOD GATE",null,
              AI_GATE, STOP, Job.NONE, Dir.NONE,
              Ofl.DEVICE|Ofl.AQUALUNG, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 0,0,
              -1,Mnu.GATE,-1, a); }

        // --- LIFT -----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(320, 320), Ofl.PICKUP|Ofl.FALL);
          OBJECTS[Typ.LIFT] = new Def("LIFT","LIFT",
              "A VERTICAL MOVING PLATFORM\nCARRIES YOUR DIGGERS",
              AI_DEPLOY, STOP, Job.NONE, Dir.NONE,
              Ofl.SELLABLE|Ofl.DEVICE|Ofl.EXPLODE|Ofl.AQUALUNG, ANIM_NORMAL, 0,-1,0,0.0, 0,0,200, 220,3,
              -1,Mnu.DEPLOY,-1, a); }

        // --- LIFTB (deployed lift car) --------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F(dU,0,0, dNo,0,0, dD,0,0), Ofl.BLOCK|Ofl.PHASETARGET);
          a[CREEP] = A(F(dU,0,0, dNo,0,0, dD,0,0), Ofl.BLOCK|Ofl.PHASETARGET);
          OBJECTS[Typ.LIFTB] = new Def("ELEVATOR","ELEVATOR",null,
              AI_LIFT, STOP, Job.NONE, Dir.D,
              Ofl.DEVICE|Ofl.AQUALUNG, ANIM_NORMAL, 0,-1,0,0.0, 0,0,0, 0,0,
              -1,Mnu.LIFT, Typ.LIFTC, a); }

        // --- LIFTC (attached shaft marker) ----------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(F4(dU,1,1,0,-16, dNo,1,1,0,-16, dD,1,1,0,-16), 0L);
          a[CREEP] = A(F4(dU,1,1,0,-16, dNo,1,1,0,-16, dD,1,1,0,-16), 0L);
          OBJECTS[Typ.LIFTC] = new Def("LIFTC","ELEVATOR",null,
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.DEVICE|Ofl.EXPLODE|Ofl.AQUALUNG, ANIM_NORMAL, 0,-1,0,0.0, 0,0,0, 0,0,
              -1,Mnu.LIFT, Typ.LIFT, a); }

        // --- CAMPFIRE -------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(133, 134), Ofl.BUSY|Ofl.HEALNEARBY|Ofl.PHASETARGET);
          OBJECTS[Typ.CAMPFIRE] = new Def("CAMPFIRE","CAMPFIRE",
              "HEALS YOUR DIGGERS FASTER WHEN NEARBY",
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.DEVICE|Ofl.EXPLODE, ANIM_NORMAL, 0,-1,0,0.0, 0,0,0, 110,0,
              -1,Mnu.NONE,-1, a); }

        // --- TEST -----------------------------------------------------------
        { ActData[] a = new ActData[14];
          a[DEATH] = DEATH_GEN;
          a[STOP]  = A(noneDir(478, 478), Ofl.BUSY);
          OBJECTS[Typ.TEST] = new Def("TEST OBJECT MASK","TEST OBJECT MASK",
              "TEST MASK SPRITE",
              AI_NONE, STOP, Job.NONE, Dir.NONE,
              Ofl.AQUALUNG, 60, 0,-1,0,0.0, 0,0,0, 0,0,
              -1,Mnu.NONE,-1, a); }
    }

    /** Returns the Def for the given Typ id, or null if undefined. */
    public static Def get(int typId) {
        if (typId < 0 || typId >= OBJECTS.length) return null;
        return OBJECTS[typId];
    }
}
