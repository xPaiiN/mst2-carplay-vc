/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.bridge;

import de.vw.mib.app.framework.AppDefinition;
import de.vw.mib.datapool.AppAdapterListItemControlManager;
import de.vw.mib.event.dispatcher.ViewEventDispatcher;
import de.vw.mib.view.internal.ViewHandlerAppServices;
import de.vw.mib.widgets.controller.WidgetController;
import de.vw.mib.widgets.event.OutEventListener;
import de.vw.mib.widgets.models.AbstractTextModel;
import de.vw.mib.widgets.models.ContainerModel;
import de.vw.mib.widgets.models.ViewModel;
import de.vw.mib.widgets.models.WidgetModel;
import java.io.File;
import java.io.FileInputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/*
 * Shared helpers for hooks in stock app views: a services wrapper that reports the app's event dispatcher and every
 * view init, widget search by name, text changes, work on the HMI thread, switch files and one debug log.
 * Nothing here throws; every hook swallows its errors so a stock view never fails because of us.
 */
public final class Mst2ViewKit {
    public static final String LOG = Mst2Log.SHM_DIR + "/cpvc-viewhooks.log";
    static final long LOG_CAP = 262144L;
    static final int MAX_DEPTH = 32;
    static final int MAX_WIDGETS = 4000;
    private static final Set TRACED = new HashSet();

    private Mst2ViewKit() {
    }

    /* Called during the init of every view of one app (the stock views ask for the dispatcher there). */
    public interface InitListener {
        void onViewInit(ViewEventDispatcher dispatcher);
    }

    public static ViewHandlerAppServices wrap(ViewHandlerAppServices services, InitListener listener) {
        if (services == null || listener == null) {
            return services;
        }
        return new Services(services, listener);
    }

    static final class Services implements ViewHandlerAppServices {
        private final ViewHandlerAppServices delegate;
        private final InitListener listener;

        Services(ViewHandlerAppServices delegate, InitListener listener) {
            this.delegate = delegate;
            this.listener = listener;
        }

        public AppDefinition getAppDefinition() {
            return this.delegate.getAppDefinition();
        }

        public AppAdapterListItemControlManager getAppAdapterListItemControlManager() {
            return this.delegate.getAppAdapterListItemControlManager();
        }

        public ViewEventDispatcher getViewEventDispatcher() {
            ViewEventDispatcher dispatcher = this.delegate.getViewEventDispatcher();
            try {
                this.listener.onViewInit(dispatcher);
            } catch (Throwable t) {
                trace("kit", "init listener failed " + t);
            }
            return dispatcher;
        }
    }

    /* Queues work on the HMI thread; without a dispatcher nothing runs. */
    public static boolean post(ViewEventDispatcher dispatcher, final String tag, final Runnable work) {
        if (dispatcher == null || work == null) {
            return false;
        }
        try {
            dispatcher.invoke(new Runnable() {
                public void run() {
                    try {
                        work.run();
                    } catch (Throwable t) {
                        trace(tag, "posted work failed " + t);
                    }
                }
            });
            return true;
        } catch (Throwable t) {
            trace(tag, "post failed " + t);
            return false;
        }
    }

    /* Adds the listener to the controller of the view root (stock deInit drops all listeners; add again on init). */
    public static boolean listenRoot(ViewModel view, OutEventListener listener) {
        try {
            WidgetController controller = view == null ? null : view.getController();
            if (controller == null) {
                return false;
            }
            controller.addOutEventListener(listener);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /* All widgets below root whose qualified name ends with suffix (depth and count capped). */
    public static void collect(WidgetModel root, String suffix, List out) {
        int[] visited = new int[1];
        collect(root, suffix, out, 0, visited);
    }

    private static void collect(WidgetModel widget, String suffix, List out, int depth, int[] visited) {
        if (widget == null || depth > MAX_DEPTH || visited[0] >= MAX_WIDGETS) {
            return;
        }
        visited[0]++;
        String name = widget.getQualifiedName();
        if (name != null && name.endsWith(suffix) && !out.contains(widget)) {
            out.add(widget);
        }
        if (widget instanceof ContainerModel) {
            WidgetModel[] children = ((ContainerModel)widget).getChildren();
            for (int i = 0; children != null && i < children.length; i++) {
                collect(children[i], suffix, out, depth + 1, visited);
            }
        }
    }

    /* First text widget below root (or root itself) whose qualified name ends with suffix. */
    public static AbstractTextModel findText(WidgetModel root, String suffix) {
        List found = new java.util.ArrayList();
        collect(root, suffix, found);
        for (int i = 0; i < found.size(); i++) {
            if (found.get(i) instanceof AbstractTextModel) {
                return (AbstractTextModel)found.get(i);
            }
        }
        return null;
    }

    public static boolean setText(AbstractTextModel text, String value) {
        if (text == null || value == null) {
            return false;
        }
        String now = text.get_text();
        if (value.equals(now)) {
            return false;
        }
        text.set_text(value);
        return true;
    }

    /* Function switched off in the settings file; name is its key ("section.key"). */
    public static boolean off(String name) {
        try {
            return !Mst2Config.on(name);
        } catch (Throwable t) {
            return true;
        }
    }

    /* One read of up to max bytes (also used for PPS objects, which hand out their state in one read). */
    public static String read(String path, int max) {
        FileInputStream in = null;
        try {
            File file = new File(path);
            if (!file.exists()) {
                return null;
            }
            in = new FileInputStream(file);
            byte[] buf = new byte[max];
            int n = in.read(buf);
            return n > 0 ? new String(buf, 0, n, "UTF-8") : "";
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

    public static void trace(String tag, String line) {
        if (!Mst2Log.debug()) {
            return;
        }
        Mst2Log.append(LOG, System.currentTimeMillis() + " " + tag + " " + line, LOG_CAP);
    }

    /* Each distinct line once per boot (at most 512 lines). */
    public static void traceOnce(String tag, String line) {
        synchronized (TRACED) {
            if (TRACED.size() > 512 || !TRACED.add(tag + " " + line)) {
                return;
            }
        }
        trace(tag, line);
    }

    /* Listener base: only HMI events are of interest; a failing hook never reaches the stock event loop. */
    public abstract static class RootEvents implements OutEventListener {
        public final void outHMIEventFired(String s) {
            try {
                onHmiEvent(s);
            } catch (Throwable t) {
                trace("kit", "event failed " + s + " " + t);
            }
        }

        protected abstract void onHmiEvent(String s);

        public void outIntegerEventFired(String s, int i) {
        }

        public void outBooleanEventFired(String s, boolean flag) {
        }

        public void outStringEventFired(String s, String s1) {
        }

        public void outPointEventFired(String s, int i, int j, int k, int l) {
        }

        public void outListItemEventFired(String s, int i, int j, int k, int l, String s1, long i1) {
        }

        public void outSpellerEventFired(String s, String s1, int i, int j, int k) {
        }
    }
}
