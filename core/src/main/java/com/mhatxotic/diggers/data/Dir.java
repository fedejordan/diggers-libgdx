package com.mhatxotic.diggers.data;

/** Movement directions. Port of DIR in data.lua. */
public final class Dir {
    private Dir() {}

    public static final int UL   = 0x01;
    public static final int U    = 0x02;
    public static final int UR   = 0x03;
    public static final int L    = 0x04;
    public static final int NONE = 0x05;
    public static final int R    = 0x06;
    public static final int DL   = 0x07;
    public static final int D    = 0x08;
    public static final int DR   = 0x09;

    // Command-only values
    public static final int UD       = 0xFFFFFFF9;
    public static final int LR       = 0xFFFFFFFA;
    public static final int OPPOSITE = 0xFFFFFFFB;
    public static final int TCTR     = 0xFFFFFFFC;
    public static final int KEEPMOVE = 0xFFFFFFFD;
    public static final int HOME     = 0xFFFFFFFE;
    public static final int KEEP     = 0xFFFFFFFF;
}
