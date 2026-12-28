/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package generated.de.vw.mib.smartphoneintegration.view.internal;

import com.mst2.carplay.bridge.Mst2HookedFactory;
import com.mst2.carplay.menu.Mst2MenuHook;
import de.vw.mib.perf.service.PerfService;
import de.vw.mib.skin.SkinClassLoader;
import de.vw.mib.util.StringBuilder;
import de.vw.mib.view.internal.LocalViewHandlerFactory;
import de.vw.mib.view.internal.ViewHandlerAppServices;
import de.vw.mib.view.internal.ViewHandlerServices;
import de.vw.mib.viewmanager.internal.ViewHandler;
import java.util.Set;

// Stock view list of this app, wrapped so that our hook hears about new views. Generated.
public class LocalViewHandlerFactoryImpl extends Mst2HookedFactory {
    public LocalViewHandlerFactoryImpl(SkinClassLoader skin, PerfService perf, ViewHandlerServices services,
                                       ViewHandlerAppServices app) {
        super(new Stock(skin, perf, services, hook(app)));
    }

    private static ViewHandlerAppServices hook(ViewHandlerAppServices app) {
        try {
            ViewHandlerAppServices wrapped = Mst2MenuHook.wrap(app);
            return wrapped == null ? app : wrapped;
        } catch (Throwable ignored) {
            return app;
        }
    }

    protected void viewCreated(String name, ViewHandler handler) {
        Mst2MenuHook.viewCreated(name, handler);
    }

    static final class Stock extends LocalViewHandlerFactory {
        private final Set shared;
        private final Set popups;
        private final StringBuilder local = newBuffer("generated.de.vw.mib.smartphoneintegration.view.internal.");
        private final StringBuilder global = newBuffer("generated.de.vw.mib.global.view.internal.");

        Stock(SkinClassLoader skin, PerfService perf, ViewHandlerServices services, ViewHandlerAppServices app) {
            super(skin, perf, services, app);
            this.shared = setOf(new String[]{
                "Gde", "Gdna", "Gdnas", "Psgpb"
            });
            this.popups = setOf(new String[]{
                "Psaid_B535", "Pscnvc1", "Pscnvc2", "Psccdcd", "Pscedt", "Pscnad", "Psicf", "Psid",
                "Psins", "Psincdc", "Psisc", "Psgpb"
            });
        }

        protected boolean isAppPopup(String s) {
            return this.popups.contains(s);
        }

        protected String getQualifiedClassName(String s) {
            return buildQualifiedClassName(this.shared.contains(s) ? this.global : this.local, s);
        }

        public String getPopupBackgroundViewHandler() {
            return "Psgpb";
        }
    }
}
