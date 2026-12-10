package com.veloster.neondrive;

import com.veloster.vehicle.NaviLanes;
import com.veloster.vehicle.NaviSafety;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;

/**
 * Navigation on the Neon Drive road (설정 → 내비 정보): how many lanes, which to take, where the car drives, and the
 * signs that pass on the right. Fed with the patched navigation's cluster copies (sendClusterData: 0 turn, 2 trip,
 * 1 / 4 / 40 cameras and limits, 6127 lane guidance; ADAS SEG / POS for the lane count when there is no lane
 * guidance), advanced with the distance driven. Pure Java: host tests run it.
 */
public final class NaviScene {
    public static final float LANE_M = 3.6f;
    /** Lanes drawn when nothing is known (the classic road). */
    public static final int DEFAULT_LANES = 3, MAX_LANES = 6;
    /** Lane guidance and the ADAS lane count stay this long after their last message. */
    static final long LANES_MS = 60_000L, ADAS_MS = 20_000L, TRIP_MS = 30_000L, TURN_MS = 120_000L;
    /** Signs: first this far ahead, then again every REPEAT_M while the limit holds; removed once behind. */
    static final float SIGN_AHEAD_M = 140f, REPEAT_M = 600f, BEHIND_M = 30f;

    public static final int SIGN_LIMIT = 0, SIGN_CAMERA = 1, SIGN_CURVE_LEFT = 2, SIGN_CURVE_RIGHT = 3,
        SIGN_MERGE_LEFT = 4, SIGN_MERGE_RIGHT = 5;

    /** A roadside sign at `at` metres along the road. */
    public static final class Sign {
        public final int kind, value;
        public double at;
        Sign(int kind, int value, double at) { this.kind = kind; this.value = value; this.at = at; }
    }

    final NaviSafety safety = new NaviSafety();
    NaviLanes lanes;
    long lanesAt = Long.MIN_VALUE;
    private final TreeMap<Integer, Integer> segLanes = new TreeMap<Integer, Integer>();
    private int posOffset = -1, adasLanes;
    private long adasAt = Long.MIN_VALUE;
    private int turnAngleSide;
    /** The next turn as a place on the road (metres), set from its distance when the message arrives. */
    private double turnDistM, turnWorld = Double.NaN;
    private boolean turnDirty;
    /** Road arrows: ARROW_M long, every ARROW_GAP_M in the last ARROWS_M before the turn (as painted before a junction). */
    public static final float ARROW_M = 6f, ARROW_GAP_M = 30f, ARROWS_M = 150f;
    private long turnAt = Long.MIN_VALUE;
    /** Remaining distance and arrival time (sendClusterData 2). */
    private String tripText = "";
    private long tripAt = Long.MIN_VALUE;

    private final List<Sign> signs = new ArrayList<Sign>();
    private boolean cameraDirty;
    private Sign camera;
    private int limitShown, curveShown, mergeShown;
    private double lastLimitAt = Double.NaN;

    private int carLane = -1;

    // ---- inputs ----

    /** One sendClusterData copy (com.veloster.navi.CLUSTER): type, ints, bytes, now (elapsed ms). */
    public void cluster(int type, int[] ints, byte[] bytes, long now) {
        heardAt = now;
        switch (type) {
            case 0:
                if (ints != null && ints.length >= 8) {
                    int code = ints[0];
                    boolean active = code != 0 && code != 2 && code != 8 && code != 9 && ints[3] != 0xffff;
                    if (active) {
                        float d = ints[2] >= 0 && ints[2] < 48 ? ints[2] * 7.5f : 0;
                        float a = d > 180 ? d - 360 : d;
                        turnAngleSide = Math.abs(a) < 15 ? 0 : a > 0 ? 1 : -1;
                        turnAt = now;
                        int unit = ints[4], dec = ints[7] >= 0 && ints[7] <= 9 ? ints[7] : 0;
                        turnDistM = unit == 1 ? ints[3] * 1000.0 + dec * 100.0 : unit == 2 ? (ints[3] + dec / 10.0) * 1609.3
                            : unit == 3 ? ints[3] * 0.3048 : ints[3];
                        turnDirty = true;
                    } else turnWorld = Double.NaN;
                }
                break;
            case 1: safety.trap(ints, now); break;
            case 4: safety.camera(ints, now); cameraDirty = true; break;
            case 40: safety.road(ints, now); break;
            case 2: trip(ints, now); break;
            case 6127: lanes = NaviLanes.from(bytes); lanesAt = now; break;
            default: break;
        }
    }

    /** One ADAS horizon message (com.veloster.navi.RAW from sendClusterADASParser): SEG 0x6E, POS 0x6B. */
    public void adas(int type, byte[] d, long now) {
        heardAt = now;
        if (d == null || d.length < 8) return;
        if (type == 0x6e) {
            int offset = (((d[3] & 1) << 8 | (d[2] & 0xff)) << 4) | ((d[1] >> 4) & 15);
            int dir = (d[5] >> 1) & 7;
            if (dir >= 1 && dir <= 6) segLanes.put(offset, dir);
            while (segLanes.size() > 64) segLanes.remove(segLanes.firstKey());
            refreshAdas(now);
        } else if (type == 0x6b) {
            int offset = ((d[2] & 0xff) << 5) | ((d[1] >> 3) & 31);
            if (posOffset >= 0 && offset + 2000 < posOffset) segLanes.clear();   // the 13-bit offset wrapped
            posOffset = offset;
            refreshAdas(now);
        }
    }

    private void refreshAdas(long now) {
        if (segLanes.isEmpty()) return;
        java.util.Map.Entry<Integer, Integer> e = posOffset >= 0 ? segLanes.floorEntry(posOffset) : null;
        if (e == null) e = segLanes.firstEntry();
        adasLanes = e.getValue();
        adasAt = now;
    }

    private void trip(int[] w, long now) {
        if (w == null || w.length < 9) return;
        if (w[1] == 65535 || w[0] == 15) { tripText = ""; return; }
        String unit = w[0] == 1 ? "km" : w[0] == 2 ? "mi" : w[0] == 3 ? "ft" : "m";
        String dist = w[0] == 1 || w[0] == 2 ? w[1] + "." + Math.max(0, Math.min(9, w[2])) + " " + unit : w[1] + " " + unit;
        String time = w[3] >= 0 && w[3] < 24 && w[4] >= 0 && w[4] < 60 ? String.format(java.util.Locale.US, "%02d:%02d", w[3], w[4]) : "";
        tripText = time.length() > 0 ? time + "  " + dist : dist;
        tripAt = now;
    }

    // ---- state for drawing ----

    /** Long.MIN_VALUE means never (and must not be subtracted from: it overflows). */
    /** Anything from the patched navigation lately (shown in the settings: is the patch talking at all?). */
    private long heardAt = Long.MIN_VALUE;
    public boolean hearing(long now) { return fresh(heardAt, 15_000L, now); }

    static boolean fresh(long at, long ms, long now) { return at != Long.MIN_VALUE && now - at < ms; }

    public boolean lanesActive(long now) { return lanes != null && fresh(lanesAt, LANES_MS, now); }

    /** Lanes to draw: the lane guidance, else the ADAS count, else the classic three. */
    public int laneCount(long now) {
        int n = lanesActive(now) ? lanes.count : fresh(adasAt, ADAS_MS, now) && adasLanes > 0 ? adasLanes : DEFAULT_LANES;
        return Math.max(1, Math.min(MAX_LANES, n));
    }

    /** Lanes to take (lit) for the drawn lane count, or null. */
    public boolean[] take(long now) {
        if (!lanesActive(now)) return null;
        int n = laneCount(now);
        boolean[] t = new boolean[n];
        boolean any = false;
        for (int i = 0; i < n && i < lanes.count; i++) { t[i] = lanes.take(i); any |= t[i]; }
        return any ? t : null;
    }

    /** Icons of a lane (angle codes, -1 none) and whether each is lit; null without lane guidance. */
    public int[] icons(int lane, long now) { return lanesActive(now) && lane < lanes.count ? lanes.icons[lane] : null; }
    public int[] poss(int lane, long now) { return lanesActive(now) && lane < lanes.count ? lanes.poss[lane] : null; }
    public boolean bus(int lane, long now) { return lanesActive(now) && lanes.has(lanes.bus, lane); }

    /** The lane the car drives in: a lane to take (the nearest to where it is), else it stays, centred by default. */
    public int carLane(long now) {
        int n = laneCount(now);
        if (carLane < 0 || carLane >= n) carLane = n / 2;   // centre, or right of centre on an even count
        boolean[] t = take(now);
        if (t != null && !t[carLane]) {
            int best = -1;
            for (int i = 0; i < n; i++) if (t[i] && (best < 0 || Math.abs(i - carLane) < Math.abs(best - carLane))) best = i;
            if (best >= 0) carLane = best;
        }
        return carLane;
    }

    /** Lateral centre of a lane, metres right of the road centre. */
    public static float laneCentre(int lane, int count) { return (lane + 0.5f - count / 2f) * LANE_M; }

    /** Guide line colour in the neon palette after the Korean road ones: neon mint toward a right turn, magenta otherwise. */
    public static final int GUIDE_MINT = 0xff39ffb0, GUIDE_MAGENTA = 0xffff4fd8;
    public int guideColour(long now) { return fresh(turnAt, TURN_MS, now) && turnAngleSide > 0 ? GUIDE_MINT : GUIDE_MAGENTA; }

    public String tripText(long now) { return fresh(tripAt, TRIP_MS, now) ? tripText : ""; }

    /** The limit for roadside signs: the zone limit from the trap message, else the road's. */
    public int roadLimit() { return safety.limit > 0 ? safety.limit : safety.roadLimit; }

    /** Start positions (metres along the road) of the road arrows: before the next turn, with lane guidance. */
    public double[] arrows(double metres, long now) {
        if (Double.isNaN(turnWorld) || !fresh(turnAt, TURN_MS, now) || !lanesActive(now)) return new double[0];
        int n = 0;
        double[] a = new double[(int) (ARROWS_M / ARROW_GAP_M) + 1];
        for (double at = turnWorld - 12 - ARROW_M; at > turnWorld - ARROWS_M && n < a.length; at -= ARROW_GAP_M)
            if (at + ARROW_M > metres - 20) a[n++] = at;
        return java.util.Arrays.copyOf(a, n);
    }

    /** Places and retires signs for the car at `metres`. */
    public void update(double metres, long now) {
        if (turnDirty) { turnDirty = false; turnWorld = metres + turnDistM; }
        int limit = roadLimit();
        if (limit > 0 && (limit != limitShown || Double.isNaN(lastLimitAt) || metres - lastLimitAt > REPEAT_M)) {
            signs.add(new Sign(SIGN_LIMIT, limit, metres + SIGN_AHEAD_M));
            lastLimitAt = metres;
        }
        limitShown = limit;
        if (cameraDirty) {
            cameraDirty = false;
            if (safety.cameraAhead()) {
                double at = metres + (safety.camScale == 1 ? safety.camDistance * 1000.0 + safety.camDecimal * 100.0 : safety.camDistance);
                int speed = safety.fixedSpeed > 0 ? safety.fixedSpeed : safety.mobileSpeed > 0 ? safety.mobileSpeed : safety.redLightSpeed;
                if (camera == null || camera.value != speed || !signs.contains(camera)) { camera = new Sign(SIGN_CAMERA, Math.max(0, speed), at); signs.add(camera); }
                else camera.at = at;
            } else if (camera != null) { signs.remove(camera); camera = null; }
        }
        if (safety.curve != curveShown) {
            if (safety.curve == 1 || safety.curve == 3) signs.add(new Sign(SIGN_CURVE_RIGHT, 0, metres + SIGN_AHEAD_M * 0.7));
            if (safety.curve == 2 || safety.curve == 4) signs.add(new Sign(SIGN_CURVE_LEFT, 0, metres + SIGN_AHEAD_M * 0.7));
            curveShown = safety.curve;
        }
        if (safety.merge != mergeShown) {
            if (safety.merge == 1) signs.add(new Sign(SIGN_MERGE_RIGHT, 0, metres + SIGN_AHEAD_M * 0.7));
            if (safety.merge == 2) signs.add(new Sign(SIGN_MERGE_LEFT, 0, metres + SIGN_AHEAD_M * 0.7));
            mergeShown = safety.merge;
        }
        for (int i = signs.size() - 1; i >= 0; i--) if (signs.get(i).at < metres - BEHIND_M) {
            if (signs.get(i) == camera) camera = null;
            signs.remove(i);
        }
        while (signs.size() > 12) signs.remove(0);
    }

    public List<Sign> signs() { return signs; }
}
