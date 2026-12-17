package com.veloster.vehicle;

import com.veloster.i18n.UiText;

/** Regression cases adapted from sung9155/i30-pd-dashboard v1.34.4 (MIT), using the Veloster's two message formats. */
public final class NaviTripTest {
    private static NaviTurn turn(int steps, int metres) {
        return NaviTurn.fromInts(new int[]{13, 0, steps, metres, 0, 0, 15, 0});
    }

    private static void distances() {
        for (int km : new int[]{1, 4}) {
            NaviTurn t = NaviTurn.fromInts(new int[]{91, 0, 255, km, 1, 0, 15, 0});
            assert t.metres() == km * 1000 && t.distanceText().equals(km + ".0 km");
            assert t.angle == 0 && t.instruction().equals("지하차도 진입");
            assert t.caption("왼쪽 진출").equals("지하차도 진입");
        }
        NaviTurn il = NaviTurn.fromIl(new byte[]{91, 0, 0, -1, 4, 0, 0x10, (byte) 0xf0});
        assert il.metres() == 4000 && il.caption("중앙로").equals("지하차도 진입 · 중앙로");
        NaviTurn side = NaviTurn.fromInts(new int[]{0x55, 0, 0, 10, 0, 0, 0, 0});
        assert side.sideRoad() && side.angle < 0 && !side.instruction().equals("지하차도 진입");
        assert !turn(0, -1).active();
        int[] angles = {0, 1, 3, 8, 9, 12, 15, 18, 22, 23, 24, 26, 30, 36, 39, 42, 45, 47};
        String[] text = {"직진","직진","오른쪽 방향","오른쪽 방향","우회전","우회전","급우회전","급우회전","급우회전",
            "유턴","유턴","급좌회전","급좌회전","좌회전","좌회전","왼쪽 방향","왼쪽 방향","직진"};
        for (int i = 0; i < angles.length; i++) assert turn(angles[i], 100).instruction().equals(text[i]) : angles[i];
        assert turn(3, 200).caption("우회전").equals("오른쪽 방향");
        assert turn(255, 200).caption("대로").equals("대로");
        assert turn(45, 200).caption("사거리").equals("왼쪽 방향 · 사거리");
    }

    private static void zeros() {
        NaviTurn.Filter f = new NaviTurn.Filter();
        NaviTurn far = turn(3, 900), zero = turn(3, 0);
        assert f.update(far, 100) == far;
        assert f.update(zero, 1600) == far && f.update(zero, 3100) == far;
        assert f.update(turn(3, 800), 4600).metres() == 800;
        assert f.expire(12000) == null;
        f.update(turn(3, 20), 13000);
        assert f.update(zero, 14500) == zero;
        f.update(far, 16000);
        assert f.update(turn(45, 0), 17500).metres() == 0;
        f.update(far, 19000);
        assert f.update(zero, 26000) == zero;
        f.update(far, 30000);
        assert f.update(zero, 31000) == far;
        assert f.update(zero, 35500) == far && f.expire(35999) == null;
        assert f.expire(36000) == zero && f.expire(37000) == null;
        f.update(far, 40000);
        assert f.update(zero, 41000) == far;
        assert !f.update(NaviTurn.fromInts(new int[]{9, 0, 0, 0, 0, 0, 0, 0}), 42000).active();
        assert f.expire(48000) == null;
    }

    public static void main(String[] args) {
        UiText.configure("ko","ko");
        distances();
        zeros();
        NaviTrip t = NaviTrip.fromInts(new int[]{0, 900, 0, 17, 40, 255, 0, 1, 1});
        assert t.text().equals("남은 거리 900 m  ·  도착 17:40") : t.text();
        assert NaviTrip.fromIl(new byte[]{0, 17, 40, 0, 1, (byte) 0x84, 3, 1}).text().equals(t.text());
        assert NaviTrip.fromIl(new byte[]{0x14, 23, 3, 0, 1, 12, 0}).text().equals("남은 거리 12.4 km  ·  도착 23:03");
        assert NaviTrip.fromInts(new int[]{1, 6, 1, 0, 17, 255, 0, 1, 1}).text().equals("남은 거리 6.1 km  ·  도착 00:17");
        assert NaviTrip.fromInts(new int[]{1, 4, 0, 1, 3, 0, 0, 0, 2}).text().equals("남은 거리 4.0 km");
        assert NaviTrip.fromInts(new int[]{1, 4, 0, 24, 60, 0, 0, 0, 1}).arrival.isEmpty();
        assert NaviTrip.fromInts(new int[]{15, 65535, 15, 255, 255, 42, 255, 3, 3}) == null;
        assert NaviTrip.fromInts(null) == null && NaviTrip.fromInts(new int[8]) == null && NaviTrip.fromIl(new byte[6]) == null;
        UiText.configure("en","en");
        assert t.text().equals("Remaining 900 m  ·  Arrival 17:40");
        assert turn(45, 100).caption(null).equals("Bear left");
        System.out.println("PASS navigation turn distances, zero expiry, turn captions, trip distance and arrival clock");
    }
}
