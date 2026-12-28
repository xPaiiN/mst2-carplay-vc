/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.menu;

import java.util.ArrayList;
import java.util.List;

// Pages and rows of the menu, without any widget. Everything outside comes in through Env.
final class Mst2Menu {
    static final int HOME = 0;
    static final int SETTINGS = 1;
    static final int CLUSTER = 2;
    static final int DISPLAY = 3;
    static final int LIGHT = 4;
    static final int MANAGE = 5;
    static final int INFO = 6;
    static final int DIAG = 7;
    static final int FEATURES = 8;

    static final int TEXT = 0;
    static final int TITLE = 1;
    static final int GO = 2;
    static final int SWITCH = 3;
    static final int ACTION = 4;
    static final int BACK = 5;
    static final int CHOICE = 6;

    static final String[] SCALES = {"110", "115", "120", "125"};
    static final String COVER_LIGHT = "ambient.cover";
    static final long SURE_MS = 5000L;
    static final long NOTE_MS = 6000L;

    interface Env {
        long now();
        String language();
        boolean on(String key);
        String value(String key);
        void set(String key, String value);
        void reset();
        boolean saveFailed();
        // Facts of the unit file: release, hmi, platform, phone, audiobox, icons, navigation.
        String unit(String key);
        boolean connected();
        String resolution();
        String zoom();
        boolean debug();
        void setDebug(boolean on);
        // "#RRGGBB" or null when the car has no such light.
        String colorNow();
        String colorSaved();
        boolean coverColor();
        String saveColor();
        void collectLogs();
    }

    static final class Row {
        final int style;
        final String id;
        final String text;
        String value = "";
        int icon;
        int page = -1;
        boolean on;
        boolean enabled = true;
        // The unit does not have this function: grey, the reason on the right instead of tick or arrow.
        boolean missing;

        Row(int style, String id, String text) {
            this.style = style;
            this.id = id;
            this.text = text;
        }

        boolean selectable() {
            return this.enabled && this.style >= GO;
        }

        // Grey: not there on this unit, or a control that can't be used now. Every other row stays white.
        boolean locked() {
            return this.missing || !this.enabled && this.style >= GO;
        }
    }

    private final Env env;
    private int page = HOME;
    private final List path = new ArrayList();
    private boolean arrow;
    private boolean wentBack;
    private boolean dropDown;
    private String armed;
    private long armedMs;
    // Result of the last action, shown on its own row for a moment; "" = none.
    private String note = "";
    private String noteRow;
    private long noteMs;
    private volatile int logs;

    Mst2Menu(Env env) {
        this.env = env;
    }

    int page() {
        return this.page;
    }

    // The last change of the page was a step back: the list then shows the same rows as before.
    boolean wentBack() {
        return this.wentBack;
    }

    // The stock back arrow works for us: our own back row is not needed then.
    void setArrow(boolean works) {
        this.arrow = works;
    }

    // The stock list of values opens on the choice row; without it a tap takes the next value.
    void setDropDown(boolean works) {
        this.dropDown = works;
    }

    boolean dropDown() {
        return this.dropDown;
    }

    void open() {
        this.page = HOME;
        this.wentBack = false;
        this.path.clear();
        calm();
    }

    boolean back() {
        if (this.path.isEmpty()) {
            return false;
        }
        this.page = ((Integer)this.path.remove(this.path.size() - 1)).intValue();
        this.wentBack = true;
        calm();
        return true;
    }

    private void calm() {
        this.armed = null;
        this.note = "";
    }

    private String t(String key) {
        return Mst2MenuText.get(key, Mst2MenuText.language(this.env.language()));
    }

    String title() {
        switch (this.page) {
            case SETTINGS: return t("settings");
            case CLUSTER: return t("cluster");
            case DISPLAY: return t("display");
            case LIGHT: return t("light");
            case MANAGE: return t("manage");
            case INFO: return t("info");
            case DIAG: return t("diag");
            case FEATURES: return t("features");
            default: return null;
        }
    }

    private boolean fact(String key) {
        return "yes".equals(this.env.unit(key));
    }

    private boolean zr() {
        return !"pq".equals(this.env.unit("platform"));
    }

    private boolean light() {
        String now = this.env.colorNow();
        // A car without colour light reports black; shortly after a start every car may.
        return zr() && now != null
            && (!"#000000".equals(now) || this.env.on(COVER_LIGHT) || this.env.colorSaved() != null);
    }

    // ---- rows ----

    private static Row icon(Row row, int icon) {
        row.icon = icon;
        return row;
    }

    private Row go(int target, String key, int icon) {
        Row row = icon(new Row(GO, key, t(key)), icon);
        row.page = target;
        return row;
    }

    private Row text(String text, String value, int icon) {
        Row row = icon(new Row(TEXT, "", text), icon);
        row.value = value == null ? "" : value;
        return row;
    }

    private Row title(String key) {
        return new Row(TITLE, "", t(key));
    }

    private Row change(String key, String label, int icon, boolean enabled) {
        Row row = icon(new Row(SWITCH, key, t(label)), icon);
        row.on = this.env.on(key);
        row.value = t(row.on ? "on" /*t*/ : "off" /*t*/);
        row.enabled = enabled;
        return row;
    }

    private Row missing(Row row, boolean there) {
        if (!there) {
            row.missing = true;
            row.enabled = false;
            row.on = false;
            row.value = t("na");
        }
        return row;
    }

    private boolean scaled() {
        return !"100".equals(this.env.value("display.scale"));
    }

    // An action row: its label, the question while a second tap is due, or the result for a moment.
    private Row action(String id, String label, String question, int icon, boolean enabled) {
        long now = this.env.now();
        String text = label;
        if (id.equals(this.noteRow) && this.note.length() > 0 && now >= this.noteMs && now - this.noteMs < NOTE_MS) {
            text = this.note;
        } else if (id.equals(this.armed) && sure(now)) {
            text = question;
        }
        Row row = icon(new Row(ACTION, id, text), icon);
        row.enabled = enabled;
        return row;
    }

    private boolean sure(long now) {
        return now >= this.armedMs && now - this.armedMs < SURE_MS;
    }

    private void say(String row, String text) {
        this.note = text;
        this.noteRow = row;
        this.noteMs = this.env.now();
        this.armed = null;
    }

    Row[] rows() {
        List out = new ArrayList();
        if (this.page != HOME && !this.arrow) {
            out.add(new Row(BACK, "back", t("back")));
        }
        switch (this.page) {
            case SETTINGS:
                out.add(go(CLUSTER, "cluster", 487));
                out.add(go(DISPLAY, "display", 557));
                out.add(missing(go(LIGHT, "light", 484), light()));
                out.add(go(MANAGE, "manage", 430));
                break;
            case CLUSTER:
                cluster(out);
                break;
            case DISPLAY:
                display(out);
                break;
            case LIGHT:
                light(out);
                break;
            case MANAGE:
                out.add(text(t("reset.scope"), "", 485));
                out.add(action("reset", t("reset"), t("sure"), 480, true));
                break;
            case INFO:
                out.add(title("h.info"));
                out.add(text(t("version"), "v" + this.env.unit("release"), 461));
                out.add(go(FEATURES, "features", 435));
                out.add(title("h.unit"));
                out.add(text(t("hmi"), dash(this.env.unit("hmi")), 485));
                out.add(text(t("fw"), dash(firmware(this.env.unit("train"))), 485));
                out.add(text(t("unit"), "mqb".equals(this.env.unit("platform")) ? "ZR" : zr() ? "-" : "PQ", 485));
                out.add(text(t("language"), t("language.name"), 426));
                break;
            case DIAG:
                diag(out);
                break;
            case FEATURES:
                features(out);
                break;
            default:
                boolean on = this.env.connected();
                out.add(text(t(on ? "connected" /*t*/ : "offline" /*t*/), on ? "USB CarPlay" : "", on ? 492 : 299));
                out.add(go(SETTINGS, "settings", 528));
                out.add(go(INFO, "info", 461));
                out.add(go(DIAG, "diag", 435));
        }
        if (this.env.saveFailed() && (this.page == CLUSTER || this.page == DISPLAY || this.page == LIGHT)) {
            out.add(text(t("unsaved"), "", 485));
        }
        return (Row[])out.toArray(new Row[out.size()]);
    }

    private void cluster(List out) {
        boolean media = this.env.on("kombi.media");
        boolean phone = fact("phone");
        out.add(title("h.media"));
        out.add(change("kombi.media", "media" /*t*/, 327, true));
        out.add(missing(change("kombi.cover", "cover" /*t*/, 530, media), zr()));
        out.add(missing(change("kombi.timestamp", "time" /*t*/, 425, media), zr()));
        out.add(missing(change("kombi.shuffle", "shuffle" /*t*/, 524, media), zr()));
        out.add(title("h.phone"));
        out.add(missing(change("kombi.phone", "phone" /*t*/, 325, true), phone));
        out.add(text(t("phone.info"), "", 485));
        if (phone) {
            out.add(text(t("phone.next"), "", 485));
        }
    }

    private void display(List out) {
        boolean on = scaled();
        out.add(title("h.picture"));
        Row scale = icon(new Row(SWITCH, "scale.on", t("scale.enabled")), 557);
        scale.on = on;
        scale.value = t(on ? "on" /*t*/ : "off" /*t*/);
        out.add(scale);
        Row step = icon(new Row(CHOICE, "scale", t("scale")), 557);
        step.value = on ? this.env.value("display.scale") + " %" : "-";
        step.enabled = on;
        out.add(step);
        out.add(text(t("resolution"), this.env.connected() ? this.env.resolution() : "-", 485));
        out.add(text(t("zoom"), this.env.connected() ? this.env.zoom() : "-", 485));
        out.add(text(t("phone.next"), "", 485));
        out.add(title("h.show"));
        out.add(missing(change("hu.map_audio", "audiobox" /*t*/, 528, true), fact("audiobox")));
        out.add(change("hu.device_names", "names" /*t*/, 400, true));
        out.add(missing(text(t("share"), t("yes"), 485), fact("navigation")));
        out.add(title("h.system"));
        Row park = missing(change("hu.park_view", "park" /*t*/, 472, true), zr());
        if (park.missing) {
            // The long label leaves no room for the words.
            park.value = t("na.short");
        }
        out.add(park);
        out.add(text(t("park.info"), "", 485));
    }

    private void light(List out) {
        out.add(change(COVER_LIGHT, "ambient" /*t*/, 530, true));
        out.add(change("ambient.call_green", "green" /*t*/, 325, this.env.on(COVER_LIGHT)));
        out.add(action("save", t("save"), this.env.coverColor() ? t("save.sure") : t("sure"), 430, true));
        out.add(text(t("color.now"), dash(this.env.colorNow()), 485));
        out.add(text(t("color.saved"), dash(this.env.colorSaved()), 485));
    }

    private void diag(List out) {
        Row debug = icon(new Row(SWITCH, "debug", t("debug")), 469);
        debug.on = this.env.debug();
        debug.value = t(debug.on ? "on" /*t*/ : "off" /*t*/);
        out.add(debug);
        out.add(text(t("debug.info"), "", 485));
        String label = this.logs == 1 ? t("logs.run") : t("logs");
        out.add(action("logs", label, label, 298, this.logs != 1));
        out.add(text(t("logs.private"), "", 485));
    }

    private void features(List out) {
        feature(out, "kombi.media", "f.media" /*t*/, 327, true);
        feature(out, "kombi.cover", "cover" /*t*/, 528, zr());
        feature(out, "kombi.timestamp", "time" /*t*/, 425, zr());
        feature(out, "kombi.shuffle", "shuffle" /*t*/, 524, zr());
        feature(out, "kombi.phone", "phone" /*t*/, 325, fact("phone"));
        feature(out, "hu.map_audio", "f.audiobox" /*t*/, 327, fact("audiobox"));
        feature(out, "hu.device_names", "f.names" /*t*/, 299, true);
        feature(out, "hu.park_view", "park" /*t*/, 472, zr());
        feature(out, COVER_LIGHT, "ambient" /*t*/, 484, light());
    }

    private void feature(List out, String key, String label, int icon, boolean there) {
        Row row = missing(text(t(label), t(this.env.on(key) ? "on" /*t*/ : "off" /*t*/), icon), there);
        if (row.missing) {
            row.value = t("na.short");
        }
        out.add(row);
    }

    // "MST2_EU_SE_ZR_P0516T" -> "0516"; empty when the name looks different.
    static String firmware(String train) {
        int at = train == null ? -1 : train.lastIndexOf("_P");
        if (at < 0 || train.length() < at + 6) {
            return "";
        }
        String number = train.substring(at + 2, at + 6);
        for (int i = 0; i < 4; i++) {
            if (number.charAt(i) < '0' || number.charAt(i) > '9') {
                return "";
            }
        }
        return number;
    }

    private static String dash(String s) {
        return s == null || s.length() == 0 ? "-" : s;
    }

    // ---- taps ----

    void tap(Row row) {
        if (row == null || !row.selectable()) {
            return;
        }
        if (row.style == BACK) {
            back();
        } else if (row.style == GO) {
            this.path.add(new Integer(this.page));
            this.page = row.page;
            this.wentBack = false;
            calm();
        } else if (row.style == SWITCH) {
            calm();
            if ("scale.on".equals(row.id)) {
                if (row.on) {
                    this.env.set("display.scale_step", this.env.value("display.scale"));
                }
                this.env.set("display.scale", row.on ? "100" : this.env.value("display.scale_step"));
            } else if ("debug".equals(row.id)) {
                this.env.setDebug(!row.on);
            } else {
                this.env.set(row.id, row.on ? "off" : "on");
            }
        } else if (row.style == CHOICE) {
            if (!this.dropDown) {
                pick((step() + 1) % SCALES.length);
            }
        } else if ("logs".equals(row.id)) {
            if (this.logs != 1) {
                this.logs = 1;
                calm();
                this.env.collectLogs();
            }
        } else if (!row.id.equals(this.armed) || !sure(this.env.now())) {
            this.note = "";
            this.armed = row.id;
            this.armedMs = this.env.now();
        } else if ("reset".equals(row.id)) {
            this.env.reset();
            say("reset", t("reset.ok"));
        } else if ("save".equals(row.id)) {
            say("save", saved(this.env.saveColor()));
        }
    }

    // Entry of the scale list that counts now, -1 while the scale is off.
    int step() {
        for (int i = 0; i < SCALES.length; i++) {
            if (SCALES[i].equals(this.env.value("display.scale"))) {
                return i;
            }
        }
        return -1;
    }

    void pick(int index) {
        if (index >= 0 && index < SCALES.length && scaled()) {
            calm();
            this.env.set("display.scale", SCALES[index]);
        }
    }

    private String saved(String result) {
        if ("ok".equals(result) || "ok-ours".equals(result)) {
            return t("save.ok");
        }
        if ("same".equals(result)) {
            return t("save.same");
        }
        if ("call".equals(result)) {
            return t("save.call");
        }
        return t("fading".equals(result) ? "save.wait" /*t*/ : "save.fail" /*t*/);
    }

    // End of the log script: 0 done, 1 no card, anything else failed.
    void logsDone(int result) {
        this.logs = 0;
        say("logs", t(result == 0 ? "logs.ok" /*t*/ : result == 1 ? "logs.nosd" /*t*/ : "logs.fail" /*t*/));
    }

    boolean showsIcons() {
        return fact("icons");
    }
}
