import com.veloster.vehicle.RoadAhead;
import java.util.List;

/** 앞길: the road ahead rebuilt from ADAS SEG / STUB / POS / PROSHORT messages. */
public final class RoadAheadTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    static byte[] pos(int off, int path) {
        byte[] d = new byte[8];
        d[0] = (byte) (1 | ((path & 7) << 5)); d[1] = (byte) (((path >> 3) & 7) | ((off & 31) << 3)); d[2] = (byte) ((off >> 5) & 255);
        d[7] = 0x7f;
        return d;
    }
    static byte[] head(int type, int off, int path) {
        byte[] d = new byte[8];
        d[0] = (byte) (type | ((path & 3) << 6)); d[1] = (byte) (((path >> 2) & 15) | ((off & 15) << 4));
        d[2] = (byte) ((off >> 4) & 255); d[3] = (byte) ((off >> 12) & 1);
        return d;
    }
    static byte[] seg(int off, int path, int lanes, int tunnel, int bridge) {
        byte[] d = head(2, off, path);
        d[5] = (byte) ((lanes << 1) | (tunnel << 6)); d[6] = (byte) bridge;
        return d;
    }
    static byte[] stub(int off, int path, int angle, int lanes) {
        byte[] d = head(3, off, path);
        d[4] = (byte) angle; d[6] = (byte) (lanes << 1);
        return d;
    }
    static byte[] curve(int off, int path, int v0, int len, int v1) {
        byte[] d = head(4, off, path);
        d[3] |= (byte) (1 << 2);   // profile type 1
        d[4] = (byte) (v0 & 255); d[5] = (byte) (((v0 >> 8) & 3) | ((len & 63) << 2));
        d[6] = (byte) (((len >> 6) & 15) | ((v1 & 15) << 4)); d[7] = (byte) ((v1 >> 4) & 63);
        return d;
    }

    public static void main(String[] a) {
        RoadAhead r = new RoadAhead();
        check(!r.live(0), "nothing yet");
        r.adas(0x6b, pos(1000, 0), 0);
        check(!r.hasRoad(0), "position alone is not road geometry");
        r.adas(0x6e, seg(1000, 0, 2, 0, 0), 0);
        check(r.hasRoad(0) && !r.hasRoad(RoadAhead.STALE_MS + 1), "road data expires");
        r.adas(0x6e, seg(1200, 0, 3, 1, 0), 0);
        r.adas(0x6e, seg(1200, 5, 6, 0, 0), 0);   // another path: ignored
        check(r.live(0), "live");
        check(r.segmentAt(0)[0] == 2 && r.segmentAt(250)[0] == 3 && r.segmentAt(250)[3] == 1, "segments by distance, tunnel");
        check(r.lanesHere(0) == 2 && r.lanesHere(RoadAhead.STALE_MS + 1) == 0, "lanes here, none when stale");
        RoadAhead.Shape s = r.shape(200);
        check(Math.abs(s.x[s.n - 1]) < 0.01 && Math.abs(s.y[s.n - 1] - 200) < 0.01, "no curvature: straight ahead");
        // a right bend: value 761 = +250 x4 steps = 0.1 1/m over 20 m from 100 m ahead: heading +2 rad
        r.adas(0x6d, curve(1100, 0, 761, 20, 761), 0);
        s = r.shape(200);
        float hEnd = s.h[s.n - 1];
        check(Math.abs(hEnd - 2.0) < 0.15 && s.x[s.n - 1] > 50, "right bend turns the road right: h=" + hEnd + " x=" + s.x[s.n - 1]);
        check(Math.abs(s.h[s.at(90)]) < 0.01, "straight before the bend");
        // a branch 64 (90 deg right) at 150 m, and the path itself (angle 0) is not a branch
        r.adas(0x6f, stub(1150, 0, 64, 1), 0);
        r.adas(0x6f, stub(1150, 0, 64, 1), 0);   // sent again
        r.adas(0x6f, stub(1160, 0, 0, 2), 0);
        r.adas(0x6f, stub(1170, 0, 192, 1), 0);  // 270 = 90 deg left
        List<int[]> br = r.branches(500);
        check(br.size() == 2 && br.get(0)[0] == 150 && br.get(0)[1] == 90 && br.get(1)[1] == -90, "branches: " + br.size());
        // the car moves on: things behind go, and the 13-bit offset wraps
        r.adas(0x6b, pos(1300, 0), 1000);
        check(r.branches(500).isEmpty(), "branches behind are dropped");
        RoadAhead w = new RoadAhead();
        w.adas(0x6b, pos(8150, 1), 0);
        w.adas(0x6e, seg(20, 1, 4, 0, 1), 0);   // 62 m ahead across the wrap
        check(w.segmentAt(70) != null && w.segmentAt(70)[0] == 4 && w.segmentAt(70)[4] == 1 && w.segmentAt(10) == null, "wrap");
        // stale
        check(!w.live(RoadAhead.STALE_MS + 1), "stale after 30 s");
        // guidance: turn 300 m right (12 x 7.5 = 90), lanes, limit
        r.cluster(0, new int[] {13, 0, 12, 300, 0, 0, 3, 0}, null, 0);
        check(r.turnDistM == 300 && r.turnAngle == 90, "turn");
        r.cluster(0, new int[] {13, 0, 12, 1, 1, 0, 3, 2}, null, 0);
        check(r.turnDistM == 1200, "turn in km: " + r.turnDistM);
        r.cluster(0, new int[] {0x43, 0, 255, 1, 1, 0, 15, 15}, null, 0);
        check(r.turnAngle == 90 && r.turnDistM == 1000, "code-only right turn and absent decimal");
        r.cluster(0, new int[] {0x46, 0, 255, 100, 3, 0, 15, 15}, null, 0);
        check(r.turnAngle == -90 && r.turnDistM == 30, "code-only left turn in feet");
        r.cluster(0, new int[] {0x43, 0, 255, 1, 2, 0, 15, 5}, null, 0);
        check(r.turnDistM == 2414, "fractional miles");
        r.cluster(9, null, null, 0);
        r.cluster(0, new int[] {9, 0, 0, 65535, 15, 0, 15, 15}, null, 0);
        check(r.turnDistM == -1, "guidance off");
        r.cluster(40, new int[] {50, 0, 0, 1, 410, 1, 0, 7, 3, 0, 0}, null, 0);
        check(r.limit == 50, "limit");
        byte[] lanes = new byte[81]; lanes[1] = 3; lanes[3 + 2] = 2;
        r.cluster(6127, null, lanes, 0);
        check(r.laneCount == 3 && r.take[2] && !r.take[0], "lanes");
        System.out.println("PASS road ahead: segments, path filter, curvature bend, branches, pruning, offset wrap, staleness, guidance");
    }
}
