/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.bridge;

// Finds the light color for a new cover: decodes the picture small, picks the most dominant clear color and writes it to
// the state file in RAM. Runs on its own thread.
public final class Mst2CoverColorProducer {
    private static final String ROOT = System.getProperty("cpvc.test.root", "");

    private static final String LIVE_STATE = ROOT + "/ramdisk/carplayvc/cover-current.path";
    private static final String COLOR_STATE = ROOT + "/ramdisk/carplayvc/cover-color.state";
    private static final String COLOR_STATE_TMP = ROOT + "/ramdisk/carplayvc/cover-color.state.tmp";
    private static final String DEBUG_MARKER = ROOT + "/tsd/var/carplayvc/debug-enabled";
    private static final String DEBUG_LOG = ROOT + "/dev/shmem/cpvc-cover-color.log";
    private static final long DEBUG_LOG_MAX = 256L * 1024L;

    private static final int GRID = 32;
    private static final int HUE_BINS = 24;
    private static final String METHOD = "peak-hue";

    private static long generation = 0L;
    private static String lastUrl = null;
    /* Images decoded and given back to the decoder service (for the memory line). */
    private static int decodes = 0;
    private static int releases = 0;

    private Mst2CoverColorProducer() {
    }

    /** Called once per accepted cover commit; derivation runs on its own thread. */
    public static void onCoverCommit(final Object locator, final String url) {
        long jobGen;
        synchronized (Mst2CoverColorProducer.class) {
            if (locator == null || url == null || url.length() == 0) return;
            if (url.equals(lastUrl)) return;
            lastUrl = url;
            generation++;
            jobGen = generation;
        }
        final long jobGeneration = jobGen;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    decode(locator, jobGeneration);
                } catch (Throwable th) {
                    debug("event=color-rejected;reason=decode-job-error;" + th);
                }
            }
        }, "Mst2CoverColorProducer");
        try {
            t.setDaemon(true);
            t.start();
        } catch (Throwable th) {
            debug("event=color-rejected;reason=thread-start-failed");
        }
    }

    /* The decoder service handle is package private inside the stock image
     * loader; the only access is one reflective read at boot, no library
     * behavior is changed by it. */
    private static Object decoderService() {
        try {
            java.lang.reflect.Field f = Class.forName(
                "de.vw.mib.graphics.image.internal.ServiceManager").getDeclaredField("imageSPI");
            f.setAccessible(true);
            return f.get(null);
        } catch (Throwable t) {
            return null;
        }
    }

    /* Locates a public no-arg method reflectively and invokes it. */
    private static Object call(Object target, String name) {
        try {
            java.lang.reflect.Method m = target.getClass().getMethod(name, (Class[]) null);
            return m.invoke(target, (Object[]) null);
        } catch (Throwable t) {
            return null;
        }
    }

    private static int intOf(Object target, String name) {
        Object v = call(target, name);
        if (v instanceof Integer) return ((Integer) v).intValue();
        return -1;
    }

    private static int formatConst(Class c, String name) {
        try {
            return ((Integer) c.getField(name).get(null)).intValue();
        } catch (Throwable t) {
            return Integer.MIN_VALUE;
        }
    }

    static synchronized int decodeCount() {
        return decodes;
    }

    static synchronized int releaseCount() {
        return releases;
    }

    /* Clears the published state for a current job; false when a newer cover overtook it. */
    private static synchronized boolean startJob(long jobGeneration) {
        if (jobGeneration != generation) return false;
        clearState();
        return true;
    }

    private static void decode(Object locator, long jobGeneration) {
        // A job overtaken by a newer cover does nothing; a current one invalidates the preceding state first.
        if (!startJob(jobGeneration)) {
            debug("event=color-rejected;reason=superseded;generation=" + jobGeneration);
            return;
        }
        String coverPath = readLivePath();
        if (coverPath == null) {
            debug("event=color-rejected;reason=live-cover-state-missing;generation=" + jobGeneration);
            return;
        }
        Object spi = decoderService();
        Object image = null;
        if (spi != null) {
            try {
                java.lang.reflect.Method m = spi.getClass().getMethod(
                    "loadImageFromResource",
                    new Class[] { Class.forName("org.dsi.ifc.global.ResourceLocator"),
                                  int.class,
                                  Class.forName("de.vw.mib.graphics.image.spi.NativeImageLoadingListener") });
                image = m.invoke(spi, new Object[] { locator, new Integer(1), null });
            } catch (Throwable t) {
                debug("event=color-rejected;reason=imageSPI-call-failed;" + t);
            }
        } else {
            debug("event=color-rejected;reason=imageSPI-unavailable;generation=" + jobGeneration);
        }
        if (image == null) {
            debug("event=color-rejected;reason=jpeg-decode-failed;generation=" + jobGeneration);
            return;
        }
        Object buffer = call(image, "getBuffer");
        synchronized (Mst2CoverColorProducer.class) {
            decodes++;
        }
        try {
            derive(image, buffer, coverPath, jobGeneration);
        } finally {
            releaseImage(spi, buffer);
        }
    }

    /* Natively decoded images are freed only through the decoder service, exactly once (the stock image cache
     * does the same on eviction). */
    private static void releaseImage(Object spi, Object buffer) {
        if (spi == null || buffer == null) return;
        try {
            spi.getClass().getMethod("releaseImage", new Class[] { Class.forName("java.nio.ByteBuffer") })
               .invoke(spi, new Object[] { buffer });
            synchronized (Mst2CoverColorProducer.class) {
                releases++;
            }
        } catch (Throwable t) {
            debug("event=image-release-failed;" + t);
        }
    }

    private static void derive(Object image, Object buffer, String coverPath, long jobGeneration) {
        Class imageClass = image.getClass();
        int fmtRgba8 = formatConst(imageClass, "FORMAT_RGBA8");
        int fmtRgb8 = formatConst(imageClass, "FORMAT_RGB8");
        int fmt = intOf(image, "getFormat");
        int width = intOf(image, "getWidth");
        int height = intOf(image, "getHeight");
        if (width <= 0 || height <= 0) {
            debug("event=color-rejected;reason=jpeg-decode-failed;generation=" + jobGeneration);
            return;
        }
        int channels = (fmt == fmtRgba8) ? 4 : 3;
        long need = (long) width * (long) height * (long) channels;
        int remaining = intOf(buffer, "remaining");
        if (buffer == null || remaining < (int) need) {
            debug("event=color-rejected;reason=jpeg-decode-failed;generation=" + jobGeneration);
            return;
        }
        byte[] raw = new byte[(int) need];
        try {
            Object shadowBuffer = call(buffer, "duplicate");
            if (shadowBuffer == null) shadowBuffer = buffer;
            buffer.getClass().getMethod("get", new Class[] { byte[].class })
                  .invoke(shadowBuffer, new Object[] { raw });
        } catch (Throwable t) {
            debug("event=color-rejected;reason=buffer-read-failed;" + t);
            return;
        }
        Derived d = new Derived();
        chooseColor(raw, fmt == fmtRgba8 || fmt == fmtRgb8, channels, width, height, d);
        long hash = fnv1a(raw);
        String rawHex = hex(d.rawR, d.rawG, d.rawB);
        String displayHex = hex(d.displayR, d.displayG, d.displayB);
        int published;
        synchronized (Mst2CoverColorProducer.class) {
            // Only the newest job publishes; jobs share the temp file, so publishing is serial.
            published = jobGeneration != generation ? -1
                : writeState(jobGeneration, hash, coverPath, rawHex, displayHex, d) ? 1 : 0;
        }
        if (published < 0) {
            debug("event=color-rejected;reason=superseded;generation=" + jobGeneration
                  + ";hash=" + longHex8(hash));
        } else if (published > 0) {
            debug("event=color-derived;schema=1;generation=" + jobGeneration
                  + ";hash=" + longHex8(hash) + ";path=" + coverPath
                  + ";raw=" + rawHex + ";display=" + displayHex
                  + ";source=" + d.source + ";reason=" + d.reason
                  + ";confidence=" + d.confidence
                  + ";raw_luma=" + lumaMilli(d.rawR, d.rawG, d.rawB)
                  + ";display_luma=" + lumaMilli(d.displayR, d.displayG, d.displayB));
        } else {
            debug("event=color-rejected;reason=state-publish-failed;generation=" + jobGeneration
                  + ";hash=" + longHex8(hash));
        }
    }

    private static void chooseColor(byte[] rgb, boolean rgb8, int channels,
                                    int width, int height, Derived d) {
        int[] grid = new int[GRID * GRID * 3];
        int i = 0;
        for (int gy = 0; gy < GRID; gy++) {
            int y = (gy * (height - 1)) / (GRID - 1);
            for (int gx = 0; gx < GRID; gx++) {
                int x = (gx * (width - 1)) / (GRID - 1);
                int p = (y * width + x) * (rgb8 ? channels : 2);
                if (rgb8) {
                    grid[i++] = rgb[p] & 0xFF;
                    grid[i++] = rgb[p + 1] & 0xFF;
                    grid[i++] = rgb[p + 2] & 0xFF;
                } else {
                    int v = ((rgb[p] & 0xFF) << 8) | (rgb[p + 1] & 0xFF);
                    grid[i++] = ((v >> 11) & 0x1F) << 3;
                    grid[i++] = ((v >> 5) & 0x3F) << 2;
                    grid[i++] = (v & 0x1F) << 3;
                }
            }
        }
        chooseFromGrid(grid, d);
    }

    /* Works on the 32x32 samples (r,g,b per cell, row by row): the strongest
     * bright hue wins, grey, black and brown count little, the output is always
     * bright. A colourless cover becomes a light grey from its brightest parts. */
    static void chooseFromGrid(int[] grid, Derived d) {
        int n = GRID * GRID;
        double[] hist = new double[HUE_BINS];
        double[] sampleH = new double[n];
        double[] sampleS = new double[n];
        double[] sampleW = new double[n];
        int[] sampleK = new int[n];
        double[] hsv = new double[3];
        int count = 0;
        int white = 0;
        for (int c = 0; c < n; c++) {
            rgbToHsv(grid[c * 3] / 255.0, grid[c * 3 + 1] / 255.0, grid[c * 3 + 2] / 255.0, hsv);
            double h = hsv[0];
            double s = hsv[1];
            double v = hsv[2];
            if (v > 0.80 && s < 0.15) white++;
            if (v < 0.10 || s < 0.15 || (v < 0.25 && s < 0.30)) continue;
            double w = s * (v < 0.25 ? 0.25 : v);
            if ((h < 0.125 || h > 0.97) && (s < 0.40 || v < 0.45)) w *= 0.25;
            int gx = c % GRID;
            int gy = c / GRID;
            if (gx >= 8 && gx < 24 && gy >= 8 && gy < 24) w *= 1.25;
            int k = ((int) (h * HUE_BINS)) % HUE_BINS;
            hist[k] += w;
            sampleH[count] = h;
            sampleS[count] = s;
            sampleW[count] = w;
            sampleK[count] = k;
            count++;
        }
        if (count == 0) {
            neutralLight(grid, d, "no-colour-pixels");
            return;
        }
        int peak = 0;
        double peakValue = -1.0;
        for (int k = 0; k < HUE_BINS; k++) {
            double smooth = hist[(k + HUE_BINS - 1) % HUE_BINS] * 0.5 + hist[k]
                            + hist[(k + 1) % HUE_BINS] * 0.5;
            if (smooth > peakValue) {
                peakValue = smooth;
                peak = k;
            }
        }
        double share = peakValue / n;
        if (share < 0.010 || (white > n * 0.35 && share < 0.05)) {
            neutralLight(grid, d, "weak-colour");
            return;
        }
        double center = (peak + 0.5) / HUE_BINS;
        double sd = 0.0;
        double sw = 0.0;
        double ss = 0.0;
        for (int j = 0; j < count; j++) {
            int a = (sampleK[j] - peak + HUE_BINS) % HUE_BINS;
            int b = (peak - sampleK[j] + HUE_BINS) % HUE_BINS;
            if ((a < b ? a : b) > 1) continue;
            double dh = sampleH[j] - center;
            if (dh >= 0.5) dh -= 1.0;
            else if (dh < -0.5) dh += 1.0;
            sd += dh * sampleW[j];
            ss += sampleS[j] * sampleW[j];
            sw += sampleW[j];
        }
        double hue = (center + sd / sw) % 1.0;
        if (hue < 0.0) hue += 1.0;
        double sat = 1.2 * (ss / sw);
        if (sat < 0.50) sat = 0.50;
        if (sat > 1.0) sat = 1.0;
        double[] out = new double[3];
        hsvToRgb(hue, sat, 1.0, out);
        d.rawR = (int) (out[0] * 255.0 + 0.5);
        d.rawG = (int) (out[1] * 255.0 + 0.5);
        d.rawB = (int) (out[2] * 255.0 + 0.5);
        d.displayR = d.rawR;
        d.displayG = d.rawG;
        d.displayB = d.rawB;
        d.source = "vibrant";
        d.reason = "peak-hue";
        int conf = (int) (share * 1000.0);
        d.confidence = conf > 100 ? 100 : conf;
    }

    private static void neutralLight(int[] grid, Derived d, String reason) {
        int n = GRID * GRID;
        double[] lum = new double[n];
        for (int c = 0; c < n; c++) {
            double l = luma(grid[c * 3], grid[c * 3 + 1], grid[c * 3 + 2]);
            int j = c - 1;
            while (j >= 0 && lum[j] > l) {
                lum[j + 1] = lum[j];
                j--;
            }
            lum[j + 1] = l;
        }
        double level = lum[(int) (n * 0.95)];
        if (level > 1.0) level = 1.0;
        if (level < 0.80) level = 0.80;
        int g = (int) (level * 255.0 + 0.5);
        d.rawR = g;
        d.rawG = g;
        d.rawB = g;
        d.displayR = g;
        d.displayG = g;
        d.displayB = g;
        d.source = "neutral-light";
        d.reason = reason;
        d.confidence = 50;
    }

    /* Same arithmetic as Python colorsys.rgb_to_hsv. */
    private static void rgbToHsv(double r, double g, double b, double[] hsv) {
        double maxc = r > g ? r : g;
        if (b > maxc) maxc = b;
        double minc = r < g ? r : g;
        if (b < minc) minc = b;
        double rangec = maxc - minc;
        hsv[2] = maxc;
        if (minc == maxc) {
            hsv[0] = 0.0;
            hsv[1] = 0.0;
            return;
        }
        hsv[1] = rangec / maxc;
        double rc = (maxc - r) / rangec;
        double gc = (maxc - g) / rangec;
        double bc = (maxc - b) / rangec;
        double h;
        if (r == maxc) h = bc - gc;
        else if (g == maxc) h = 2.0 + rc - bc;
        else h = 4.0 + gc - rc;
        h = (h / 6.0) % 1.0;
        if (h < 0.0) h += 1.0;
        hsv[0] = h;
    }

    /* Same arithmetic as Python colorsys.hsv_to_rgb. */
    private static void hsvToRgb(double h, double s, double v, double[] rgb) {
        if (s == 0.0) {
            rgb[0] = v;
            rgb[1] = v;
            rgb[2] = v;
            return;
        }
        int i = (int) (h * 6.0);
        double f = (h * 6.0) - i;
        double p = v * (1.0 - s);
        double q = v * (1.0 - s * f);
        double t = v * (1.0 - s * (1.0 - f));
        i = i % 6;
        if (i == 0) { rgb[0] = v; rgb[1] = t; rgb[2] = p; }
        else if (i == 1) { rgb[0] = q; rgb[1] = v; rgb[2] = p; }
        else if (i == 2) { rgb[0] = p; rgb[1] = v; rgb[2] = t; }
        else if (i == 3) { rgb[0] = p; rgb[1] = q; rgb[2] = v; }
        else if (i == 4) { rgb[0] = t; rgb[1] = p; rgb[2] = v; }
        else { rgb[0] = v; rgb[1] = p; rgb[2] = q; }
    }

    private static int lumaMilli(int r, int g, int b) {
        return (int) (luma(r, g, b) * 1000.0 + 0.5);
    }

    private static double luma(int r, int g, int b) {
        return (0.2126 * (double) r + 0.7152 * (double) g + 0.0722 * (double) b) / 255.0;
    }

    private static String hex(int r, int g, int b) {
        return "#" + twoHex(r) + twoHex(g) + twoHex(b);
    }

    private static String twoHex(int v) {
        String s = Integer.toHexString(v & 0xFF).toUpperCase();
        return s.length() < 2 ? "0" + s : s;
    }

    private static String longHex8(long v) {
        String s = Long.toHexString(v & 0xFFFFFFFFL).toUpperCase();
        while (s.length() < 8) s = "0" + s;
        return s;
    }

    private static long fnv1a(byte[] data) {
        long hash = 0x811C9DC5L;
        for (int i = 0; i < data.length; i++) {
            hash = (hash ^ (long) (data[i] & 0xFF)) * 0x01000193L;
            hash &= 0xFFFFFFFFL;
        }
        return hash;
    }

    private static void clearState() {
        new java.io.File(COLOR_STATE_TMP).delete();
        new java.io.File(COLOR_STATE).delete();
    }

    private static String readLivePath() {
        java.io.FileInputStream fis = null;
        try {
            java.io.File sf = new java.io.File(LIVE_STATE);
            if (!sf.exists()) return null;
            int len = (int) sf.length();
            if (len <= 0 || len >= 4096) return null;
            byte[] buf = new byte[len];
            fis = new java.io.FileInputStream(sf);
            int off = 0;
            int read;
            while (off < len && (read = fis.read(buf, off, len - off)) > 0) off += read;
            String p = new String(buf, 0, off);
            int e = p.length();
            while (e > 0) {
                char c = p.charAt(e - 1);
                if (c == '\n' || c == '\r' || c == ' ' || c == '\t') e--; else break;
            }
            if (e == 0) return null;
            p = p.substring(0, e);
            if ("NOCOVER".equals(p)) return null;
            try {
                return new java.io.File(p).exists() ? p : null;
            } catch (Throwable t2) {
                return null;
            }
        } catch (Throwable t) {
            return null;
        } finally {
            if (fis != null) try { fis.close(); } catch (Throwable t2) {}
        }
    }

    private static boolean writeState(long stateGeneration, long hash, String coverPath,
                                      String rawHex, String displayHex, Derived d) {
        java.io.FileOutputStream out = null;
        try {
            StringBuffer sb = new StringBuffer();
            sb.append("schema=1;generation=").append(stateGeneration);
            sb.append(";cover_hash=").append(longHex8(hash));
            sb.append(";cover_path=").append(coverPath);
            sb.append(";raw_candidate_hex=").append(rawHex);
            sb.append(";display_candidate_hex=").append(displayHex);
            sb.append(";candidate_source=").append(d.source);
            sb.append(";method=").append(METHOD);
            sb.append(";reason=").append(d.reason);
            sb.append(";confidence=").append(d.confidence);
            sb.append(";raw_luma_milli=").append(lumaMilli(d.rawR, d.rawG, d.rawB));
            sb.append(";display_luma_milli=").append(lumaMilli(d.displayR, d.displayG, d.displayB));
            sb.append('\n');
            out = new java.io.FileOutputStream(COLOR_STATE_TMP, false);
            out.write(sb.toString().getBytes("UTF-8"));
            out.flush();
            out.getFD().sync();
            out.close();
            out = null;
            if (!new java.io.File(COLOR_STATE_TMP).renameTo(new java.io.File(COLOR_STATE))) {
                new java.io.File(COLOR_STATE_TMP).delete();
                return false;
            }
            return true;
        } catch (Throwable t) {
            return false;
        } finally {
            if (out != null) try { out.close(); } catch (Throwable t2) {}
        }
    }

    private static void debug(String line) {
        java.io.File marker = new java.io.File(DEBUG_MARKER);
        if (!marker.exists()) return;
        java.io.File log = new java.io.File(DEBUG_LOG);
        if (log.length() > DEBUG_LOG_MAX) log.delete();
        java.io.FileOutputStream out = null;
        try {
            out = new java.io.FileOutputStream(DEBUG_LOG, true);
            out.write(("[" + System.currentTimeMillis() + "] " + line + "\n").getBytes("UTF-8"));
        } catch (Throwable t) {
            // best effort only
        } finally {
            if (out != null) try { out.close(); } catch (Throwable t2) {}
        }
    }

    static final class Derived {
        int rawR;
        int rawG;
        int rawB;
        int displayR;
        int displayG;
        int displayB;
        String source;
        String reason;
        int confidence;
    }
}
