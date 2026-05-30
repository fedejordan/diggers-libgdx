package com.mhatxotic.diggers.data;

/** Object type IDs. Port of TYP in data.lua. Order matches level .dat files. */
public final class Typ {
    private Typ() {}

    public static final int FTARG    = 0x00;
    public static final int HABBISH  = 0x01;
    public static final int GRABLIN  = 0x02;
    public static final int QUARRIOR = 0x03;
    public static final int JENNITE  = 0x04;
    public static final int DIAMOND  = 0x05;
    public static final int GOLD     = 0x06;
    public static final int EMERALD  = 0x07;
    public static final int RUBY     = 0x08;
    public static final int PHANTOM  = 0x09;
    public static final int SKELETON = 0x0A;
    public static final int ZOMBIE   = 0x0B;
    public static final int GHOST    = 0x0C;
    public static final int ZIPPER   = 0x0D;
    public static final int SWRLYPRT = 0x0E;
    public static final int PIRANA   = 0x0F;
    public static final int FUNGUS   = 0x10;
    public static final int MUTANT   = 0x11;
    public static final int EGG      = 0x12;
    public static final int BIRD     = 0x13;
    public static final int FISH     = 0x14;
    public static final int RAPTOR   = 0x15;
    public static final int ROTARY   = 0x16;
    public static final int STEGO    = 0x17;
    public static final int STEGOB   = 0x18;
    public static final int TURTLE   = 0x19;
    public static final int TROLL    = 0x1A;
    public static final int STUNNEL  = 0x1B;
    public static final int LTUNNEL  = 0x1C;
    public static final int LTUNNELB = 0x1D;
    public static final int CORK     = 0x1E;
    public static final int TELEPOLE = 0x1F;
    public static final int TNT      = 0x20;
    public static final int FIRSTAID = 0x21;
    public static final int MAP      = 0x22;
    public static final int TRACK    = 0x23;
    public static final int TRAIN    = 0x24;
    public static final int BRIDGE   = 0x25;
    public static final int BOAT     = 0x26;
    public static final int GATE     = 0x27;
    public static final int GATEB    = 0x28;
    public static final int LIFT     = 0x29;
    public static final int LIFTB    = 0x2A;
    public static final int LIFTC    = 0x2B;
    public static final int CAMPFIRE = 0x2C;
    public static final int MAX      = 0x2D;

    // Special values
    public static final int TEST      = 0xFE;
    public static final int DIGRANDOM = 0xFF;

    /** The 4 playable races in selection order. */
    public static final int[] RACES = { FTARG, GRABLIN, HABBISH, QUARRIOR };

    /** Items available in the shop, in order. */
    public static final int[] SHOP_ITEMS = {
        GATE, TRAIN, LIFT, TNT, LTUNNEL, CORK, MAP,
        BOAT, BRIDGE, STUNNEL, TRACK, TELEPOLE, FIRSTAID
    };
}
