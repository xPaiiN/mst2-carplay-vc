/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package de.vw.mib.bap.mqbab2.telephone.functions.carplay;

import de.vw.mib.bap.array.timer.Timer;
import de.vw.mib.bap.array.timer.TimerNotifier;
import de.vw.mib.bap.datatypes.BAPEntity;
import de.vw.mib.bap.datatypes.BAPString;
import de.vw.mib.bap.functions.BAPFunctionListener;
import de.vw.mib.bap.functions.Property;
import de.vw.mib.bap.functions.PropertyListener;
import de.vw.mib.bap.mqbab2.common.api.carplay.CarPlayService;
import de.vw.mib.bap.mqbab2.common.api.carplay.CarPlayServiceListener;
import de.vw.mib.bap.mqbab2.common.api.carplay.datatypes.iterator.elements.CarPlayCall;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStage;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStageInitializer;
import de.vw.mib.bap.mqbab2.common.api.stages.Function;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.CallInfo_Status;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;
import java.util.Iterator;

// Name of the caller with the call duration behind it, and the number. The cluster has its own field for the time, but
// with CarPlay it only shows "Active" there.
public final class CpvcCallInfo
extends Function
implements Property,
TimerNotifier,
ASLTelephoneConstants,
CarPlayServiceListener {
    private static final int MAX_CALLS = 7;
    private static final int PBNAME_MAX = 100;
    private static final String GARBAGE_NAME = "([Lde/vw/mib/cio/CioExecutor;)V";
    protected static final int[] CAR_PLAY_LISTENER_IDS = new int[]{-2147475645};

    private final long[] activeSinceJ9Ms = new long[MAX_CALLS];
    private final String[] callUuids = new String[MAX_CALLS];
    private Timer tickTimer;

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        this.getCarPlayService().addCarPlayServiceListener(this, CAR_PLAY_LISTENER_IDS);
        this.tickTimer = this.getTimerService().createTimer(this, 1000);
        return this.computeCallInfoStatus();
    }

    protected CallInfo_Status dequeueBAPEntity() {
        return (CallInfo_Status)this.context.dequeueBAPEntity(this, CallInfo_Status.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 23;
    }

    private static String formatElapsed(long elSec) {
        if (elSec < 0L) elSec = 0L;
        if (elSec > 359999L) elSec = 359999L;
        int s = (int)(elSec % 60L);
        int m = (int)((elSec / 60L) % 60L);
        int h = (int)(elSec / 3600L);
        StringBuffer sb = new StringBuffer(10);
        if (h > 0) {
            sb.append(h);
            sb.append(':');
            if (m < 10) sb.append('0');
            sb.append(m);
            sb.append(':');
            if (s < 10) sb.append('0');
            sb.append(s);
        } else {
            sb.append(m);
            sb.append(':');
            if (s < 10) sb.append('0');
            sb.append(s);
        }
        return sb.toString();
    }

    private static String withDuration(String name, long elSec) {
        String dur = CpvcCallInfo.formatElapsed(elSec);
        String base = name == null ? "" : name;
        String out = base.length() == 0 ? dur : (base + " " + dur);
        if (out.length() > PBNAME_MAX) {
            int keep = PBNAME_MAX - 1 - dur.length();
            if (keep < 1) {
                return dur.length() > PBNAME_MAX ? dur.substring(0, PBNAME_MAX) : dur;
            }
            out = base.substring(0, keep) + " " + dur;
        }
        return out;
    }

    private static boolean isActiveOrHold(int status) {
        return status == CarPlayCall.CAR_PLAY_SERVICE__CALL_STATE__ACTIVE
                || status == CarPlayCall.CAR_PLAY_SERVICE__CALL_STATE__HOLD;
    }

    private static boolean validName(String n) {
        return n != null && n.length() > 0 && !n.equals(GARBAGE_NAME);
    }

    private void setName(BAPString field, String name, int slot) {
        if (this.activeSinceJ9Ms[slot] > 0L) {
            long el = (System.currentTimeMillis() - this.activeSinceJ9Ms[slot]) / 1000L;
            String labeled = CpvcCallInfo.withDuration(CpvcCallInfo.validName(name) ? name : "", el);
            com.mst2.carplay.bridge.BapStr.set(field, labeled);
            if (slot == 0) {
                CpvcTelMarker.jlog("callinfo elapsed=" + el + " value-present=" + (labeled.length() > 0 ? "1" : "0"));
            }
            return;
        }
        if (CpvcCallInfo.validName(name)) {
            com.mst2.carplay.bridge.BapStr.set(field, name);
        } else {
            field.setNullString();
        }
    }

    private void trackCall(CarPlayCall call) {
        int slot = call.getMappedCallID();
        if (slot < 0 || slot >= MAX_CALLS) return;
        if (CpvcCallInfo.isActiveOrHold(call.getStatus())) {
            String uuid = call.getUniqueCarPlayCallID();
            if (this.activeSinceJ9Ms[slot] == 0L
                    || (uuid != null && !uuid.equals(this.callUuids[slot]))) {
                this.activeSinceJ9Ms[slot] = System.currentTimeMillis();
                this.callUuids[slot] = uuid;
            }
        } else {
            this.activeSinceJ9Ms[slot] = 0L;
            this.callUuids[slot] = null;
        }
    }

    private void setCallInfoStatusData(CallInfo_Status st) {
        boolean[] seen = new boolean[MAX_CALLS];
        Iterator iterator = CpvcTelMarker.calls(this.getCarPlayService());
        while (iterator.hasNext()) {
            CarPlayCall call = (CarPlayCall)iterator.next();
            int slot = call.getMappedCallID();
            if (slot < 0 || slot >= MAX_CALLS) continue;
            seen[slot] = true;
            this.trackCall(call);
            String name = call.getCallerName();
            String num = call.getPhoneNumber();
            switch (slot) {
                case 0:
                    st.category0 = 0;
                    this.setName(st.pbName0, name, 0);
                    com.mst2.carplay.bridge.BapStr.set(st.telNumber0, num == null ? "" : num);
                    break;
                case 1:
                    st.category1 = 0;
                    this.setName(st.pbName1, name, 1);
                    com.mst2.carplay.bridge.BapStr.set(st.telNumber1, num == null ? "" : num);
                    break;
                case 2:
                    st.category2 = 0;
                    this.setName(st.pbName2, name, 2);
                    com.mst2.carplay.bridge.BapStr.set(st.telNumber2, num == null ? "" : num);
                    break;
                case 3:
                    st.category3 = 0;
                    this.setName(st.pbName3, name, 3);
                    com.mst2.carplay.bridge.BapStr.set(st.telNumber3, num == null ? "" : num);
                    break;
                case 4:
                    st.category4 = 0;
                    this.setName(st.pbName4, name, 4);
                    com.mst2.carplay.bridge.BapStr.set(st.telNumber4, num == null ? "" : num);
                    break;
                case 5:
                    st.category5 = 0;
                    this.setName(st.pbName5, name, 5);
                    com.mst2.carplay.bridge.BapStr.set(st.telNumber5, num == null ? "" : num);
                    break;
                case 6:
                    st.category6 = 0;
                    this.setName(st.pbName6, name, 6);
                    com.mst2.carplay.bridge.BapStr.set(st.telNumber6, num == null ? "" : num);
                    break;
                default:
                    break;
            }
        }
        for (int i = 0; i < MAX_CALLS; ++i) {
            if (!seen[i]) {
                this.activeSinceJ9Ms[i] = 0L;
                this.callUuids[i] = null;
            }
        }
    }

    private CallInfo_Status computeCallInfoStatus() {
        CallInfo_Status st = this.dequeueBAPEntity();
        this.setCallInfoStatusData(st);
        return st;
    }

    private void sendCallInfoStatus(CallInfo_Status st) {
        this.getDelegate().getPropertyListener(this).statusProperty(st, this);
    }

    private boolean anyActive() {
        for (int i = 0; i < MAX_CALLS; ++i) {
            if (this.activeSinceJ9Ms[i] > 0L) return true;
        }
        return false;
    }

    private void retriggerTick() {
        if (this.anyActive() && this.tickTimer != null) {
            this.tickTimer.retrigger(new Integer(1));
        }
    }

    public void process(int n) {
        this.sendCallInfoStatus(this.computeCallInfoStatus());
        this.retriggerTick();
    }

    public void timerFired(Timer timer2) {
        this.sendCallInfoStatus(this.computeCallInfoStatus());
        this.retriggerTick();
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
        if (this.tickTimer != null) {
            this.tickTimer.stop();
        }
        this.getCarPlayService().removeCarPlayServiceListener(this, CAR_PLAY_LISTENER_IDS);
    }

    public void indicationError(int n, BAPFunctionListener bAPFunctionListener) {
    }

    public void setGetProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(69, this);
    }

    public void ackProperty(BAPEntity bAPEntity, PropertyListener propertyListener) {
        propertyListener.requestError(65, this);
    }

    public void updateCarPlayData(CarPlayService carPlayService, int n) {
        this.process(-1);
    }
}
