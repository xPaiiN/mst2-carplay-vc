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
import de.vw.mib.bap.mqbab2.common.api.carplay.CarPlayService;
import de.vw.mib.bap.mqbab2.common.api.carplay.CarPlayServiceListener;
import de.vw.mib.bap.mqbab2.common.api.carplay.datatypes.iterator.elements.CarPlayCall;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStage;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStageInitializer;
import de.vw.mib.bap.mqbab2.common.api.stages.Function;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.CallDurationSync_Status;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;
import java.io.File;
import java.util.Iterator;

// Start time of every call, taken from the clock of the unit through the phone library.
public final class CpvcCallDurationSync
extends Function
implements Property,
TimerNotifier,
ASLTelephoneConstants,
CarPlayServiceListener {
    private static final int MAX_CALLS = 7;
    private static final int DURATION_NOT_AVAILABLE = 65535;
    private static final int ANCHOR_NONE = -1;
    private static final int ANCHOR_PENDING = -2;
    private static final int DAY_SECONDS = 86400;
    protected static final int[] CAR_PLAY_LISTENER_IDS = new int[]{-2147475645};

    private final int[] callAnchorSod = new int[MAX_CALLS];
    private final long[] callReqJ9Ms = new long[MAX_CALLS];
    private final String[] callUuids = new String[MAX_CALLS];
    private Timer timer;
    private int cdsPublishCount = 0;

    public CpvcCallDurationSync() {
        for (int i = 0; i < MAX_CALLS; ++i) {
            this.callAnchorSod[i] = ANCHOR_NONE;
            this.callReqJ9Ms[i] = 0L;
        }
    }

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        this.getCarPlayService().addCarPlayServiceListener(this, CAR_PLAY_LISTENER_IDS);
        this.timer = this.getTimerService().createTimer(this, 200);
        return this.computeCallDurationSyncStatus();
    }

    protected CallDurationSync_Status dequeueBAPEntity() {
        return (CallDurationSync_Status)this.context.dequeueBAPEntity(this, CallDurationSync_Status.class);
    }

    public int getFunctionId() {
        return 24;
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    private void requestHuAnchor(int slot, String uuid) {
        this.callReqJ9Ms[slot] = System.currentTimeMillis();
        this.callAnchorSod[slot] = ANCHOR_PENDING;
        this.callUuids[slot] = uuid;
        try {
            new File(CpvcTelMarker.TIME).delete();
        } catch (Throwable t) {
        }
        CpvcTelMarker.write(CpvcTelMarker.TIME_REQ, "1");
        CpvcTelMarker.jlog("time-req slot=" + slot);
        if (this.timer != null) {
            this.timer.retrigger(new Integer(1));
        }
    }

    private void resolvePendingAnchor(int slot) {
        if (this.callAnchorSod[slot] != ANCHOR_PENDING) return;
        int huSod = CpvcTelMarker.readIntFile(CpvcTelMarker.TIME, -1);
        if (huSod < 0 || huSod >= DAY_SECONDS) return;
        long latencySec = (System.currentTimeMillis() - this.callReqJ9Ms[slot]) / 1000L;
        if (latencySec < 0L) latencySec = 0L;
        if (latencySec > 5L) latencySec = 5L;
        int ts = huSod - (int)latencySec;
        if (ts < 0) ts += DAY_SECONDS;
        this.callAnchorSod[slot] = ts;
        CpvcTelMarker.jlog("time-anchor resolved slot=" + slot);
    }

    private int timestampForSlot(int slot) {
        int anchor = this.callAnchorSod[slot];
        if (anchor == ANCHOR_PENDING) {
            this.resolvePendingAnchor(slot);
            anchor = this.callAnchorSod[slot];
        }
        if (anchor < 0) {
            return DURATION_NOT_AVAILABLE;
        }
        return anchor;
    }

    private boolean anyPendingAnchor() {
        for (int i = 0; i < MAX_CALLS; ++i) {
            if (this.callAnchorSod[i] == ANCHOR_PENDING) return true;
        }
        return false;
    }

    private CallDurationSync_Status computeCallDurationSyncStatus() {
        Iterator iterator = CpvcTelMarker.calls(this.getCarPlayService());
        boolean[] seen = new boolean[MAX_CALLS];
        while (iterator.hasNext()) {
            CarPlayCall call = (CarPlayCall)iterator.next();
            int slot = call.getMappedCallID();
            if (slot < 0 || slot >= MAX_CALLS) continue;
            seen[slot] = true;
            int status = call.getStatus();
            if (status == CarPlayCall.CAR_PLAY_SERVICE__CALL_STATE__ACTIVE
                    || status == CarPlayCall.CAR_PLAY_SERVICE__CALL_STATE__HOLD) {
                String uuid = call.getUniqueCarPlayCallID();
                if (this.callAnchorSod[slot] == ANCHOR_NONE
                        || (uuid != null && !uuid.equals(this.callUuids[slot]))) {
                    this.requestHuAnchor(slot, uuid);
                } else if (this.callAnchorSod[slot] == ANCHOR_PENDING) {
                    this.resolvePendingAnchor(slot);
                }
            } else {
                this.callAnchorSod[slot] = ANCHOR_NONE;
                this.callUuids[slot] = null;
            }
        }
        for (int i = 0; i < MAX_CALLS; ++i) {
            if (!seen[i]) {
                this.callAnchorSod[i] = ANCHOR_NONE;
                this.callUuids[i] = null;
            }
        }
        CallDurationSync_Status status2 = this.dequeueBAPEntity();
        status2.timeStampCall0 = this.timestampForSlot(0);
        status2.timeStampCall1 = this.timestampForSlot(1);
        status2.timeStampCall2 = this.timestampForSlot(2);
        status2.timeStampCall3 = this.timestampForSlot(3);
        status2.timeStampCall4 = this.timestampForSlot(4);
        status2.timeStampCall5 = this.timestampForSlot(5);
        status2.timeStampCall6 = this.timestampForSlot(6);
        CpvcTelMarker.jlog("cds timestamps-ready="
                + (status2.timeStampCall0 >= 0 ? "1" : "0")
                + (status2.timeStampCall1 >= 0 ? "1" : "0"));
        return status2;
    }

    private void sendCallDurationSync(CallDurationSync_Status callDurationSync_Status) {
        ++this.cdsPublishCount;
        CpvcTelMarker.jlog("cds-pub n=" + this.cdsPublishCount
                + " timestamps-ready="
                + (callDurationSync_Status.timeStampCall0 >= 0 ? "1" : "0")
                + (callDurationSync_Status.timeStampCall1 >= 0 ? "1" : "0"));
        this.getDelegate().getPropertyListener(this).statusProperty(callDurationSync_Status, this);
    }

    public void process(int n) {
        this.sendCallDurationSync(this.computeCallDurationSyncStatus());
    }

    public void timerFired(Timer timer2) {
        if (this.anyPendingAnchor()) {
            this.sendCallDurationSync(this.computeCallDurationSyncStatus());
            if (this.anyPendingAnchor() && this.timer != null) {
                this.timer.retrigger(new Integer(1));
            }
        }
    }

    public void updateCarPlayData(CarPlayService carPlayService, int n) {
        this.process(-1);
    }

    public void getProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(128, this);
    }

    public void requestAcknowledge() {
        this.process(-1);
    }

    public void errorAcknowledge() {
    }

    public void initialize(boolean bl) {
    }

    public void uninitialize() {
        if (this.timer != null) {
            this.timer.stop();
        }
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

    public void processHMIEvent(int n) {
    }
}
