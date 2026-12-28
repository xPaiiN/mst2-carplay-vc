/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package de.vw.mib.bap.mqbab2.telephone.functions.carplay;

import de.vw.mib.bap.datatypes.BAPEntity;
import de.vw.mib.bap.functions.BAPFunctionListener;
import de.vw.mib.bap.functions.Property;
import de.vw.mib.bap.functions.PropertyListener;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStage;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStageInitializer;
import de.vw.mib.bap.mqbab2.common.api.stages.Function;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.MicroMuteOnOff_SetGet;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.MicroMuteOnOff_Status;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;

// Mute button of the cluster: keeps the state and asks the phone library to mute the call.
public final class CpvcMicroMuteOnOff
extends Function
implements Property,
ASLTelephoneConstants {

    private static boolean muteOn = false;

    /** Live stage instance, so the static idle clear can publish through the normal property path. */
    private static volatile CpvcMicroMuteOnOff live = null;

    /** Clears mute in memory and in the marker file when the call goes idle. Called from CpvcCallState. */
    static void clearMuteOnIdle() {
        muteOn = false;
        CpvcTelMarker.write(CpvcTelMarker.MUTE, "0");
        CpvcMicroMuteOnOff f = live;
        if (f != null) {
            try {
                f.getDelegate().getPropertyListener(f).statusProperty(f.computeMuteStatus(), f);
            } catch (Throwable t) {
                // The stage may be torn down or have no context; the marker file stays authoritative.
            }
        }
    }

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        live = this;
        return this.computeMuteStatus();
    }

    protected MicroMuteOnOff_Status dequeueBAPEntity() {
        return (MicroMuteOnOff_Status)this.context.dequeueBAPEntity(this, MicroMuteOnOff_Status.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 34;
    }

    private MicroMuteOnOff_Status computeMuteStatus() {
        MicroMuteOnOff_Status microMuteOnOff_Status = this.dequeueBAPEntity();
        microMuteOnOff_Status.microMuteOnOff.on = muteOn;
        return microMuteOnOff_Status;
    }

    public void process(int n) {
        this.getDelegate().getPropertyListener(this).statusProperty(this.computeMuteStatus(), this);
    }

    public void getProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(65, this);
    }

    public void requestAcknowledge() {
    }

    public void errorAcknowledge() {
    }

    public void initialize(boolean bl) {
    }

    public void uninitialize() {
        // Drop the static reference, so a torn-down stage cannot be published into later.
        if (live == this) live = null;
    }

    public void indicationError(int n, BAPFunctionListener bAPFunctionListener) {
    }

    public void setGetProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        MicroMuteOnOff_SetGet microMuteOnOff_SetGet = (MicroMuteOnOff_SetGet)bAPEntity;
        boolean want = microMuteOnOff_SetGet.microMuteOnOff.on;
        muteOn = want;
        CpvcTelMarker.write(CpvcTelMarker.MUTE, want ? "1" : "0");
        propertyListener.statusProperty(this.computeMuteStatus(), this);
    }

    public void ackProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(65, this);
    }
}
