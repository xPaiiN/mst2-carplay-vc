/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.bridge;

import de.vw.mib.event.dispatcher.ViewEventDispatcher;
import de.vw.mib.graphics.font.Font;
import de.vw.mib.graphics.font.FontAttribs;
import de.vw.mib.graphics.font.TextLayoutManager;
import de.vw.mib.graphics.font.layout.TextLayout;
import de.vw.mib.graphics.font.style.TextStyle;
import de.vw.mib.view.internal.ViewHandlerAppServices;
import de.vw.mib.viewmanager.internal.ViewHandler;
import de.vw.mib.widgets.internal.ServiceManager;
import de.vw.mib.widgets.models.AbstractTextModel;
import de.vw.mib.widgets.models.TextAreaModel;
import de.vw.mib.widgets.models.ViewModel;
import de.vw.mib.widgets.models.WidgetModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/*
 * AUDIO box of the navigation map (split screen and push-up) and AUDIO push-up of the car views. For CarPlay these
 * stock views show a fixed "USB" text with the USB icon in their CarPlay container. While CarPlay plays, the icon is
 * hidden and the label uses the box height for three lines (artist, album, title; two without the album if the box
 * holds only two); else it shows "Apple CarPlay".
 * Without an icon widget, or with room for one line only, the label keeps one line "title, dash, artist". A line wider
 * than the label would wrap and push the next one out of the box, so each line is measured with the stock text engine
 * and cut to fit. Track data comes from the now playing bridge; a small worker posts only real changes to the HMI thread.
 */
public final class Mst2MapAudio {
    static final String TAG = "mapaudio";
    // Map views, then the car views whose AUDIO push-up carries the same CarPlay container.
    static final String[] VIEWS = {"Nmn", "Nmg",
        "Cmc", "Cmcb", "Cmf_3DE2", "Cmf_98DB", "Cmftr_7C7A", "Cmftr_60DA", "Cmec", "Cmo",
        "Cebr", "Cee", "Cepz", "Cer", "Csc", "Csd", "Ctt"};
    // Memory caps; all views above may be cached at the same time.
    static final int VIEWS_MAX = 32;
    static final int MEMO_MAX = 64;
    static final String LABEL = ".Container_Carplay.Label";
    static final String ICON = ".Container_Carplay.Source_Icon";
    static final String IDLE = "Apple CarPlay";
    // En dash; the skin texts use it too, so the font has the glyph.
    static final String SEPARATOR = " – ";
    // Line break marker of the stock text widgets (backslash, n).
    static final String BREAK = "\\n";
    static final String ELLIPSIS = "…";
    static final String OFF = "hu.map_audio";
    static final int MAX_TEXT = 40;
    // Character limits for the case the text engine cannot measure.
    static final int LINE_NARROW = 17;
    static final int LINE_WIDE = 21;
    static final int WIDE_FROM = 300;
    static final int FITS_MAX = 12;
    static final int ICON_GAP = 5;
    static final int ALIGN_V = 1;
    static final long POLL_MS = 1000L;
    static final long REFRESH_MS = 10000L;

    private static final Object LOCK = new Object();
    private static final Map HANDLERS = new HashMap();
    // Handlers replaced by a new instance of their view, under LOCK.
    private static final List REPLACED = new ArrayList();
    // Text fields found per view instance, and the stock text of every field we changed.
    private static final Map FIELDS = new IdentityHashMap();
    private static final Map STOCK = new IdentityHashMap();
    // Last text we wrote into each field.
    private static final Map OURS = new IdentityHashMap();
    // Stock layout and our layout of every field.
    private static final Map GEO = new IdentityHashMap();
    // Measured lines per field; the refresh passes write the same lines again.
    private static final Map FITS = new IdentityHashMap();
    private static final Events ROOT = new Events();
    private static volatile ViewEventDispatcher dispatcher;
    private static volatile String[] wanted;
    private static Thread worker;

    private Mst2MapAudio() {
    }

    /* Layout memory of one label: stock values, the values we set, and the icon next to it. */
    static final class Geo {
        WidgetModel icon;
        boolean applied;
        int stockY;
        int stockHeight;
        int stockAlign;
        boolean iconVisible;
        int ourY;
        int ourHeight;

        /* True while the label still has the layout we set (the stock pool did not reset it). */
        boolean holds(AbstractTextModel field) {
            return applied && field.get_y() == ourY && field.get_height() == ourHeight
                && (icon == null || !icon.is_visible());
        }
    }

    public static ViewHandlerAppServices wrap(ViewHandlerAppServices services) {
        return Mst2ViewKit.wrap(services, new Mst2ViewKit.InitListener() {
            public void onViewInit(ViewEventDispatcher d) {
                if (d != null) {
                    dispatcher = d;
                }
                List handlers;
                synchronized (LOCK) {
                    handlers = new ArrayList(HANDLERS.values());
                }
                for (int i = 0; i < handlers.size(); i++) {
                    listen("init", (ViewHandler)handlers.get(i));
                }
            }
        });
    }

    private static void listen(String name, ViewHandler handler) {
        try {
            ViewModel view = handler.getView();
            if (view != null) {
                Mst2ViewKit.listenRoot(view, ROOT);
            }
        } catch (NullPointerException e) {
            // The generated handler has no view until its own setup ran.
        } catch (Throwable t) {
            Mst2ViewKit.traceOnce(TAG, "listen failed " + name + " " + t);
        }
    }

    public static void viewCreated(String name, ViewHandler handler) {
        if (handler == null || !isMapView(name)) {
            return;
        }
        synchronized (LOCK) {
            Object old = HANDLERS.put(name, handler);
            // The HMI built this view again: the old instance is dropped on the next pass (HMI thread).
            if (old != null && old != handler) {
                REPLACED.add(old);
            }
        }
        // The view init already ran; listen now so the first ViewEntered of a new view is seen. A handler without a
        // view yet is picked up by the next view init.
        listen(name, handler);
        Mst2ViewKit.traceOnce(TAG, "view created " + name);
        start();
    }

    static boolean isMapView(String name) {
        for (int i = 0; i < VIEWS.length; i++) {
            if (VIEWS[i].equals(name)) {
                return true;
            }
        }
        return false;
    }

    static final class Events extends Mst2ViewKit.RootEvents {
        protected void onHmiEvent(String s) {
            if ("ViewEntered".equals(s) || "ViewReEntered".equals(s)) {
                applyAll();
            }
        }
    }

    /* One line text (no icon widget): title and artist while playing, else the CarPlay name. */
    static String text(String title, String artist, boolean playing) {
        String t = title == null ? "" : title.trim();
        String a = artist == null ? "" : artist.trim();
        if (!playing || t.length() == 0) {
            return IDLE;
        }
        String s = a.length() == 0 ? t : t + SEPARATOR + a;
        return s.length() <= MAX_TEXT ? s : s.substring(0, MAX_TEXT - 3) + "...";
    }

    private static String clip(String s, int max) {
        return s.length() <= max ? s : s.substring(0, max - 1) + ELLIPSIS;
    }

    /* Multi line text: artist, album, title; empty lines dropped, each line cut alone. Idle text is one line. */
    private static String lines(AbstractTextModel field, String artist, String album, String title, boolean playing, int max) {
        String t = title == null ? "" : title.trim();
        if (!playing || t.length() == 0) {
            return IDLE;
        }
        String[] parts = {artist, album, t};
        StringBuffer out = new StringBuffer();
        for (int i = 0; i < parts.length; i++) {
            String p = parts[i] == null ? "" : parts[i].trim();
            if (p.length() == 0) {
                continue;
            }
            if (out.length() > 0) {
                out.append(BREAK);
            }
            out.append(fitted(field, p, max));
        }
        return out.toString();
    }

    /* The line as it fits the label: measured, else cut by character count. */
    private static String fitted(AbstractTextModel field, String s, int max) {
        String fit = field == null ? null : measured(field, s);
        return fit != null ? fit : clip(s, max);
    }

    private static String measured(AbstractTextModel field, String s) {
        FontAttribs font = field.get_font();
        String key = field.getMaxLineWidth() + ":" + field.get_height() + ":" + (font == null ? -1 : font.getSize()) + ":" + s;
        Map known = (Map)FITS.get(field);
        if (known == null) {
            known = new HashMap();
            FITS.put(field, known);
        }
        String fit = (String)known.get(key);
        if (fit == null) {
            fit = measure(field, s);
            if (fit != null) {
                if (known.size() >= FITS_MAX) {
                    known.clear();
                }
                known.put(key, fit);
            }
        }
        return fit;
    }

    /* Longest start of the line that stays on one line with the ellipsis, the whole line if it fits; null = no measure. */
    private static String measure(AbstractTextModel field, String s) {
        try {
            TextLayoutManager manager = ServiceManager.textLayoutManager;
            Font font = field.getFont();
            TextStyle[] styles = field.getTextStyles();
            int width = field.getMaxLineWidth();
            int height = field.get_height();
            if (manager == null || font == null || styles == null || styles.length == 0 || width <= 0 || height <= 0) {
                return null;
            }
            if (oneLine(manager, width, height, styles, s, font)) {
                return s;
            }
            int fits = 0;
            int over = s.length();
            while (over - fits > 1) {
                int mid = (fits + over) >>> 1;
                if (oneLine(manager, width, height, styles, cut(s, mid), font)) {
                    fits = mid;
                } else {
                    over = mid;
                }
            }
            return fits == 0 ? null : cut(s, fits);
        } catch (Throwable t) {
            Mst2ViewKit.traceOnce(TAG, "measure failed " + t);
            return null;
        }
    }

    private static String cut(String s, int length) {
        return s.substring(0, length).trim() + ELLIPSIS;
    }

    private static boolean oneLine(TextLayoutManager manager, int width, int height, TextStyle[] styles, String s, Font font) {
        TextLayout layout = manager.performTextLayout(width, height, 1, false, ELLIPSIS.charAt(0), false, '-', styles, s, font);
        try {
            return !layout.isTruncated() && layout.getLineCount() == 1;
        } finally {
            layout.dispose();
        }
    }

    /* Track state: artist, album, title, playing flag. */
    static String[] current() {
        try {
            return new String[]{Mst2NowPlayingBridge.getCachedArtist(), Mst2NowPlayingBridge.getCachedAlbum(),
                Mst2NowPlayingBridge.getCachedTitle(), Mst2NowPlayingBridge.isPlaying() ? "1" : "0"};
        } catch (Throwable t) {
            return new String[]{"", "", "", "0"};
        }
    }

    private static String key(String[] c) {
        return c[0] + "\u0001" + c[1] + "\u0001" + c[2] + "\u0001" + c[3];
    }

    private static void start() {
        synchronized (LOCK) {
            if (worker != null) {
                return;
            }
            try {
                worker = new Thread(new Runnable() {
                    public void run() {
                        poll();
                    }
                }, "cpvc-map-audio");
                worker.setDaemon(true);
                worker.start();
            } catch (Throwable t) {
                worker = null;
            }
        }
    }

    /*
     * Posts to the HMI thread when the wanted track or the switch changed, and every REFRESH_MS anyway: the stock
     * view writes its fixed text again after a language change.
     */
    private static void poll() {
        String last = null;
        // Nothing of ours is shown yet: while the switch is off there is nothing to do.
        boolean lastOff = true;
        long lastPost = 0L;
        while (true) {
            try {
                Thread.sleep(POLL_MS);
            } catch (InterruptedException e) {
                return;
            }
            try {
                String[] cur = current();
                String now = key(cur);
                boolean off = Mst2ViewKit.off(OFF);
                long t = System.currentTimeMillis();
                if (off != lastOff || !off && (!now.equals(last) || t - lastPost >= REFRESH_MS || t < lastPost)) {
                    wanted = cur;
                    // Without a dispatcher yet the change stays pending and is tried again next round.
                    if (Mst2ViewKit.post(dispatcher, TAG, APPLY)) {
                        last = now;
                        lastOff = off;
                        lastPost = t;
                    }
                }
            } catch (Throwable t) {
                Mst2ViewKit.trace(TAG, "poll failed " + t);
            }
        }
    }

    private static final Runnable APPLY = new Runnable() {
        public void run() {
            applyAll();
        }
    };

    /* HMI thread. */
    static void applyAll() {
        List handlers;
        List replaced;
        synchronized (LOCK) {
            handlers = new ArrayList(HANDLERS.entrySet());
            replaced = new ArrayList(REPLACED);
            REPLACED.clear();
        }
        for (int i = 0; i < replaced.size(); i++) {
            try {
                ViewModel gone = ((ViewHandler)replaced.get(i)).getView();
                if (gone != null) {
                    FIELDS.remove(gone);
                }
            } catch (Throwable t) {
                Mst2ViewKit.traceOnce(TAG, "drop failed " + t);
            }
        }
        boolean off = Mst2ViewKit.off(OFF);
        String[] value = wanted == null ? current() : wanted;
        for (Iterator it = handlers.iterator(); it.hasNext();) {
            Map.Entry entry = (Map.Entry)it.next();
            try {
                apply((String)entry.getKey(), (ViewHandler)entry.getValue(), off, value);
            } catch (Throwable t) {
                Mst2ViewKit.trace(TAG, "apply failed " + entry.getKey() + " " + t);
            }
        }
    }

    private static void apply(String name, ViewHandler handler, boolean off, String[] value) {
        ViewModel view = handler.getView();
        if (view == null) {
            return;
        }
        List fields = fields(view, name);
        boolean playing = "1".equals(value[3]);
        for (int i = 0; i < fields.size(); i++) {
            AbstractTextModel field = (AbstractTextModel)fields.get(i);
            // A failing field must not stop the other copy of the box.
            try {
                applyField(name, field, off, value, playing);
            } catch (Throwable t) {
                Mst2ViewKit.trace(TAG, "field failed " + field.getQualifiedName() + " " + t);
            }
        }
    }

    private static void applyField(String name, AbstractTextModel field, boolean off, String[] value, boolean playing) {
        Geo g = (Geo)GEO.get(field);
        String now = field.get_text();
        // The stock view wrote its own text again (language change, new init): that is the stock text.
        if (now != null && !now.equals(OURS.get(field))) {
            STOCK.put(field, now);
        }
        if (g != null && g.applied && !g.holds(field)) {
            if (field.get_y() == g.ourY && field.get_height() == g.ourHeight) {
                // Only the icon came back: the noted stock values stay right.
                g.icon.set_visible(false);
            } else {
                // Reset by the stock pool: the current values are stock again.
                g.applied = false;
            }
        }
        boolean changed;
        if (off) {
            changed = restore(field, g, (String)STOCK.get(field));
        } else {
            String target;
            if (g != null && g.icon != null) {
                if (!g.applied) {
                    layout(field, g);
                }
                // The stock breaks at the marker only if the box holds more than one line; ask it, after the layout.
                int room = field.getMaxLineCount();
                if (room >= 2) {
                    int max = field.get_width() >= WIDE_FROM ? LINE_WIDE : LINE_NARROW;
                    target = lines(field, value[0], room >= 3 ? value[1] : null, value[2], playing, max);
                } else {
                    target = text(value[2], value[0], playing);
                }
            } else {
                target = text(value[2], value[0], playing);
            }
            changed = Mst2ViewKit.setText(field, target);
            if (changed) {
                OURS.put(field, target);
            }
        }
        if (changed) {
            Mst2ViewKit.trace(TAG, name + " " + field.getQualifiedName() + " visible=" + field.is_visible()
                + " text=" + field.get_text());
            if (Mst2Log.debug()) {
                Mst2ViewKit.trace(TAG, name + " " + field.getQualifiedName() + " " + diag(field));
            }
        }
    }

    /* Geometry first: the line break marker only breaks when the box can hold more than one line. */
    private static void layout(AbstractTextModel field, Geo g) {
        g.stockY = field.get_y();
        g.stockHeight = field.get_height();
        // Only raised: a label reset alone finds the icon still hidden by us.
        g.iconVisible = g.iconVisible || g.icon.is_visible();
        g.stockAlign = field instanceof TextAreaModel ? ((TextAreaModel)field).get_alignmentVertical() : ALIGN_V;
        int bottom = g.stockY + g.stockHeight;
        g.ourY = g.icon.get_y() + ICON_GAP;
        g.ourHeight = bottom - g.ourY;
        // Noted first: a failing setter leaves a state the catch can undo.
        g.applied = true;
        try {
            g.icon.set_visible(false);
            field.set_y(g.ourY);
            field.set_height(g.ourHeight);
            if (field instanceof TextAreaModel && g.stockAlign != ALIGN_V) {
                ((TextAreaModel)field).set_alignmentVertical(ALIGN_V);
            }
        } catch (RuntimeException e) {
            restoreLayout(field, g);
            throw e;
        }
    }

    /* Text back first, then the geometry, then the icon: the marker is never shown as plain text. */
    private static boolean restore(AbstractTextModel field, Geo g, String stockText) {
        String stock = stockText == null ? "" : stockText;
        boolean changed = Mst2ViewKit.setText(field, stock);
        if (changed) {
            OURS.put(field, stock);
        }
        return restoreLayout(field, g) || changed;
    }

    private static boolean restoreLayout(AbstractTextModel field, Geo g) {
        if (g == null || !g.applied) {
            return false;
        }
        g.applied = false;
        field.set_y(g.stockY);
        field.set_height(g.stockHeight);
        if (field instanceof TextAreaModel && g.stockAlign != ALIGN_V) {
            ((TextAreaModel)field).set_alignmentVertical(g.stockAlign);
        }
        if (g.icon != null) {
            g.icon.set_visible(g.iconVisible);
        }
        return true;
    }

    private static String diag(AbstractTextModel field) {
        FontAttribs font = field.get_font();
        // lines is 0 while the box is hidden: the stock lays the text out on its first paint.
        return "lines=" + field.get_visualLineCount() + " room=" + field.getMaxLineCount() + " width=" + field.getMaxLineWidth()
            + " y=" + field.get_y() + " height=" + field.get_height() + " font=" + (font == null ? -1 : font.getSize());
    }

    /* The icon next to a label: same qualified name, only the last part differs. */
    private static WidgetModel findIcon(ViewModel view, AbstractTextModel field) {
        String n = field.getQualifiedName();
        if (n == null || !n.endsWith(LABEL)) {
            return null;
        }
        String want = n.substring(0, n.length() - LABEL.length()) + ICON;
        List found = new ArrayList();
        Mst2ViewKit.collect(view, ICON, found);
        for (int i = 0; i < found.size(); i++) {
            WidgetModel w = (WidgetModel)found.get(i);
            if (want.equals(w.getQualifiedName())) {
                return w;
            }
        }
        return null;
    }

    /*
     * CarPlay container labels of one view instance, found once per instance. An empty result is not kept: the
     * widget tree may not exist yet, so the next pass searches again. Widgets are pooled by the stock HMI: a cached
     * field that now belongs to another view is dropped and the view is searched again.
     */
    private static List fields(ViewModel view, String name) {
        List fields = (List)FIELDS.get(view);
        if (fields != null && live(fields, view)) {
            return fields;
        }
        FIELDS.remove(view);
        List found = new ArrayList();
        Mst2ViewKit.collect(view, LABEL, found);
        fields = new ArrayList();
        for (int i = 0; i < found.size(); i++) {
            if (found.get(i) instanceof AbstractTextModel) {
                fields.add(found.get(i));
            }
        }
        if (fields.isEmpty()) {
            Mst2ViewKit.traceOnce(TAG, name + " no carplay fields yet view=" + view.getQualifiedName());
            return fields;
        }
        if (FIELDS.size() > VIEWS_MAX) {
            dropStale();
        }
        if (STOCK.size() > MEMO_MAX || GEO.size() > MEMO_MAX || FITS.size() > MEMO_MAX) {
            prune(fields);
        }
        for (int i = 0; i < fields.size(); i++) {
            // Found again: the text is the stock text unless it is still the one we wrote.
            AbstractTextModel field = (AbstractTextModel)fields.get(i);
            String text = field.get_text();
            if (!STOCK.containsKey(field) || text == null || !text.equals(OURS.get(field))) {
                STOCK.put(field, text);
            }
            Geo g = (Geo)GEO.get(field);
            if (g == null) {
                g = new Geo();
                GEO.put(field, g);
            }
            g.icon = findIcon(view, field);
        }
        FIELDS.put(view, fields);
        Mst2ViewKit.trace(TAG, name + " carplay fields=" + fields.size() + " view=" + view.getQualifiedName());
        return fields;
    }

    // A view the HMI built again leaves the old instance here; live views keep their fields, so their memory survives.
    private static void dropStale() {
        List handlers;
        synchronized (LOCK) {
            handlers = new ArrayList(HANDLERS.values());
        }
        Map live = new IdentityHashMap();
        for (int i = 0; i < handlers.size(); i++) {
            ViewModel v = ((ViewHandler)handlers.get(i)).getView();
            if (v != null) {
                live.put(v, Boolean.TRUE);
            }
        }
        for (Iterator it = FIELDS.keySet().iterator(); it.hasNext();) {
            if (!live.containsKey(it.next())) {
                it.remove();
            }
        }
        if (FIELDS.size() > VIEWS_MAX) {
            FIELDS.clear();
        }
    }

    /* Keeps the memory of the fields still in use; old views no longer hold widget trees through the maps. */
    private static void prune(List extra) {
        Map keep = new IdentityHashMap();
        for (Iterator it = FIELDS.values().iterator(); it.hasNext();) {
            List list = (List)it.next();
            for (int i = 0; i < list.size(); i++) {
                keep.put(list.get(i), Boolean.TRUE);
            }
        }
        for (int i = 0; i < extra.size(); i++) {
            keep.put(extra.get(i), Boolean.TRUE);
        }
        Map[] maps = {STOCK, OURS, GEO, FITS};
        for (int m = 0; m < maps.length; m++) {
            for (Iterator it = maps[m].keySet().iterator(); it.hasNext();) {
                if (!keep.containsKey(it.next())) {
                    it.remove();
                }
            }
        }
    }

    private static boolean live(List fields, ViewModel view) {
        for (int i = 0; i < fields.size(); i++) {
            AbstractTextModel field = (AbstractTextModel)fields.get(i);
            ViewModel owner = field.getView();
            String n = field.getQualifiedName();
            if ((owner != null && owner != view) || n == null || !n.endsWith(LABEL)) {
                return false;
            }
            Geo g = (Geo)GEO.get(field);
            if (g != null && g.icon != null) {
                ViewModel iconOwner = g.icon.getView();
                if (iconOwner != null && iconOwner != view) {
                    return false;
                }
            }
        }
        return true;
    }
}
