/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package com.mst2.carplay.bridge;

import de.vw.mib.viewmanager.internal.PopupViewHandler;
import de.vw.mib.viewmanager.internal.ViewHandler;
import de.vw.mib.viewmanager.internal.ViewHandlerFactory;

// Passes everything to the stock factory of one app and reports the views it made. A failing hook never reaches the stock.
public abstract class Mst2HookedFactory implements ViewHandlerFactory {
    private final ViewHandlerFactory stock;

    protected Mst2HookedFactory(ViewHandlerFactory stock) {
        this.stock = stock;
    }

    protected abstract void viewCreated(String name, ViewHandler handler);

    public final ViewHandler createViewHandler(String s) {
        ViewHandler handler = this.stock.createViewHandler(s);
        if (handler != null) {
            try {
                viewCreated(s, handler);
            } catch (Throwable ignored) {
            }
        }
        return handler;
    }

    public final PopupViewHandler createPopupViewHandler(String s) {
        return this.stock.createPopupViewHandler(s);
    }

    public final String[] getFastAccessibleViewHandler() {
        return this.stock.getFastAccessibleViewHandler();
    }

    public final String[] getFastAccessiblePopupViewHandler() {
        return this.stock.getFastAccessiblePopupViewHandler();
    }

    public final String getDarkFaderIndicatorViewHandler() {
        return this.stock.getDarkFaderIndicatorViewHandler();
    }

    public final String getPopupBackgroundViewHandler() {
        return this.stock.getPopupBackgroundViewHandler();
    }
}
