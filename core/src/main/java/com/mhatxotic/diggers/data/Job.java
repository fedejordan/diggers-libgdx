package com.mhatxotic.diggers.data;

/** Object secondary jobs. Port of JOB in data.lua. */
public final class Job {
    private Job() {}

    public static final int NONE     = 0x01;
    public static final int BOUNCE   = 0x02;
    public static final int DIG      = 0x03;
    public static final int DIGDOWN  = 0x04;
    public static final int HOME     = 0x05;
    public static final int INDANGER = 0x06;
    public static final int PHASE    = 0x07;
    public static final int SEARCH   = 0x08;

    // Command-only values
    public static final int KNDD = 0xFFFFFFFE;
    public static final int KEEP = 0xFFFFFFFF;
}
