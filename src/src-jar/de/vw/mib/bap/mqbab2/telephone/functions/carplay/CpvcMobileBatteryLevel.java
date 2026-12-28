/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package de.vw.mib.bap.mqbab2.telephone.functions.carplay;

import de.vw.mib.bap.array.timer.Timer;
import de.vw.mib.bap.array.timer.TimerNotifier;
import de.vw.mib.bap.datatypes.BAPEntity;
import de.vw.mib.bap.functions.BAPFunctionListener;
import de.vw.mib.bap.functions.Property;
import de.vw.mib.bap.functions.PropertyListener;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStage;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStageInitializer;
import de.vw.mib.bap.mqbab2.common.api.stages.Function;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.MobileBatteryLevel_Status;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;

// Battery of the iPhone in the five steps the cluster knows.
public final class CpvcMobileBatteryLevel
extends Function
implements Property,
TimerNotifier,
ASLTelephoneConstants {
    private static final int NO_DEVICE = 255;
    private static final int NOT_PRESENT = 254;
    private static final int POLL_MS = 5000;
    private Timer timer;
    private int lastLevel = -1;

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        this.timer = this.getTimerService().createTimer(this, POLL_MS);
        if (this.timer != null) {
            this.timer.retrigger(new Integer(1));
        }
        return this.computeMobileBatteryLevelStatus();
    }

    protected MobileBatteryLevel_Status dequeueBAPEntity() {
        return (MobileBatteryLevel_Status)this.context.dequeueBAPEntity(this, MobileBatteryLevel_Status.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 43;
    }

    private static int barForPercent(int pct) {
        if (pct < 0 || pct > 100) return NOT_PRESENT;
        if (pct <= 20) return 19;
        if (pct <= 40) return 39;
        if (pct <= 60) return 59;
        if (pct <= 80) return 79;
        return 100;
    }

    private int currentLevel() {
        int pct = CpvcTelMarker.readPpsInt(CpvcTelMarker.PPS_DEVICE, "BatteryChargeLevel", -1);
        return CpvcMobileBatteryLevel.barForPercent(pct);
    }

    private MobileBatteryLevel_Status computeMobileBatteryLevelStatus() {
        MobileBatteryLevel_Status s = this.dequeueBAPEntity();
        int level = this.currentLevel();
        s.chargeLevel_Mobile1 = level;
        s.chargeLevel_Mobile2 = NO_DEVICE;
        s.chargeLevel_Handset1 = NO_DEVICE;
        s.chargeLevel_Handset2 = NO_DEVICE;
        s.warningLevel.mobile1ChargeLevelCritical = false;
        s.warningLevel.mobile2ChargeLevelCritical = false;
        s.warningLevel.handset1ChargeLevelCritical = false;
        s.warningLevel.handset2ChargeLevelCritical = false;
        if (level != this.lastLevel) {
            this.lastLevel = level;
            CpvcTelMarker.jlog("batt level=" + level
                    + " state=" + CpvcTelMarker.readPpsAttr(CpvcTelMarker.PPS_DEVICE, "BatteryChargingState"));
        }
        return s;
    }

    private void sendMobileBatteryLevel(MobileBatteryLevel_Status s) {
        this.getDelegate().getPropertyListener(this).statusProperty(s, this);
    }

    public void process(int n) {
        this.sendMobileBatteryLevel(this.computeMobileBatteryLevelStatus());
    }

    public void timerFired(Timer timer2) {
        this.process(-1);
        if (this.timer != null) {
            this.timer.retrigger(new Integer(1));
        }
    }

    public void getProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(69, this);
    }

    public void requestAcknowledge() {
    }

    public void errorAcknowledge() {
    }

    public void initialize(boolean bl) {
    }

    public void uninitialize() {
        if (this.timer != null) {
            this.timer.stop();
        }
    }

    public void indicationError(int n, BAPFunctionListener bAPFunctionListener) {
    }

    public void setGetProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(69, this);
    }

    public void ackProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(65, this);
    }

    public void processHMIEvent(int n) {
    }
}
