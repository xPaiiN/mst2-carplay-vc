/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.display;

import java.io.FileOutputStream;
import org.dsi.ifc.carplay.ServiceConfiguration;

// Display scale: CarPlay is told a larger screen in millimetres, the pixels stay the same. The iPhone then draws smaller.
public final class Mst2DisplayScale {

    static final String ROOT = System.getProperty("cpvc.test.root", "");
    static final String SCALE_STATE = ROOT + "/ramdisk/cpvc-cp-scale.state";

    private Mst2DisplayScale() {
    }

    // Any problem keeps the stock values; only the physical size in mm changes.
    public static void apply(ServiceConfiguration config) {
        if (config == null) return;
        try {
            int percent = readPercent();
            int height = config.physicalDisplayHeight;
            int width = config.physicalDisplayWidth;
            int newHeight = scale(height, percent);
            int newWidth = scale(width, percent);
            config.physicalDisplayHeight = newHeight;
            config.physicalDisplayWidth = newWidth;
            if (config.xResolution > 0 && config.yResolution > 0 && width > 0 && height > 0 && width <= 10000 && height <= 10000) {
                last = new int[]{config.xResolution, config.yResolution, percent};
            }
            writeState("cpscale percent=" + percent
                    + " stock=" + width + "x" + height
                    + " sent=" + newWidth + "x" + newHeight
                    + " px=" + config.xResolution + "x" + config.yResolution
                    + " touch=" + config.touchpadXResolution + "x" + config.touchpadYResolution);
        } catch (Throwable t) {
        }
    }

    private static volatile int[] last;

    // The sent configuration is separate from the requested value. Video pixels do not change.
    private static String dimensions(int[] sent, int percent) {
        return scale(sent[0], percent) + "\u00d7" + scale(sent[1], percent);
    }

    public static String lastResolution() {
        int[] sent = last;
        if (sent == null) return "-";
        int requested = readPercent();
        String current = dimensions(sent, sent[2]);
        return requested == sent[2] ? current : current + " \u2192 " + dimensions(sent, requested);
    }

    // Size of the picture iOS 26 draws before it shrinks it to the video, measured on the iPhone for every step.
    private static String zoom(int percent) {
        switch (percent) {
            case 110: return "1014\u00d7608";
            case 115: return "1062\u00d7638";
            case 120: return "1110\u00d7666";
            case 125: return "1736\u00d71042";
            default: return "924\u00d7554";
        }
    }

    public static String lastZoom() {
        int[] sent = last;
        if (sent == null) return "-";
        int requested = readPercent();
        return requested == sent[2] ? zoom(requested) : zoom(sent[2]) + " \u2192 " + zoom(requested);
    }

    // Allowed steps only; a missing, long or unknown value means stock.
    static int readPercent() {
        int p = com.mst2.carplay.bridge.Mst2Config.getInt("display.scale", 100);
        if (p == 110 || p == 115 || p == 120 || p == 125) return p;
        return 100;
    }

    static int scale(int mm, int percent) {
        if (percent == 100 || mm <= 0 || mm > 10000) return mm;
        return (mm * percent + 50) / 100;
    }

    // One overwritten line, never grows.
    private static void writeState(String line) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(SCALE_STATE, false);
            out.write((line + "\n").getBytes("US-ASCII"));
        } catch (Throwable t) {
        } finally {
            if (out != null) { try { out.close(); } catch (Throwable t) {} }
        }
    }
}
