/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.bridge;

import de.vw.mib.asl.api.car.ASLCarFactory;
import de.vw.mib.asl.api.car.light.ASLLightAPI;
import de.vw.mib.asl.api.car.light.LightService;
import de.vw.mib.asl.api.system.ASLSystemAPI;
import de.vw.mib.asl.api.system.ASLSystemFactory;
import de.vw.mib.asl.api.system.powerstate.ClampSignalListener;
import de.vw.mib.asl.api.system.powerstate.ClampSignalService;
import de.vw.mib.asl.api.system.powerstate.PowerStateListener;
import de.vw.mib.asl.api.system.powerstate.PowerStateService;
import de.vw.mib.asl.framework.internal.framework.ServiceManager;
import de.vw.mib.genericevents.EventDispatcherHSM;
import de.vw.mib.genericevents.EventGeneric;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.FileReader;
import java.io.IOException;

// Ambient light in the color of the cover. Fades to a new color, turns green during a call and gives the own color of the
// car back when CarPlay stops, pauses for long or the car is switched off. Switches: ambient.cover, ambient.call_green.
public final class Mst2CoverColorBridge {

    /** Only for tests on a PC: another root folder. On the unit the property does not exist. */
    private static final String ROOT = System.getProperty("cpvc.test.root", "");
    /** Only for tests on a PC: a fixed own color. */
    private static final String PROP_LIGHT_COLOR = "cpvc.test.light-color";

    private static final String LIVE_STATE    = ROOT + "/ramdisk/carplayvc/cover-current.path";
    private static final String COLOR_STATE   = ROOT + "/ramdisk/carplayvc/cover-color.state";
    /** Original colour of the car, kept over restarts (package state, removed on uninstall). */
    private static final String DEFAULT_STATE = ROOT + "/tsd/var/carplayvc/cover-color-default";
    private static final String DEFAULT_TMP   = ROOT + "/tsd/var/carplayvc/cover-color-default.tmp";
    /** Present while the car may show a colour of ours. */
    private static final String OWNED_STATE   = ROOT + "/tsd/var/carplayvc/cover-color-owned";
    private static final String DEBUG_MARKER  = ROOT + "/tsd/var/carplayvc/debug-enabled";
    private static final String DEBUG_LOG     = ROOT + "/dev/shmem/cpvc-cover-color.log";
    private static final long DEBUG_LOG_MAX   = 262144L;

    private static final int CAR_LIGHT_TARGET_ID = 1200018;
    private static final int SET_AMBIANCE_LIGHT_COLOR_EVENT = 1073745199;

    private static final Object LOCK = new Object();
    private static boolean mediaActive = false;
    private static boolean snapshotAttempted = false;
    private static String defaultColor = null;
    private static String livePath = null;
    private static String appliedKey = null;
    private static String attemptedKey = null;
    private static boolean overrideOwned = false;
    private static boolean restoreSent = false;
    /** Who set the colour the car shows: cover, own (saved original) or call; logged on every change. */
    private static String lastSource = null;
    private static String sourceReason = "start";
    /** Last colour sent to the car light; start point of the next fade. */
    private static String sentColor = null;
    /** Bumped on every new target; a running fade stops when it changes. */
    private static int fadeGeneration = 0;

    private static final int FADE_STEPS = 5;
    private static final long FADE_STEP_MS = 250L;
    // After the last colour sent the car may still show a step of the fade.
    private static final long FADE_SETTLE_MS = 1500L;
    /** Ticks (2 s each) a new cover may stay without a colour record before the default returns. */
    private static final int HOLD_MAX_TICKS = 5;
    private static int holdTicks = 0;
    /** Only for tests on a PC: 0 runs all fade steps at once. */
    private static final String PROP_FADE_MS = "cpvc.test.fade-ms";
    /** Only for tests on a PC: no background thread. */
    private static final String PROP_GUARD_OFF = "cpvc.test.guard-off";

    /** Set by the now-playing bridge when the CarPlay session ends or comes back. */
    public static volatile boolean sessionDown = false;

    private static final String CALL_COLOR = "#00FF00";
    private static final long PAUSE_RESTORE_MS = 90000L;
    /* The car colour is read again only this long after our last colour went out (fade steps included). */
    static final long RECAPTURE_GAP_MS = 10000L;
    /* A failed restore is tried again by the guard, at most this often. */
    static final int RESTORE_RETRY_MAX = 30;
    /* Memory line with the debug marker: Java heap, process size and cover images, once a minute. */
    static final long MEM_LINE_MS = 60000L;
    private static final String PROC_SELF_AS = "/proc/self/as";
    private static long memLineMs = 0L;
    /** The iAP2 now-playing object gone this long counts as a lost iPhone. */
    private static final long SESSION_LOST_MS = 5000L;
    private static final long GUARD_MS = 2000L;
    /** Boot restore retries while the light target is not up yet (guard ticks). */
    private static final int BOOT_RETRY_MAX = 60;

    private static boolean booted = false;
    private static boolean defaultFromBoot = false;
    private static int bootRetries = 0;
    private static boolean guardStarted = false;
    private static boolean powerListeners = false;
    private static int powerListenerTries = 0;
    /** Listener registration attempts (guard ticks) before giving up. */
    private static final int POWER_TRY_MAX = 30;
    /** Ignition off (clamp 15) and HU power state off, from their own listeners. */
    private static boolean clampOff = false;
    private static boolean powerOff = false;
    /** Ignition or HU going off: no colour of ours until it is on again. */
    private static boolean powerDown = false;
    private static boolean callShown = false;
    private static boolean pauseRestored = false;
    /* Time of our last queued colour, the end of the last call, a restore that still has to reach the car. */
    private static long lastDispatchMs = 0L;
    private static long callEndedMs = 0L;
    private static String pendingRestore = null;
    private static int restoreRetries = 0;
    private static boolean sessionLost = false;
    /* Colour written into the owned marker; a restore keeps the marker until the car reads back the original. */
    private static String ownedColor = null;
    private static boolean confirmPending = false;
    private static int confirmTries = 0;
    /* Read back this long after our last colour; a missing original is sent again at most CONFIRM_TRY_MAX times. */
    static final long CONFIRM_GAP_MS = 4000L;
    static final int CONFIRM_TRY_MAX = 10;
    /* A black or unreadable first read is repeated by the guard while media is on, at most this often. */
    static final int SNAPSHOT_RETRY_MAX = 60;
    private static int snapshotRetries = 0;

    private Mst2CoverColorBridge() { }

    /*
     * Called from the cover ticker of the kombi picture use case. carplayMediaActive
     * is the existing source gate: CarPlay audio active on a CarPlay source type.
     */
    public static void onTick(boolean carplayMediaActive) {
        tickRun(carplayMediaActive);
        synchronized (LOCK) { noteSource(); }
    }

    private static void tickRun(boolean carplayMediaActive) {
        synchronized (LOCK) {
            if (!guardStarted && !overrideOwned && !Mst2Config.on("ambient.cover")) return;
        }
        startGuard();
        synchronized (LOCK) {
            if (callShown || powerDown) return;
            if (!Mst2Config.on("ambient.cover")) {
                if (overrideOwned || mediaActive) {
                    restoreDefault("ambient-off");
                    mediaActive = false;
                    if (pendingRestore == null) overrideOwned = false;
                    livePath = null;
                    appliedKey = null;
                    attemptedKey = null;
                }
                return;
            }
            if (!carplayMediaActive || sessionDown) {
                if (!mediaActive) return;
                mediaActive = false;
                restoreDefault(sessionDown ? "session-down" : "media-inactive");
                livePath = null;
                appliedKey = null;
                attemptedKey = null;
                return;
            }
            if (!mediaActive) {
                mediaActive = true;
                restoreSent = false;
                pendingRestore = null;
                restoreRetries = 0;
                snapshotRetries = 0;
                livePath = null;
                appliedKey = null;
                attemptedKey = null;
                if (!snapshotAttempted || defaultColor == null) captureDefaultOnce();
                else recaptureDefault(System.currentTimeMillis());
                debug("event=media-enter;default=" + safe(defaultColor));
            }

            if (pauseRestored || sessionLost) return;

            String currentPath = readLivePath();
            if (currentPath == null) {
                if (livePath != null || overrideOwned) restoreDefault("no-cover");
                livePath = null;
                appliedKey = null;
                attemptedKey = null;
                return;
            }

            if (livePath != null && !currentPath.equals(livePath)) {
                /* Hold the current colour while the producer works on the new cover. */
                debug("event=cover-changed;hold=" + safe(sentColor));
                appliedKey = null;
                attemptedKey = null;
                holdTicks = 0;
            }
            livePath = currentPath;

            ColorState state = readColorState();
            if (state == null || !currentPath.equals(state.coverPath)) {
                /* No record for this cover (e.g. undecodable): hold only for a while. */
                if (overrideOwned && ++holdTicks >= HOLD_MAX_TICKS) restoreDefault("no-record");
                return;
            }
            holdTicks = 0;

            String key = state.generation + ":" + state.coverHash;
            if (key.equals(appliedKey) || key.equals(attemptedKey)) return;
            attemptedKey = key;
            if (defaultColor == null) {
                /* The one allowed default read failed. This boot stays
                 * untouched; no fixed fallback is sent. */
                debug("event=color-skip;reason=default-unreadable;key=" + safe(key));
                return;
            }
            if (state.displayColor == null) {
                debug("event=color-skip;reason=invalid-display-state;key=" + safe(key));
                return;
            }
            String shown = sentColor != null ? sentColor : defaultColor;
            if (state.displayColor.equals(shown)) {
                appliedKey = key;
                pendingRestore = null;
                debug("event=color-noop;reason=equals-shown-colour;key=" + safe(key));
                return;
            }

            String result = fadeTo(state.displayColor);
            debug("event=override-dispatch;result=" + safe(result)
                + ";key=" + safe(key) + ";color=" + state.displayColor
                + ";from=" + safe(shown));
            if ("queued".equals(result)) {
                appliedKey = key;
                overrideOwned = !state.displayColor.equals(defaultColor);
                sourceReason = "cover";
                restoreSent = false;
                pendingRestore = null;
                restoreRetries = 0;
                bootRetries = BOOT_RETRY_MAX;
                if (overrideOwned) {
                    confirmPending = false;
                    markOwned(state.displayColor);
                } else if (new File(OWNED_STATE).exists()) {
                    /* The cover colour is the original: the marker goes once the car reads it back. */
                    awaitConfirm();
                }
            }
        }
    }

    /* The car colour is read only while no colour of ours can be shown; otherwise
     * the saved original counts. */
    private static void captureDefaultOnce() {
        snapshotAttempted = true;
        String saved = savedDefault();
        String marked = null;
        if (saved == null && !defaultFromBoot && new File(OWNED_STATE).exists()) {
            /* Marker without a saved original: nothing to go back to, the car colour counts again,
             * but never the colour of ours named in the marker. */
            marked = ownedMarkerColor();
            clearOwned();
            debug("event=default-snapshot;owned-without-saved=1;marked=" + safe(marked));
        }
        if (defaultFromBoot || new File(OWNED_STATE).exists()) {
            defaultColor = saved;
            debug("event=default-snapshot;result=saved;color=" + safe(saved));
            return;
        }
        String car = normalizeColor(readLightColor());
        if ("#000000".equals(car) || car == null || CALL_COLOR.equals(car) || car.equals(marked)) {
            /* Read too early after boot, unreadable or a colour of ours; the saved one meanwhile. */
            defaultColor = saved;
            if (saved == null) snapshotAttempted = false;
            debug("event=default-snapshot;result=" + (car == null ? "unreadable"
                : "#000000".equals(car) ? "black-retry-later" : "ours-retry-later")
                + ";saved=" + safe(saved));
            return;
        }
        defaultColor = car;
        if (!car.equals(saved)) writeDefault(car);
        debug("event=default-snapshot;result=ok;color=" + defaultColor);
    }

    /* A colour picked in the car menu while none of ours was shown becomes the new original. Not while a
     * colour of ours may still be on its way or shown (owned, marker, fade within RECAPTURE_GAP_MS). */
    static void recaptureDefault(long now) {
        if (overrideOwned || new File(OWNED_STATE).exists()) return;
        if (lastDispatchMs > 0L && now - lastDispatchMs < RECAPTURE_GAP_MS) return;
        String car = normalizeColor(readLightColor());
        if (car == null || "#000000".equals(car) || car.equals(defaultColor)) return;
        if (car.equals(sentColor) || CALL_COLOR.equals(car)) return;
        debug("event=default-snapshot;result=changed;from=" + safe(defaultColor) + ";color=" + car);
        defaultColor = car;
        writeDefault(car);
    }

    /* Only a queued restore counts; otherwise the colour stays ours and the guard tries again, up to
     * RESTORE_RETRY_MAX tries until a colour of ours goes out again. */
    private static void restoreDefault(String reason) {
        if (!overrideOwned || restoreSent || defaultColor == null) return;
        if (restoreRetries >= RESTORE_RETRY_MAX) {
            if (pendingRestore != null) debug("event=restore-given-up;reason=" + safe(pendingRestore));
            pendingRestore = null;
            return;
        }
        fadeGeneration++;
        String result = dispatchToCarLight(defaultColor);
        if ("queued".equals(result)) {
            restoreSent = true;
            overrideOwned = false;
            pendingRestore = null;
            restoreRetries = 0;
            awaitConfirm();
            sourceReason = reason;
        } else {
            pendingRestore = reason;
            restoreRetries++;
        }
        debug("event=restore-dispatch;reason=" + safe(reason)
            + ";result=" + safe(result) + ";color=" + defaultColor
            + (pendingRestore != null ? ";retry=" + restoreRetries : ""));
    }

    /* Restore without fading and forget the cover state; used when the car or the
     * iPhone goes away. Called under LOCK. */
    private static void forceRestore(String reason) {
        if (!overrideOwned || defaultColor == null) return;
        fadeGeneration++;
        String result = dispatchToCarLight(defaultColor);
        if ("queued".equals(result)) {
            overrideOwned = false;
            restoreSent = true;
            pendingRestore = null;
            restoreRetries = 0;
            awaitConfirm();
            sourceReason = reason;
        } else {
            pendingRestore = reason;
            restoreRetries++;
        }
        mediaActive = false;
        callShown = false;
        livePath = null;
        appliedKey = null;
        attemptedKey = null;
        debug("event=restore-dispatch;reason=" + safe(reason)
            + ";result=" + safe(result) + ";color=" + defaultColor + ";fade=0");
    }

    /* Once per HU start, from the now-playing attach: a colour of ours left in the
     * car goes back to the saved original. */
    public static void boot() {
        synchronized (LOCK) {
            if (booted) return;
            booted = true;
            String saved = savedDefault();
            boolean owned = new File(OWNED_STATE).exists();
            debug("event=boot;owned=" + owned + ";saved=" + safe(saved));
            if (owned && saved != null) {
                defaultColor = saved;
                defaultFromBoot = true;
                overrideOwned = true;
                bootRestore();
            } else {
                if (owned) clearOwned();
                return;
            }
        }
        startGuard();
    }

    private static void bootRestore() {
        String result = dispatchToCarLight(defaultColor);
        if ("queued".equals(result)) {
            overrideOwned = false;
            restoreSent = true;
            awaitConfirm();
            sourceReason = "boot";
            bootRetries = BOOT_RETRY_MAX;
        } else {
            bootRetries++;
        }
        debug("event=restore-dispatch;reason=boot;result=" + safe(result) + ";color=" + safe(defaultColor)
            + ";try=" + bootRetries);
    }

    private static void startGuard() {
        synchronized (LOCK) {
            if (guardStarted || System.getProperty(PROP_GUARD_OFF) != null) return;
            guardStarted = true;
        }
        Thread t = new Thread(new Runnable() {
            public void run() {
                while (true) {
                    try {
                        Thread.sleep(GUARD_MS);
                        guardTick(System.currentTimeMillis());
                    } catch (InterruptedException e) {
                        return;
                    } catch (Throwable th) {
                        debug("event=guard-fail;error=" + safe(String.valueOf(th)));
                    }
                }
            }
        }, "Mst2CoverColorGuard");
        try {
            t.setDaemon(true);
            t.start();
        } catch (Throwable th) {
            synchronized (LOCK) { guardStarted = false; }
        }
    }

    /* The green call colour is a menu choice; without it a call is a plain pause. Guard thread only. */
    static boolean callWanted(boolean active) {
        boolean wanted = active && Mst2Config.on("ambient.call_green");
        boolean skipped = active && !wanted;
        if (skipped != callSkipNoted) {
            callSkipNoted = skipped;
            debug("event=call;state=green-off;skipped=" + skipped);
        }
        return wanted;
    }

    /* Call state of the stock target; the property is only for tests on a PC. */
    static boolean callActive() {
        String forced = System.getProperty("cpvc.test.call");
        if (forced != null) return "1".equals(forced);
        return Mst2NowPlayingBridge.isCallActive();
    }

    /* Call, pause and lost iPhone; the inputs are read outside the lock. */
    static void guardTick(long now) {
        memLine(now);
        installPowerListeners();
        guardStep(now, callWanted(callActive()), Mst2NowPlayingBridge.isPlaying(),
            Mst2NowPlayingBridge.getPausedSinceMs(), Mst2NowPlayingBridge.getPpsMissingSinceMs(),
            !Mst2Config.on("ambient.cover"));
    }

    static void memLine(long now) {
        if (memLineMs != 0L && now >= memLineMs && now - memLineMs < MEM_LINE_MS) return;
        memLineMs = now;
        if (!Mst2Log.debug()) return;
        Runtime rt = Runtime.getRuntime();
        long as = 0L;
        try { as = new File(PROC_SELF_AS).length(); } catch (Throwable t) { }
        Mst2Log.quiet("mem", "heap_free_kb=" + rt.freeMemory() / 1024L + " heap_total_kb=" + rt.totalMemory() / 1024L
            + " process_kb=" + as / 1024L + " cover_decodes=" + Mst2CoverColorProducer.decodeCount()
            + " cover_released=" + Mst2CoverColorProducer.releaseCount());
    }

    static void guardStep(long now, boolean call, boolean playing, long pausedSince, long missingSince,
                          boolean ambientOff) {
        guardRun(now, call, playing, pausedSince, missingSince, ambientOff);
        synchronized (LOCK) { noteSource(); }
    }

    private static void guardRun(long now, boolean call, boolean playing, long pausedSince, long missingSince,
                                 boolean ambientOff) {
        boolean lost = missingSince > 0L && now - missingSince >= SESSION_LOST_MS;
        synchronized (LOCK) {
            if (overrideOwned && bootRetries > 0 && bootRetries < BOOT_RETRY_MAX && defaultFromBoot) {
                bootRestore();
            }
            if (pendingRestore != null) {
                if (overrideOwned) restoreDefault(pendingRestore);
                else pendingRestore = null;
            }
            if (lost != sessionLost) {
                sessionLost = lost;
                debug("event=session;lost=" + lost);
                if (lost) forceRestore("iphone-lost");
            }
            if (confirmPending && !overrideOwned && !powerDown && now - lastDispatchMs >= CONFIRM_GAP_MS) {
                confirmRestore();
            }
            if (ambientOff || powerDown) {
                /* The ticker restores for ambient off; power off restored already. */
                callShown = false;
                pauseRestored = false;
                return;
            }
            if (mediaActive && !callShown && defaultColor == null && !snapshotAttempted
                    && snapshotRetries < SNAPSHOT_RETRY_MAX) {
                snapshotRetries++;
                captureDefaultOnce();
                /* The cover skipped for the missing original gets its colour on the next tick. */
                if (defaultColor != null) attemptedKey = null;
            }
            if (call && !sessionLost) {
                if (!callShown) {
                    if (defaultColor == null && !snapshotAttempted) captureDefaultOnce();
                    if (defaultColor == null) return;
                    String result = fadeTo(CALL_COLOR);
                    callShown = true;
                    if ("queued".equals(result)) {
                        overrideOwned = true;
                        sourceReason = "call-start";
                        restoreSent = false;
                        pendingRestore = null;
                        restoreRetries = 0;
                        bootRetries = BOOT_RETRY_MAX;
                        confirmPending = false;
                        markOwned(CALL_COLOR);
                    }
                    debug("event=call;state=start;result=" + safe(result));
                }
                return;
            }
            if (callShown) {
                callShown = false;
                callEndedMs = now;
                appliedKey = null;
                attemptedKey = null;
                holdTicks = 0;
                sourceReason = "call-end";
                debug("event=call;state=end;media=" + mediaActive + ";paused=" + pauseRestored);
                /* Back to the cover colour on the next tick; to the original without media or in a long pause. */
                if (!mediaActive || pauseRestored) restoreDefault("call-end");
            }
            /* A call pauses the music: the pause counts from the end of the call. */
            long pauseFrom = pausedSince > callEndedMs ? pausedSince : callEndedMs;
            boolean pausedLong = !playing && pausedSince > 0L && now - pauseFrom >= PAUSE_RESTORE_MS;
            if (pausedLong && !pauseRestored && mediaActive) {
                pauseRestored = true;
                restoreDefault("pause");
            } else if (pauseRestored && playing) {
                pauseRestored = false;
                appliedKey = null;
                attemptedKey = null;
                restoreSent = false;
                pendingRestore = null;
                debug("event=pause-end");
            }
        }
    }

    private static final ClampSignalListener CLAMP_LISTENER = new ClampSignalListener() {
        public void onClamp15ValueChanged(boolean on) {
            clampChange(!on);
        }

        public void onClampSValueChanged(boolean on) {
        }
    };

    private static final PowerStateListener POWER_LISTENER = new PowerStateListener() {
        public void onNewPowerState(int state) {
            powerStateChange(state);
        }
    };

    static boolean powerStateOff(int state) {
        return state == PowerStateService.POWER_STATE_OFF || state == PowerStateService.POWER_STATE_OFF_CLOCK
            || state == PowerStateService.POWER_STATE_LIMITED_PHONE_MODE;
    }

    static void clampChange(boolean off) {
        synchronized (LOCK) {
            clampOff = off;
            powerChange("clamp15-" + (off ? "off" : "on"));
        }
    }

    static void powerStateChange(int state) {
        synchronized (LOCK) {
            powerOff = powerStateOff(state);
            powerChange("power-" + state);
        }
    }

    /* Either source off is enough; both have to be on again. Called under LOCK. */
    private static void powerChange(String reason) {
        boolean down = clampOff || powerOff;
        if (powerDown == down) return;
        powerDown = down;
        debug("event=power;on=" + !down + ";reason=" + safe(reason));
        if (down) forceRestore(reason);
    }

    /* From the guard: stock listeners only notify, the current values are taken at registration. */
    private static void installPowerListeners() {
        synchronized (LOCK) {
            if (powerListeners || powerListenerTries >= POWER_TRY_MAX) return;
            powerListenerTries++;
        }
        try {
            ASLSystemAPI api = ASLSystemFactory.getSystemApi();
            if (api == null) return;
            ClampSignalService clamp = api.getClampSignalService();
            PowerStateService power = api.getPowerStateService();
            if (clamp == null || power == null) return;
            clamp.addListener(CLAMP_LISTENER);
            power.addListener(POWER_LISTENER);
            synchronized (LOCK) { powerListeners = true; }
            boolean clamp15 = clamp.isCurrentClamp15Activated();
            int state = power.getPowerState();
            debug("event=power-listeners;result=ok;clamp15=" + clamp15 + ";state=" + state);
            clampChange(!clamp15);
            powerStateChange(state);
        } catch (Throwable t) {
            debug("event=power-listeners;result=" + safe(String.valueOf(t)));
        }
    }

    private static String savedDefault() {
        return normalizeColor(readFirstLine(new File(DEFAULT_STATE)));
    }

    /* Removes the marker (no colour of ours can be shown any more); ends a pending confirm. */
    private static void clearOwned() {
        confirmPending = false;
        ownedColor = null;
        File marker = new File(OWNED_STATE);
        if (marker.exists()) marker.delete();
    }

    /* Marker with a colour of ours. Written when it is created and when the call colour comes or goes, not on
     * every cover change (flash). */
    private static void markOwned(String color) {
        File marker = new File(OWNED_STATE);
        if (marker.exists() && (color.equals(ownedColor)
                || (!CALL_COLOR.equals(color) && !CALL_COLOR.equals(ownedColor) && ownedColor != null))) return;
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(marker, false);
            out.write((color + "\n").getBytes("UTF-8"));
            ownedColor = color;
        } catch (Throwable t) {
            debug("event=owned-marker;result=write-failed");
        } finally {
            if (out != null) try { out.close(); } catch (Throwable ignored) { }
        }
    }

    /* Colour named in the marker; null for a marker without one. */
    private static String ownedMarkerColor() {
        return normalizeColor(readFirstLine(new File(OWNED_STATE)));
    }

    /* A restore went out: the marker stays until the car reads back the original. Called under LOCK. */
    private static void awaitConfirm() {
        confirmPending = true;
        confirmTries = 0;
    }

    /* From the guard, under LOCK, while no colour of ours is shown and the car is on. */
    private static void confirmRestore() {
        String car = normalizeColor(readLightColor());
        if (car == null || "#000000".equals(car)) return;
        if (car.equals(defaultColor)) {
            clearOwned();
            /* From here on a colour picked in the car counts again. */
            defaultFromBoot = false;
            debug("event=restore-confirm;result=ok;color=" + car);
            return;
        }
        if (confirmTries >= CONFIRM_TRY_MAX) {
            /* The marker stays; the next HU start sends the original again. */
            confirmPending = false;
            debug("event=restore-confirm;result=given-up;car=" + car + ";color=" + safe(defaultColor));
            return;
        }
        confirmTries++;
        String result = dispatchToCarLight(defaultColor);
        debug("event=restore-confirm;result=resend;car=" + car + ";send=" + safe(result) + ";try=" + confirmTries);
    }

    /* Menu: the colour the car shows now becomes the original, on the user's word also a cover colour. Such a colour
     * stays ours (marker, restore), only its target changes. The call colour and a colour in the middle of a fade are
     * refused: the car would stay in them after the call and after every boot. Returns ok, ok-ours (saved, but a
     * colour of ours), call, fading, unreadable, same or write-failed. */
    public static String adoptCarColor() {
        synchronized (LOCK) {
            String car = normalizeColor(readLightColor());
            if (car == null || "#000000".equals(car)) return "unreadable";
            if (car.equals(defaultColor) && car.equals(savedDefault())) return "same";
            if (callShown || CALL_COLOR.equals(car)) {
                debug("event=default-snapshot;result=menu-call;color=" + car);
                return "call";
            }
            long now = System.currentTimeMillis();
            if (lastDispatchMs > 0L && now >= lastDispatchMs && now - lastDispatchMs < FADE_SETTLE_MS) {
                debug("event=default-snapshot;result=menu-fading;color=" + car);
                return "fading";
            }
            boolean ours = overrideOwned || confirmPending || car.equals(ownedColor) || car.equals(ownedMarkerColor());
            debug("event=default-snapshot;result=menu;from=" + safe(defaultColor) + ";color=" + car + ";ours=" + ours);
            defaultColor = car;
            snapshotAttempted = true;
            writeDefault(car);
            if (!car.equals(savedDefault())) return "write-failed";
            if (ours) return "ok-ours";
            clearOwned();
            return "ok";
        }
    }

    /* Menu info lines: the colour the car shows now and the saved original. */
    public static String carColor() {
        return normalizeColor(readLightColor());
    }

    public static boolean showsCoverColor() {
        synchronized (LOCK) { return overrideOwned && !restoreSent; }
    }

    public static String savedColor() {
        return savedDefault();
    }

    /* Source of the colour the car shows: call, cover (colour of ours from the cover) or own (saved original). */
    static String sourceKind() {
        if (callShown) return "call";
        if (!overrideOwned || restoreSent) return "own";
        /* After a call the green stays until the cover colour is sent again. */
        return CALL_COLOR.equals(ownedColor) ? "call" : "cover";
    }

    /* One log line per change of the source. Called under LOCK. */
    private static void noteSource() {
        String kind = sourceKind();
        if (kind.equals(lastSource)) return;
        lastSource = kind;
        String color = "call".equals(kind) ? CALL_COLOR : "cover".equals(kind) ? ownedColor : defaultColor;
        debug("event=source;now=" + kind + ";color=" + safe(color) + ";reason=" + safe(sourceReason));
    }

    /* Called under LOCK. The first step is sent at once, the rest by a short
     * worker; a newer target or a restore stops the worker. */
    private static String fadeTo(String target) {
        final int generation = ++fadeGeneration;
        final String from = sentColor != null ? sentColor : defaultColor;
        long stepMs = FADE_STEP_MS;
        String forced = System.getProperty(PROP_FADE_MS);
        if (forced != null) {
            try { stepMs = Long.parseLong(forced); } catch (Throwable t) { }
        }
        if (from == null || from.equals(target)) return dispatchToCarLight(target);
        final int a = parseRgb(from);
        final int b = parseRgb(target);
        final String finalColor = target;
        String first = dispatchToCarLight(mix(a, b, 1));
        if (!"queued".equals(first)) return first;
        if (stepMs <= 0L) {
            for (int step = 2; step <= FADE_STEPS; step++) dispatchToCarLight(mix(a, b, step));
            return first;
        }
        final long sleepMs = stepMs;
        Thread t = new Thread(new Runnable() {
            public void run() {
                for (int step = 2; step <= FADE_STEPS; step++) {
                    try { Thread.sleep(sleepMs); } catch (InterruptedException e) { return; }
                    synchronized (LOCK) {
                        if (generation != fadeGeneration) return;
                        dispatchToCarLight(step == FADE_STEPS ? finalColor : mix(a, b, step));
                    }
                }
            }
        }, "Mst2CoverColorFade");
        try {
            t.setDaemon(true);
            t.start();
        } catch (Throwable th) {
            dispatchToCarLight(finalColor);
        }
        return first;
    }

    private static String mix(int a, int b, int step) {
        int r = mixChannel((a >> 16) & 0xFF, (b >> 16) & 0xFF, step);
        int g = mixChannel((a >> 8) & 0xFF, (b >> 8) & 0xFF, step);
        int bl = mixChannel(a & 0xFF, b & 0xFF, step);
        String hex = Integer.toHexString((r << 16) | (g << 8) | bl).toUpperCase();
        while (hex.length() < 6) hex = "0" + hex;
        return "#" + hex;
    }

    private static int mixChannel(int from, int to, int step) {
        return from + ((to - from) * step) / FADE_STEPS;
    }

    private static String dispatchToCarLight(String color) {
        try {
            if (ServiceManager.eventMain == null) return "no-event-main";
            if (ServiceManager.mGenericEventFactory == null) return "no-event-factory";
            EventDispatcherHSM dispatcher = ServiceManager.eventMain.getEventDispatcher();
            if (dispatcher == null) return "no-event-dispatcher";
            if (!dispatcher.isTargetRegistered(CAR_LIGHT_TARGET_ID)) {
                return "target-unregistered";
            }
            EventGeneric event = ServiceManager.mGenericEventFactory.newEvent(
                0, CAR_LIGHT_TARGET_ID, SET_AMBIANCE_LIGHT_COLOR_EVENT);
            event.setInt(0, parseRgb(color));
            dispatcher.send(event);
            sentColor = color;
            lastDispatchMs = System.currentTimeMillis();
            return "queued";
        } catch (Throwable t) {
            return "dispatch-error";
        }
    }

    private static ColorState readColorState() {
        String line = readFirstLine(new File(COLOR_STATE));
        if (line == null || !"1".equals(field(line, "schema="))) return null;
        String generation = field(line, "generation=");
        String hash = field(line, "cover_hash=");
        String path = field(line, "cover_path=");
        String display = normalizeColor(field(line, "display_candidate_hex="));
        if (generation.length() == 0 || hash.length() == 0
            || path.length() == 0 || display == null) return null;
        return new ColorState(generation, hash, path, display);
    }

    private static final class ColorState {
        private final String generation;
        private final String coverHash;
        private final String coverPath;
        private final String displayColor;

        private ColorState(String stateGeneration, String stateHash,
                           String statePath, String stateDisplay) {
            generation = stateGeneration;
            coverHash = stateHash;
            coverPath = statePath;
            displayColor = stateDisplay;
        }
    }

    private static String readLivePath() {
        String path = readFirstLine(new File(LIVE_STATE));
        if (path == null || path.length() == 0 || "NOCOVER".equals(path)) return null;
        try {
            return new File(path).exists() ? path : null;
        } catch (Throwable t) {
            return null;
        }
    }

    private static String readLightColor() {
        String forced = System.getProperty(PROP_LIGHT_COLOR);
        if (forced != null && forced.length() > 0) return forced;
        try {
            ASLLightAPI api = ASLCarFactory.getLightAPI();
            if (api == null) return null;
            LightService service = api.getLightService();
            if (service == null) return null;
            return service.getColorSRGB();
        } catch (Throwable t) {
            return null;
        }
    }

    private static void writeDefault(String color) {
        FileOutputStream out = null;
        try {
            out = new FileOutputStream(DEFAULT_TMP, false);
            out.write((color + "\n").getBytes("UTF-8"));
            out.flush();
            out.close();
            out = null;
            File tmp = new File(DEFAULT_TMP);
            File target = new File(DEFAULT_STATE);
            if (!tmp.renameTo(target)) {
                // Some file systems refuse to rename over an existing file.
                target.delete();
                if (!tmp.renameTo(target)) tmp.delete();
            }
        } catch (Throwable t) {
            if (out != null) try { out.close(); } catch (Throwable ignored) { }
            new File(DEFAULT_TMP).delete();
        }
    }

    private static String readFirstLine(File file) {
        BufferedReader reader = null;
        try {
            if (!file.exists() || file.length() <= 0L || file.length() > 4096L) return null;
            reader = new BufferedReader(new FileReader(file));
            return reader.readLine();
        } catch (Throwable t) {
            return null;
        } finally {
            if (reader != null) try { reader.close(); } catch (IOException ignored) { }
        }
    }

    private static String field(String line, String key) {
        int start = line.indexOf(key);
        int end;
        if (start < 0) return "";
        start += key.length();
        end = line.indexOf(';', start);
        if (end < 0) end = line.length();
        return line.substring(start, end);
    }

    private static String normalizeColor(String value) {
        if (value == null) return null;
        value = value.trim();
        if (value.length() != 7 || value.charAt(0) != '#') return null;
        StringBuffer out = new StringBuffer(7);
        out.append('#');
        for (int i = 1; i < 7; i++) {
            char c = value.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'A' && c <= 'F')
                  || (c >= 'a' && c <= 'f'))) return null;
            if (c >= 'a' && c <= 'f') c = (char)(c - 'a' + 'A');
            out.append(c);
        }
        return out.toString();
    }

    private static int parseRgb(String color) {
        return Integer.parseInt(color.substring(1), 16);
    }

    private static boolean callSkipNoted;

    private static void debug(String line) {
        FileOutputStream out = null;
        try {
            if (!new File(DEBUG_MARKER).exists()) return;
            File target = new File(DEBUG_LOG);
            if (target.length() >= DEBUG_LOG_MAX) return;
            byte[] bytes = ("[" + System.currentTimeMillis() + "] "
                + line + "\n").getBytes("UTF-8");
            if (target.length() + bytes.length > DEBUG_LOG_MAX) return;
            out = new FileOutputStream(target, true);
            out.write(bytes);
            out.flush();
        } catch (Throwable t) {
        } finally {
            if (out != null) try { out.close(); } catch (IOException ignored) { }
        }
    }

    private static String safe(String value) {
        if (value == null) return "";
        StringBuffer out = new StringBuffer(value.length());
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            if (c == ';' || c == '\r' || c == '\n' || c < 0x20 || c > 0x7e)
                out.append('_');
            else
                out.append(c);
        }
        return out.toString();
    }
}
