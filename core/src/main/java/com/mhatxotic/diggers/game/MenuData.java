package com.mhatxotic.diggers.game;

import com.mhatxotic.diggers.data.*;

/**
 * Static context menu table. Port of oMenuData in data.lua.
 *
 * Each entry is {cols, rows, items[]} where each item is:
 *   {spriteId, disableWhenBusy, submenu, action, job, dir, tip}
 *
 * disableWhenBusy=true  → MFL.BUSY: dim and block if object is busy.
 * submenu=Mnu.NONE (1)  → no sub-menu; execute action/job/dir instead.
 * action=0              → sub-menu navigation only (no action dispatch).
 */
public final class MenuData {
    private MenuData() {}

    public static final class Item {
        public final int     spriteId;
        public final boolean disableWhenBusy;
        public final int     submenu;
        public final int     action;
        public final int     job;
        public final int     dir;
        public final String  tip;

        Item(int s, boolean busy, int sub, int act, int job, int dir, String tip) {
            this.spriteId        = s;
            this.disableWhenBusy = busy;
            this.submenu         = sub;
            this.action          = act;
            this.job             = job;
            this.dir             = dir;
            this.tip             = tip;
        }
    }

    public static final class Menu {
        public final int    cols;
        public final int    rows;
        public final Item[] items;

        Menu(int cols, int rows, Item... items) {
            this.cols  = cols;
            this.rows  = rows;
            this.items = items;
        }
    }

    private static final boolean B = true;   // disableWhenBusy shorthand
    private static final int     N = Mnu.NONE;

    /** Returns the Menu definition for the given Mnu.* id, or null. */
    public static Menu get(int menuId) {
        if (menuId < 0 || menuId >= MENUS.length) return null;
        return MENUS[menuId];
    }

    // Indexed by Mnu.* constant (Mnu.NONE=1 .. Mnu.LIFT=15)
    private static final Menu[] MENUS = new Menu[16];

    static {
        MENUS[Mnu.MAIN]   = new Menu(8, 1, new Item[]{
            new Item(765, false, Mnu.MOVE, 0,         0,        0,        "MOVE"),
            new Item(761, false, Mnu.DIG,  0,         0,        0,        "DIG"),
            new Item(755, false, N, Act.GRAB,  Job.KEEP,  Dir.KEEP, "GRAB"),
            new Item(756, false, Mnu.DROP, 0,         0,        0,        "INVENTORY"),
            new Item(762, B,     N, Act.KEEP,  Job.HOME,  Dir.HOME, "GO HOME"),
            new Item(760, B,     N, Act.STOP,  Job.NONE,  Dir.NONE, "HALT"),
            new Item(759, B,     N, Act.WALK,  Job.SEARCH,Dir.LR,   "SEARCH"),
            new Item(772, B,     N, Act.PHASE, Job.PHASE, Dir.U,    "TELEPORT"),
        });

        MENUS[Mnu.MOVE]   = new Menu(4, 2, new Item[]{
            new Item(750, B,     N, Act.WALK, Job.KNDD,  Dir.L,    "WALK LEFT"),
            new Item(763, B,     N, Act.JUMP, Job.KEEP,  Dir.KEEP, "JUMP"),
            new Item(751, B,     N, Act.WALK, Job.KNDD,  Dir.R,    "WALK RIGHT"),
            new Item(760, B,     N, Act.STOP, Job.NONE,  Dir.NONE, "HALT"),
            new Item(753, B,     N, Act.RUN,  Job.KNDD,  Dir.L,    "RUN LEFT"),
            new Item(752, B,     N, Act.STOP, Job.KNDD,  Dir.KEEP, "STOP"),
            new Item(754, B,     N, Act.RUN,  Job.KNDD,  Dir.R,    "RUN RIGHT"),
            new Item(771, false, Mnu.MAIN, 0, 0,        0,         "MAIN MENU"),
        });

        MENUS[Mnu.DIG]    = new Menu(4, 2, new Item[]{
            new Item(773, B,     N, Act.WALK, Job.DIG,     Dir.UL,   "DIG UP-LEFT"),
            new Item(750, B,     N, Act.WALK, Job.DIG,     Dir.L,    "DIG LEFT"),
            new Item(751, B,     N, Act.WALK, Job.DIG,     Dir.R,    "DIG RIGHT"),
            new Item(775, B,     N, Act.WALK, Job.DIG,     Dir.UR,   "DIG UP-RIGHT"),
            new Item(774, B,     N, Act.WALK, Job.DIG,     Dir.DL,   "DIG DN-LEFT"),
            new Item(764, B,     N, Act.WALK, Job.DIGDOWN, Dir.TCTR, "DIG DOWN"),
            new Item(771, false, Mnu.MAIN, 0, 0,          0,         "MAIN MENU"),
            new Item(776, B,     N, Act.WALK, Job.DIG,     Dir.DR,   "DIG DN-RIGHT"),
        });

        MENUS[Mnu.DROP]   = new Menu(3, 2, new Item[]{
            new Item(777, false, N, Act.NEXT, Job.KEEP, Dir.KEEP, "NEXT ITEM"),
            new Item(779, false, N, Act.DROP, Job.KEEP, Dir.KEEP, "DROP ITEM"),
            new Item(780, false, N, Act.DROP, Job.KEEP, Dir.KEEP, "DROP ITEM"),
            new Item(778, false, Mnu.MAIN, 0, 0,        0,        "MAIN MENU"),
            new Item(781, false, N, Act.DROP, Job.KEEP, Dir.KEEP, "DROP ITEM"),
            new Item(782, false, N, Act.DROP, Job.KEEP, Dir.KEEP, "DROP ITEM"),
        });

        MENUS[Mnu.TUNNEL] = new Menu(3, 1, new Item[]{
            new Item(750, B,     N, Act.WALK,  Job.DIG,  Dir.L,    "DIG LEFT"),
            new Item(752, B,     N, Act.STOP,  Job.NONE, Dir.KEEP, "HALT"),
            new Item(751, B,     N, Act.WALK,  Job.DIG,  Dir.R,    "DIG RIGHT"),
        });

        MENUS[Mnu.CORK]   = new Menu(2, 2, new Item[]{
            new Item(750, B,     N, Act.CREEP, Job.NONE,    Dir.L,    "GO LEFT"),
            new Item(751, B,     N, Act.CREEP, Job.NONE,    Dir.R,    "GO RIGHT"),
            new Item(764, B,     N, Act.CREEP, Job.DIGDOWN, Dir.TCTR, "DIG DOWN"),
            new Item(752, B,     N, Act.STOP,  Job.NONE,    Dir.KEEP, "HALT"),
        });

        MENUS[Mnu.TNT]    = new Menu(1, 1, new Item[]{
            new Item(769, B,     N, Act.DYING, Job.NONE, Dir.NONE, "DETONATE"),
        });

        MENUS[Mnu.MAP]    = new Menu(1, 1, new Item[]{
            new Item(783, B,     N, Act.MAP,   Job.NONE, Dir.NONE, "DISPLAY"),
        });

        MENUS[Mnu.TRAIN]  = new Menu(3, 2, new Item[]{
            new Item(750, B,     N, Act.WALK,  Job.NONE,   Dir.L,    "GO LEFT"),
            new Item(752, B,     N, Act.STOP,  Job.NONE,   Dir.KEEP, "HALT"),
            new Item(751, B,     N, Act.WALK,  Job.NONE,   Dir.R,    "GO RIGHT"),
            new Item(755, false, N, Act.GRAB,  Job.KEEP,   Dir.KEEP, "GRAB"),
            new Item(756, false, N, Act.DROP,  Job.KEEP,   Dir.KEEP, "INVENTORY"),
            new Item(759, B,     N, Act.WALK,  Job.SEARCH, Dir.LR,   "SEARCH"),
        });

        MENUS[Mnu.TRDROP] = new Menu(3, 2, new Item[]{
            new Item(777, false, N,         Act.NEXT, Job.KEEP, Dir.KEEP, "NEXT ITEM"),
            new Item(779, false, N,         Act.DROP, Job.KEEP, Dir.KEEP, "DROP ITEM"),
            new Item(780, false, N,         Act.DROP, Job.KEEP, Dir.KEEP, "DROP ITEM"),
            new Item(778, false, Mnu.TRAIN, 0,        0,        0,        "MAIN CONTROL"),
            new Item(781, false, N,         Act.DROP, Job.KEEP, Dir.KEEP, "DROP ITEM"),
            new Item(782, false, N,         Act.DROP, Job.KEEP, Dir.KEEP, "DROP ITEM"),
        });

        MENUS[Mnu.FLOAT]  = new Menu(3, 1, new Item[]{
            new Item(750, B,     N, Act.CREEP, Job.NONE, Dir.L,    "MOVE LEFT"),
            new Item(752, B,     N, Act.STOP,  Job.NONE, Dir.KEEP, "HALT"),
            new Item(751, B,     N, Act.CREEP, Job.NONE, Dir.R,    "MOVE RIGHT"),
        });

        MENUS[Mnu.GATE]   = new Menu(2, 1, new Item[]{
            new Item(767, B,     N, Act.CLOSE, Job.NONE, Dir.NONE, "CLOSE"),
            new Item(768, B,     N, Act.OPEN,  Job.NONE, Dir.NONE, "OPEN"),
        });

        MENUS[Mnu.DEPLOY] = new Menu(1, 1, new Item[]{
            new Item(770, B,     N, Act.DEPLOY, Job.NONE, Dir.NONE, "DEPLOY"),
        });

        MENUS[Mnu.LIFT]   = new Menu(3, 1, new Item[]{
            new Item(763, B,     N, Act.CREEP, Job.NONE, Dir.U,    "ASCEND"),
            new Item(752, B,     N, Act.CREEP, Job.NONE, Dir.NONE, "STOP"),
            new Item(764, B,     N, Act.CREEP, Job.NONE, Dir.D,    "DESCEND"),
        });
    }
}
