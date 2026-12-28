/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.bridge;

// What the installer found out about this unit: one "key=value" per line. Without the file nothing optional is offered.
public final class Mst2Unit {
    static final String FILE = Mst2Log.ROOT + "/tsd/var/carplayvc/unit";
    private static String text;

    private Mst2Unit() {
    }

    public static synchronized String get(String key) {
        if (text == null) {
            String read = Mst2ViewKit.read(FILE, 512);
            if (read == null) {
                return "";
            }
            text = "\n" + read;
        }
        int at = text.indexOf("\n" + key + "=");
        if (at < 0) {
            return "";
        }
        int from = at + key.length() + 2;
        int end = text.indexOf('\n', from);
        return text.substring(from, end < 0 ? text.length() : end).trim();
    }

    public static boolean phone() {
        return "yes".equals(get("phone"));
    }
}
