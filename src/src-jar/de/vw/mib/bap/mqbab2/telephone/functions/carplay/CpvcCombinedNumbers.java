/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package de.vw.mib.bap.mqbab2.telephone.functions.carplay;

import de.vw.mib.bap.array.timer.Timer;
import de.vw.mib.bap.array.timer.TimerNotifier;
import de.vw.mib.bap.datatypes.BAPArrayElement;
import de.vw.mib.bap.datatypes.BAPEntity;
import de.vw.mib.bap.functions.Array;
import de.vw.mib.bap.functions.ArrayListener;
import de.vw.mib.bap.functions.BAPFunctionListener;
import de.vw.mib.bap.mqbab2.common.api.carplay.CarPlayService;
import de.vw.mib.bap.mqbab2.common.api.carplay.CarPlayServiceListener;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStage;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStageInitializer;
import de.vw.mib.bap.mqbab2.common.api.stages.Function;
import de.vw.mib.bap.mqbab2.common.arrays.FsgArrayListComplete;
import de.vw.mib.bap.mqbab2.common.arrays.FsgArrayListElementComparator;
import de.vw.mib.bap.mqbab2.common.arrays.FsgArrayListGenericIdGenerator;
import de.vw.mib.bap.mqbab2.common.arrays.FsgArrayMessageBlockingRequestTracker;
import de.vw.mib.bap.mqbab2.common.arrays.FsgArrayMessageBlockingTracker;
import de.vw.mib.bap.mqbab2.common.arrays.FsgArrayRequestData;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.CombinedNumbers_ChangedArray;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.CombinedNumbers_Data;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.CombinedNumbers_GetArray;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.CombinedNumbers_StatusArray;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;
import java.io.BufferedReader;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.util.Calendar;
import java.util.Date;
import java.util.TimeZone;

// Call list of the cluster. The entries come from the phone library, dates are shown in the local time of the phone.
public class CpvcCombinedNumbers
extends Function
implements TimerNotifier,
FsgArrayListElementComparator,
Array,
ASLTelephoneConstants,
CarPlayServiceListener {
    private FsgArrayListComplete fullCombinedNumbers = null;
    private Timer timer = null;
    private static final int MAX_RECENTS = 40;
    private FsgArrayMessageBlockingTracker _arrayRequestTracker;
    private String lastSnapshot = "";
    protected static final int[] CAR_PLAY_LISTENER_IDS = new int[]{-2147475645};

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        this.getCarPlayService().addCarPlayServiceListener(this, CAR_PLAY_LISTENER_IDS);
        this.timer = this.getTimerService().createTimer(this, 400);
        this.fullCombinedNumbers = new FsgArrayListComplete(new FsgArrayListGenericIdGenerator(65535, 1));
        CpvcTelMarker.write(CpvcTelMarker.RECENTS_REQ, "1");
        this.computeFullMixedCallsList(true);
        return this.getCombinedNumbersFullRangeUpdate();
    }

    protected CombinedNumbers_ChangedArray dequeueBAPEntity() {
        return (CombinedNumbers_ChangedArray)this.context.dequeueBAPEntity(this, CombinedNumbers_ChangedArray.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 49;
    }

    private FsgArrayMessageBlockingTracker getArrayRequestTracker() {
        if (this._arrayRequestTracker == null) {
            this._arrayRequestTracker = new FsgArrayMessageBlockingRequestTracker(this, this.getDelegate().getArrayListener(this));
        }
        return this._arrayRequestTracker;
    }

    public void process(int n) {
        this.refreshFromFile();
    }

    public void getArray(BAPEntity bAPEntity, ArrayListener arrayListener) {
        CombinedNumbers_GetArray combinedNumbers_GetArray = (CombinedNumbers_GetArray)bAPEntity;
        if (this.getArrayRequestTracker().requestGetArray(combinedNumbers_GetArray)) {
            int recordAddress = combinedNumbers_GetArray.getArrayHeader().getRecordAddress();
            int maxElems = CpvcCombinedNumbers.maximumElementsForRecordAddress(recordAddress);
            CpvcTelMarker.jlog("getArray start=" + combinedNumbers_GetArray.getArrayHeader().start
                    + " elems=" + combinedNumbers_GetArray.getArrayHeader().elements
                    + " max=" + maxElems
                    + " list=" + this.fullCombinedNumbers.getSize());
            FsgArrayRequestData fsgArrayRequestData = FsgArrayRequestData.computeArrayRequestData(combinedNumbers_GetArray.getArrayHeader(), this.fullCombinedNumbers, maxElems);
            CombinedNumbers_StatusArray combinedNumbers_StatusArray = new CombinedNumbers_StatusArray();
            fsgArrayRequestData.setStatusArrayHeaderDataAndFillRequestData(combinedNumbers_StatusArray, combinedNumbers_GetArray, this.fullCombinedNumbers);
            fsgArrayRequestData.setTransmissionPosForArbitraryArray(combinedNumbers_StatusArray);
            this.transmitStatus(arrayListener, combinedNumbers_StatusArray);
        }
    }

    public void setGetArray(BAPEntity bAPEntity, ArrayListener arrayListener) {
        arrayListener.requestError(129, this);
    }

    public void requestAcknowledge() {
        this.getArrayRequestTracker().requestAcknowledge();
    }

    public void errorAcknowledge() {
    }

    public void initialize(boolean bl) {
    }

    public void uninitialize() {
        this.timer.stop();
        this.getArrayRequestTracker().reset();
        this.getCarPlayService().removeCarPlayServiceListener(this, CAR_PLAY_LISTENER_IDS);
    }

    public void indicationError(int n, BAPFunctionListener bAPFunctionListener) {
        this.getArrayRequestTracker().indicationError(n);
    }

    private void transmitStatus(ArrayListener arrayListener, CombinedNumbers_StatusArray combinedNumbers_StatusArray) {
        this.getArrayRequestTracker().reportStatusArray(combinedNumbers_StatusArray);
    }

    private CombinedNumbers_ChangedArray getCombinedNumbersFullRangeUpdate() {
        CombinedNumbers_ChangedArray combinedNumbers_ChangedArray = this.dequeueBAPEntity();
        combinedNumbers_ChangedArray.getArrayHeader().setFullRangeUpdate(true);
        return combinedNumbers_ChangedArray;
    }

    private void refreshFromFile() {
        if (!this.computeFullMixedCallsList(false)) {
            return;
        }
        CpvcTelMarker.jlog("recents refresh list=" + this.fullCombinedNumbers.getSize());
        this.getArrayRequestTracker().reportChangedArray(this.getCombinedNumbersFullRangeUpdate());
    }

    private static int mapCallMode(int appleType) {
        switch (appleType) {
            case 1: return CombinedNumbers_Data.CALL_MODE_RECEIVED_CALL;
            case 2: return CombinedNumbers_Data.CALL_MODE_DIALED_NUMBER;
            case 3: return CombinedNumbers_Data.CALL_MODE_MISSED_CALL;
            default: return CombinedNumbers_Data.CALL_MODE_UNKNOWN_CALL_MODE;
        }
    }

    private static int mapNumberType(String label) {
        if (label == null || label.length() == 0) {
            return CombinedNumbers_Data.NUMBER_TYPE_UNKNOWN_NUMBER_TYPE;
        }
        String l = label.toLowerCase();
        if (l.indexOf("mobile") >= 0 || l.indexOf("iphone") >= 0 || l.indexOf("cell") >= 0) {
            return CombinedNumbers_Data.NUMBER_TYPE_MOBILE;
        }
        if (l.indexOf("work") >= 0 || l.indexOf("office") >= 0) {
            return CombinedNumbers_Data.NUMBER_TYPE_OFFICE;
        }
        if (l.indexOf("home") >= 0) {
            return CombinedNumbers_Data.NUMBER_TYPE_HOME;
        }
        if (l.indexOf("fax") >= 0) {
            return CombinedNumbers_Data.NUMBER_TYPE_FAX;
        }
        if (l.indexOf("pager") >= 0) {
            return CombinedNumbers_Data.NUMBER_TYPE_PAGER;
        }
        if (l.indexOf("main") >= 0 || l.indexOf("other") >= 0) {
            return CombinedNumbers_Data.NUMBER_TYPE_GENERAL;
        }
        return CombinedNumbers_Data.NUMBER_TYPE_UNKNOWN_NUMBER_TYPE;
    }

    private static int parseIntSafe(String s, int def) {
        try {
            return Integer.parseInt(s.trim());
        } catch (Throwable t) {
            return def;
        }
    }

    private static String[] splitFields(String s, int maxFields) {
        String[] out = new String[maxFields];
        int n = 0;
        int start = 0;
        int len = s.length();
        for (int i = 0; i < len && n < maxFields - 1; ++i) {
            if (s.charAt(i) == '|') {
                out[n++] = s.substring(start, i);
                start = i + 1;
            }
        }
        out[n++] = s.substring(start);
        for (int i = n; i < maxFields; ++i) {
            out[i] = "";
        }
        return out;
    }

    private static String buildDisplayName(String number, String name, int occ, String timesuffix) {
        String base;
        if (name != null && name.length() != 0) {
            base = name;
        } else if (number != null && number.length() != 0) {
            base = number;
        } else {
            base = "";
        }
        if (occ > 1) {
            base = base + " (" + occ + ")";
        }
        if (timesuffix != null && timesuffix.length() != 0) {
            if (base.length() == 0) {
                return timesuffix;
            }
            return base + " - " + timesuffix;
        }
        return base;
    }

    private static String lastTzMode = "";

    private static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    private static long ppsNowEpochSec() {
        long v = CpvcTelMarker.readPpsInt(CpvcTelMarker.PPS_DEVICE,
                "DeviceTimeSecondsSinceReferenceDate", Integer.MIN_VALUE);
        if (v == Integer.MIN_VALUE) {
            return Long.MIN_VALUE;
        }
        if (v >= 1600000000L && v <= 2100000000L) {
            return v;
        }
        if (v >= 600000000L && v < 1600000000L) {
            return v + 978307200L;
        }
        return Long.MIN_VALUE;
    }

    private static String localTimeSuffix(String sd, String sm, String sy, String sh, String smin, String fallback) {
        int d = CpvcCombinedNumbers.parseIntSafe(sd, 0);
        int m = CpvcCombinedNumbers.parseIntSafe(sm, 0);
        int y = CpvcCombinedNumbers.parseIntSafe(sy, 0);
        int hh = CpvcCombinedNumbers.parseIntSafe(sh, -1);
        int mi = CpvcCombinedNumbers.parseIntSafe(smin, -1);
        if (d <= 0 || m <= 0 || y <= 0 || hh < 0 || mi < 0) {
            return fallback;
        }
        try {
            Calendar utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
            utc.clear();
            utc.set(y, m - 1, d, hh, mi, 0);
            long epochMs = utc.getTime().getTime();
            int ppsMin = CpvcTelMarker.readPpsInt(CpvcTelMarker.PPS_DEVICE,
                    "DeviceTimeTimeZoneOffsetMinutes", Integer.MIN_VALUE);
            Calendar loc;
            String mode;
            if (ppsMin != Integer.MIN_VALUE) {
                int offSec = ppsMin * 60;
                loc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                loc.setTime(new Date(epochMs + (long)offSec * 1000L));
                mode = "pps-tz:" + offSec;
            } else {
                loc = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                loc.setTime(new Date(epochMs));
                mode = "j9tz";
            }
            int ld = loc.get(Calendar.DAY_OF_MONTH);
            int lm = loc.get(Calendar.MONTH) + 1;
            int ly = loc.get(Calendar.YEAR);
            int lh = loc.get(Calendar.HOUR_OF_DAY);
            int lmi = loc.get(Calendar.MINUTE);
            Calendar nowL;
            String nowMode;
            long ppsNow = CpvcCombinedNumbers.ppsNowEpochSec();
            if (ppsNow != Long.MIN_VALUE) {
                int offSecNow = ppsMin != Integer.MIN_VALUE ? ppsMin * 60 : 0;
                nowL = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                nowL.setTime(new Date((ppsNow + (long)offSecNow) * 1000L));
                nowMode = "pps-now";
            } else if (ppsMin != Integer.MIN_VALUE) {
                int offSecNow = ppsMin * 60;
                nowL = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                nowL.setTime(new Date(System.currentTimeMillis() + (long)offSecNow * 1000L));
                nowMode = "j9+pps-tz";
            } else {
                // No offset from the phone: use UTC explicitly instead of the zoneinfo-dependent default.
                nowL = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
                nowMode = "j9";
            }
            int nd = nowL.get(Calendar.DAY_OF_MONTH);
            int nm = nowL.get(Calendar.MONTH) + 1;
            int ny = nowL.get(Calendar.YEAR);
            boolean today = ld == nd && lm == nm && ly == ny;
            String suffix = CpvcCombinedNumbers.two(lh) + ":" + CpvcCombinedNumbers.two(lmi);
            if (!today) {
                suffix = suffix + " / " + CpvcCombinedNumbers.two(ld) + "." + CpvcCombinedNumbers.two(lm) + ".";
            }
            if (!mode.equals(CpvcCombinedNumbers.lastTzMode)) {
                CpvcCombinedNumbers.lastTzMode = mode;
                CpvcTelMarker.jlog("tz mode=" + mode + " today=" + (today ? "1" : "0")
                        + " nowsrc=" + nowMode);
            }
            return suffix;
        } catch (Throwable t) {
            return fallback;
        }
    }

    private static String readFileSnapshot() {
        BufferedReader br = null;
        StringBuffer sb = new StringBuffer();
        try {
            br = new BufferedReader(new InputStreamReader(new FileInputStream(CpvcTelMarker.RECENTS), "UTF-8"));
            String line;
            while ((line = br.readLine()) != null) {
                sb.append(line);
                sb.append('\n');
            }
        } catch (Throwable t) {
            return "";
        } finally {
            if (br != null) {
                try { br.close(); } catch (Throwable t2) {}
            }
        }
        return sb.toString();
    }

    private boolean computeFullMixedCallsList(boolean force) {
        String snap = CpvcCombinedNumbers.readFileSnapshot();
        if (!force && snap.equals(this.lastSnapshot)) {
            return false;
        }
        this.lastSnapshot = snap;
        this.fullCombinedNumbers.clear();
        if (snap.length() == 0) {
            return true;
        }
        int seq = 0;
        int from = 0;
        while (from < snap.length() && seq < MAX_RECENTS) {
            int nl = snap.indexOf('\n', from);
            if (nl < 0) nl = snap.length();
            String line = snap.substring(from, nl);
            from = nl + 1;
            if (line.length() == 0 || line.startsWith("count::")) {
                continue;
            }

            String[] f = CpvcCombinedNumbers.splitFields(line, 14);
            CombinedNumbers_Data combinedNumbers_Data = new CombinedNumbers_Data(null);
            int occ = CpvcCombinedNumbers.parseIntSafe(f[11], 1);
            if (occ <= 0) occ = 1;
            int appleIndex = CpvcCombinedNumbers.parseIntSafe(f[12], -1);
            String suffix = CpvcCombinedNumbers.localTimeSuffix(f[3], f[4], f[5], f[6], f[7], f[13]);
            String display = CpvcCombinedNumbers.buildDisplayName(f[1], f[2], occ, suffix);
            this.setTelNumberAndPbName(combinedNumbers_Data, f[1], display);
            combinedNumbers_Data.numberType = CpvcCombinedNumbers.mapNumberType(f[9]);
            combinedNumbers_Data.callMode = CpvcCombinedNumbers.mapCallMode(CpvcCombinedNumbers.parseIntSafe(f[0], 0));
            combinedNumbers_Data.day = 255;
            combinedNumbers_Data.month = 255;
            combinedNumbers_Data.year = 255;
            combinedNumbers_Data.hour = 255;
            combinedNumbers_Data.minute = 255;
            combinedNumbers_Data.second = 255;
            int posId;
            if (appleIndex >= 0 && appleIndex < 65535) {
                posId = appleIndex + 1;
            } else {
                ++seq;
                posId = seq;
            }
            if (appleIndex >= 0) {
                ++seq;
            }
            this.fullCombinedNumbers.putElement(posId, combinedNumbers_Data, 0L);
        }
        return true;
    }

    protected void setTelNumberAndPbName(CombinedNumbers_Data combinedNumbers_Data, String string, String string2) {
        com.mst2.carplay.bridge.BapStr.set(combinedNumbers_Data.telNumber, string);
        if (string2 != null && string2.length() != 0) {
            com.mst2.carplay.bridge.BapStr.set(combinedNumbers_Data.pbName, string2);
        } else {
            combinedNumbers_Data.pbName.setNullString();
        }
    }

    private static int maximumElementsForRecordAddress(int n) {
        switch (n) {
            case 0: return 4;
            case 1: return 5;
            case 2: return 12;
            case 15: return 300;
            default: return 0;
        }
    }

    public int compare(BAPArrayElement bAPArrayElement, BAPArrayElement bAPArrayElement2, int n) {
        int n2;
        CombinedNumbers_Data combinedNumbers_Data = (CombinedNumbers_Data)bAPArrayElement;
        CombinedNumbers_Data combinedNumbers_Data2 = (CombinedNumbers_Data)bAPArrayElement2;
        boolean bl = combinedNumbers_Data.pbName.toString().compareTo(combinedNumbers_Data2.pbName.toString()) == 0;
        boolean bl2 = combinedNumbers_Data.numberType == combinedNumbers_Data2.numberType;
        boolean bl3 = combinedNumbers_Data.callMode == combinedNumbers_Data2.callMode;
        boolean bl4 = combinedNumbers_Data.telNumber.toString().compareTo(combinedNumbers_Data2.telNumber.toString()) == 0;
        boolean bl5 = combinedNumbers_Data.day == combinedNumbers_Data2.day && combinedNumbers_Data.month == combinedNumbers_Data2.month && combinedNumbers_Data.year == combinedNumbers_Data2.year && combinedNumbers_Data.hour == combinedNumbers_Data2.hour && combinedNumbers_Data.minute == combinedNumbers_Data2.minute && combinedNumbers_Data.second == combinedNumbers_Data2.second;
        switch (n) {
            case -1: {
                if (!(bl4 && bl5 || bl && bl3)) {
                    n2 = 0;
                    break;
                }
                if (!(bl && bl3 && bl2)) {
                    n2 = 1;
                    break;
                }
                if (!bl4 || !bl5) {
                    n2 = 2;
                    break;
                }
                n2 = -1;
                break;
            }
            case 1: {
                if (!bl4 || !bl5) {
                    n2 = 0;
                    break;
                }
                if (!(bl && bl3 && bl2)) {
                    n2 = n;
                    break;
                }
                n2 = -1;
                break;
            }
            case 2: {
                if (!(bl && bl3 && bl2)) {
                    n2 = 0;
                    break;
                }
                if (!bl4 || !bl5) {
                    n2 = n;
                    break;
                }
                n2 = -1;
                break;
            }
            default: {
                n2 = !bl || !bl3 || !bl4 || !bl5 || !bl2 ? n : -1;
            }
        }
        return n2;
    }

    public void timerFired(Timer timer) {
        int n = ((Integer)timer.getUserInfo()).intValue();
        switch (n) {
            case 1: {
                this.refreshFromFile();
                break;
            }
        }
    }

    public void processHMIEvent(int n) {
    }

    public void updateCarPlayData(CarPlayService carPlayService, int n) {
        CpvcTelMarker.write(CpvcTelMarker.RECENTS_REQ, "1");
        this.timer.retrigger(new Integer(1));
    }
}
