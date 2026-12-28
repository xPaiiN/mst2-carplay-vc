/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package de.vw.mib.bap.mqbab2.telephone.functions.carplay;

import de.vw.mib.bap.datatypes.BAPEntity;
import de.vw.mib.bap.functions.BAPFunctionListener;
import de.vw.mib.bap.functions.Method;
import de.vw.mib.bap.functions.MethodListener;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStage;
import de.vw.mib.bap.mqbab2.common.api.stages.BAPStageInitializer;
import de.vw.mib.bap.mqbab2.common.api.stages.Function;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.DialNumber_Result;
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.DialNumber_StartResult;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;

// Calls a number of the call list through the phone library.
public final class CpvcDialNumber
extends Function
implements Method,
ASLTelephoneConstants {

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        return null;
    }

    protected DialNumber_Result dequeueBAPEntity() {
        return (DialNumber_Result)this.context.dequeueBAPEntity(this, DialNumber_Result.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 26;
    }

    public void process(int n) {
    }

    private static String sanitizeNumber(String raw) {
        if (raw == null) return null;
        StringBuffer sb = new StringBuffer(raw.length());
        for (int i = 0; i < raw.length(); ++i) {
            char c = raw.charAt(i);
            if (c == '|' || c == '\n' || c == '\r' || c == ' ') continue;
            sb.append(c);
        }
        return sb.length() == 0 ? null : sb.toString();
    }

    public void startResult(BAPEntity bAPEntity, MethodListener methodListener) {
        DialNumber_StartResult start = (DialNumber_StartResult)bAPEntity;
        String num = null;
        if (start != null && start.telNumber != null
                && !start.telNumber.isNullString()
                && !start.telNumber.isEmptyString()) {
            num = CpvcDialNumber.sanitizeNumber(start.telNumber.toString());
        }
        if (num == null) {
            methodListener.requestError(131, this);
            return;
        }
        CpvcTelMarker.write(CpvcTelMarker.DIAL, num);
        DialNumber_Result result = this.dequeueBAPEntity();
        result.dialNumber_Result = 0;
        methodListener.result(result, this);
    }

    public void abortResult(BAPEntity bAPEntity, MethodListener methodListener) {
        methodListener.requestError(80, this);
    }

    public void indicationError(int n, BAPFunctionListener bAPFunctionListener) {
    }

    public void requestAcknowledge() {
    }

    public void errorAcknowledge() {
    }

    public void initialize(boolean bl) {
    }

    public void uninitialize() {
    }
}
