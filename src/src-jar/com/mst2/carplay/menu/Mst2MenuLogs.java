/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.menu;

import java.io.InputStream;

// Runs the log script of the package, the only script this menu can start. One run at a time.
final class Mst2MenuLogs {
    static final String SCRIPT = "/tsd/etc/persistence/esd/scripts/cpvc_logs.sh";
    static final int OK = 0;
    static final int NO_CARD = 1;
    static final int FAILED = 2;

    interface Done {
        void done(int result);
    }

    private static boolean running;

    private Mst2MenuLogs() {
    }

    static synchronized boolean start(long limitMs, Done done) {
        return start(new String[]{"/bin/sh", "-c", "exec sh " + SCRIPT + " 2>&1"}, limitMs, done);
    }

    static synchronized boolean start(final String[] command, final long limitMs, final Done done) {
        if (running) {
            return false;
        }
        running = true;
        Thread t = new Thread(new Runnable() {
            public void run() {
                int result = FAILED;
                try {
                    result = execute(command, limitMs);
                } catch (Throwable ignored) {
                }
                synchronized (Mst2MenuLogs.class) {
                    running = false;
                }
                done.done(result);
            }
        }, "cpvc-menu-logs");
        t.setDaemon(true);
        t.start();
        return true;
    }

    private static int execute(String[] command, long limitMs) throws Exception {
        final Process p = Runtime.getRuntime().exec(command);
        p.getOutputStream().close();
        final StringBuffer out = new StringBuffer();
        Thread reader = new Thread(new Runnable() {
            public void run() {
                try {
                    InputStream in = p.getInputStream();
                    byte[] buf = new byte[512];
                    int n;
                    while ((n = in.read(buf)) >= 0) {
                        if (out.length() < 8192) {
                            out.append(new String(buf, 0, n, "ISO-8859-1"));
                        }
                    }
                } catch (Throwable ignored) {
                }
            }
        }, "cpvc-menu-logs-out");
        reader.setDaemon(true);
        reader.start();
        // The reader ends with the script; a hanging one is stopped.
        reader.join(limitMs);
        if (reader.isAlive()) {
            p.destroy();
            return FAILED;
        }
        int code = p.waitFor();
        return code == 0 ? OK : out.toString().indexOf("(L01)") >= 0 ? NO_CARD : FAILED;
    }
}
