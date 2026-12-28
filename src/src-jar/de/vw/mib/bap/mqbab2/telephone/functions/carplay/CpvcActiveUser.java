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
import de.vw.mib.bap.mqbab2.common.api.carplay.CarPlayService;
import de.vw.mib.bap.mqbab2.common.api.carplay.CarPlayServiceListener;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStage;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStageInitializer;
import de.vw.mib.bap.mqbab2.common.api.stages.Function;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.ActiveUser_Status;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;

// Name of the phone in the phone menu of the cluster.
public final class CpvcActiveUser
extends Function
implements Property,
ASLTelephoneConstants,
CarPlayServiceListener {
    private static final String APPLE_CAR_PLAY_NAME = "Apple CarPlay";
    private static final int MAX_DEVNAME_LEN = 50;
    protected static final int[] CAR_PLAY_LISTENER_IDS = new int[]{-2147475645};
    private static String lastLoggedName = null;

    public CpvcActiveUser() {
    }

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        this.getCarPlayService().addCarPlayServiceListener(this, CAR_PLAY_LISTENER_IDS);
        return this.computeActiveUseStatus();
    }

    protected ActiveUser_Status dequeueBAPEntity() {
        return (ActiveUser_Status)this.context.dequeueBAPEntity(this, ActiveUser_Status.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 17;
    }

    private void sendActiveUserStatus(ActiveUser_Status activeUser_Status) {
        this.getDelegate().getPropertyListener(this).statusProperty(activeUser_Status, this);
    }

    public void getProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(128, this);
    }

    public void requestAcknowledge() {
    }

    public void errorAcknowledge() {
    }

    public void initialize(boolean bl) {
    }

    public void uninitialize() {
        this.getCarPlayService().removeCarPlayServiceListener(this, CAR_PLAY_LISTENER_IDS);
    }

    public void indicationError(int n, BAPFunctionListener bAPFunctionListener) {
    }

    public void setGetProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(128, this);
    }

    public void ackProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(65, this);
    }

    public void process(int n) {
        this.sendActiveUserStatus(this.computeActiveUseStatus());
    }

    private ActiveUser_Status computeActiveUseStatus() {
        ActiveUser_Status activeUser_Status = this.dequeueBAPEntity();
        com.mst2.carplay.bridge.BapStr.set(activeUser_Status.userName, this.getBapActiveUserName());
        return activeUser_Status;
    }

    private String getBapActiveUserName() {
        String name = null;
        try {
            name = CpvcTelMarker.readPpsAttr(CpvcTelMarker.PPS_DEVICE, "DeviceName");
        } catch (Throwable t) {
            name = null;
        }
        String out;
        String src;
        if (name != null) {
            name = name.trim();
        }
        if (name != null && name.length() != 0) {
            if (name.length() > MAX_DEVNAME_LEN) {
                name = name.substring(0, MAX_DEVNAME_LEN);
            }
            out = name;
            src = "pps";
        } else {
            out = APPLE_CAR_PLAY_NAME;
            src = "fallback";
        }
        if (!out.equals(lastLoggedName)) {
            lastLoggedName = out;
            CpvcTelMarker.jlog("devname source=" + src + " present=" + (out.length() > 0 ? "1" : "0") + " length=" + out.length());
        }
        return out;
    }

    public void updateCarPlayData(CarPlayService carPlayService, int n) {
        this.process(-1);
    }

    public void processHMIEvent(int n) {
    }
}
