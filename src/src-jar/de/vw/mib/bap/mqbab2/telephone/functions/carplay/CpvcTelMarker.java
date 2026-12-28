/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package de.vw.mib.bap.mqbab2.telephone.functions.carplay;

import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;

// What the phone classes share: the switch, the small files in RAM that the phone library reads and writes, and the
// phone state in PPS.
final class CpvcTelMarker {
    static final String HOLD        = com.mst2.carplay.bridge.Mst2Log.RAM_DIR + "/tel-hold";
    static final String MUTE        = com.mst2.carplay.bridge.Mst2Log.RAM_DIR + "/tel-mute";
    static final String RECENTS_REQ = com.mst2.carplay.bridge.Mst2Log.RAM_DIR + "/tel-recents-req";
    static final String RECENTS     = com.mst2.carplay.bridge.Mst2Log.RAM_DIR + "/tel-recents";
    static final String TIME_REQ    = com.mst2.carplay.bridge.Mst2Log.RAM_DIR + "/tel-time-req";
    static final String TIME        = com.mst2.carplay.bridge.Mst2Log.RAM_DIR + "/tel-time";
    static final String DIAL        = com.mst2.carplay.bridge.Mst2Log.RAM_DIR + "/tel-dial";
    static final String PPS_DEVICE  = "/pps/services/multimedia/iap2/device";
    static final String PPS_COMMS   = "/pps/services/multimedia/iap2/communications";

    private static final String JAVA_LOG     = "/tsd/var/carplayvc/cpvc-tel-java.log";
    private static final long LOG_MAX      = 262144L;

    private CpvcTelMarker() {
    }

    // Our stages need the switch and the native part the installer adds only to matching firmware.
    static boolean extended() {
        boolean on = false;
        try {
            on = com.mst2.carplay.bridge.Mst2Unit.phone() && com.mst2.carplay.bridge.Mst2Config.on("kombi.phone");
        } catch (Throwable t) {
        }
        jlog("factory extended=" + (on ? "1" : "0"));
        return on;
    }

    static java.util.Iterator calls(de.vw.mib.bap.mqbab2.common.api.carplay.CarPlayService service) {
        return service.getCarPlayCalls();
    }

    static void write(String path, String value) {
        com.mst2.carplay.bridge.Mst2Log.ensureRamDir();
        FileOutputStream f = null;
        boolean ok = false;
        try {
            f = new FileOutputStream(path, false);
            f.write((value + " " + Long.toString(System.currentTimeMillis())).getBytes("UTF-8"));
            f.close();
            f = null;
            ok = true;
        } catch (Throwable t) {
        } finally {
            if (f != null) try { f.close(); } catch (Throwable t2) {}
        }
        String marker = markerName(path);
        String safeValue = value == null ? "" : value;
        // The dial marker carries a phone number: log its presence only, never the number.
        if (DIAL.equals(path)) {
            safeValue = "present=" + (safeValue.length() > 0 ? "1" : "0");
        } else {
            safeValue = "value=" + safeValue;
        }
        jlog((ok ? "write " : "write-FAIL ") + "marker=" + marker + " " + safeValue);
    }

    private static String markerName(String path) {
        if (HOLD.equals(path)) return "hold";
        if (MUTE.equals(path)) return "mute";
        if (RECENTS_REQ.equals(path)) return "recents-request";
        if (TIME_REQ.equals(path)) return "time-request";
        if (DIAL.equals(path)) return "dial";
        return "other";
    }

    static int readIntFile(String path, int def) {
        BufferedReader br = null;
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(path), "UTF-8"));
            String line = br.readLine();
            if (line == null || line.length() == 0) return def;
            // Marker files hold "value timestamp"; only the value token is parsed.
            int sp = line.indexOf(' ');
            String tok = sp >= 0 ? line.substring(0, sp) : line;
            return Integer.parseInt(tok.trim());
        } catch (Throwable t) {
            return def;
        } finally {
            if (br != null) try { br.close(); } catch (Throwable t2) {}
        }
    }

    static String readPpsAttr(String path, String attr) {
        BufferedReader br = null;
        String prefix = attr + "::";
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(path), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                if (line.startsWith(prefix)) {
                    return line.substring(prefix.length());
                }
            }
            return null;
        } catch (Throwable t) {
            return null;
        } finally {
            if (br != null) try { br.close(); } catch (Throwable t2) {}
        }
    }

    static int readPpsInt(String path, String attr, int def) {
        String v = readPpsAttr(path, attr);
        if (v == null) return def;
        int sp = v.indexOf(' ');
        String tok = sp >= 0 ? v.substring(0, sp) : v;
        try {
            return Integer.parseInt(tok.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    static void jlog(String s) {
        if (com.mst2.carplay.bridge.Mst2Log.debug()) {
            com.mst2.carplay.bridge.Mst2Log.append(JAVA_LOG, System.currentTimeMillis() + " " + s, LOG_MAX);
        }
    }
}
