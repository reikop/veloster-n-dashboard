import com.veloster.vehicle.NaviLanes;
import com.veloster.vehicle.NaviSafety;

/** Lane guidance (sendClusterData 6127) and cameras / limits (types 1, 4, 40) as the turn card reads them. */
public final class NaviGuidanceTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    public static void main(String[] a) {
        byte[] d = new byte[81];
        d[1] = 3; d[2] = 0x01;                        // 3 lanes, right pocket 1
        d[3] = 1; d[19] = 4;                          // lane 1: left, may
        d[4] = 2 | (1 << 2); d[22] = 0; d[23] = 2;    // lane 2: ahead (take) + slight left (may)
        d[5] = 0; d[25] = 3;                          // lane 3: right, not on the route
        d[71] = 4;                                    // bus priority on lane 3
        NaviLanes l = NaviLanes.from(d);
        check(l != null && l.count == 3 && l.rightPocket == 1, "parsed");
        check(!l.take(0) && l.take(1) && !l.take(2), "take lane 2 only");
        check(l.best(0) == 1 && l.best(2) == 0, "possibilities");
        check(l.icons[1][0] == 0 && l.icons[1][1] == 2 && l.icons[1][2] == -1, "lane 2 icons, empty third");
        check(l.has(l.bus, 2) && !l.has(l.bus, 1), "bus lane");
        check(l.takeText().equals("2"), "take text");
        check(NaviLanes.angle(3) == 90 && NaviLanes.angle(4) == -90 && NaviLanes.angle(7) == -180 && NaviLanes.angle(0) == 0, "angles");
        byte[] clear = new byte[81];
        check(NaviLanes.from(clear) == null && NaviLanes.from(new byte[10]) == null, "clear and short give none");
        NaviLanes plain = NaviLanes.plain(3);
        check(plain.count == 3 && plain.takeText().length() == 0 && plain.icons[0][0] == 0 && plain.icons[0][1] == -1, "road lane count: plain lanes");
        check(NaviLanes.plain(0) == null && NaviLanes.plain(12).count == 8, "plain lane bounds");

        NaviSafety s = new NaviSafety();
        // 11/29 car: type 1 with [8] = 30 (school zone?) and no camera; type 40 road limit 50
        int[] trap = new int[22]; trap[2] = 3; trap[8] = 30; trap[11] = 1; trap[12] = 5; trap[19] = 40;
        s.trap(trap, 1000);
        s.road(new int[] {50, 0, 0, 1, 410, 1, 0, 7, 3, 0, 0}, 1000);
        check(s.shownLimit() == 30 && !s.cameraAhead() && s.warning() == null && s.any(), "zone limit over the road limit");
        trap[8] = 0; s.trap(trap, 2000);
        check(s.shownLimit() == 50, "road limit when no zone limit");
        // fixed camera 60 km/h at 210 m, right curve
        trap[0] = 6; trap[6] = 1; s.trap(trap, 3000);
        s.camera(new int[] {210, 0, 0}, 3000);
        check(s.cameraAhead() && s.shownLimit() == 60 && s.cameraText().equals("210 m"), "camera: " + s.cameraText());
        check("오른쪽 급커브".equals(s.warning()), "curve warning");
        check("과속 단속".equals(s.cameraKind()), "camera kind: speed");
        s.camera(new int[] {65535, 15, 15}, 4000);
        check(!s.cameraAhead() && s.cameraText().length() == 0 && s.shownLimit() == 50, "camera passed");
        trap[0] = 15; trap[6] = 15; trap[7] = 2; s.trap(trap, 5000);
        check("왼쪽 합류".equals(s.warning()) && s.curve == 0, "merge, curve invalid");
        System.out.println("PASS navigation guidance: lane message, possibilities, icons, masks, clear; limits, cameras, warnings");
    }
}
