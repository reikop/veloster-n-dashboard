import com.veloster.neondrive.NaviScene;

/** Neon Drive 내비 정보: lane count, the lane to take, the car's lane, guide colour and the roadside signs. */
public final class NaviSceneTest {
    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    static byte[] lanes(int n, int... takeLanes) {
        byte[] d = new byte[81];
        d[1] = (byte) n;
        for (int i = 0; i < n; i++) { d[19 + 3 * i] = 0; d[3 + i] = 1; }
        for (int t : takeLanes) d[3 + t] = 2;
        return d;
    }

    public static void main(String[] a) {
        NaviScene s = new NaviScene();
        check(s.laneCount(0) == 3 && s.take(0) == null && s.carLane(0) == 1, "nothing known: classic 3 lanes, centre");
        // ADAS: SEG offsets 0 (2 lanes) and 300 (4 lanes); position 120 m -> 2 lanes, then 350 m -> 4
        s.adas(0x6e, seg(0, 2), 1000);
        s.adas(0x6e, seg(300, 4), 1000);
        s.adas(0x6b, pos(120), 1000);
        check(s.laneCount(1000) == 2, "ADAS lanes at 120 m: " + s.laneCount(1000));
        s.adas(0x6b, pos(350), 1100);
        check(s.laneCount(1100) == 4, "ADAS lanes at 350 m");
        check(s.laneCount(1100 + 30_000) == 3, "stale ADAS falls back to 3");
        // lane guidance beats ADAS: 5 lanes, take 4 and 5 (index 3, 4); the car moves to the nearest
        s.cluster(6127, null, lanes(5, 3, 4), 2000);
        check(s.laneCount(2000) == 5 && s.take(2000)[3] && s.take(2000)[4] && !s.take(2000)[0], "guidance lanes");
        check(s.carLane(2000) == 3, "car to the nearest lane to take: " + s.carLane(2000));
        check(Math.abs(NaviScene.laneCentre(3, 5) - 3.6f) < 0.01f && Math.abs(NaviScene.laneCentre(0, 4) + 5.4f) < 0.01f, "lane centres");
        // right turn: green guide line; left / none: pink
        s.cluster(0, new int[] {13, 0, 12, 300, 0, 0, 3, 0}, null, 2000);
        check(s.guideColour(2000) == NaviScene.GUIDE_MINT, "green toward a right turn");
        s.cluster(0, new int[] {13, 0, 36, 300, 0, 0, 3, 0}, null, 2100);
        check(s.guideColour(2100) == NaviScene.GUIDE_MAGENTA, "pink toward a left turn");
        // the engine's clear: guidance ends, the count goes back
        s.cluster(6127, null, new byte[81], 3000);
        check(!s.lanesActive(3000) && s.take(3000) == null, "lane guidance cleared");

        // signs: road limit 50 -> a limit sign 140 m ahead; zone 30 replaces it; repeat after 600 m; retire behind
        NaviScene g = new NaviScene();
        g.cluster(40, new int[] {50, 0, 0, 1, 410, 1, 0, 7, 3, 0, 0}, null, 0);
        g.update(1000, 0);
        check(g.signs().size() == 1 && g.signs().get(0).value == 50 && g.signs().get(0).at == 1140, "limit sign ahead");
        g.update(1100, 10);
        check(g.signs().size() == 1, "no repeat within 600 m");
        int[] trap = new int[22]; trap[0] = 15; trap[1] = 15; trap[3] = 15; trap[6] = 15; trap[8] = 30; trap[12] = 5;
        g.cluster(1, trap, null, 20);
        g.update(1200, 20);
        // the 50 sign (1140) is behind by now and retired; the 30 sign is 140 m ahead
        check(g.signs().size() == 1 && g.signs().get(0).value == 30 && g.signs().get(0).at == 1340, "zone limit sign, old one retired");
        g.update(1850, 30);   // the 30 sign behind, repeated more than 600 m later
        check(g.signs().size() == 1 && g.signs().get(0).value == 30 && g.signs().get(0).at == 1990, "repeat: " + g.signs().size());
        // camera 60 km/h at 210 m: one sign at the camera's place, moved as the distance counts down
        trap[0] = 6; trap[8] = 0; g.cluster(1, trap, null, 40);
        g.cluster(4, new int[] {210, 0, 0}, null, 40);
        g.update(2000, 40);
        NaviScene.Sign cam = null;
        for (NaviScene.Sign x : g.signs()) if (x.kind == NaviScene.SIGN_CAMERA) cam = x;
        check(cam != null && cam.value == 60 && cam.at == 2210, "camera sign at its distance");
        g.cluster(4, new int[] {100, 0, 0}, null, 50);
        g.update(2105, 50);
        int cams = 0; for (NaviScene.Sign x : g.signs()) if (x.kind == NaviScene.SIGN_CAMERA) { cams++; check(x.at == 2205, "re-anchored: " + x.at); }
        check(cams == 1, "one camera sign");
        g.cluster(4, new int[] {65535, 15, 15}, null, 60);
        g.update(2210, 60);
        for (NaviScene.Sign x : g.signs()) check(x.kind != NaviScene.SIGN_CAMERA, "camera passed, sign gone");
        trap[0] = 15; trap[6] = 1; g.cluster(1, trap, null, 70);
        g.update(2300, 70);
        boolean curve = false; for (NaviScene.Sign x : g.signs()) curve |= x.kind == NaviScene.SIGN_CURVE_RIGHT;
        check(curve, "curve warning sign");
        // trip line: 12.3 km, arrival 14:05
        g.cluster(2, new int[] {1, 12, 3, 14, 5, 42, 0, 0, 1}, null, 80);
        check(g.tripText(80).equals("14:05  12.3 km"), "trip: " + g.tripText(80));
        // road arrows: only with lane guidance and a turn, in the last 150 m before it, 6 m long
        NaviScene r = new NaviScene();
        r.cluster(0, new int[] {13, 0, 12, 300, 0, 0, 3, 0}, null, 0);
        r.update(1000, 0);
        check(r.arrows(1000, 0).length == 0, "no arrows without lane guidance");
        r.cluster(6127, null, lanes(3, 2), 0);
        double[] arr = r.arrows(1000, 0);
        check(arr.length == 5 && arr[0] == 1300 - 12 - 6 && arr[4] == 1282 - 120, "arrows before the turn at 1300: " + java.util.Arrays.toString(arr));
        check(r.arrows(1285, 0).length == 1, "passed arrows drop: " + r.arrows(1285, 0).length);
        System.out.println("PASS Neon Drive navigation: ADAS / guidance lane count, lane to take, car lane, guide colour, limit / camera / curve signs, trip");
    }

    static byte[] seg(int offset, int lanes) {
        byte[] d = new byte[8];
        d[0] = 2; d[1] = (byte) ((offset & 15) << 4); d[2] = (byte) ((offset >> 4) & 255); d[3] = (byte) ((offset >> 12) & 1);
        d[5] = (byte) (lanes << 1);
        return d;
    }

    static byte[] pos(int offset) {
        byte[] d = new byte[8];
        d[0] = 1; d[1] = (byte) ((offset & 31) << 3); d[2] = (byte) ((offset >> 5) & 255);
        return d;
    }
}
