package com.veloster.vehicle;

import com.veloster.i18n.UiText;

/**
 * Destination distance and arrival clock, separate from the distance to the next turn.
 * Same fields as the stock cluster's TBT SubInfo, before its display strings lose the hour
 * and mislabel the distance unit. See sung9155/i30-pd-dashboard v1.34.4 (MIT).
 */
public final class NaviTrip {
    public final String distance, arrival;

    private NaviTrip(String distance, String arrival) {
        this.distance = distance;
        this.arrival = arrival;
    }

    private static NaviTrip read(int unit, int whole, int digit, int hour, int minute, int timeType) {
        String distance = NaviTurn.distance(unit, whole, digit);
        // 1 is a wall clock, 2 is a duration, 3 is unavailable. Preserve the actual hour even on long routes.
        String arrival = timeType == 1 && hour >= 0 && hour < 24 && minute >= 0 && minute < 60
                ? Fmt.f("%02d:%02d", hour, minute) : "";
        return distance.isEmpty() && arrival.isEmpty() ? null : new NaviTrip(distance, arrival);
    }

    /** sendClusterData type 2. Fields 5..7 carry compass, point type and clock display preference. */
    public static NaviTrip fromInts(int[] w) {
        if (w == null || w.length < 9) return null;
        return read(w[0], w[1], w[2], w[3], w[4], w[8]);
    }

    /** IL message 0x4D. The high nibble of byte 0 is the unit, the low nibble is the decimal. */
    public static NaviTrip fromIl(byte[] b) {
        if (b == null || b.length < 7) return null;
        return read((b[0] & 255) >> 4, (b[5] & 255) | (b[6] & 255) << 8, b[0] & 15,
                b[1] & 255, b[2] & 255, b[4] & 255);
    }

    public String text() {
        String left = distance.isEmpty() ? "" : UiText.t("남은 거리") + " " + distance;
        if (arrival.isEmpty()) return left;
        return left + (left.isEmpty() ? "" : "  ·  ") + UiText.t("도착") + " " + arrival;
    }
}
