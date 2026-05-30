package com.mhatxotic.diggers.data;

/**
 * Items available for purchase in the trade centre. Port of {@code aShopData}
 * in {@code data.lua} (~line 135).
 *
 * Used by {@code EconomySystem.buyItem} and the AI's
 * {@code AIEnterTradeCentreLogic} which buys a random item to keep scores
 * balanced when one player gets too far ahead.
 */
public final class ShopData {

    private ShopData() {}

    /** Typ ids that the player can buy (and the AI can buy randomly). */
    public static final int[] ITEMS = {
        Typ.GATE, Typ.TRAIN, Typ.LIFT, Typ.TNT, Typ.LTUNNEL, Typ.CORK, Typ.MAP,
        Typ.BOAT, Typ.BRIDGE, Typ.STUNNEL, Typ.TRACK, Typ.TELEPOLE, Typ.FIRSTAID
    };
}
