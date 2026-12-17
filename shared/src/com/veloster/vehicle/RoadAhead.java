package com.veloster.vehicle;

import java.util.ArrayList;
import java.util.List;

/**
 * The road ahead of the car rebuilt from the navigation's ADAS horizon (ADASIS v2 messages the engine sends to the
 * instrument cluster, copied by the navigation patch v2): segments (SEG 0x6E: lanes, road class, tunnel, bridge, on
 * route), branches (STUB 0x6F: offset, turn angle), the car's place (POS 0x6B) and the curvature profile (PROSHORT
 * 0x6D / 0x7A type 1). No latitude or longitude: the shape is relative to the car, heading up. Plus the guidance the
 * dashboard already gets (next turn distance, lanes, camera distance, limits), placed on that shape.
 *
 * Offsets are metres along the path in 13 bits (they wrap at 8192); only the car's path (POS path index) is used.
 * Curvature: the engine packs value = (curvature >> 2) + 511 (CShortMsgMgr::SetCurveMsg); CURV_UNIT (1/m per step)
 * and CURV_SIGN (+ right) are estimates to check against the steering angle on a drive. Pure Java: host-tested.
 */
public final class RoadAhead {
    public static final int WRAP = 8192;
    /** 1/m per curvature step ((value - 511) * 4 steps): 1e-4 reads a 720 near a parked car as a 12 m corner. */
    public static double CURV_UNIT = 1e-4;
    /** +1: a positive curvature bends right (to check on a drive). */
    public static int CURV_SIGN = 1;
    /** Messages older than this are dropped (the horizon is resent while driving). */
    public static final long STALE_MS = 30_000L;
    public static final float STEP_M = 5f, MAX_AHEAD_M = 1500f;

    static final class Seg { int off, lanes, roadClass, onRoute, tunnel, bridge; long at; }
    static final class Stub { int off, angle, lanes, roadClass, onRoute; long at; }
    static final class Curve { int off, len, v0, v1; long at; }

    private final List<Seg> segs = new ArrayList<Seg>();
    private final List<Stub> stubs = new ArrayList<Stub>();
    private final List<Curve> curves = new ArrayList<Curve>();
    private int pos = -1, path = -1;
    private long posAt;

    /** Guidance placed on the road: next turn (distance m, angle deg + right), lanes, camera, limits. */
    public int turnDistM = -1, turnAngle, turnCode;
    public long turnAt;
    public int laneCount, cameraDistM = -1, cameraSpeed, limit;
    public boolean[] take;
    public long laneAt, cameraAt, limitAt;

    private static final RoadAhead SHARED = new RoadAhead();
    /** The dashboard's one instance (the navigation broadcasts feed it, the 앞길 page draws it). */
    public static RoadAhead shared() { return SHARED; }

    // ---- feeding ----

    static int u(byte b) { return b & 0xff; }
    static int offset4(byte[] d) { return (((d[3] & 1) << 8 | u(d[2])) << 4) | ((d[1] >> 4) & 15); }
    static int path4(byte[] d) { return ((d[1] & 15) << 2) | ((d[0] >> 6) & 3); }

    /** One ADAS message (type 0x6B / 0x6D / 0x6E / 0x6F / 0x7A) as sent; others are ignored. */
    public synchronized void adas(int type, byte[] d, long now) {
        if (d == null || d.length < 8) return;
        switch (type) {
            case 0x6b: {
                int off = (u(d[2]) << 5) | ((d[1] >> 3) & 31), p = ((d[1] & 7) << 3) | ((d[0] >> 5) & 7);
                if (pos >= 0 && (p != path || ahead(off, pos) < -500)) clear();   // a new path or a jump back: start over
                pos = off; path = p; posAt = now;
                break;
            }
            case 0x6e: {
                if (!mine(path4(d))) return;
                Seg s = new Seg();
                s.off = offset4(d); s.at = now;
                s.roadClass = (d[3] >> 2) & 7; s.lanes = (d[5] >> 1) & 7; s.tunnel = (d[5] >> 6) & 3;
                s.bridge = d[6] & 3; s.onRoute = (d[7] >> 5) & 3;
                replace(segs, s.off, s);
                break;
            }
            case 0x6f: {
                if (!mine(path4(d))) return;
                Stub s = new Stub();
                s.off = offset4(d); s.at = now; s.angle = u(d[4]);
                s.lanes = (d[6] >> 1) & 7; s.roadClass = (d[7] >> 2) & 7; s.onRoute = (d[7] >> 5) & 3;
                for (int i = stubs.size() - 1; i >= 0; i--)   // the same branch sent again
                    if (stubs.get(i).off == s.off && stubs.get(i).angle == s.angle) stubs.remove(i);
                stubs.add(s);
                break;
            }
            case 0x6d: case 0x7a: {
                if (!mine(path4(d)) || ((d[3] >> 2) & 31) != 1) return;   // profile type 1: curvature
                Curve c = new Curve();
                c.off = offset4(d); c.at = now;
                c.v0 = ((d[5] & 3) << 8) | u(d[4]); c.len = ((d[6] & 15) << 6) | ((d[5] >> 2) & 63);
                c.v1 = ((d[7] & 63) << 4) | ((d[6] >> 4) & 15);
                replace(curves, c.off, c);
                break;
            }
            default: break;
        }
        prune(now);
    }

    /** The same filtered reading as the on-screen turn, also for the IL byte path. */
    public synchronized void turn(NaviTurn t, long now) {
        turnDistM = t.metres();
        if (turnDistM < 0) return;
        turnCode = t.code;
        turnAngle = Math.round(t.angle);
        turnAt = now;
    }

    /** The guidance messages (sendClusterData copies): 0 turn, 1 / 40 limits, 4 camera, 6127 lanes. */
    public synchronized void cluster(int type, int[] w, byte[] b, long now) {
        if (type == 0 && w != null && w.length >= 8) {
            turn(NaviTurn.fromInts(w), now);
        } else if (type == 4 && w != null && w.length >= 1) {
            cameraDistM = w[0] == 65535 ? -1 : w[0]; cameraAt = now;
        } else if (type == 1 && w != null && w.length >= 9) {
            cameraSpeed = w[0] > 0 && w[0] < 15 ? w[0] * 10 : 0;
            if (w[8] > 0 && w[8] < 255) { limit = w[8]; limitAt = now; }
        } else if (type == 40 && w != null && w.length >= 1) {
            if (w[0] > 0 && w[0] < 255) { limit = w[0]; limitAt = now; }
        } else if (type == 6127) {
            NaviLanes l = NaviLanes.from(b);
            laneAt = now;
            if (l == null) { laneCount = 0; take = null; return; }
            laneCount = l.count; take = new boolean[l.count];
            for (int i = 0; i < l.count; i++) take[i] = l.take(i);
        }
    }

    private boolean mine(int p) { return path < 0 || p == path; }

    private static <T> void replace(List<T> list, int off, T item) {
        for (int i = 0; i < list.size(); i++) {
            Object o = list.get(i);
            int oo = o instanceof Seg ? ((Seg) o).off : ((Curve) o).off;
            if (oo == off) { list.set(i, item); return; }
        }
        list.add(item);
    }

    private void clear() { segs.clear(); stubs.clear(); curves.clear(); }

    private void prune(long now) {
        if (pos < 0) return;
        for (int i = segs.size() - 1; i >= 0; i--) if (now - segs.get(i).at > STALE_MS) segs.remove(i);
        for (int i = stubs.size() - 1; i >= 0; i--) {
            Stub s = stubs.get(i);
            if (now - s.at > STALE_MS || ahead(s.off, pos) < -50) stubs.remove(i);
        }
        for (int i = curves.size() - 1; i >= 0; i--) {
            Curve c = curves.get(i);
            if (now - c.at > STALE_MS || ahead(c.off + c.len, pos) < -50) curves.remove(i);
        }
        while (stubs.size() > 64) stubs.remove(0);
    }

    /** Metres from `from` to `off` along the path, with the 13-bit wrap; negative is behind. */
    static int ahead(int off, int from) {
        int d = ((off - from) % WRAP + WRAP) % WRAP;
        return d > WRAP - 1500 ? d - WRAP : d;
    }

    // ---- reading ----

    public synchronized boolean live(long now) { return pos >= 0 && now - posAt < STALE_MS; }

    /** A position alone gives no road geometry to draw. */
    public synchronized boolean hasRoad(long now) {
        return live(now) && (!segs.isEmpty() || !stubs.isEmpty() || !curves.isEmpty());
    }

    /** Curvature (1/m, + right) at d metres ahead: linear within a curvature profile entry, 0 elsewhere. */
    synchronized double curvatureAt(float d) {
        for (Curve c : curves) {
            int a = ahead(c.off, pos);
            if (d >= a && d < a + Math.max(1, c.len)) {
                float t = c.len <= 0 ? 0 : (d - a) / c.len;
                int v0 = c.v0 == 1023 ? 511 : c.v0, v1 = c.v1 == 1023 ? v0 : c.v1;
                double v = v0 + (v1 - v0) * t;
                return CURV_SIGN * (v - 511) * 4 * CURV_UNIT;
            }
        }
        return 0;
    }

    /** How far ahead anything is known (the last segment, branch or curve), at most MAX_AHEAD_M. */
    public synchronized float knownAhead() {
        int m = 0;
        for (Seg s : segs) m = Math.max(m, ahead(s.off, pos));
        for (Stub s : stubs) m = Math.max(m, ahead(s.off, pos));
        for (Curve c : curves) m = Math.max(m, ahead(c.off + c.len, pos));
        return Math.min(MAX_AHEAD_M, Math.max(m + 100, 200));
    }

    /** The road ahead as points every STEP_M: x (m, + right), y (m, ahead), heading (rad, + right), from the car. */
    public static final class Shape {
        public float[] x, y, h;
        public int n;
        /** Index of the point nearest d metres ahead. */
        public int at(float d) { return Math.max(0, Math.min(n - 1, Math.round(d / STEP_M))); }
    }

    public synchronized Shape shape(float length) {
        int n = (int) (length / STEP_M) + 1;
        Shape s = new Shape();
        s.x = new float[n]; s.y = new float[n]; s.h = new float[n]; s.n = n;
        double x = 0, y = 0, h = 0;
        for (int i = 0; i < n; i++) {
            s.x[i] = (float) x; s.y[i] = (float) y; s.h[i] = (float) h;
            double k = curvatureAt(i * STEP_M);
            double hm = h + k * STEP_M / 2;   // midpoint heading
            x += Math.sin(hm) * STEP_M; y += Math.cos(hm) * STEP_M; h += k * STEP_M;
        }
        return s;
    }

    /** A segment's attributes at d metres ahead (the nearest segment starting at or before d), or null. */
    public synchronized int[] segmentAt(float d) {
        Seg best = null; int bestA = Integer.MIN_VALUE;
        for (Seg s : segs) { int a = ahead(s.off, pos); if (a <= d && a > bestA) { best = s; bestA = a; } }
        return best == null ? null : new int[] {best.lanes, best.roadClass, best.onRoute, best.tunnel, best.bridge, bestA};
    }

    /** The lane count of the road the car is on (its direction, ADAS SEG), 1..6; 0 unknown or no live horizon. */
    public synchronized int lanesHere(long now) {
        if (!live(now)) return 0;
        int[] seg = segmentAt(0);
        return seg == null || seg[0] < 1 || seg[0] > 6 ? 0 : seg[0];
    }

    /** Branches ahead: {distance m, angle deg (+ right), lanes, road class}. */
    public synchronized List<int[]> branches(float length) {
        List<int[]> out = new ArrayList<int[]>();
        for (Stub s : stubs) {
            int a = ahead(s.off, pos);
            if (a < -20 || a > length) continue;
            int deg = Math.round(s.angle * 360f / 256f);
            if (deg > 180) deg -= 360;
            if (Math.abs(deg) < 4) continue;   // the path itself
            out.add(new int[] {a, deg, s.lanes, s.roadClass});
        }
        return out;
    }

    public synchronized void reset() { clear(); pos = -1; path = -1; turnDistM = -1; cameraDistM = -1; laneCount = 0; take = null; limit = 0; }
}
