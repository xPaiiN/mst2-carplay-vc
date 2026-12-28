/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package de.vw.mib.bap.mqbab2.telephone.functions.carplay;

import de.vw.mib.bap.mqbab2.common.api.stages.BAPStage;
import de.vw.mib.bap.mqbab2.telephone.functions.GenericEmptyArray;
import de.vw.mib.bap.mqbab2.telephone.functions.GenericNotSuccessfullMethod;
import de.vw.mib.bap.mqbab2.telephone.functions.MissedCallIndication;
import de.vw.mib.bap.mqbab2.telephone.functions.TelephoneBindingFactoryAll;

// Stock class. Picks the class for every phone function of the cluster while CarPlay is the phone. Added: with the phone
// switch on, our classes take the place of the stock ones. The switch is read once per CarPlay session.
public class TelephoneBindingFactoryCarPlay extends TelephoneBindingFactoryAll {
    private final boolean extended = CpvcTelMarker.extended();

    public BAPStage createNewFSGSetupStage() {
        if (this.extended) {
            return new CpvcFSGSetup();
        }

        return new FSGSetupCarPlay();
    }

    public BAPStage createNewFSGOperationStateStage() {
        return new FSGOperationStateHandlingCarPlay();
    }

    public BAPStage createNewMobileServiceSupportStage() {
        if (this.extended) {
            return new CpvcMobileServiceSupport();
        }

        return new MobileServiceSupportCarPlay();
    }

    public BAPStage createNewActiveUserStage() {
        if (this.extended) {
            return new CpvcActiveUser();
        }

        return new ActiveUserCarPlay();
    }

    public BAPStage createNewRegisterStateStage() {
        return new RegisterStateCarPlay();
    }

    public BAPStage createNewLockStateStage() {
        return null;
    }

    public BAPStage createNewNetworkProviderStage() {
        if (this.extended) {
            return new CpvcNetworkProvider();
        }

        return new NetworkProviderCarPlay();
    }

    public BAPStage createNewSignalQualityStage() {
        return new SignalQualityCarPlay();
    }

    public BAPStage createNewCallStateStage() {
        if (this.extended) {
            return new CpvcCallState();
        }

        return new CallStateCarPlay();
    }

    public BAPStage createNewCallInfoStage() {
        if (this.extended) {
            return new CpvcCallInfo();
        }

        return new CallInfoCarPlay();
    }

    public BAPStage createNewCallDurationSyncStage() {
        if (this.extended) {
            return new CpvcCallDurationSync();
        }

        return null;
    }

    public BAPStage createNewDisconnectReasonStage() {
        return null;
    }

    public BAPStage createNewDialNumberStage() {
        if (this.extended) {
            return new CpvcDialNumber();
        }

        return new GenericNotSuccessfullMethod(
            26,
            0,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.DialNumber_Result.class
        );
    }

    public BAPStage createNewDialServiceStage() {
        return new GenericNotSuccessfullMethod(
            27,
            1,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.DialService_Result.class
        );
    }

    public BAPStage createNewConfirmEmergencyCallStage() {
        return null;
    }

    public BAPStage createNewHangupCallStage() {
        return new HangupCallCarPlay();
    }

    public BAPStage createNewAcceptCallStage() {
        return new AcceptCallCarPlay();
    }

    public BAPStage createNewCallHoldStage() {
        if (this.extended) {
            return new CpvcCallHold();
        }

        return new GenericNotSuccessfullMethod(
            31,
            1,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.CallHold_Result.class
        );
    }

    public BAPStage createNewResumeCallStage() {
        if (this.extended) {
            return new CpvcResumeCall();
        }

        return new GenericNotSuccessfullMethod(
            32,
            1,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.ResumeCall_Result.class
        );
    }

    public BAPStage createNewHandsFreeOnOffStage() {
        return null;
    }

    public BAPStage createNewMicroMuteOnOffStage() {
        if (this.extended) {
            return new CpvcMicroMuteOnOff();
        }

        return null;
    }

    public BAPStage createNewMPReleaseActiveCallAccpetWaitingCallStage() {
        return new GenericNotSuccessfullMethod(
            35,
            1,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.MPRelActiveCallAcceptWC_Result.class
        );
    }

    public BAPStage createNewMPSwapStage() {
        return null;
    }

    public BAPStage createNewMPCallHoldAcceptWaitingCallStage() {
        return new GenericNotSuccessfullMethod(
            37,
            1,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.MPCallHoldAcceptWC_Result.class
        );
    }

    public BAPStage createNewMPReleaseAllCallsAcceptWaitingCallStage() {
        return new GenericNotSuccessfullMethod(
            38,
            1,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.MPRelAllCallsAcceptWC_Result.class
        );
    }

    public BAPStage createNewMPSetWaitingCallOnHoldStage() {
        return new GenericNotSuccessfullMethod(
            39,
            1,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.MPSetWaitingCallOnHold_Result.class
        );
    }

    public BAPStage createNewCCJoinStage() {
        return new GenericNotSuccessfullMethod(
            40,
            1,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.CCJoin_Result.class
        );
    }

    public BAPStage createNewCCSplitStage() {
        return new GenericNotSuccessfullMethod(
            41,
            1,
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.CCSplit_Result.class
        );
    }

    public BAPStage createNewKeypadStage() {
        return null;
    }

    public BAPStage createNewMobileBatteryLevelStage() {
        if (this.extended) {
            return new CpvcMobileBatteryLevel();
        }

        return null;
    }

    public BAPStage createNewDataConnectionIndicationStage() {
        return null;
    }

    public BAPStage createNewMissedCallIndicationStage() {
        return new MissedCallIndication();
    }

    public BAPStage createNewMissedCallsStage() {
        return new GenericEmptyArray(
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.MissedCalls_StatusArray.class,
            46
        );
    }

    public BAPStage createNewReceivedCallsStage() {
        return new GenericEmptyArray(
            de.vw.mib.bap.mqbab2.telephone.functions.ReceivedCalls.class,
            47
        );
    }

    public BAPStage createNewDialedNumbersStage() {
        return new GenericEmptyArray(
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.DialedNumbers_StatusArray.class,
            48
        );
    }

    public BAPStage createNewCombinedNumbersStage() {
        if (this.extended) {
            return new CpvcCombinedNumbers();
        }

        return new GenericEmptyArray(
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.CombinedNumbers_StatusArray.class,
            49
        );
    }

    public BAPStage createNewCallStackDeleteAllStage() {
        return null;
    }

    public BAPStage createNewPbStateStage() {
        return null;
    }

    public BAPStage createNewPhonebookStage() {
        return new GenericEmptyArray(
            de.vw.mib.bap.mqbab2.generated.telephone.serializer.Phonebook_StatusArray.class,
            52
        );
    }

    public BAPStage createNewPbSpellerStage() {
        return null;
    }

    public BAPStage createNewGetNextListPosStage() {
        return null;
    }

    public BAPStage createNewSMSStateStage() {
        return null;
    }

    public BAPStage createNewRingToneMuteOnOffStage() {
        return null;
    }

    public BAPStage createNewAutomaticRedialStage() {
        return null;
    }

    public BAPStage createNewAutomaticRedialExtendedInfoStage() {
        return null;
    }

    public BAPStage createNewSupportedServiceNumbersStage() {
        return null;
    }

    public BAPStage createNewFavoriteListStage() {
        return new GenericEmptyArray(
            de.vw.mib.bap.mqbab2.generated.navsd.serializer.FavoriteDest_List_StatusArray.class,
            60
        );
    }
}
