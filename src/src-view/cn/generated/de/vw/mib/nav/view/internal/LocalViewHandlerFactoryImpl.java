/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package generated.de.vw.mib.nav.view.internal;

import com.mst2.carplay.bridge.Mst2HookedFactory;
import com.mst2.carplay.bridge.Mst2MapAudio;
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
            ViewHandlerAppServices wrapped = Mst2MapAudio.wrap(app);
            return wrapped == null ? app : wrapped;
        } catch (Throwable ignored) {
            return app;
        }
    }

    protected void viewCreated(String name, ViewHandler handler) {
        Mst2MapAudio.viewCreated(name, handler);
    }

    static final class Stock extends LocalViewHandlerFactory {
        private final Set shared;
        private final Set popups;
        private final StringBuilder local = newBuffer("generated.de.vw.mib.nav.view.internal.");
        private final StringBuilder global = newBuffer("generated.de.vw.mib.global.view.internal.");

        Stock(SkinClassLoader skin, PerfService perf, ViewHandlerServices services, ViewHandlerAppServices app) {
            super(skin, perf, services, app);
            this.shared = setOf(new String[]{
                "Cws", "Gde", "Gdna", "Psgpb", "Scdac", "Wcc", "Wccs_974F", "Wccs_259D",
                "Wcid", "Wcnw", "Wcns", "Wcnsa", "Wcscm", "Wcsi", "Wcsep", "Wcw",
                "Wcwhl", "Wocnaa", "Wocnip", "Wocnipwf", "Wocnis", "Wocnisu", "Wocnp", "Wocnpoa",
                "Wocnui", "Wof", "Wosll", "Wos"
            });
            this.popups = setOf(new String[]{
                "Pancre", "Pcncrq", "Pcncad", "Pcnnipha", "Pcnrrg", "Pcnsgq", "Pghsm", "Pgnri",
                "Pgnria", "Pgnriaw", "Pincaph", "Pincnah", "Pincnahme", "Pincnanc", "Pinnasare", "Pinnasnhh",
                "Pinodie", "Pinodif", "Pinodina", "Pinodip", "Pinodis", "Pinpose", "Pinpse", "Pinsde",
                "Pinsf", "Pncasl", "Pndmdd", "Pndmscc", "Pndmsce", "Pndmscf", "Pndmsnq", "Pndmsqmf",
                "Pnhs", "Pnndsl", "Pnniphf", "Pnoemdc", "Pnoemdh", "Pnoie", "Pnoip", "Pnoir",
                "Pnomsd", "Pnospc", "Pnosdq", "Pnrwd", "Pnrwh", "Pntbc", "Pntdre", "Pntfw",
                "Pntfwc", "Pntfwcp", "Pntfwl", "Pntfwlp", "Pntfwp", "Pntrd1", "Pntrd2", "Pntrd3",
                "Pntxu", "Pntwfna", "Pntmhc", "Pntmhlaf", "Pntmhls", "Pntmhmd", "Pntmhmn", "Pntmhmsc",
                "Pntmhms", "Pntmhsc", "Pntmhsm", "Pntlu", "Pnw", "Pnwi", "Ppncr", "Psgpb",
                "Ptndmdtf", "Ptmmae", "Ptmmlw", "Ptmmrh", "Ptmmre"
            });
        }

        protected boolean isAppPopup(String s) {
            return this.popups.contains(s);
        }

        protected String getQualifiedClassName(String s) {
            return buildQualifiedClassName(this.shared.contains(s) ? this.global : this.local, s);
        }

        public String[] getFastAccessibleViewHandler() {
            return new String[]{"Nmg", "Nmn"};
        }

        public String getPopupBackgroundViewHandler() {
            return "Psgpb";
        }
    }
}
