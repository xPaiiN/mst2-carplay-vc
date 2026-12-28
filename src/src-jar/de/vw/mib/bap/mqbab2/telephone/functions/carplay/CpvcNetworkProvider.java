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
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.NetworkProvider_Status;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;

// Carrier name in the phone menu.
public final class CpvcNetworkProvider
extends Function
implements Property,
ASLTelephoneConstants,
CarPlayServiceListener {
    protected static final int[] CAR_PLAY_LISTENER_IDS = new int[]{-2147475647};
    private static String lastLogged = null;

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        this.getCarPlayService().addCarPlayServiceListener(this, CAR_PLAY_LISTENER_IDS);
        return this.computeNetworkProviderStatus();
    }

    protected NetworkProvider_Status dequeueBAPEntity() {
        return (NetworkProvider_Status)this.context.dequeueBAPEntity(this, NetworkProvider_Status.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 20;
    }

    private String resolveProviderName() {
        try {
            String op = this.getCarPlayService().getCarPlayDeviceState().getCarPlayCellularNetworkOperator();
            if (op != null) {
                return op;
            }
        } catch (Throwable t) {
        }
        String c = CpvcTelMarker.readPpsAttr(CpvcTelMarker.PPS_COMMS, "CarrierName");
        return c != null ? c : "";
    }

    private void setNetworkProviderData(NetworkProvider_Status networkProvider_Status) {
        String name = this.resolveProviderName();
        if (name == null) {
            name = "";
        }
        com.mst2.carplay.bridge.BapStr.set(networkProvider_Status.networkProviderName, name);
        networkProvider_Status.networkProviderState = name.length() == 0 ? 0 : 1;
        if (!name.equals(lastLogged)) {
            lastLogged = name;
            CpvcTelMarker.jlog("network-provider present=" + (name.length() > 0 ? "1" : "0") + " length=" + name.length());
        }
    }

    private void setServiceProviderData(NetworkProvider_Status networkProvider_Status) {
        networkProvider_Status.serviceProviderState = 0;
        networkProvider_Status.serviceProviderName.setNullString();
    }

    private void sendNetworkProviderStatus(NetworkProvider_Status networkProvider_Status) {
        this.getDelegate().getPropertyListener(this).statusProperty(networkProvider_Status, this);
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
        this.sendNetworkProviderStatus(this.computeNetworkProviderStatus());
    }

    private NetworkProvider_Status computeNetworkProviderStatus() {
        NetworkProvider_Status networkProvider_Status = this.dequeueBAPEntity();
        this.setNetworkProviderData(networkProvider_Status);
        this.setServiceProviderData(networkProvider_Status);
        return networkProvider_Status;
    }

    public void updateCarPlayData(CarPlayService carPlayService, int n) {
        this.process(-1);
    }

    public void processHMIEvent(int n) {
    }
}
