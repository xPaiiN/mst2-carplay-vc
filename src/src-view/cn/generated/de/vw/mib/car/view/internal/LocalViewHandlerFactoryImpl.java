/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package generated.de.vw.mib.car.view.internal;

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
        private final StringBuilder local = newBuffer("generated.de.vw.mib.car.view.internal.");
        private final StringBuilder global = newBuffer("generated.de.vw.mib.global.view.internal.");

        Stock(SkinClassLoader skin, PerfService perf, ViewHandlerServices services, ViewHandlerAppServices app) {
            super(skin, perf, services, app);
            this.shared = setOf(new String[]{
                "Cpd", "Cpm", "Cptp", "Cpts", "Gde", "Gdna", "Psgpb", "Scdac",
                "Ssd_A1E6", "Sst_1067", "Sst_B44A", "Sstd", "Ssu"
            });
            this.popups = setOf(new String[]{
                "Pccecpda", "Pccecpdo", "Pccftrc", "Pccse", "Pccsfsr", "Pccsmrl", "Pccsmrt_F21E", "Pccsmrt_A41D",
                "Pccsoud", "Pccsoude", "Pccspc", "Pccspec", "Pccspka", "Pccspm", "Pccspo", "Pccspr_1EA9",
                "Pccspr_DC5F", "Pccsps", "Pcfsr", "Picde_F968", "Picde_C8F6", "Picdk", "Picds_0936", "Picds_C308",
                "Picdt", "Picdu", "Picecp", "Picecpdc", "Picecpml", "Picects", "Picec", "Piceda",
                "Piceew", "Piceh", "Picftrh", "Pichme", "Picpf", "Picsouds", "Picspecw", "Picspke",
                "Picspkp", "Picspks", "Picspkw", "Picsprw_CDC7", "Picsprw_D380", "Picstre", "Picstrs", "Picscs_08BD",
                "Picscsr", "Picvf", "Pifbs_A7B9", "Pifbs_6CD2", "Pmca_9E87", "Pmcaei", "Pmcbv", "Pmceh",
                "Pmcehi", "Pmcf", "Pmchei", "Pmcmo", "Pmco", "Pmcrn", "Pmcsd_8058", "Pmcsn",
                "Pmdm", "Pmfm", "Pmfsp7", "Pmfspx", "Pmfso", "Psgpb"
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
