package com.mnsoft.navi.util;

/** Host-only state for MapPaceTest. */
public final class NaviConfig {
    public static int skip;
    public static boolean getRearViewState() { return skip == 3; }
    public static boolean isEmergencyCallStatus() { return skip == 4; }
    public static boolean getFirstLoadingState() { return skip == 5; }
    public static boolean getVRRouteAllLoadingState() {
        if (skip == 7) throw new IllegalStateException();
        return skip == 6;
    }
}
