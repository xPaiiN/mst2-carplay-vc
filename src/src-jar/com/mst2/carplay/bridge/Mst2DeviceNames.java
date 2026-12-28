/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.bridge;

import de.vw.mib.asl.internal.smartphoneintegration.transformer.SmartPhoneIntegrationDeviceListCollector;
import de.vw.mib.event.dispatcher.ViewEventDispatcher;
import de.vw.mib.hmi.internal.ServiceManagerCommon;
import de.vw.mib.list.DynamicListData;
import de.vw.mib.view.internal.ViewHandlerAppServices;
import de.vw.mib.viewmanager.internal.ViewHandler;
import de.vw.mib.widgets.list.ListItemTransfer;
import de.vw.mib.widgets.models.AbstractTextModel;
import de.vw.mib.widgets.models.ListItemModel;
import de.vw.mib.widgets.models.TemplateListModel;
import de.vw.mib.widgets.models.ViewModel;
import java.io.File;
import java.io.FileOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/*
 * Real iPhone names in the stock device list (Full Link, available devices). The list text comes from the device
 * discovery, which only knows "iPhone"; the phone's own name is in the iAP2 device object in PPS. A generic row
 * gets that name when the row can be matched; an unmatched second generic row becomes "iPhone (2)".
 */
public final class Mst2DeviceNames {
    static final String TAG = "devnames";
    static final String VIEW = "Sm_B005";
    static final int LIST_ID = 2910025;
    static final String LIST = ".Technology_Plates.WidgetList";
    static final String ROW_TEXT = ".TextArea";
    static final String GENERIC = "iPhone";
    static final String OFF = "hu.device_names";
    static final String PPS_DIR = Mst2Log.ROOT + "/pps/services/multimedia/iap2";
    static final String PPS_PREFIX = "device";
    static final String KEY_NAME = "DeviceName::";
    static final String KEY_UUID = "DeviceUUID::";
    static final long READ_GAP_MS = 3000L;
    static final int MAX_LABEL = 40;
    static final int MAX_LEARNED = 8;
    static final String STORE = Mst2Log.TSD_DIR + "/device-names";
    private static final String WEAK = "weak";

    private static final Object LOCK = new Object();
    private static volatile ViewHandler handler;
    private static volatile ViewEventDispatcher dispatcher;
    // PPS devices as {name, uuid}; replaced as a whole by the reader thread.
    private static volatile String[][] devices = new String[0][];
    private static long readMs;
    private static boolean reading;
    private static boolean pendingReapply;
    // Learned names as {plain address, name, null or WEAK (memory only)}, oldest first; guarded by LOCK.
    private static final List LEARNED = new ArrayList();
    private static boolean loaded;
    private static boolean dirty;
    private static boolean writing;
    private static final Map ROWS = new HashMap();
    private static final Map STOCK_TEXT = new HashMap();
    private static final Events ROOT = new Events();

    private Mst2DeviceNames() {
    }

    public static ViewHandlerAppServices wrap(ViewHandlerAppServices services) {
        return Mst2ViewKit.wrap(services, new Mst2ViewKit.InitListener() {
            public void onViewInit(ViewEventDispatcher d) {
                if (d != null) {
                    dispatcher = d;
                }
                ViewHandler h = handler;
                ViewModel view = h == null ? null : h.getView();
                if (view != null) {
                    Mst2ViewKit.listenRoot(view, ROOT);
                }
            }
        });
    }

    public static void viewCreated(String name, ViewHandler h) {
        if (VIEW.equals(name) && h != null) {
            handler = h;
            Mst2ViewKit.traceOnce(TAG, "view created " + name);
        }
    }

    static final class Events extends Mst2ViewKit.RootEvents {
        protected void onHmiEvent(String s) {
            if ("ViewEntered".equals(s) || "ViewReEntered".equals(s)) {
                entered();
            }
        }
    }

    /* HMI thread. */
    static void entered() {
        try {
            ViewHandler h = handler;
            ViewModel view = h == null ? null : h.getView();
            if (view == null) {
                return;
            }
            List lists = new ArrayList();
            Mst2ViewKit.collect(view, LIST, lists);
            for (int i = 0; i < lists.size(); i++) {
                Object list = lists.get(i);
                if (list instanceof TemplateListModel) {
                    TemplateListModel model = (TemplateListModel)list;
                    ListItemTransfer current = model.getListItemTransfer();
                    // The stock view sets its transfer at init; without one there is nothing to wrap.
                    if (current != null && !(current instanceof Transfer)) {
                        // New view instance: rows of the old one are gone.
                        synchronized (ROWS) {
                            ROWS.clear();
                            STOCK_TEXT.clear();
                        }
                        model.setListItemTransfer(new Transfer(current));
                        Mst2ViewKit.trace(TAG, "list transfer wrapped " + model.getQualifiedName());
                    }
                }
            }
            // Rows filled before the wrap keep their stock text until the next transfer: take them over now.
            List items = new ArrayList();
            Mst2ViewKit.collect(view, LIST + ".ListItem", items);
            for (int i = 0; i < items.size(); i++) {
                if (items.get(i) instanceof ListItemModel) {
                    ListItemModel master = (ListItemModel)items.get(i);
                    takeOver(master);
                    List clones = master.getItemClones();
                    for (int k = 0; clones != null && k < clones.size(); k++) {
                        if (clones.get(k) instanceof ListItemModel && clones.get(k) != master) {
                            takeOver((ListItemModel)clones.get(k));
                        }
                    }
                }
            }
            refresh(true);
        } catch (Throwable t) {
            Mst2ViewKit.trace(TAG, "enter failed " + t);
        }
    }

    /* Stock first, then the name for generic iPhone rows. */
    static final class Transfer implements ListItemTransfer {
        private final ListItemTransfer stock;

        Transfer(ListItemTransfer stock) {
            this.stock = stock;
        }

        public boolean transferData(ListItemModel row, int i, int j) {
            boolean result = this.stock.transferData(row, i, j);
            // Only rows the stock just filled: their text is the stock text.
            if (result) {
                try {
                    applyRow(row, j);
                } catch (Throwable t) {
                    Mst2ViewKit.trace(TAG, "row failed " + t);
                }
            }
            return result;
        }
    }

    private static void takeOver(ListItemModel row) {
        int index = row.get_dynamicIndex();
        boolean known;
        synchronized (ROWS) {
            known = ROWS.containsKey(row);
        }
        if (index >= 0 && !known) {
            applyRow(row, index);
        }
    }

    static void applyRow(ListItemModel row, int index) {
        if (row == null || index < 0) {
            return;
        }
        AbstractTextModel text = Mst2ViewKit.findText(row, ROW_TEXT);
        if (text == null) {
            Mst2ViewKit.traceOnce(TAG, "no text in row " + row.getQualifiedName());
            return;
        }
        synchronized (ROWS) {
            ROWS.put(row, new Integer(index));
            STOCK_TEXT.put(row, text.get_text());
        }
        if (Mst2ViewKit.off(OFF)) {
            return;
        }
        String[][] r = rows();
        learn(index, r, devices);
        String label = labelFor(index, r, devices);
        if (label != null) {
            Mst2ViewKit.setText(text, label);
        }
    }

    /* Rows of the ASL list as {stock name, address}; null entries for rows not loaded. */
    static String[][] rows() {
        DynamicListData list = null;
        try {
            list = ServiceManagerCommon.dynamicListManager.getDynamicList(LIST_ID);
        } catch (Throwable t) {
            list = null;
        }
        if (list == null) {
            return new String[0][];
        }
        int count = list.getItemCount();
        String[][] out = new String[count < 0 ? 0 : Math.min(count, 8)][];
        for (int i = 0; i < out.length; i++) {
            Object item = list.getRowItem(i);
            if (item instanceof SmartPhoneIntegrationDeviceListCollector) {
                SmartPhoneIntegrationDeviceListCollector c = (SmartPhoneIntegrationDeviceListCollector)item;
                out[i] = new String[]{c.getDeviceName(), c.getDeviceAdress()};
                Mst2ViewKit.traceOnce(TAG, "row " + i + " generic=" + isGeneric(out[i][0]) + " address-length=" + plain(out[i][1]).length() + " id="
                    + c.getDeviceID() + " type=" + c.getDeviceConnectionType() + " method=" + c.getDeviceConnectionMethod());
            }
        }
        return out;
    }

    /*
     * Text for row index, or null for the stock text. Only generic iPhone rows change:
     * 1. the address matches the UUID of a PPS device,
     * 2. the only generic row while PPS knows exactly one device,
     * 3. the name learned for this address (PPS only knows the connected phone, its UUID changes per boot,
     *    the list address stays),
     * 4. the one row left without a name while PPS names a phone no other row stands for,
     * 5. otherwise the second and further unnamed generic rows get "iPhone (n)".
     */
    static String labelFor(int index, String[][] rows, String[][] pps) {
        String[] d = decide(index, rows, pps);
        return d == null ? null : d[0];
    }

    /* {label or null, name to learn or null}; null when the row is not a generic iPhone row. */
    private static String[] decide(int index, String[][] rows, String[][] pps) {
        if (rows == null || index < 0 || index >= rows.length || rows[index] == null || !isGeneric(rows[index][0])) {
            return null;
        }
        String address = rows[index][1];
        for (int i = 0; pps != null && i < pps.length; i++) {
            if (sameId(address, pps[i][1]) && pps[i][0].length() > 0) {
                return new String[]{fit(pps[i][0]), pps[i][0]};
            }
        }
        boolean single = pps != null && pps.length == 1 && pps[0][0].length() > 0 && !matchedAny(rows, pps);
        int generic = 0;
        int unnamed = 0;
        boolean taken = false;
        for (int i = 0; i < rows.length; i++) {
            if (rows[i] != null && isGeneric(rows[i][0]) && !matched(rows[i][1], pps)) {
                generic++;
                String name = learnedName(rows[i][1]);
                if (name == null) {
                    unnamed++;
                } else if (single && name.equals(clean(pps[0][0]))) {
                    taken = true;
                }
            }
        }
        if (generic == 1 && single) {
            return new String[]{fit(pps[0][0]), pps[0][0]};
        }
        String known = learnedName(address);
        if (known != null) {
            return new String[]{known, null};
        }
        // Only this row has no name yet: the connected phone is this one unless a named row already stands for it.
        // Weak: a renamed phone beside this row would look the same, so the name lives in memory only.
        if (single && unnamed == 1 && !taken) {
            return new String[]{fit(pps[0][0]), pps[0][0], WEAK};
        }
        int ordinal = 0;
        for (int i = 0; i < index; i++) {
            if (rows[i] != null && isGeneric(rows[i][0]) && !matched(rows[i][1], pps) && learnedName(rows[i][1]) == null) {
                ordinal++;
            }
        }
        return new String[]{ordinal >= 1 ? GENERIC + " (" + (ordinal + 1) + ")" : null, null};
    }

    private static String learnedName(String address) {
        String key = plain(address);
        if (key.length() == 0) {
            return null;
        }
        synchronized (LOCK) {
            for (int i = 0; i < LEARNED.size(); i++) {
                String[] e = (String[])LEARNED.get(i);
                if (e[0].equals(key)) {
                    return e[1];
                }
            }
        }
        return null;
    }

    /* Remembers the name of an unambiguous row (memory only; a worker writes the file). */
    static void learn(int index, String[][] rows, String[][] pps) {
        if (Mst2ViewKit.off(OFF)) {
            return;
        }
        // A list still loading could make a row look like the only one.
        for (int i = 0; rows != null && i < rows.length; i++) {
            if (rows[i] == null) {
                return;
            }
        }
        String[] d = decide(index, rows, pps);
        if (d == null || d[1] == null) {
            return;
        }
        String address = rows[index][1];
        String name = clean(d[1]);
        if (!validAddress(address) || name.length() == 0 || isGeneric(name) || "phone".equalsIgnoreCase(name)
            || name.equalsIgnoreCase(rows[index][0] == null ? "" : rows[index][0].trim())) {
            return;
        }
        String key = plain(address);
        boolean weak = d.length > 2;
        synchronized (LOCK) {
            if (!loaded) {
                return;
            }
            for (int i = 0; i < LEARNED.size(); i++) {
                String[] e = (String[])LEARNED.get(i);
                if (e[0].equals(key)) {
                    if (e[1].equals(name) && (weak || e[2] == null)) {
                        return;
                    }
                    LEARNED.remove(i);
                    break;
                }
            }
            LEARNED.add(new String[]{key, name, weak ? WEAK : null});
            while (LEARNED.size() > MAX_LEARNED) {
                LEARNED.remove(0);
            }
            if (!weak) {
                dirty = true;
            }
        }
        Mst2ViewKit.trace(TAG, "learned name-length=" + name.length() + (weak ? " memory only" : ""));
        if (!weak) {
            scheduleWrite();
        }
    }

    static boolean validAddress(String a) {
        if (a == null) {
            return false;
        }
        String t = a.trim();
        if (t.length() < 4 || t.length() > 64) {
            return false;
        }
        for (int i = 0; i < t.length(); i++) {
            char c = t.charAt(i);
            if (!((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F') || c == ':' || c == '-')) {
                return false;
            }
        }
        return true;
    }

    private static String clean(String s) {
        if (s == null) {
            return "";
        }
        StringBuffer out = new StringBuffer(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            out.append(c == '\t' || c == '\r' || c == '\n' ? ' ' : c);
        }
        return fit(out.toString());
    }

    /* Worker thread: reads the store once. */
    static void ensureLoaded() {
        synchronized (LOCK) {
            if (loaded) {
                return;
            }
        }
        if (Mst2ViewKit.off(OFF)) {
            return;
        }
        List read = new ArrayList();
        String text = Mst2ViewKit.read(STORE, 8192);
        // A file that fails to read is not an empty store: try again later, never write over it.
        if (text == null && new File(STORE).exists()) {
            return;
        }
        int pos = 0;
        while (text != null && pos < text.length()) {
            int end = text.indexOf('\n', pos);
            String line = text.substring(pos, end < 0 ? text.length() : end);
            pos = end < 0 ? text.length() : end + 1;
            int tab = line.indexOf('\t');
            if (tab < 0) {
                continue;
            }
            String address = line.substring(0, tab).trim();
            String name = clean(line.substring(tab + 1)).trim();
            if (!validAddress(address) || name.length() == 0 || isGeneric(name) || "phone".equalsIgnoreCase(name)) {
                continue;
            }
            String key = plain(address);
            for (int i = 0; i < read.size(); i++) {
                if (((String[])read.get(i))[0].equals(key)) {
                    read.remove(i);
                    break;
                }
            }
            read.add(new String[]{key, name, null});
        }
        while (read.size() > MAX_LEARNED) {
            read.remove(0);
        }
        synchronized (LOCK) {
            if (loaded) {
                return;
            }
            LEARNED.clear();
            LEARNED.addAll(read);
            loaded = true;
        }
        Mst2ViewKit.trace(TAG, "store entries=" + read.size());
    }

    private static void scheduleWrite() {
        synchronized (LOCK) {
            if (writing) {
                return;
            }
            writing = true;
        }
        try {
            Thread thread = new Thread(new Runnable() {
                public void run() {
                    writeLoop();
                }
            }, "cpvc-device-names-store");
            thread.setDaemon(true);
            thread.start();
        } catch (Throwable t) {
            synchronized (LOCK) {
                writing = false;
            }
        }
    }

    private static void writeLoop() {
        try {
            while (true) {
                StringBuffer out = new StringBuffer();
                synchronized (LOCK) {
                    if (!dirty) {
                        writing = false;
                        return;
                    }
                    dirty = false;
                    for (int i = 0; i < LEARNED.size(); i++) {
                        String[] e = (String[])LEARNED.get(i);
                        if (e[2] == null) {
                            out.append(e[0]).append('\t').append(e[1]).append('\n');
                        }
                    }
                }
                if (!Mst2ViewKit.off(OFF)) {
                    writeStore(out.toString());
                }
            }
        } catch (Throwable t) {
            synchronized (LOCK) {
                writing = false;
            }
        }
    }

    private static void writeStore(String text) {
        FileOutputStream os = null;
        File tmp = new File(STORE + ".tmp");
        try {
            File target = new File(STORE);
            // The package folder comes from the installer; after an uninstall nothing is created again.
            File dir = target.getParentFile();
            if (dir == null || !dir.isDirectory()) {
                return;
            }
            os = new FileOutputStream(tmp);
            os.write(text.getBytes("UTF-8"));
            os.close();
            os = null;
            if (!tmp.renameTo(target)) {
                target.delete();
                tmp.renameTo(target);
            }
        } catch (Throwable t) {
            Mst2ViewKit.trace(TAG, "store write failed " + t);
        } finally {
            if (os != null) {
                try {
                    os.close();
                } catch (Throwable t) {
                }
            }
            if (tmp.exists()) {
                tmp.delete();
            }
        }
    }

    static boolean isGeneric(String name) {
        return name != null && GENERIC.equalsIgnoreCase(name.trim());
    }

    private static boolean matched(String address, String[][] pps) {
        for (int i = 0; pps != null && i < pps.length; i++) {
            if (sameId(address, pps[i][1])) {
                return true;
            }
        }
        return false;
    }

    private static boolean matchedAny(String[][] rows, String[][] pps) {
        for (int i = 0; i < rows.length; i++) {
            if (rows[i] != null && matched(rows[i][1], pps)) {
                return true;
            }
        }
        return false;
    }

    /* Same identifier ignoring case, dashes and colons; empty never matches. */
    static boolean sameId(String a, String b) {
        String x = plain(a);
        return x.length() >= 6 && x.equals(plain(b));
    }

    private static String plain(String s) {
        if (s == null) {
            return "";
        }
        StringBuffer out = new StringBuffer(s.length());
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c != '-' && c != ':' && c != ' ') {
                out.append(Character.toUpperCase(c));
            }
        }
        return out.toString();
    }

    static String fit(String s) {
        String t = s.trim();
        return t.length() <= MAX_LABEL ? t : t.substring(0, MAX_LABEL - 3) + "...";
    }

    /* Reads the PPS device objects off the HMI thread; afterwards the known rows get their texts again. */
    static void refresh(final boolean reapply) {
        synchronized (LOCK) {
            long now = System.currentTimeMillis();
            if (reading) {
                // A read is under way; its end applies the rows for this request too.
                pendingReapply = pendingReapply || reapply;
                return;
            }
            if (!reapply && now - readMs < READ_GAP_MS && now >= readMs) {
                return;
            }
            reading = true;
            readMs = now;
        }
        try {
            Thread thread = new Thread(new Runnable() {
                public void run() {
                    String[][] found;
                    boolean changed;
                    boolean again;
                    boolean fresh = false;
                    try {
                        synchronized (LOCK) {
                            fresh = !loaded;
                        }
                        ensureLoaded();
                        synchronized (LOCK) {
                            fresh = fresh && loaded;
                        }
                        found = readDevices();
                        changed = !same(found, devices);
                        devices = found;
                    } finally {
                        // Also after an error: a later request must be able to read again.
                        synchronized (LOCK) {
                            reading = false;
                            again = pendingReapply;
                            pendingReapply = false;
                        }
                    }
                    if (changed) {
                        for (int i = 0; i < found.length; i++) {
                            Mst2ViewKit.trace(TAG, "pps device name-length=" + found[i][0].length() + " uuid-length=" + found[i][1].length());
                        }
                        Mst2ViewKit.trace(TAG, "pps devices=" + found.length);
                    }
                    if (reapply || changed || again || fresh) {
                        Mst2ViewKit.post(dispatcher, TAG, new Runnable() {
                            public void run() {
                                reapply();
                            }
                        });
                    }
                }
            }, "cpvc-device-names");
            thread.setDaemon(true);
            thread.start();
        } catch (Throwable t) {
            synchronized (LOCK) {
                reading = false;
            }
        }
    }

    static String[][] readDevices() {
        List out = new ArrayList();
        try {
            String[] names = new File(PPS_DIR).list();
            for (int i = 0; names != null && i < names.length && out.size() < 8; i++) {
                if (names[i] == null || !names[i].startsWith(PPS_PREFIX)) {
                    continue;
                }
                String text = Mst2ViewKit.read(PPS_DIR + "/" + names[i], 4096);
                String name = value(text, KEY_NAME);
                if (name.length() > 0) {
                    out.add(new String[]{name, value(text, KEY_UUID)});
                }
            }
        } catch (Throwable t) {
        }
        String[][] result = new String[out.size()][];
        for (int i = 0; i < result.length; i++) {
            result[i] = (String[])out.get(i);
        }
        return result;
    }

    static String value(String text, String key) {
        if (text == null) {
            return "";
        }
        int at = text.indexOf("\n" + key);
        if (at < 0 && text.startsWith(key)) {
            at = -1;
        } else if (at < 0) {
            return "";
        }
        int start = at + 1 + key.length();
        int end = text.indexOf('\n', start);
        return text.substring(start, end < 0 ? text.length() : end).trim();
    }

    private static boolean same(String[][] a, String[][] b) {
        if (a.length != b.length) {
            return false;
        }
        for (int i = 0; i < a.length; i++) {
            if (!a[i][0].equals(b[i][0]) || !a[i][1].equals(b[i][1])) {
                return false;
            }
        }
        return true;
    }

    /*
     * HMI thread: known row clones get their text again (stock text when switched off). Rows are pooled widgets:
     * without a live device list, or once a row belongs to another view, it is forgotten instead of written.
     */
    static void reapply() {
        ViewHandler h = handler;
        ViewModel live = h == null ? null : h.getView();
        List rows;
        synchronized (ROWS) {
            if (live == null) {
                ROWS.clear();
                STOCK_TEXT.clear();
                return;
            }
            rows = new ArrayList(ROWS.entrySet());
        }
        boolean off = Mst2ViewKit.off(OFF);
        String[][] r = rows();
        for (int i = 0; !off && i < r.length; i++) {
            learn(i, r, devices);
        }
        for (Iterator it = rows.iterator(); it.hasNext();) {
            Map.Entry entry = (Map.Entry)it.next();
            ListItemModel row = (ListItemModel)entry.getKey();
            ViewModel owner = row.getView();
            if (owner != null && owner != live) {
                synchronized (ROWS) {
                    ROWS.remove(row);
                    STOCK_TEXT.remove(row);
                }
                continue;
            }
            int index = row.get_dynamicIndex();
            if (index < 0) {
                index = ((Integer)entry.getValue()).intValue();
            }
            AbstractTextModel text = Mst2ViewKit.findText(row, ROW_TEXT);
            if (text == null) {
                continue;
            }
            String label = off ? null : labelFor(index, r, devices);
            if (label == null) {
                String stock = null;
                synchronized (ROWS) {
                    stock = (String)STOCK_TEXT.get(row);
                }
                label = stock;
            }
            Mst2ViewKit.setText(text, label);
        }
    }
}
