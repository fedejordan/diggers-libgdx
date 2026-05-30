package com.mhatxotic.diggers.data;

/** Object flags (64-bit bitmask). Port of OFL in data.lua. */
public final class Ofl {
    private Ofl() {}

    public static final long NONE         = 0x0000000000L;
    public static final long NOAI         = 0x0000000001L;
    public static final long RESPAWN      = 0x0000000002L;
    public static final long BUSY         = 0x0000000004L;
    public static final long FALL         = 0x0000000008L;
    public static final long LIVING       = 0x0000000010L;
    public static final long ENEMY        = 0x0000000020L;
    public static final long DELICATE     = 0x0000000040L;
    public static final long INWATER      = 0x0000000080L;
    public static final long PHASETARGET  = 0x0000000100L;
    public static final long SOUNDLOOP    = 0x0000000200L;
    public static final long NOANIMLOOP   = 0x0000000400L;
    public static final long DIGGER       = 0x0000000800L;
    public static final long REGENERATE   = 0x0000001000L;
    public static final long TPMASTER     = 0x0000002000L;
    public static final long IMPATIENT    = 0x0000004000L;
    public static final long JUMPFALL     = 0x0000008000L;
    public static final long JUMPRISE     = 0x0000010000L;
    public static final long EXPLODE      = 0x0000020000L;
    public static final long FLOAT        = 0x0000040000L;
    public static final long FLOATING     = 0x0000080000L;
    public static final long HURTDIGGER   = 0x0000100000L;
    public static final long PHASEDIGGER  = 0x0000200000L;
    public static final long PICKUP       = 0x0000400000L;
    public static final long PURSUEDIGGER = 0x0000800000L;
    public static final long RNGSPRITE    = 0x0001000000L;
    public static final long SELLABLE     = 0x0002000000L;
    public static final long STATIONARY   = 0x0004000000L;
    public static final long TRACK        = 0x0008000000L;
    public static final long TREASURE     = 0x0010000000L;
    public static final long DANGEROUS    = 0x0020000000L;
    public static final long WATERBASED   = 0x0040000000L;
    public static final long AQUALUNG     = 0x0080000000L;
    public static final long BLOCK        = 0x0100000000L;
    public static final long DEVICE       = 0x0200000000L;
    public static final long HEALNEARBY   = 0x0400000000L;
    public static final long CONSUME      = 0x0800000000L;
    public static final long NOHOME       = 0x1000000000L;
    public static final long STAMINABOOST = 0x2000000000L;
    public static final long NOSOUND      = 0x4000000000L;

    // Composite masks
    public static final long JUMP         = JUMPRISE | JUMPFALL;
    public static final long JUMPBUSY     = JUMP | BUSY;
    public static final long JUMPFLOAT    = JUMP | FLOATING;
    public static final long JUMPRISEBUSY = JUMPRISE | BUSY;
    public static final long JUMPFALLBUSY = JUMPFALL | BUSY;
    public static final long PUMANY       = PICKUP | BUSY;
    public static final long PUMGEMS      = PUMANY | TREASURE;
    public static final long PUEANY       = PICKUP;
    public static final long PUEGEMS      = PUEANY | TREASURE;
    public static final long NOAIBUSY     = NOAI | BUSY;
    public static final long DGRWB        = DIGGER | WATERBASED;
    public static final long DGRBUSY      = DIGGER | BUSY;

    // Inverted masks for AND-clearing operations
    public static final long iBUSY        = ~BUSY;
    public static final long iFALL        = ~FALL;
    public static final long iFLOATING    = ~FLOATING;
    public static final long iINWATER     = ~INWATER;
    public static final long iJUMP        = ~JUMP;
    public static final long iJUMPRISE    = ~JUMPRISE;
    public static final long iNOHOME      = ~NOHOME;
    public static final long iJUMPFALLBUSY = ~JUMPFALLBUSY;
    public static final long iNOSOUND    = ~NOSOUND;
}
