package com.veloster.vehicle;

/**
 * The next turn of the navigation's route guidance, as the OEM navigation sends it to the instrument cluster
 * (patched navigation: VnOsdBridge forwards it). No Android imports: host-tested (tests/NaviTurnTest).
 *
 * Both engine paths carry the same eight values: display type (the cluster icon code), side streets, direction
 * (x 7.5 deg), distance integer part (0xffff invalid), unit (0 m, 1 km, 2 mi, 3 ft), combined side streets, bar graph
 * level (15 none) and the distance's first decimal (15 invalid). Byte path 0x4E: b0, b2b1, b3, b5b4, b6 hi / lo,
 * b7 hi / lo. Int path (sendClusterData type 0): ints[0..7] in that order.
 *
 * Icon codes: the cluster's code space as the OEM projection apps (V039 HKMC_DiPO RouteGuidanceAnalyzer) map
 * maneuvers to it, documented by github.com/Chunwol/gen5w-kr (ClusterIcon; facts only, no code taken), e.g. 0x43 right
 * and 0x46 left with the direction invalid (255). The factory navigation on this car (drive log 2026-11-29) also sends
 * small display types: 13 a turn drawn from its direction and side streets (the name is the turn point or "좌회전"),
 * 2 and 8 no turn ahead (distance 0, the direction follows the heading: after a turn until the next one), 9 guidance
 * off (all invalid). Other codes outside the table are drawn from the direction value.
 */
public final class NaviTurn {
    /** This navigation's direction-drawn turn and its no-turn / off display types (drive log 2026-11-29). */
    public static final int CODE_DIRECTION_TURN = 13, CODE_HEADING = 2, CODE_HEADING_2 = 8, CODE_OFF = 9;
    public static final int UNKNOWN = 0, STRAIGHT = 1, TURN = 2, UTURN = 3, ROUNDABOUT = 4, ARRIVE = 5, RAMP_IN = 6,
        RAMP_OUT = 7, HIGHWAY = 8, FERRY = 9, TOLL = 10, REST = 11, OVERPASS = 12, UNDERPASS = 13;
    public static final int M = 0, KM = 1, MI = 2, FT = 3;

    public final int code, kind, sideStreets, unit, bar;
    /** Turn angle in degrees, 0 ahead, positive to the right, +-180 back. */
    public final float angle;
    private final boolean hasDirection;
    public final int distanceInt, distanceDecimal;

    private NaviTurn(int code, int sideStreets, int direction, int distanceInt, int unit, int bar, int decimal) {
        this.code = code & 0xff;
        this.sideStreets = sideStreets;
        this.unit = unit;
        this.bar = bar;
        this.distanceInt = distanceInt;
        this.distanceDecimal = decimal;
        this.kind = kindOf(this.code);
        float a = angleOf(this.code);
        hasDirection = !Float.isNaN(a) || direction >= 0 && direction < 48;
        if (Float.isNaN(a)) {   // not in the table: the engine's direction value, read as a turn angle
            float d = direction >= 0 && direction < 48 ? direction * 7.5f : 0;   // 255: no direction
            a = d > 180 ? d - 360 : d;
        }
        this.angle = a;
    }

    /** Byte path, message 0x4E. Null when too short. */
    public static NaviTurn fromIl(byte[] d) {
        if (d == null || d.length < 8) return null;
        return new NaviTurn(d[0] & 0xff, (d[2] & 0xff) << 8 | (d[1] & 0xff), d[3] & 0xff, (d[5] & 0xff) << 8 | (d[4] & 0xff),
                (d[6] >> 4) & 15, (d[7] >> 4) & 15, d[7] & 15);
    }

    /** Int path, sendClusterData type 0. Null when too short. */
    public static NaviTurn fromInts(int[] w) {
        if (w == null || w.length < 8) return null;
        return new NaviTurn(w[0], w[1], w[2], w[3], w[4], w[6], w[7]);
    }

    /** A turn to show: a known or unknown icon code with a valid distance. */
    public boolean active() {
        return code != 0 && code != CODE_HEADING && code != CODE_HEADING_2 && code != CODE_OFF && validDistance(unit, distanceInt);
    }

    private static boolean validDistance(int unit, int whole) {
        return whole >= 0 && whole < 0xffff && unit >= M && unit <= FT;
    }

    /** Read the unit bits directly: 1.0 km stays 1.0 km, 900 m stays 900 m. */
    static String distance(int unit, int whole, int digit) {
        if (!validDistance(unit, whole)) return "";
        String u = unit == KM ? "km" : unit == MI ? "mi" : unit == FT ? "ft" : "m";
        boolean dec = digit >= 0 && digit <= 9 && (unit == KM || unit == MI);
        return (dec ? whole + "." + digit : String.valueOf(whole)) + " " + u;
    }

    public String distanceText() {
        return active() ? distance(unit, distanceInt, distanceDecimal) : "";
    }

    /** Turn thresholds from sung9155/i30-pd-dashboard v1.34.4, Tbt.label (MIT). */
    public String instruction() {
        if (!active()) return "";
        if (code == 0x5b) return "지하차도 진입";
        if (kind == UTURN) return "유턴";
        if (kind == STRAIGHT) return "직진";
        if (kind != TURN || !hasDirection) return "";
        float a = Math.abs(angle);
        if (a < 10) return "직진";
        if (a >= 170) return "유턴";
        if (a < 67.5f) return angle > 0 ? "오른쪽 방향" : "왼쪽 방향";
        if (a < 112.5f) return angle > 0 ? "우회전" : "좌회전";
        return angle > 0 ? "급우회전" : "급좌회전";
    }

    public boolean sameManeuver(NaviTurn other) {
        return other != null && code == other.code && angle == other.angle && hasDirection == other.hasDirection;
    }

    /** A generic factory turn name may disagree with the measured angle. Keep real junction names. */
    public String caption(String name) {
        String street = name == null ? "" : name.trim();
        String key = instruction();
        if (key.isEmpty()) return street;
        String label = com.veloster.i18n.UiText.t(key);
        if (street.isEmpty() || street.equals(key) || street.equals(label) || street.equals("좌회전")
                || street.equals("우회전") || street.equals("직진") || street.equals("유턴")
                || code == 0x5b && street.equals("왼쪽 진출")) return label;
        return label + " · " + street;
    }

    /**
     * Ignore a brief zero after a distant reading of the same maneuver (sung9155 v1.34.4).
     * The bridge only sends changes. Limit the hold from the last real reading even if zeros
     * repeat, and let the UI expire it when no further message arrives.
     */
    public static final class Filter {
        private static final long HOLD_MS = 6000;
        private NaviTurn last, pending;
        private long lastAt;

        public NaviTurn update(NaviTurn t, long now) {
            if (t.active() && t.metres() == 0 && t.sameManeuver(last)
                    && last.metres() >= 100 && now >= lastAt && now - lastAt < HOLD_MS) {
                pending = t;
                return last;
            }
            pending = null;
            last = t;
            lastAt = now;
            return t;
        }

        public NaviTurn expire(long now) {
            return pending != null && now - lastAt >= HOLD_MS ? update(pending, now) : null;
        }
    }

    /** A missing decimal (15) contributes nothing, including at the 300 m pace note threshold. */
    public int metres() {
        if (!active()) return -1;
        int decimal = distanceDecimal >= 0 && distanceDecimal <= 9 ? distanceDecimal : 0;
        switch (unit) {
            case KM: return distanceInt * 1000 + decimal * 100;
            case MI: return Math.round((distanceInt + decimal / 10f) * 1609.344f);
            case FT: return Math.round(distanceInt * .3048f);
            default: return distanceInt;
        }
    }

    /** Ramp, arrive, grade and highway icons: -1 left, 0 centre, 1 right. */
    public int side() {
        switch (code) {
            case 0xa1: case 0xa4: case 0x71: case 0xad: case 0x51: case 0x54: case 0x57: case 0x5a: return 1;
            case 0xa2: case 0xa5: case 0x72: case 0xae: case 0x52: case 0x55: return -1;
            default: return 0;
        }
    }

    /** Over / underpass side road (as opposed to its entry). */
    public boolean sideRoad() { return code == 0x51 || code == 0x52 || code == 0x54 || code == 0x55; }

    static int kindOf(int c) {
        if (c == CODE_DIRECTION_TURN) return TURN;
        if (c == 0x41 || c == 0xac) return STRAIGHT;
        if (c >= 0x42 && c <= 0x47 || c == 0x90 || c == 0x91) return TURN;
        if (c == 0x48 || c == 0x49) return UTURN;
        if (c >= 0x60 && c <= 0x69 || c >= 0xc0 && c <= 0xcb) return ROUNDABOUT;
        if (c >= 0x70 && c <= 0x72) return ARRIVE;
        if (c >= 0xa0 && c <= 0xa2) return RAMP_IN;
        if (c >= 0xa3 && c <= 0xa5) return RAMP_OUT;
        if (c == 0xad || c == 0xae) return HIGHWAY;
        if (c == 0xb0) return FERRY;
        if (c == 0xb2) return TOLL;
        if (c == 0xb7) return REST;
        if (c == 0x51 || c == 0x52 || c == 0x57 || c == 0x58) return OVERPASS;
        if (c == 0x54 || c == 0x55 || c == 0x5a || c == 0x5b) return UNDERPASS;
        return UNKNOWN;
    }

    /** The arrow's angle for a code; NaN when the table has none. */
    static float angleOf(int c) {
        switch (c) {
            case 0x41: case 0xac: case 0x58: case 0x5b: case 0xa0: case 0xa3: case 0x70: case 0xb0: case 0xb2: case 0xb7: return 0;
            case 0x42: return 45; case 0x43: return 90; case 0x44: return 135;
            case 0x45: return -135; case 0x46: return -90; case 0x47: return -45;
            case 0x90: return 30; case 0x91: return -30;
            case 0x48: case 0x49: return 180;
            // roundabout exits (right-hand traffic 0x60..0x69, left-hand 0xc0..0xcb)
            case 0x60: return 45; case 0x61: case 0xc0: case 0xc1: return 0; case 0x62: return 45; case 0x63: case 0xc3: return 90;
            case 0x64: case 0xc4: return 135; case 0x65: return 160; case 0x66: case 0xc6: return 180; case 0x67: return -160;
            case 0x68: case 0xc8: return -135; case 0x69: case 0xc9: return -90; case 0xcb: return -30;
            case 0xa1: case 0xa4: case 0x71: case 0xad: case 0x51: case 0x54: case 0x57: case 0x5a: return 30;
            case 0xa2: case 0xa5: case 0x72: case 0xae: case 0x52: case 0x55: return -30;
            default: return Float.NaN;
        }
    }
}
