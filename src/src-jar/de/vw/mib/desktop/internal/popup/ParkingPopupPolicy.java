/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package de.vw.mib.desktop.internal.popup;

import de.vw.mib.desktop.internal.common.ServiceManager;
import de.vw.mib.viewmanager.internal.ViewHandler;
import de.vw.mib.viewmanager.internal.popup.PopupInformationTable;
import de.vw.mib.widgets.models.PopupViewModel;

// Two answers of the stock popup manager for the small parking view: CarPlay behind it stays visible and usable.
// Every other popup and the switched off state give the stock answer.
public final class ParkingPopupPolicy {
    private static final String MINI_OPS = "PO_MISC_CAR_MINI_OPS";
    private static int lastBackground = -1;
    private static int lastRestriction = -1;

    private ParkingPopupPolicy() {}

    // Switched on in the menu and CarPlay is the main screen.
    private static boolean carPlayVisible() {
        if (!com.mst2.carplay.bridge.Mst2Config.on("hu.park_view")) return false;
        if (ServiceManager.desktopManager == null) return false;
        ViewHandler main = ServiceManager.desktopManager.getCurrentViewHandler();
        return main != null && "CARPLAY_MAIN".equals(main.getName())
            && main.getView() != null && main.getView().is_visible();
    }

    // Does the popup hide what is behind it?
    public static boolean hasInvisibleInactiveArea(
        PopupInformationTable table, int popupId, PopupEntry entry
    ) {
        boolean stock = table.hasInvisibleInactiveArea(popupId);
        boolean mini = false;
        boolean keep = false;
        try {
            mini = entry != null && entry.getViewHandler() != null
                && "Pmcmo".equals(entry.getViewHandler().getShortViewHandlerName());
            keep = mini
                && entry.isAvailableAndVisible()
                && !entry.isLeaveAnimationRunning()
                && MINI_OPS.equals(entry.getViewHandlerName())
                && entry.getViewHandler().getView() != null
                && MINI_OPS.equals(entry.getViewHandler().getView().get_name())
                && carPlayVisible();
        } catch (Throwable ignored) {
            keep = false;
        }
        if (mini) trace(0, keep);
        return stock || keep;
    }

    // 1 locks the screen behind the popup, 0 leaves it usable.
    public static int getRestrictionMode(PopupViewModel popup) {
        int stock = popup.get_restrictionMode();
        boolean mini = false;
        boolean keep = false;
        try {
            mini = MINI_OPS.equals(popup.get_name());
            keep = stock == 1 && mini
                && popup.is_visible() && carPlayVisible();
        } catch (Throwable ignored) {
            keep = false;
        }
        if (mini) trace(1, keep);
        return keep ? 0 : stock;
    }

    private static String mainName() {
        try {
            ViewHandler main = ServiceManager.desktopManager.getCurrentViewHandler();
            return main == null ? "none" : main.getName();
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    // One debug line per change, not per call.
    private static synchronized void trace(int lane, boolean keep) {
        int value = keep ? 1 : 0;
        if (lane == 0) {
            if (value == lastBackground) return;
            lastBackground = value;
        } else {
            if (value == lastRestriction) return;
            lastRestriction = value;
        }
        try {
            if (!com.mst2.carplay.bridge.Mst2Log.debug()) return;
            com.mst2.carplay.bridge.Mst2Log.append(
                com.mst2.carplay.bridge.Mst2Log.ramFile("cpvc-screen.log"),
                System.currentTimeMillis() + " pdc-popup " + (lane == 0 ? "background" : "restriction")
                    + " keep-carplay=" + value + " main=" + mainName(), 65536L);
        } catch (Throwable ignored) {
        }
    }
}
