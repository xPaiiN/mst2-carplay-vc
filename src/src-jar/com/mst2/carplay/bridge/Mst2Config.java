/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.bridge;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;

// Settings of the menu. One text file, written only when the user changes something; it goes with the uninstall.
// The reader is strict: a broken line, an unknown key or an invalid value falls back to the default of that key only.
public final class Mst2Config {
    static final String DIR = Mst2Log.ROOT + "/tsd/var/carplayvc";
    public static final String FILE = DIR + "/settings.conf";
    static final String TMP = FILE + ".cpvc-new";
    static final int VERSION = 1;
    static final int MAX_BYTES = 4096;
    static final int MAX_LINE = 160;
    static final long CHECK_MS = 1000L;

    // key, default, allowed values
    private static final String[][] KEYS = {
        {"kombi.media", "on", "on", "off"},
        {"kombi.cover", "on", "on", "off"},
        {"kombi.timestamp", "on", "on", "off"},
        {"kombi.shuffle", "on", "on", "off"},
        {"kombi.phone", "off", "on", "off"},
        {"hu.device_names", "off", "on", "off"},
        {"hu.map_audio", "off", "on", "off"},
        {"hu.park_view", "off", "on", "off"},
        {"ambient.cover", "off", "on", "off"},
        {"ambient.call_green", "off", "on", "off"},
        {"display.scale", "100", "100", "110", "115", "120", "125"},
        // The step the switch goes back to; the scale itself is only display.scale.
        {"display.scale_step", "110", "110", "115", "120", "125"}
    };

    private static final Object LOCK = new Object();
    private static String[] values;
    // Lines this version doesn't know are kept, so a newer file survives.
    private static String unknown = "";
    private static long fileLen = -2L;
    private static long fileMod = -2L;
    private static long checkedMs;
    // The values in memory are newer than the file.
    private static boolean unsaved;
    private static boolean writing;
    private static boolean failed;

    private Mst2Config() {
    }

    private static int indexOf(String key) {
        for (int i = 0; i < KEYS.length; i++) {
            if (KEYS[i][0].equals(key)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean allowed(int i, String value) {
        for (int j = 2; j < KEYS[i].length; j++) {
            if (KEYS[i][j].equals(value)) {
                return true;
            }
        }
        return false;
    }

    private static String[] defaults() {
        String[] out = new String[KEYS.length];
        for (int i = 0; i < out.length; i++) {
            out[i] = KEYS[i][1];
        }
        return out;
    }

    public static String get(String key) {
        int i = indexOf(key);
        if (i < 0) {
            return null;
        }
        synchronized (LOCK) {
            load();
            return values[i];
        }
    }

    public static boolean on(String key) {
        return "on".equals(get(key));
    }

    public static int getInt(String key, int fallback) {
        try {
            return Integer.parseInt(get(key));
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static void load() {
        long now = System.currentTimeMillis();
        if (values != null && (unsaved || (now - checkedMs < CHECK_MS && now >= checkedMs))) {
            return;
        }
        checkedMs = now;
        File f = new File(FILE);
        long len = f.isFile() ? f.length() : -1L;
        long mod = len >= 0L ? f.lastModified() : -1L;
        if (values != null && len == fileLen && mod == fileMod) {
            return;
        }
        fileLen = len;
        fileMod = mod;
        unknown = "";
        String text = len > 0L && len <= MAX_BYTES ? read(f) : null;
        values = text == null ? defaults() : parse(text);
    }

    private static String[] parse(String text) {
        String[] out = defaults();
        StringBuffer rest = new StringBuffer();
        int from = 0;
        while (from < text.length()) {
            int end = text.indexOf('\n', from);
            // The last line counts only with its line end: a cut file never gives half a value.
            if (end < 0) {
                break;
            }
            String line = text.substring(from, end).trim();
            from = end + 1;
            int eq = line.indexOf('=');
            if (line.length() == 0 || line.length() > MAX_LINE || line.charAt(0) == '#' || eq < 1 || !plain(line)) {
                continue;
            }
            String key = line.substring(0, eq).trim();
            String value = line.substring(eq + 1).trim();
            int i = indexOf(key);
            if (i < 0) {
                if (!"version".equals(key)) {
                    rest.append(line).append('\n');
                }
            } else if (allowed(i, value)) {
                out[i] = value;
            }
        }
        unknown = rest.toString();
        return out;
    }

    private static boolean plain(String line) {
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c < 0x20 || c > 0x7e) {
                return false;
            }
        }
        return true;
    }

    // Counts at once; a short thread saves it, so no caller waits for the flash.
    public static void set(String key, String value) {
        int i = indexOf(key);
        if (i < 0 || !allowed(i, value)) {
            return;
        }
        synchronized (LOCK) {
            load();
            String[] next = (String[])values.clone();
            next[i] = value;
            take(next);
        }
    }

    public static void reset() {
        synchronized (LOCK) {
            load();
            take(defaults());
        }
    }

    // The last save failed: the values count until the restart only.
    public static boolean saveFailed() {
        synchronized (LOCK) {
            return failed;
        }
    }

    private static void take(String[] next) {
        values = next;
        unsaved = true;
        if (writing) {
            return;
        }
        writing = true;
        try {
            Thread t = new Thread(new Runnable() {
                public void run() {
                    save();
                }
            }, "cpvc-settings");
            t.setDaemon(true);
            t.start();
        } catch (Throwable t) {
            writing = false;
            failed = true;
        }
    }

    private static void save() {
        while (true) {
            String[] now;
            String text;
            synchronized (LOCK) {
                now = values;
                text = render(now);
            }
            boolean ok = write(text);
            synchronized (LOCK) {
                if (values != now) {
                    continue;
                }
                failed = !ok;
                unsaved = !ok;
                writing = false;
                if (ok) {
                    File f = new File(FILE);
                    fileLen = f.length();
                    fileMod = f.lastModified();
                    checkedMs = System.currentTimeMillis();
                }
                return;
            }
        }
    }

    private static String render(String[] v) {
        StringBuffer b = new StringBuffer(512);
        b.append("version=").append(VERSION).append('\n');
        for (int i = 0; i < KEYS.length; i++) {
            b.append(KEYS[i][0]).append('=').append(v[i]).append('\n');
        }
        return b.append(unknown).toString();
    }

    private static boolean write(String text) {
        FileOutputStream out = null;
        File tmp = new File(TMP);
        try {
            // Without the marker the patch was removed while the HMI still runs: write nothing.
            if (!new File(DIR + "/active").isFile()) {
                return false;
            }
            out = new FileOutputStream(tmp);
            out.write(text.getBytes("US-ASCII"));
            out.getFD().sync();
            out.close();
            out = null;
            File target = new File(FILE);
            // The host file system may refuse to rename over a file; the unit doesn't.
            if (!tmp.renameTo(target) && !(target.delete() && tmp.renameTo(target))) {
                tmp.delete();
                return false;
            }
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (Throwable t) {
                }
                tmp.delete();
            }
        }
    }

    private static String read(File f) {
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] buf = new byte[MAX_BYTES];
            int used = 0;
            int n;
            while (used < buf.length && (n = in.read(buf, used, buf.length - used)) > 0) {
                used += n;
            }
            return new String(buf, 0, used, "ISO-8859-1");
        } catch (Throwable t) {
            return null;
        } finally {
            if (in != null) {
                try {
                    in.close();
                } catch (Throwable t) {
                }
            }
        }
    }
}
