package com.veloster.vehicle;

/** Pixel geometry shared by the in-dash navigation card, its settings sample and drag handling. */
public final class GuideLayout {
    static final int PAD = 8, GAP = 8, TILE = 56, TEXT = TILE + 11, LANES = 38, WARNING = 26;
    static final int TRIP = 22;
    final int width, height, map, main, body, laneTop, laneRight, warningTop, tripTop;
    final boolean sideBySide;

    /** Widths are measured in the actual typeface before laying out the optional rows. */
    GuideLayout(int maxWidth, boolean road, int turnWidth, int count, int badgeWidth, int warningWidth) {
        this(maxWidth, road, turnWidth, count, badgeWidth, warningWidth, 0);
    }

    GuideLayout(int maxWidth, boolean road, int turnWidth, int count, int badgeWidth, int warningWidth, int tripWidth) {
        int room = Math.max(1, maxWidth - 2 * PAD);
        boolean turn = turnWidth > 0;
        int reserve = badgeWidth > 0 ? badgeWidth + 2 * GAP : 0;
        int row = turn ? TEXT + Math.max(99, Math.min(244, turnWidth)) + reserve : badgeWidth;
        int lanes = count > 0 ? Math.max(90, 38 * count) : 0;
        // After a turn is passed or dismissed the lanes can sit directly beside the badge.
        sideBySide = !turn && count > 0 && badgeWidth > 0 && room >= reserve + 29 * count;
        int laneMin = Math.max(29 * count, count > 0 ? 72 : 0) + (sideBySide ? reserve : 0);
        int min = Math.max(turn ? TEXT + 95 + reserve : badgeWidth, laneMin);
        map = road && room >= min + 68 && (turn || count > 0) ? Math.min(90, room - min) : 0;
        int column = Math.min(room - map, Math.max(row, Math.max(lanes + (sideBySide ? reserve : 0), warningWidth)));
        column = Math.max(column, Math.min(room, tripWidth) - map);
        main = turn || sideBySide ? column - reserve : column;
        width = 2 * PAD + map + column;
        body = badgeWidth > 0 ? 64 : turn ? TILE : 0;
        laneTop = PAD + (sideBySide ? (body - LANES) / 2 : body + (body > 0 && count > 0 ? GAP : 0));
        laneRight = PAD + map + (sideBySide ? main : column);
        int rows = sideBySide ? PAD + body : laneTop + (count > 0 ? LANES : 0);
        warningTop = rows + (rows > PAD && warningWidth > 0 ? GAP : 0);
        int end = warningTop + (warningWidth > 0 ? WARNING : 0);
        tripTop = end + (tripWidth > 0 && end > PAD ? GAP : 0);
        height = tripTop + (tripWidth > 0 ? TRIP : 0) + PAD;
    }

    /** A fractional position inside the available area keeps an edge pinned as the card grows or shrinks. */
    public static final class Bounds {
        public final int right, top, bottom;

        public Bounds(int screenW, int screenH, int cardW, int cardH) {
            right = Math.max(0, screenW - cardW);
            bottom = Math.max(0, screenH - cardH);
            top = Math.min(bottom, Math.round(52f * screenH / 480));
        }

        public int x(int left) { return Math.max(0, Math.min(right, left)); }
        public int y(int upper) { return Math.max(top, Math.min(bottom, upper)); }

        public int anchor(int left, int upper) {
            int ax = right == 0 ? 1000 : Math.round(1000f * x(left) / right);
            int ay = bottom == top ? 1000 : Math.round(1000f * (y(upper) - top) / (bottom - top));
            return ax * 1001 + ay;
        }

        public int left(int anchor) { return x(Math.round((anchor / 1001) * (right / 1000f))); }
        public int upper(int anchor) { return y(top + Math.round((anchor % 1001) * ((bottom - top) / 1000f))); }
    }
}
