package com.veloster.vehicle;

/**
 * Speed cameras, speed limits and road warnings from the navigation's cluster messages (NaviClusterManager
 * .sendClusterData), as the factory code names them:
 *  type 1 (TBT trap info, 22 ints): [0] fixed camera speed / 10 (15 none), [1] mobile camera speed / 10, [2] over-speed
 *    alarm (0 none, 1 alarm, 3 invalid), [3] red light camera speed / 10, [4] non-speed camera bits, [5] warning zone
 *    bits, [6] curve (1 right, 2 left, 3 / 4 continuous right / left, 15 none), [7] merge (1 right, 2 left),
 *    [8] speed limit, [9] bus speed type, [10] limit type, [11] limit unit, [12] speed info type, [16] toll display,
 *    [17] toll, [18] toll currency, [19] TBT bar graph %.
 *  type 4 (camera distance): [0] distance, [1] scale (0 m, 1 km?), [2] decimal; 65535 none.
 *  type 40 (SLIF / ISLW): [0] road speed limit, [1] link class, [3] unit, [4] country, [8] built-up area, [9] tunnel exit.
 * On the car (11/29): type 1 [8] = 30 with [12] = 5 once, [11] = 1; type 40 [0] 30 / 50; type 4 counted down in 10 m.
 */
public final class NaviSafety {
    public int fixedSpeed = -1, mobileSpeed = -1, redLightSpeed = -1, overSpeed, curve, merge, limit, limitInfo;
    public int warningZone, nonSpeed;
    public int camDistance = -1, camScale, camDecimal;
    public int roadLimit;
    public long trapAt, camAt, roadAt;

    static int tens(int v) { return v == 15 || v <= 0 ? -1 : v * 10; }

    public void trap(int[] w, long now) {
        if (w == null || w.length < 13) return;
        fixedSpeed = tens(w[0]); mobileSpeed = tens(w[1]); overSpeed = w[2]; redLightSpeed = tens(w[3]);
        nonSpeed = w[4]; warningZone = w[5]; curve = w[6] == 15 ? 0 : w[6]; merge = w[7] == 3 ? 0 : w[7];
        limit = w[8] > 0 && w[8] < 255 ? w[8] : 0; limitInfo = w[12];
        trapAt = now;
    }

    public void camera(int[] w, long now) {
        if (w == null || w.length < 3) return;
        camDistance = w[0] == 65535 || w[0] < 0 ? -1 : w[0];
        camScale = w[1]; camDecimal = w[2];
        camAt = now;
    }

    public void road(int[] w, long now) {
        if (w == null || w.length < 1) return;
        roadLimit = w[0] > 0 && w[0] < 255 ? w[0] : 0;
        roadAt = now;
    }

    /** The camera's speed when one is announced, else the zone / road limit; 0 none. */
    public int shownLimit() {
        if (cameraAhead()) {
            if (fixedSpeed > 0) return fixedSpeed;
            if (mobileSpeed > 0) return mobileSpeed;
            if (redLightSpeed > 0) return redLightSpeed;
        }
        return limit > 0 ? limit : roadLimit;
    }

    public boolean cameraAhead() {
        return camDistance >= 0 && (fixedSpeed > 0 || mobileSpeed > 0 || redLightSpeed > 0 || nonSpeed != 0);
    }

    /** "300 m", "1.2 km"; empty when no camera distance. */
    public String cameraText() {
        if (camDistance < 0) return "";
        if (camScale == 1) return camDistance + (camDecimal >= 0 && camDecimal <= 9 ? "." + camDecimal : "") + " km";
        return camDistance + " m";
    }

    /** What the camera enforces, as a translation key: "신호 단속", "이동식 단속", "과속 단속", "단속 카메라". */
    public String cameraKind() {
        if (redLightSpeed > 0) return "신호 단속";
        if (mobileSpeed > 0) return "이동식 단속";
        if (fixedSpeed > 0) return "과속 단속";
        return "단속 카메라";
    }

    /** "급커브 오른쪽" style warning key, or null. */
    public String warning() {
        switch (curve) {
            case 1: return "오른쪽 급커브";
            case 2: return "왼쪽 급커브";
            case 3: return "연속 커브 (오른쪽)";
            case 4: return "연속 커브 (왼쪽)";
            default: break;
        }
        if (merge == 1) return "오른쪽 합류";
        if (merge == 2) return "왼쪽 합류";
        return null;
    }

    /** Anything to show: a limit, a camera or a warning. */
    public boolean any() { return shownLimit() > 0 || cameraAhead() || warning() != null; }
}
