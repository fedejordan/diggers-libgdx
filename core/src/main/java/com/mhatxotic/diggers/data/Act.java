package com.mhatxotic.diggers.data;

/** Object primary actions. Port of ACT in data.lua. */
public final class Act {
    private Act() {}

    public static final int HIDE  = 0x01;
    public static final int STOP  = 0x02;
    public static final int CREEP = 0x03;
    public static final int WALK  = 0x04;
    public static final int RUN   = 0x05;
    public static final int DIG   = 0x06;
    public static final int PHASE = 0x07;
    public static final int DEATH = 0x08;
    public static final int FIGHT = 0x09;
    public static final int EATEN = 0x0A;
    public static final int DYING = 0x0B;
    public static final int JUMP  = 0x0C;
    public static final int REST  = 0x0D;

    // Command-only values (not real animation states)
    public static final int MAP    = 0xFFFFFFF7;
    public static final int GRAB   = 0xFFFFFFF8;
    public static final int DROP   = 0xFFFFFFF9;
    public static final int PREV   = 0xFFFFFFFA;
    public static final int NEXT   = 0xFFFFFFFB;
    public static final int DEPLOY = 0xFFFFFFFC;
    public static final int OPEN   = 0xFFFFFFFD;
    public static final int CLOSE  = 0xFFFFFFFE;
    public static final int KEEP   = 0xFFFFFFFF;
}
