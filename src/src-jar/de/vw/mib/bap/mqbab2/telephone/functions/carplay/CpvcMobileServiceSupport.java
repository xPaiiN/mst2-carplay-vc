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
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.MobileServiceSupport_Status;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;

// Which phone functions the cluster may offer.
public final class CpvcMobileServiceSupport
extends Function
implements Property,
ASLTelephoneConstants,
CarPlayServiceListener {
    protected static final int[] CAR_PLAY_LISTENER_IDS = new int[]{-2147475647};

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        this.getCarPlayService().addCarPlayServiceListener(this, CAR_PLAY_LISTENER_IDS);
        return this.computeMobileServiceSupportStatus();
    }

    protected MobileServiceSupport_Status dequeueBAPEntity() {
        return (MobileServiceSupport_Status)this.context.dequeueBAPEntity(this, MobileServiceSupport_Status.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 16;
    }

    private void setMobileServiceSupportStatusData(MobileServiceSupport_Status mobileServiceSupport_Status) {
        mobileServiceSupport_Status.fctList.fctActiveUserSupported = true;
        mobileServiceSupport_Status.fctList.fctRegisterStateSupported = true;
        mobileServiceSupport_Status.fctList.fctLockStateSupported = false;
        mobileServiceSupport_Status.fctList.fctNetworkProviderSupported = true;
        mobileServiceSupport_Status.fctList.fctSignalQualitySupported = true;
        mobileServiceSupport_Status.fctList.fctCallStateSupported = true;
        mobileServiceSupport_Status.fctList.fctCallInfoSupported = true;
        mobileServiceSupport_Status.fctList.fctCallDurationSyncSupported = false;
        mobileServiceSupport_Status.fctList.fctMobileBatteryLevelSupported = true;
        mobileServiceSupport_Status.fctList.fctDisconnectReasonSupported = false;
        mobileServiceSupport_Status.fctList.fctDialNumberSupported = true;
        mobileServiceSupport_Status.fctList.fctDialServiceSupported = false;
        mobileServiceSupport_Status.fctList.fctConfirmEmergencyCallSupported = false;
        mobileServiceSupport_Status.fctList.fctHangupCallSupported = true;
        mobileServiceSupport_Status.fctList.fctAcceptCallSupported = true;
        mobileServiceSupport_Status.fctList.fctCallHoldSupported = true;
        mobileServiceSupport_Status.fctList.fctResumeCallSupported = true;
        mobileServiceSupport_Status.fctList.fctHandsFreeOnOffSupported = false;
        mobileServiceSupport_Status.fctList.fctMicroMuteOnOffSupported = true;
        mobileServiceSupport_Status.fctList.fctMpreleaseActiveCallAcceptWaitingCallSupported = false;
        mobileServiceSupport_Status.fctList.fctMpswapSupported = false;
        mobileServiceSupport_Status.fctList.fctMpcallHoldAcceptWaitingCallSupported = false;
        mobileServiceSupport_Status.fctList.fctMpreleaseAllCallsAcceptWaitingCallSupported = false;
        mobileServiceSupport_Status.fctList.fctMpsetWaitingCallOnHoldSupported = false;
        mobileServiceSupport_Status.fctList.fctCcjoinSupported = false;
        mobileServiceSupport_Status.fctList.fctCcsplitSupported = false;
        mobileServiceSupport_Status.fctList.fctKeypadSupported = false;
        mobileServiceSupport_Status.fctList.fctDataConnectionIndicationSupported = false;
        mobileServiceSupport_Status.fctList.fctMissedCallIndicationSupported = false;
        mobileServiceSupport_Status.fctList.fctMissedCallsSupported = false;
        mobileServiceSupport_Status.fctList.fctReceivedCallsSupported = false;
        mobileServiceSupport_Status.fctList.fctDialedNumbersSupported = false;
        mobileServiceSupport_Status.fctList.fctCombinedNumbersSupported = true;
        mobileServiceSupport_Status.fctList.fctCallStackDeleteAllSupported = false;
        mobileServiceSupport_Status.fctList.fctPbStateSupported = false;
        mobileServiceSupport_Status.fctList.fctPhonebookSupported = false;
        mobileServiceSupport_Status.fctList.fctPbSpellerSupported = false;
        mobileServiceSupport_Status.fctList.fctGetNextListPosSupported = false;
        mobileServiceSupport_Status.fctList.fctSmsstateSupported = false;
        mobileServiceSupport_Status.fctList.fctRingToneMuteOnOffSupported = false;
        mobileServiceSupport_Status.fctList.fctAutomaticRedialSupported = false;
    }

    private void sendMobileServiceSupport(MobileServiceSupport_Status mobileServiceSupport_Status) {
        this.getDelegate().getPropertyListener(this).statusProperty(mobileServiceSupport_Status, this);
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
        this.sendMobileServiceSupport(this.computeMobileServiceSupportStatus());
    }

    private MobileServiceSupport_Status computeMobileServiceSupportStatus() {
        MobileServiceSupport_Status mobileServiceSupport_Status = this.dequeueBAPEntity();
        this.setMobileServiceSupportStatusData(mobileServiceSupport_Status);
        return mobileServiceSupport_Status;
    }

    public void updateCarPlayData(CarPlayService carPlayService, int n) {
        this.process(-1);
    }
}
