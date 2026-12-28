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
import de.vw.mib.bap.mqbab2.generated.telephone.serializer.ResumeCall_Result;
import de.vw.mib.bap.mqbab2.telephone.api.ASLTelephoneConstants;

// "Resume" button of the cluster: the counterpart of CpvcCallHold.
public final class CpvcResumeCall
extends Function
implements Method,
ASLTelephoneConstants {

    public BAPEntity init(BAPStageInitializer bAPStageInitializer) {
        return null;
    }

    protected ResumeCall_Result dequeueBAPEntity() {
        return (ResumeCall_Result)this.context.dequeueBAPEntity(this, ResumeCall_Result.class);
    }

    public void setFunctionData(BAPStage bAPStage, Object object) {
    }

    public int getFunctionId() {
        return 32;
    }

    public void process(int n) {
    }

    public void startResult(BAPEntity bAPEntity, MethodListener methodListener) {
        CpvcTelMarker.write(CpvcTelMarker.HOLD, "0");
        ResumeCall_Result resumeCall_Result = this.dequeueBAPEntity();
        resumeCall_Result.resumeCall_Result = 0;
        methodListener.result(resumeCall_Result, this);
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
