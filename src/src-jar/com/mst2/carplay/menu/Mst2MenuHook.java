/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.menu;

import com.mst2.carplay.bridge.Mst2Config;
import com.mst2.carplay.bridge.Mst2CoverColorBridge;
import com.mst2.carplay.bridge.Mst2DeviceNames;
import com.mst2.carplay.bridge.Mst2Log;
import com.mst2.carplay.bridge.Mst2NowPlayingBridge;
import com.mst2.carplay.bridge.Mst2Unit;
import com.mst2.carplay.bridge.Mst2ViewKit;
import com.mst2.carplay.display.Mst2DisplayScale;
import de.vw.mib.asl.internal.phone.ASLPhoneData;
import de.vw.mib.datapool.LocalListItemControl;
import de.vw.mib.event.dispatcher.ViewEventDispatcher;
import de.vw.mib.graphics.Color;
import de.vw.mib.graphics.Gradient;
import de.vw.mib.graphics.Insets;
import de.vw.mib.graphics.image.Image;
import de.vw.mib.graphics.image.ScaleImage;
import de.vw.mib.hmi.internal.ServiceManagerCommon;
import de.vw.mib.list.ListItemControl;
import de.vw.mib.list.ListItemControlListener;
import de.vw.mib.view.internal.ViewHandlerAppServices;
import de.vw.mib.viewmanager.internal.ViewHandler;
import de.vw.mib.widgets.controller.WidgetController;
import de.vw.mib.widgets.event.OutEventListener;
import de.vw.mib.widgets.list.ListItemTransfer;
import de.vw.mib.widgets.models.AbstractTextModel;
import de.vw.mib.widgets.models.ButtonModel;
import de.vw.mib.widgets.models.ContainerModel;
import de.vw.mib.widgets.models.DropDownButtonModel;
import de.vw.mib.widgets.models.DropDownModel;
import de.vw.mib.widgets.models.ListItemModel;
import de.vw.mib.widgets.models.StaticImageModel;
import de.vw.mib.widgets.models.TemplateListModel;
import de.vw.mib.widgets.models.ViewModel;
import de.vw.mib.widgets.models.WidgetModel;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Puts the menu into the stock Full Link settings view. The hidden stock row "ConnectionType" is the template of our rows;
// unknown stock functions remain on the first page. Every stock value we change is kept and
// put back when the view is left. Runs on the HMI thread; errors are swallowed, the stock view never fails because of us.
public final class Mst2MenuHook {
    static final String SETUP_VIEW = "Ssm_5458";
    static final String LIST = ".Container.WidgetList";
    static final String ROW = LIST + ".ConnectionType";
    static final String[] STOCK_ROWS = {LIST + ".ExternalApps", LIST + ".ListItem_Mirrorlink", LIST + ".MirrorlinkNotificationPopup"};
    static final String BACK_BUTTON = "headline.ButtonCloseREF.ButtonClose 2";
    private static final String LABEL = ".DropDownButton.TextLabel";
    private static final String VALUE = ".CurrentConnectiontype";
    private static final String SEPARATOR = ".Separator";
    private static final String SLOT = ".ArrowGlowContainer";
    private static final String PICTURE = ".ArrowGlowContainer.Arrow";
    private static final String BOX = ".ScaleImage";
    private static final String TAG = "menu";
    private static final String[] PRESS_EVENTS = {"buttonReleased", "released", "clicked"};
    private static final long RELEASE_PAIR_MS = 85L;
    private static final int[] SETTLE = {40, 120, 300, 600, 1000, 1600, 2400};
    private static final long TICK_MS = 2000L;
    private static final long LOG_LIMIT_MS = 300000L;
    private static final int ICON_GAP = 14;
    // The only picture of the menu that is wider than its place (34).
    private static final int WIDE_ICON = 557;
    private static final int WIDE_ICON_WIDTH = 37;
    private static final int MAX_HIDDEN_LOOKS = 4;

    private static ViewHandler handler;
    private static volatile ViewEventDispatcher dispatcher;
    private static Events rootEvents;
    private static ViewModel rootView;
    private static final Events HEAD_BACK = new Events(null);
    static final Mst2Menu MENU = new Mst2Menu(new Unit());

    // State of the open view.
    private static ListItemModel master;
    private static TemplateListModel list;
    private static ViewModel owner;
    private static Mst2Menu.Row[] rows = new Mst2Menu.Row[0];
    private static final Count COUNT = new Count();
    private static final Map INDEX = new HashMap();
    private static final Map LISTENERS = new HashMap();
    // The stock list of connection types of this view shows the scale steps while the menu owns the view.
    private static final String CHOICE_BOX = ".DropdownContainer_copypaste.Connectiontype";
    private static final String CHOICE_ITEM = CHOICE_BOX + ".WidgetList.ListItem";
    private static final Count CHOICES = new Count();
    private static final Map CHOICE_INDEX = new HashMap();
    private static DropDownModel choiceBox;
    // Stock values: "what" + widget -> undo.
    private static final Map UNDO = new HashMap();
    private static final List UNDO_ORDER = new ArrayList();
    private static final List HEADS = new ArrayList();
    private static final Map HEAD_TEXT = new HashMap();
    private static WidgetController backController;
    private static final int[] BACK_IDS = new int[PRESS_EVENTS.length];
    private static boolean backTaken;
    private static Image tickOn;
    private static Image tickOff;
    private static Color white;
    private static int shownPage = -1;
    // First row in sight on every page when it was left.
    private static final Map PAGE_TOP = new HashMap();
    // Rows whose picture waits until the stock has stopped moving it: row -> looks so far.
    private static final Map WAITING = new HashMap();
    private static boolean lookSoon;
    private static boolean duplicates;
    private static final Object WAKE = new Object();
    private static volatile int layout;
    private static int repairs;
    private static boolean busy;
    private static volatile int visit;
    private static boolean skipped;
    private static final Map ICONS = new HashMap();

    private Mst2MenuHook() {
    }

    // ---- entry points of the view factory ----

    public static ViewHandlerAppServices wrap(ViewHandlerAppServices services) {
        ViewHandlerAppServices names = services;
        try {
            names = Mst2DeviceNames.wrap(services);
        } catch (Throwable ignored) {
        }
        return Mst2ViewKit.wrap(names, new Mst2ViewKit.InitListener() {
            public void onViewInit(ViewEventDispatcher d) {
                if (d != null) {
                    dispatcher = d;
                }
                ViewModel view = view();
                bindRoot(view);
            }
        });
    }

    private static void bindRoot(ViewModel view) {
        if (view == null) return;
        if (rootView != view) {
            if (owner != null && owner != view) left();
            rootEvents = new Events(null);
            rootView = view;
        }
        // The controller can be replaced when a view is initialized again.
        WidgetController c = view.getController();
        if (c != null) {
            c.removeOutEventListener(rootEvents);
            c.addOutEventListener(rootEvents);
        }
    }

    public static void viewCreated(String name, ViewHandler h) {
        if (SETUP_VIEW.equals(name)) {
            if (handler != h) {
                if (rootView != null && rootEvents != null) {
                    try {
                        WidgetController c = rootView.getController();
                        if (c != null) c.removeOutEventListener(rootEvents);
                    } catch (RuntimeException ignored) {
                    }
                }
                rootEvents = null;
                rootView = null;
                if (owner != null) left();
                handler = h;
            }
        }
        try {
            Mst2DeviceNames.viewCreated(name, h);
        } catch (Throwable ignored) {
        }
    }

    private static ViewModel view() {
        ViewHandler h = handler;
        try {
            return h == null ? null : h.getView();
        } catch (RuntimeException e) {
            // A handler has no view until its own setup ran.
            return null;
        }
    }

    // ---- view ----

    static void entered() {
        try {
            left();
            ViewModel view = view();
            WidgetModel row = find(view, ROW);
            WidgetModel rowList = find(view, LIST);
            if (!(row instanceof ListItemModel) || !(rowList instanceof TemplateListModel)) {
                Mst2ViewKit.traceOnce(TAG, "template missing");
                return;
            }
            // Some HMI could use this row itself: then the view stays as it is.
            if (row.is_visible()) {
                if (!skipped) {
                    skipped = true;
                    Mst2Log.quiet(TAG, "stock row in use, menu off");
                }
                return;
            }
            owner = view;
            String variant = Mst2ViewKit.read(Mst2Log.TSD_DIR + "/cpvc-variant", 32);
            boolean euPq = "pq".equals(Mst2Unit.get("platform")) && "H29.319.93".equals(Mst2Unit.get("hmi"))
                && variant != null && "v2/eu".equals(variant.trim());
            duplicates = (MENU.showsIcons() || euPq) && find(view, STOCK_ROWS[0]) instanceof ListItemModel
                && find(view, STOCK_ROWS[1]) instanceof ListItemModel && find(view, STOCK_ROWS[2]) instanceof ListItemModel;
            repairs = 0;
            master = (ListItemModel)row;
            list = (TemplateListModel)rowList;
            AbstractTextModel label = text(master, LABEL);
            white = label == null ? null : label.get_colorForeground();
            ticks(view);
            heads(view);
            hookBack(view);
            MENU.open();
            MENU.setDropDown(ownChoice(view));
            shownPage = -1;
            lookSoon = false;
            COUNT.count = 0;
            final ListItemControl stockControl = master.getListItemControl();
            final ListItemTransfer stockTransfer = list.getListItemTransfer();
            final int limit = master.get_limitation();
            final ListItemModel m = master;
            final TemplateListModel l = list;
            undo("control", master, new Runnable() {
                public void run() {
                    m.setListItemControl(stockControl);
                    m.set_limitation(limit);
                    if (l.getListItemTransfer() instanceof Transfer) {
                        l.setListItemTransfer(stockTransfer);
                    }
                }
            });
            if (limit >= 0) {
                master.set_limitation(-1);
            }
            master.setListItemControl(COUNT);
            list.setListItemTransfer(new Transfer(stockTransfer instanceof Transfer ? ((Transfer)stockTransfer).stock : stockTransfer));
            visible(master, true);
            refresh();
            live();
        } catch (Throwable t) {
            Mst2Log.quiet(TAG, "enter failed " + t);
            left();
        }
    }

    static void left() {
        visit++;
        synchronized (WAKE) {
            WAKE.notifyAll();
        }
        HEAD_BACK.reset();
        try {
            releaseBack();
            if (backController != null) backController.removeOutEventListener(HEAD_BACK);
        } catch (RuntimeException e) {
            backTaken = false;
            Mst2ViewKit.traceOnce(TAG, "back controller unavailable");
        }
        for (int i = UNDO_ORDER.size() - 1; i >= 0; i--) {
            try {
                ((Runnable)UNDO.get(UNDO_ORDER.get(i))).run();
            } catch (Throwable ignored) {
            }
        }
        UNDO.clear();
        UNDO_ORDER.clear();
        INDEX.clear();
        WAITING.clear();
        PAGE_TOP.clear();
        LISTENERS.clear();
        HEADS.clear();
        HEAD_TEXT.clear();
        backController = null;
        CHOICE_INDEX.clear();
        choiceBox = null;
        master = null;
        list = null;
        owner = null;
        tickOn = tickOff = null;
        white = null;
        rows = new Mst2Menu.Row[0];
    }

    private static boolean open() {
        return master != null;
    }

    // Shows the current page again.
    static void refresh() {
        if (!open()) {
            return;
        }
        boolean sub = MENU.page() != Mst2Menu.HOME;
        if (shownPage >= 0 && shownPage != MENU.page()) {
            PAGE_TOP.put(new Integer(shownPage), new Integer(list.getFirstFullyVisibleIndex()));
        }
        MENU.setArrow(sub && takeBack());
        if (!sub) {
            giveBackSoon();
        }
        rows = MENU.rows();
        visible(master, true);
        for (int i = 0; i < STOCK_ROWS.length; i++) {
            stockRow(find(owner, STOCK_ROWS[i]), !sub && !duplicates);
        }
        INDEX.clear();
        COUNT.set(rows.length);
        COUNT.refresh();
        if (shownPage != MENU.page()) {
            shownPage = MENU.page();
            list.setFocusedIndex(-1);
            list.resetListView();
            Integer top = MENU.wentBack() ? (Integer)PAGE_TOP.get(new Integer(shownPage)) : null;
            if (top != null && top.intValue() > 0 && top.intValue() < rows.length + STOCK_ROWS.length) {
                // The list puts the wanted row that many places below its top.
                list.set_firstItemIndex(top.intValue() + Math.max(0, list.get_firstItemIndexPosition()));
            }
        }
        title(MENU.title());
        synchronized (WAKE) {
            layout++;
            WAKE.notifyAll();
        }
    }

    private static void stockRow(WidgetModel row, boolean show) {
        if (row == null) {
            return;
        }
        if (show) {
            // Only what we hid comes back; a row the stock hides stays hidden.
            Runnable back = (Runnable)UNDO.get(key("visible", row));
            if (back != null) {
                back.run();
            }
        } else if (row.is_visible()) {
            visible(row, false);
        }
    }

    // While the view is open, changing values (connection, colour, log run) are drawn again now and then.
    private static void live() {
        final int mine = ++visit;
        Thread t = new Thread(new Runnable() {
            public void run() {
                int seen = -1, step = 0;
                long last = System.currentTimeMillis();
                while (visit == mine) {
                    if (seen != layout) {
                        seen = layout;
                        step = 0;
                    }
                    int delay = step < SETTLE.length ? SETTLE[step] - (step == 0 ? 0 : SETTLE[step - 1]) : (int)TICK_MS;
                    try {
                        synchronized (WAKE) {
                            if (visit != mine) return;
                            if (seen != layout) continue;
                            WAKE.wait(delay);
                        }
                    } catch (InterruptedException e) {
                        return;
                    }
                    if (visit != mine) return;
                    if (seen != layout) continue;
                    step++;
                    long now = System.currentTimeMillis();
                    final boolean poll = now < last || now - last >= TICK_MS;
                    if (poll) last = now;
                    post(new Runnable() {
                        public void run() {
                            if (visit != mine || !open()) return;
                            if (poll) again();
                            else alignRows();
                        }
                    });
                }
            }
        }, "cpvc-menu");
        t.setDaemon(true);
        t.start();
    }

    // Draws again only when a row changed: the list keeps its place and its focus.
    private static void again() {
        if (!open()) {
            return;
        }
        Mst2Menu.Row[] now = MENU.rows();
        boolean same = now.length == rows.length;
        for (int i = 0; same && i < now.length; i++) {
            same = now[i].text.equals(rows[i].text) && now[i].value.equals(rows[i].value) && now[i].on == rows[i].on
                && now[i].enabled == rows[i].enabled && now[i].id.equals(rows[i].id);
        }
        if (!same) {
            refresh();
        } else {
            alignRows();
        }
    }

    static void post(Runnable work) {
        Mst2ViewKit.post(dispatcher, TAG, work);
    }

    // ---- rows ----

    private static final class Count extends LocalListItemControl {
        private final List heard = new ArrayList();
        private int count;

        Count() {
            super(0);
        }

        public int getItemCount() {
            return this.count;
        }

        public void addListItemControlListener(ListItemControlListener listener) {
            super.addListItemControlListener(listener);
            this.heard.add(listener);
        }

        public void removeListItemControlListener(ListItemControlListener listener) {
            super.removeListItemControlListener(listener);
            this.heard.remove(listener);
        }

        // The list keeps its own copy of the count and takes a new one only from listChanged.
        void set(int n) {
            if (this.count == n) {
                return;
            }
            this.count = n;
            Object[] all = this.heard.toArray();
            for (int i = 0; i < all.length; i++) {
                ((ListItemControlListener)all[i]).listChanged(n);
            }
        }
    }

    private static final class Transfer implements ListItemTransfer {
        final ListItemTransfer stock;

        Transfer(ListItemTransfer stock) {
            this.stock = stock;
        }

        public boolean transferData(ListItemModel item, int i, int j) {
            boolean result = this.stock == null || this.stock.transferData(item, i, j);
            try {
                if (open() && list.getListItemTransfer() == this && ends(item, ROW)) {
                    draw(item, j);
                }
            } catch (Throwable t) {
                Mst2ViewKit.traceOnce(TAG, "row failed " + t);
            }
            return result;
        }
    }

    private static void draw(ListItemModel item, int index) {
        if (index < 0 || index >= rows.length) {
            return;
        }
        Mst2Menu.Row row = rows[index];
        INDEX.put(item, new Integer(index));
        boolean button = row.style >= Mst2Menu.GO;
        AbstractTextModel label = text(item, LABEL);
        AbstractTextModel value = text(item, VALUE);
        WidgetModel picture = local(item, PICTURE);
        DropDownButtonModel press = pressPart(item);
        boolean choice = row.style == Mst2Menu.CHOICE && row.enabled && choiceBox != null;
        if (press != null && choice && press.get_dropDownRef() != choiceBox) {
            keepRef(press);
            press.set_dropDownRef(choiceBox);
        }
        if (press != null && press.is_openDropDown() != choice) {
            keepOpen(press);
            press.set_openDropDown(choice);
        }
        keepText(label);
        keepText(value);
        write(label, row.text);
        Image tick = row.style == Mst2Menu.SWITCH && !row.missing ? (row.on ? tickOn : tickOff) : null;
        // Without the stock tick pictures the state stands there in words.
        String right = row.style == Mst2Menu.SWITCH && tick != null ? "" : row.value;
        write(value, right);
        show(value, right.length() > 0);
        show(local(item, BOX), button);
        picture(press, picture, tick);
        show(local(item, SLOT), tick != null || !row.missing && (row.style == Mst2Menu.GO || row.style == Mst2Menu.CHOICE));
        colour(label, row.locked());
        keepSelectable(item);
        item.set_selectable(row.selectable());
        listen(item);
        WAITING.put(item, new Integer(0));
        layoutRow(item, row);
        look();
    }

    // The stock moves the parts of a new row again after this: look once more right behind it, for all rows drawn together.
    private static void look() {
        if (lookSoon) {
            return;
        }
        lookSoon = true;
        final int mine = visit;
        boolean sent = Mst2ViewKit.post(dispatcher, TAG, new Runnable() {
            public void run() {
                lookSoon = false;
                if (visit != mine || !open()) {
                    return;
                }
                alignRows();
            }
        });
        if (!sent) {
            lookSoon = false;
        }
        synchronized (WAKE) {
            layout++;
            WAKE.notifyAll();
        }
    }

    // Recheck the visible clones only. Never rebuild a list or move focus here.
    private static void alignRows() {
        Object[] items = INDEX.keySet().toArray();
        for (int i = 0; i < items.length; i++) {
            ListItemModel item = (ListItemModel)items[i];
            Integer n = (Integer)INDEX.get(item);
            if (n != null && n.intValue() < rows.length) layoutRow(item, rows[n.intValue()]);
        }
    }

    private static void layoutRow(ListItemModel item, Mst2Menu.Row row) {
        AbstractTextModel label = text(item, LABEL);
        WidgetModel spare = local(item, SEPARATOR);
        WidgetModel arrow = local(item, PICTURE);
        final DropDownButtonModel press = pressPart(item);
        boolean locked = row.locked();
        boolean shut = locked && row.style >= Mst2Menu.GO;
        // First: the stock may paint the words itself when the button is shut.
        if (locked) lockValue(text(item, VALUE), true);
        if (press != null && press.is_enabled() == shut) {
            final boolean was = press.is_enabled();
            undo("enabled", press, new Runnable() {
                public void run() { press.set_enabled(was); }
            });
            press.set_enabled(!shut);
        }
        if (locked && label != null && white != null && label.get_colorForeground() != Color.GRAY) {
            label.set_colorForeground(Color.GRAY);
        }
        if (!locked) lockValue(text(item, VALUE), false);
        if (arrow instanceof StaticImageModel) {
            if (locked) dim(arrow);
            else restore("dim", arrow);
            if (row.style == Mst2Menu.SWITCH && !row.missing) {
                Image tick = row.on ? tickOn : tickOff;
                if (tick != null && ((StaticImageModel)arrow).get_image() != tick) picture(press, arrow, tick);
            }
        }
        Image icon = MENU.showsIcons() ? icon(row.icon) : null;
        if (!(spare instanceof StaticImageModel) || !(arrow instanceof StaticImageModel) || label == null
            || icon == null || stockPlace(label)[2] <= iconSize(item) + ICON_GAP) {
            if (spare != null && spare.is_visible()) show(spare, false);
            restore("place", label);
            restore("place", spare);
            WAITING.remove(item);
            return;
        }
        StaticImageModel p = (StaticImageModel)spare;
        keepPlace(label);
        keepPlace(p);
        int size = iconSize(item);
        int[] at = stockPlace(label);
        int shift = size + ICON_GAP;
        int wide = row.icon == WIDE_ICON ? WIDE_ICON_WIDTH : size;
        int x = at[0] + 6 - (wide - size) / 2, y = at[1] + (at[3] - size) / 2;
        boolean moved = label.get_x() != at[0] + shift || label.get_width() != at[2] - shift
            || p.get_x() != x || p.get_y() != y || p.get_width() != wide || p.get_height() != size;
        if (moved) {
            if (repairs < 8 && Mst2Log.debug()) {
                repairs++;
                Mst2ViewKit.trace(TAG, "row " + row.id + " text " + label.get_x() + " -> " + (at[0] + shift)
                    + " icon " + p.get_x() + " -> " + x + " colour " + p.get_color() + " -> " + ((StaticImageModel)arrow).get_color());
            }
            show(p, false);
            label.set_x(at[0] + shift);
            label.set_width(at[2] - shift);
            p.set_x(x);
            p.set_y(y);
            p.set_width(wide);
            p.set_height(size);
        }
        if (p.get_image() != icon) p.set_image(icon);
        tint(p, (StaticImageModel)arrow, locked ? 128 : 255);
        Integer looks = (Integer)WAITING.get(item);
        if (moved && looks != null && looks.intValue() < MAX_HIDDEN_LOOKS) {
            WAITING.put(item, new Integer(looks.intValue() + 1));
            return;
        }
        WAITING.remove(item);
        show(p, true);
    }

    private static void lockValue(final AbstractTextModel value, boolean locked) {
        if (value == null) {
            return;
        }
        if (!locked) {
            restore("colour", value);
            return;
        }
        final Color was = value.get_colorForeground();
        undo("colour", value, new Runnable() {
            public void run() {
                if (value.get_colorForeground() != was) value.set_colorForeground(was);
            }
        });
        if (was != Color.GRAY) value.set_colorForeground(Color.GRAY);
    }

    private static void dim(final WidgetModel arrow) {
        final int was = arrow.get_alpha();
        if (was != 128) {
            undo("dim", arrow, new Runnable() {
                public void run() {
                    if (arrow.get_alpha() != was) arrow.set_alpha(was);
                }
            });
            arrow.set_alpha(128);
        }
    }

    // The separator has its own dark tint even at full opacity.
    private static void tint(StaticImageModel p, StaticImageModel arrow, int alpha) {
        if (p.get_alpha() != alpha) p.set_alpha(alpha);
        if (p.get_blendMode() != arrow.get_blendMode()) p.set_blendMode(arrow.get_blendMode());
        if (p.get_color() != arrow.get_color()) p.set_color(arrow.get_color());
        if (p.get_blendColor() != arrow.get_blendColor()) p.set_blendColor(arrow.get_blendColor());
        if (p.is_colorEnabled() != arrow.is_colorEnabled()) p.set_colorEnabled(arrow.is_colorEnabled());
        if (p.get_gradient() != arrow.get_gradient()) p.set_gradient(arrow.get_gradient());
        if (p.get_gradientColors() != arrow.get_gradientColors()) p.set_gradientColors(arrow.get_gradientColors());
    }

    private static int iconSize(ListItemModel item) {
        WidgetModel slot = local(item, SLOT);
        int h = slot == null ? 34 : slot.get_height();
        return h < 16 || h > 60 ? 34 : h;
    }

    // The stock button puts the picture of its state into the slot on every touch: all its states carry the tick.
    private static void picture(final ButtonModel press, WidgetModel slot, Image tick) {
        if (!(slot instanceof StaticImageModel)) {
            return;
        }
        final StaticImageModel p = (StaticImageModel)slot;
        if (tick == null) {
            restore("states", press);
            restore("image", p);
            return;
        }
        final Image was = p.get_image();
        undo("image", p, new Runnable() {
            public void run() {
                p.set_image(was);
            }
        });
        if (press != null) {
            final Image[] states = press.get_imagesState();
            if (states != null && states.length > 0) {
                undo("states", press, new Runnable() {
                    public void run() {
                        press.set_imagesState(states);
                    }
                });
                if (states[0] != tick) {
                    Image[] all = new Image[states.length];
                    for (int i = 0; i < all.length; i++) {
                        all[i] = tick;
                    }
                    press.set_imagesState(all);
                }
            }
        }
        if (p.get_image() != tick) {
            p.set_image(tick);
        }
    }

    private static void colour(final AbstractTextModel label, boolean locked) {
        if (label == null || white == null) {
            return;
        }
        final Color was = white;
        undo("colour", label, new Runnable() {
            public void run() {
                label.set_colorForeground(was);
            }
        });
        Color want = locked ? Color.GRAY : white;
        if (label.get_colorForeground() != want) {
            label.set_colorForeground(want);
        }
    }

    private static Image icon(int id) {
        if (id <= 0) {
            return null;
        }
        Integer key = new Integer(id);
        Image image = (Image)ICONS.get(key);
        if (image == null) {
            image = new Image(new ScaleImage(id, new Insets(), ScaleImage.SCALEMODE_NOSCALE_CROP));
            ICONS.put(key, image);
        }
        return image;
    }

    // The off and on picture of a stock check box of this view.
    private static void ticks(ViewModel view) {
        for (int i = 0; tickOn == null && i < STOCK_ROWS.length; i += 2) {
            ButtonModel box = button(find(view, STOCK_ROWS[i]), 0);
            Image[] states = box == null ? null : box.get_imagesState();
            if (states != null && states.length >= 2 && states[0] != null && states[1] != null) {
                tickOff = states[0];
                tickOn = states[1];
            }
        }
    }

    // ---- title and back arrow ----

    private static void heads(ViewModel view) {
        List found = new ArrayList();
        Mst2ViewKit.collect(view, ".TextLabel", found);
        Mst2ViewKit.collect(view, ".SEAT_Label", found);
        for (int i = 0; i < found.size(); i++) {
            WidgetModel w = (WidgetModel)found.get(i);
            String name = w.getQualifiedName();
            if (!(w instanceof AbstractTextModel) || name.indexOf("headline") < 0 || name.indexOf("ButtonClose") >= 0) {
                continue;
            }
            final AbstractTextModel head = (AbstractTextModel)w;
            final String stock = head.get_text();
            HEADS.add(head);
            HEAD_TEXT.put(head, stock);
            keepText(head);
        }
    }

    private static void keepText(final AbstractTextModel w) {
        if (w == null || UNDO.containsKey(key("text", w))) {
            return;
        }
        final String stock = w.get_text();
        undo("text", w, new Runnable() {
            public void run() {
                write(w, stock);
            }
        });
    }

    private static void title(String page) {
        for (int i = 0; i < HEADS.size(); i++) {
            AbstractTextModel head = (AbstractTextModel)HEADS.get(i);
            write(head, page == null ? (String)HEAD_TEXT.get(head) : page);
        }
    }

    private static void hookBack(ViewModel view) {
        WidgetModel arrow = find(view, BACK_BUTTON);
        WidgetController c = arrow instanceof ButtonModel ? arrow.getController() : null;
        if (c != null) {
            c.removeOutEventListener(HEAD_BACK);
            c.addOutEventListener(HEAD_BACK);
            backController = c;
        }
    }

    // On a sub page the stock events of the arrow are off and a press goes one page back.
    private static boolean takeBack() {
        if (backController == null) {
            return false;
        }
        for (int i = 0; i < PRESS_EVENTS.length; i++) {
            int id = backController.getOutEventMapping(PRESS_EVENTS[i]);
            if (id != -1) {
                BACK_IDS[i] = id;
                backTaken = true;
                backController.setOutEventMapping(PRESS_EVENTS[i], -1);
            }
        }
        return backTaken;
    }

    private static void releaseBack() {
        if (backTaken && backController != null) {
            for (int i = 0; i < PRESS_EVENTS.length; i++) {
                if (BACK_IDS[i] != -1 && backController.getOutEventMapping(PRESS_EVENTS[i]) == -1) {
                    backController.setOutEventMapping(PRESS_EVENTS[i], BACK_IDS[i]);
                }
            }
        }
        for (int i = 0; i < BACK_IDS.length; i++) {
            BACK_IDS[i] = -1;
        }
        backTaken = false;
    }

    // One press fires more than one event: the stock gets its arrow back a moment later, or the same press would leave the view.
    private static void giveBackSoon() {
        if (!backTaken) {
            return;
        }
        final int mine = visit;
        Thread t = new Thread(new Runnable() {
            public void run() {
                try {
                    Thread.sleep(RELEASE_PAIR_MS);
                } catch (InterruptedException e) {
                }
                post(new Runnable() {
                    public void run() {
                        if (visit == mine && MENU.page() == Mst2Menu.HOME) {
                            releaseBack();
                        }
                    }
                });
            }
        }, "cpvc-menu-back");
        t.setDaemon(true);
        t.start();
    }

    // ---- events ----

    private static final class Events implements OutEventListener {
        private final ListItemModel row;

        private boolean pressed;
        private long released;

        void reset() {
            pressed = false;
            released = 0L;
        }

        // A new down edge always starts a tap, even on the same recycled widget.
        boolean accept(String name) {
            if ("pressed".equals(name) || "buttonPressed".equals(name)) {
                pressed = true;
                return false;
            }
            if (!"released".equals(name) && !"buttonReleased".equals(name)) return false;
            long now = System.currentTimeMillis();
            if (!pressed && now >= released && now - released < RELEASE_PAIR_MS) return false;
            pressed = false;
            released = now;
            return true;
        }

        Events(ListItemModel row) {
            this.row = row;
        }

        public void outHMIEventFired(String s) {
            event(this, s);
        }

        public void outListItemEventFired(String s, int i, int j, int k, int l, String s1, long i1) {
            event(this, s);
        }

        public void outIntegerEventFired(String s, int i) {
        }

        public void outBooleanEventFired(String s, boolean flag) {
        }

        public void outStringEventFired(String s, String s1) {
        }

        public void outPointEventFired(String s, int i, int j, int k, int l) {
        }

        public void outSpellerEventFired(String s, String s1, int i, int j, int k) {
        }
    }

    static void event(Events from, String s) {
        try {
            if (from == rootEvents) {
                if ("ViewEntered".equals(s) || "ViewReEntered".equals(s)) {
                    if (rootView != null && rootView == view()) entered();
                } else if ("ViewLeft".equals(s) && rootView == owner) {
                    left();
                }
                return;
            }
            if (!open() || busy || (from != HEAD_BACK && LISTENERS.get(from.row) != from)) return;
            if (from == HEAD_BACK && MENU.page() == Mst2Menu.HOME &&
                ("pressed".equals(s) || "buttonPressed".equals(s))) {
                releaseBack();
                return;
            }
            // The stock paints the texts of a row in the colour of its button on every touch.
            if (from.row != null) look();
            if (!from.accept(s)) return;
            busy = true;
            try {
                activate(from);
            } finally {
                from.released = System.currentTimeMillis();
                busy = false;
            }
        } catch (Throwable t) {
            Mst2Log.quiet(TAG, "event failed " + t);
        }
    }

    private static void activate(Events from) {
        if (from == HEAD_BACK) {
            if (!backTaken || !MENU.back()) {
                return;
            }
        } else {
            Integer value = (Integer)CHOICE_INDEX.get(from.row);
            if (value != null) {
                MENU.pick(value.intValue());
                CHOICES.refresh();
                refresh();
                return;
            }
            Integer index = (Integer)INDEX.get(from.row);
            if (index == null || index.intValue() >= rows.length || !rows[index.intValue()].selectable()) {
                return;
            }
            // The stock opens its list on this row: a redraw now would close it again.
            if (rows[index.intValue()].style == Mst2Menu.CHOICE && MENU.dropDown()) {
                CHOICES.refresh();
                return;
            }
            MENU.tap(rows[index.intValue()]);
        }
        refresh();
    }

    private static void listen(ListItemModel item) {
        Events events = (Events)LISTENERS.get(item);
        if (events == null) {
            events = new Events(item);
            LISTENERS.put(item, events);
        }
        attach(item, events, 0);
    }

    private static void attach(final WidgetModel w, Events events, int depth) {
        if (w == null || depth > 3) {
            return;
        }
        if (!w.is_enabled() && !(w instanceof DropDownButtonModel)) {
            undo("enabled", w, new Runnable() {
                public void run() {
                    w.set_enabled(false);
                }
            });
            w.set_enabled(true);
        }
        final WidgetController c = w.getController();
        if (c != null) {
            final Events mine = events;
            c.removeOutEventListener(events);
            c.addOutEventListener(events);
            undo("listener", w, new Runnable() {
                public void run() {
                    c.removeOutEventListener(mine);
                }
            });
        }
        WidgetModel[] children = w instanceof ContainerModel ? ((ContainerModel)w).getChildren() : null;
        for (int i = 0; children != null && i < children.length; i++) {
            attach(children[i], events, depth + 1);
        }
    }

    // ---- stock values ----

    private static String key(String what, Object widget) {
        return what + "@" + System.identityHashCode(widget);
    }

    // The first value counts: it is the stock one.
    private static void undo(String what, Object widget, Runnable back) {
        String key = key(what, widget);
        if (!UNDO.containsKey(key)) {
            UNDO.put(key, back);
            UNDO_ORDER.add(key);
        }
    }

    private static void restore(String what, Object widget) {
        Runnable back = widget == null ? null : (Runnable)UNDO.get(key(what, widget));
        if (back != null) {
            back.run();
        }
    }

    private static void show(final WidgetModel w, boolean flag) {
        if (w == null || w.is_visible() == flag) {
            return;
        }
        final boolean was = w.is_visible();
        undo("visible", w, new Runnable() {
            public void run() {
                w.set_visible(was);
            }
        });
        w.set_visible(flag);
    }

    // The list takes a template only while its master is visible; the clones carry their own flag.
    private static void visible(WidgetModel row, boolean flag) {
        show(row, flag);
        List clones = row instanceof ListItemModel ? ((ListItemModel)row).getItemClones() : null;
        for (int i = 0; clones != null && i < clones.size(); i++) {
            if (clones.get(i) instanceof WidgetModel) {
                show((WidgetModel)clones.get(i), flag);
            }
        }
    }

    private static final class Place implements Runnable {
        final WidgetModel w;
        final int[] at;
        final Image image;
        final int alpha;
        final int blend;
        final Color color;
        final Color blendColor;
        final boolean colored;
        final Gradient gradient;
        final Color[] gradients;

        Place(WidgetModel w) {
            this.w = w;
            this.at = new int[]{w.get_x(), w.get_y(), w.get_width(), w.get_height()};
            this.image = w instanceof StaticImageModel ? ((StaticImageModel)w).get_image() : null;
            this.alpha = w.get_alpha();
            StaticImageModel p = w instanceof StaticImageModel ? (StaticImageModel)w : null;
            this.blend = p == null ? 0 : p.get_blendMode();
            this.color = p == null ? null : p.get_color();
            this.blendColor = p == null ? null : p.get_blendColor();
            this.colored = p != null && p.is_colorEnabled();
            this.gradient = p == null ? null : p.get_gradient();
            this.gradients = p == null ? null : p.get_gradientColors();
        }

        public void run() {
            if (this.w.get_x() != this.at[0]) this.w.set_x(this.at[0]);
            if (this.w.get_y() != this.at[1]) this.w.set_y(this.at[1]);
            if (this.w.get_width() != this.at[2]) this.w.set_width(this.at[2]);
            if (this.w.get_height() != this.at[3]) this.w.set_height(this.at[3]);
            if (this.w instanceof StaticImageModel) {
                StaticImageModel p = (StaticImageModel)this.w;
                if (p.get_image() != this.image) p.set_image(this.image);
                if (p.get_alpha() != this.alpha) p.set_alpha(this.alpha);
                if (p.get_blendMode() != this.blend) p.set_blendMode(this.blend);
                if (p.get_color() != this.color) p.set_color(this.color);
                if (p.get_blendColor() != this.blendColor) p.set_blendColor(this.blendColor);
                if (p.is_colorEnabled() != this.colored) p.set_colorEnabled(this.colored);
                if (p.get_gradient() != this.gradient) p.set_gradient(this.gradient);
                if (p.get_gradientColors() != this.gradients) p.set_gradientColors(this.gradients);
            }
        }
    }

    private static void keepPlace(WidgetModel w) {
        if (!UNDO.containsKey(key("place", w))) {
            undo("place", w, new Place(w));
        }
    }

    private static int[] stockPlace(WidgetModel w) {
        Object kept = UNDO.get(key("place", w));
        return kept != null ? ((Place)kept).at : new int[]{w.get_x(), w.get_y(), w.get_width(), w.get_height()};
    }

    private static void keepOpen(final DropDownButtonModel press) {
        final boolean was = press.is_openDropDown();
        undo("open", press, new Runnable() {
            public void run() {
                press.set_openDropDown(was);
            }
        });
    }

    private static void keepRef(final DropDownButtonModel press) {
        final DropDownModel was = press.get_dropDownRef();
        undo("ref", press, new Runnable() {
            public void run() {
                press.set_dropDownRef(was);
            }
        });
    }

    // ---- list of values ----

    private static boolean ownChoice(ViewModel view) {
        WidgetModel box = find(view, CHOICE_BOX);
        WidgetModel entries = find(view, CHOICE_BOX + ".WidgetList");
        WidgetModel entry = find(view, CHOICE_ITEM);
        if (!(box instanceof DropDownModel) || !(entries instanceof TemplateListModel) || !(entry instanceof ListItemModel)) {
            Mst2ViewKit.traceOnce(TAG, "no list of values, a tap takes the next one");
            return false;
        }
        final ListItemModel item = (ListItemModel)entry;
        final TemplateListModel l = (TemplateListModel)entries;
        final ListItemControl stockControl = item.getListItemControl();
        final ListItemTransfer stockTransfer = l.getListItemTransfer();
        final int limit = item.get_limitation();
        undo("control", item, new Runnable() {
            public void run() {
                item.setListItemControl(stockControl);
                item.set_limitation(limit);
                l.setListItemTransfer(stockTransfer);
            }
        });
        if (limit >= 0) {
            item.set_limitation(-1);
        }
        CHOICES.count = Mst2Menu.SCALES.length;
        item.setListItemControl(CHOICES);
        l.setListItemTransfer(new ListItemTransfer() {
            public boolean transferData(ListItemModel clone, int i, int j) {
                boolean result = true;
                try {
                    // The stock knows two entries and fails for every further one.
                    if (stockTransfer != null) result = stockTransfer.transferData(clone, i, j);
                } catch (RuntimeException ignored) {
                }
                try {
                    if (open() && l.getListItemTransfer() == this && ends(clone, CHOICE_ITEM)) {
                        drawChoice(clone, j);
                    }
                } catch (Throwable t) {
                    Mst2ViewKit.traceOnce(TAG, "value failed " + t);
                }
                return result;
            }
        });
        mute(item);
        List clones = item.getItemClones();
        for (int i = 0; clones != null && i < clones.size(); i++) {
            if (clones.get(i) instanceof ListItemModel) {
                mute((ListItemModel)clones.get(i));
            }
        }
        choiceBox = (DropDownModel)box;
        return true;
    }

    // The stock event of an entry would change the connection type: off while the entry is ours.
    private static void mute(ListItemModel item) {
        final WidgetController c = item.getController();
        final int id = c == null ? -1 : c.getOutEventMapping("buttonReleased");
        if (id == -1) {
            return;
        }
        undo("event", c, new Runnable() {
            public void run() {
                c.setOutEventMapping("buttonReleased", id);
            }
        });
        c.setOutEventMapping("buttonReleased", -1);
    }

    private static void drawChoice(final ListItemModel item, int index) {
        if (index < 0 || index >= Mst2Menu.SCALES.length) {
            return;
        }
        mute(item);
        CHOICE_INDEX.put(item, new Integer(index));
        List found = new ArrayList();
        Mst2ViewKit.collect(item, "", found);
        for (int i = 0; i < found.size(); i++) {
            if (found.get(i) instanceof AbstractTextModel) {
                keepText((AbstractTextModel)found.get(i));
                write((AbstractTextModel)found.get(i), Mst2Menu.SCALES[index] + " %");
                break;
            }
        }
        final int was = item.get_activatedIndex();
        undo("mark", item, new Runnable() {
            public void run() {
                item.set_activatedIndex(was);
            }
        });
        if (was != MENU.step()) {
            item.set_activatedIndex(MENU.step());
        }
        listen(item);
    }

    private static void keepSelectable(final ListItemModel item) {
        final boolean was = item.is_selectable();
        undo("selectable", item, new Runnable() {
            public void run() {
                item.set_selectable(was);
            }
        });
    }

    // ---- widgets ----

    private static boolean ends(WidgetModel w, String suffix) {
        String name = w == null ? null : w.getQualifiedName();
        return name != null && name.endsWith(suffix);
    }

    private static WidgetModel find(WidgetModel root, String suffix) {
        if (root == null) {
            return null;
        }
        List found = new ArrayList();
        Mst2ViewKit.collect(root, suffix, found);
        return found.isEmpty() ? null : (WidgetModel)found.get(0);
    }

    private static WidgetModel local(WidgetModel row, String suffix) {
        return find(row, suffix);
    }

    private static AbstractTextModel text(WidgetModel row, String suffix) {
        WidgetModel w = find(row, suffix);
        return w instanceof AbstractTextModel ? (AbstractTextModel)w : null;
    }

    private static void write(AbstractTextModel w, String s) {
        if (w != null && s != null && !s.equals(w.get_text())) {
            w.set_text(s);
        }
    }

    private static DropDownButtonModel pressPart(WidgetModel w) {
        ButtonModel b = button(w, 0);
        return b instanceof DropDownButtonModel ? (DropDownButtonModel)b : null;
    }

    private static ButtonModel button(WidgetModel w, int depth) {
        if (w instanceof ButtonModel) {
            return (ButtonModel)w;
        }
        WidgetModel[] children = w instanceof ContainerModel && depth < 6 ? ((ContainerModel)w).getChildren() : null;
        for (int i = 0; children != null && i < children.length; i++) {
            ButtonModel b = button(children[i], depth + 1);
            if (b != null) {
                return b;
            }
        }
        return null;
    }

    // ---- the unit behind the menu ----

    private static final class Unit implements Mst2Menu.Env {
        public long now() {
            return System.currentTimeMillis();
        }

        public String language() {
            try {
                return ServiceManagerCommon.configurationManager.getCurrentGuiLanguage();
            } catch (Throwable t) {
                return null;
            }
        }

        public boolean on(String key) {
            return Mst2Config.on(key);
        }

        public String value(String key) {
            return Mst2Config.get(key);
        }

        public void set(String key, String value) {
            Mst2Config.set(key, value);
            applied();
        }

        public void reset() {
            Mst2Config.reset();
            applied();
        }

        // Off the HMI thread: the cluster functions answer on their own time.
        private void applied() {
            Thread t = new Thread(new Runnable() {
                public void run() {
                    try {
                        Mst2NowPlayingBridge.settingsChanged();
                    } catch (Throwable ignored) {
                    }
                }
            }, "cpvc-menu-apply");
            t.setDaemon(true);
            t.start();
        }

        public boolean saveFailed() {
            return Mst2Config.saveFailed();
        }

        public String unit(String key) {
            return Mst2Unit.get(key);
        }

        public boolean connected() {
            try {
                ASLPhoneData phone = ASLPhoneData.getInstance();
                return phone != null && phone.carPlayConnected;
            } catch (Throwable t) {
                return false;
            }
        }

        public String resolution() {
            return Mst2DisplayScale.lastResolution();
        }

        public String zoom() {
            return Mst2DisplayScale.lastZoom();
        }

        public boolean debug() {
            return Mst2Log.debug();
        }

        public void setDebug(boolean on) {
            if (!Mst2Log.setDebug(on)) {
                Mst2Log.quiet(TAG, "debug marker not changed");
            }
        }

        public String colorNow() {
            return Mst2CoverColorBridge.carColor();
        }

        public String colorSaved() {
            return Mst2CoverColorBridge.savedColor();
        }

        public boolean coverColor() {
            return Mst2CoverColorBridge.showsCoverColor();
        }

        public String saveColor() {
            return Mst2CoverColorBridge.adoptCarColor();
        }

        public void collectLogs() {
            Mst2MenuLogs.start(LOG_LIMIT_MS, new Mst2MenuLogs.Done() {
                public void done(final int result) {
                    post(new Runnable() {
                        public void run() {
                            MENU.logsDone(result);
                            refresh();
                        }
                    });
                }
            });
        }
    }

    static {
        for (int i = 0; i < BACK_IDS.length; i++) {
            BACK_IDS[i] = -1;
        }
    }
}
