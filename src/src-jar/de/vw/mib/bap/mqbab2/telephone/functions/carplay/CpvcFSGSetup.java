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
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.FSG_Setup_Status;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;

// Tells the cluster how the phone is connected.
public final class CpvcFSGSetup
extends Function
implements Property,
ASLTelephoneConstants {
    // The connection type that makes the cluster show its phone menu.
    private static final int MOBILE_CONNECTION_TYPE = 5;

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        return this.computeFSGSetupStatus();
    }

    protected FSG_Setup_Status dequeueBAPEntity() {
        return (FSG_Setup_Status)this.context.dequeueBAPEntity(this, FSG_Setup_Status.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 14;
    }

    private void setFSGSetupStateMobileConnectionType(FSG_Setup_Status fSG_Setup_Status) {
        fSG_Setup_Status.mobileConnectionType = MOBILE_CONNECTION_TYPE;
    }

    private void setFSGSetupStatePhoneCharacteristics(FSG_Setup_Status fSG_Setup_Status) {
        fSG_Setup_Status.phoneCharacteristics.internalSimcardReader = false;
        fSG_Setup_Status.phoneCharacteristics.cableConnectionToMobilePossible = true;
        fSG_Setup_Status.phoneCharacteristics.rsapConnectionToMobilePossible = false;
        fSG_Setup_Status.phoneCharacteristics.googleLinkConnectionToMobilePossible = false;
        fSG_Setup_Status.phoneCharacteristics.appleLinkConnectionToMobilePossible = false;
        fSG_Setup_Status.phoneCharacteristics.hfpConnectionToMobilePossible = false;
    }

    private void sendFSGSetup(FSG_Setup_Status fSG_Setup_Status) {
        this.getDelegate().getPropertyListener(this).statusProperty(fSG_Setup_Status, this);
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
        this.sendFSGSetup(this.computeFSGSetupStatus());
    }

    private FSG_Setup_Status computeFSGSetupStatus() {
        FSG_Setup_Status fSG_Setup_Status = this.dequeueBAPEntity();
        this.setFSGSetupStatePhoneCharacteristics(fSG_Setup_Status);
        this.setFSGSetupStateMobileConnectionType(fSG_Setup_Status);
        CpvcTelMarker.jlog("fsg mct=" + fSG_Setup_Status.mobileConnectionType);
        return fSG_Setup_Status;
    }
}
