package com.mhatxotic.diggers.engine;

import java.util.Locale;

/**
 * General-purpose utilities. Equivalent to Util.* functions in main.lua.
 */
public final class GameUtil {

    private GameUtil() {}

    public static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    public static float clamp(float value, float min, float max) {
        return Math.max(min, Math.min(max, value));
    }

    public static int sign(int value) {
        return Integer.compare(value, 0);
    }

    public static float sign(float value) {
        return Math.signum(value);
    }

    /** Format a number with thousands separator, e.g. 17500 -> "17,500". */
    public static String formatNumber(long value) {
        return String.format(Locale.US, "%,d", value);
    }

    /** Explode string by delimiter. Equivalent to Util.Explode. */
    public static String[] explode(String str, String delimiter) {
        return str.split(java.util.regex.Pattern.quote(delimiter), -1);
    }

    /** Implode string array with separator. Equivalent to Util.Implode.
     *  Hand-rolled join — MobiVM's iOS runtime omits a handful of Java 8
     *  statics (Math.floorDiv, Collection.stream, possibly String.join…).
     *  Cheaper to avoid the gamble than to debug another mid-frame crash. */
    public static String implode(String[] parts, String separator) {
        if (parts.length == 0) return "";
        StringBuilder sb = new StringBuilder(parts[0] == null ? "" : parts[0]);
        for (int i = 1; i < parts.length; i++) {
            sb.append(separator);
            if (parts[i] != null) sb.append(parts[i]);
        }
        return sb.toString();
    }

    /** Wrap a tile index to keep it within the 128x128 level bounds. */
    public static int wrapTile(int index, int totalTiles) {
        return ((index % totalTiles) + totalTiles) % totalTiles;
    }
}
