/*
 * Made by xPaiiN <3
 * github.com/xPaiiN/mst2-carplay-vc
 * v3.0
 */
package org.dsi.ifc.carplay;

import com.mst2.carplay.display.Mst2DisplayScale;

// Stock data class with the screen CarPlay is told about. Added: the display scale, applied when a session starts.
public class ServiceConfiguration {
    public AppStateRequest[] initialAppState;
    public ResourceRequest[] initialResources;
    public int screenResolution;
    public int xResolution;
    public int yResolution;
    public int xOffset;
    public int yOffset;
    public String displayName;
    public boolean useRightHandDrive;
    public int touchpadXResolution;
    public int touchpadYResolution;
    public String[] bluetoothIdentities;
    public boolean startInNightMode;
    public int physicalDisplayHeight;
    public int physicalDisplayWidth;
    public int inputFeatures;

    public ServiceConfiguration() {
        this.initialAppState = null;
        this.initialResources = null;
        this.screenResolution = 0;
        this.xResolution = 0;
        this.yResolution = 0;
        this.xOffset = 0;
        this.yOffset = 0;
        this.displayName = "";
        this.useRightHandDrive = false;
        this.touchpadXResolution = 0;
        this.touchpadYResolution = 0;
        this.bluetoothIdentities = null;
        this.startInNightMode = false;
        this.physicalDisplayHeight = 0;
        this.physicalDisplayWidth = 0;
        this.inputFeatures = 0;
    }

    public ServiceConfiguration(AppStateRequest[] initialAppState, ResourceRequest[] initialResources,
            int screenResolution, int xOffset, int yOffset, String displayName, boolean useRightHandDrive,
            int touchpadXResolution, int touchpadYResolution, String[] bluetoothIdentities,
            boolean startInNightMode, int physicalDisplayHeight, int physicalDisplayWidth, int inputFeatures) {
        this.initialAppState = initialAppState;
        this.initialResources = initialResources;
        this.screenResolution = screenResolution;
        this.xResolution = 0;
        this.yResolution = 0;
        this.xOffset = xOffset;
        this.yOffset = yOffset;
        this.displayName = displayName;
        this.useRightHandDrive = useRightHandDrive;
        this.touchpadXResolution = touchpadXResolution;
        this.touchpadYResolution = touchpadYResolution;
        this.bluetoothIdentities = bluetoothIdentities;
        this.startInNightMode = startInNightMode;
        this.physicalDisplayHeight = physicalDisplayHeight;
        this.physicalDisplayWidth = physicalDisplayWidth;
        this.inputFeatures = inputFeatures;
    }

    // The CarPlay start path uses this constructor.
    public ServiceConfiguration(AppStateRequest[] initialAppState, ResourceRequest[] initialResources,
            int screenResolution, int xResolution, int yResolution, int xOffset, int yOffset,
            String displayName, boolean useRightHandDrive, int touchpadXResolution, int touchpadYResolution,
            String[] bluetoothIdentities, boolean startInNightMode, int physicalDisplayHeight,
            int physicalDisplayWidth, int inputFeatures) {
        this.initialAppState = initialAppState;
        this.initialResources = initialResources;
        this.screenResolution = screenResolution;
        this.xResolution = xResolution;
        this.yResolution = yResolution;
        this.xOffset = xOffset;
        this.yOffset = yOffset;
        this.displayName = displayName;
        this.useRightHandDrive = useRightHandDrive;
        this.touchpadXResolution = touchpadXResolution;
        this.touchpadYResolution = touchpadYResolution;
        this.bluetoothIdentities = bluetoothIdentities;
        this.startInNightMode = startInNightMode;
        this.physicalDisplayHeight = physicalDisplayHeight;
        this.physicalDisplayWidth = physicalDisplayWidth;
        this.inputFeatures = inputFeatures;
        Mst2DisplayScale.apply(this);
    }

    public AppStateRequest[] getInitialAppState() {
        return this.initialAppState;
    }

    public ResourceRequest[] getInitialResources() {
        return this.initialResources;
    }

    public int getScreenResolution() {
        return this.screenResolution;
    }

    public int getXResolution() {
        return this.xResolution;
    }

    public int getYResolution() {
        return this.yResolution;
    }

    public int getXOffset() {
        return this.xOffset;
    }

    public int getYOffset() {
        return this.yOffset;
    }

    public String getDisplayName() {
        return this.displayName;
    }

    public boolean isUseRightHandDrive() {
        return this.useRightHandDrive;
    }

    public int getTouchpadXResolution() {
        return this.touchpadXResolution;
    }

    public int getTouchpadYResolution() {
        return this.touchpadYResolution;
    }

    public String[] getBluetoothIdentities() {
        return this.bluetoothIdentities;
    }

    public boolean isStartInNightMode() {
        return this.startInNightMode;
    }

    public int getPhysicalDisplayWidth() {
        return this.physicalDisplayWidth;
    }

    public int getPhysicalDisplayHeight() {
        return this.physicalDisplayHeight;
    }

    public int getInputFeatures() {
        return this.inputFeatures;
    }

    public String toString() {
        StringBuffer b = new StringBuffer(1000);
        b.append("ServiceConfiguration");
        b.append('(');
        b.append("initialAppState");
        b.append('[');
        if (this.initialAppState != null) {
            b.append(this.initialAppState.length);
        }
        b.append(']');
        b.append('=');
        b.append('{');
        if (this.initialAppState != null) {
            int n = this.initialAppState.length;
            int last = n - 1;
            for (int i = 0; i < n; i++) {
                b.append(this.initialAppState[i]);
                if (i < last) {
                    b.append(',');
                }
            }
        } else {
            b.append(this.initialAppState);
        }
        b.append('}');
        b.append(',');
        b.append("initialResources");
        b.append('[');
        if (this.initialResources != null) {
            b.append(this.initialResources.length);
        }
        b.append(']');
        b.append('=');
        b.append('{');
        if (this.initialResources != null) {
            int n = this.initialResources.length;
            int last = n - 1;
            for (int i = 0; i < n; i++) {
                b.append(this.initialResources[i]);
                if (i < last) {
                    b.append(',');
                }
            }
        } else {
            b.append(this.initialResources);
        }
        b.append('}');
        b.append(',');
        b.append("screenResolution");
        b.append('=');
        b.append(this.screenResolution);
        b.append(',');
        b.append("xResolution");
        b.append('=');
        b.append(this.xResolution);
        b.append(',');
        b.append("yResolution");
        b.append('=');
        b.append(this.yResolution);
        b.append(',');
        b.append("xOffset");
        b.append('=');
        b.append(this.xOffset);
        b.append(',');
        b.append("yOffset");
        b.append('=');
        b.append(this.yOffset);
        b.append(',');
        b.append("displayName");
        b.append('=');
        b.append('"');
        b.append(this.displayName);
        b.append('"');
        b.append(',');
        b.append("useRightHandDrive");
        b.append('=');
        b.append(this.useRightHandDrive);
        b.append(',');
        b.append("touchpadXResolution");
        b.append('=');
        b.append(this.touchpadXResolution);
        b.append(',');
        b.append("touchpadYResolution");
        b.append('=');
        b.append(this.touchpadYResolution);
        b.append(',');
        b.append("bluetoothIdentities");
        b.append('[');
        if (this.bluetoothIdentities != null) {
            b.append(this.bluetoothIdentities.length);
        }
        b.append(']');
        b.append('=');
        b.append('{');
        if (this.bluetoothIdentities != null) {
            int n = this.bluetoothIdentities.length;
            int last = n - 1;
            for (int i = 0; i < n; i++) {
                b.append('"');
                b.append(this.bluetoothIdentities[i]);
                b.append('"');
                if (i < last) {
                    b.append(',');
                }
            }
        } else {
            b.append(this.bluetoothIdentities);
        }
        b.append('}');
        b.append(',');
        b.append("startInNightMode");
        b.append('=');
        b.append(this.startInNightMode);
        b.append(',');
        b.append("physicalDisplayHeight");
        b.append('=');
        b.append(this.physicalDisplayHeight);
        b.append(',');
        b.append("physicalDisplayWidth");
        b.append('=');
        b.append(this.physicalDisplayWidth);
        b.append(',');
        b.append("inputFeatures");
        b.append('=');
        b.append(this.inputFeatures);
        b.append(')');
        return b.toString();
    }
}
