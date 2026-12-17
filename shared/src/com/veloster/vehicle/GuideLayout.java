package com.veloster.vehicle;

/** Pixel geometry shared by the in-dash navigation card, its settings sample and drag handling. */
public final class GuideLayout {
    static final int PAD = 8, GAP = 8, TILE = 56, TEXT = TILE + 11, LANES = 38, WARNING = 26;
    static final int TRIP = 22;
    final int width, height, map, main, body, laneTop, laneRight, warningLeft, warningTop, tripTop;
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
        // A little extra width saves a whole row. Keep at least 34 px for each forked arrow.
        int paired = Math.max(72, count * 34) + GAP + warningWidth;
        boolean share = !sideBySide && count > 0 && warningWidth > 0 && paired <= room - map;
        if (share) column = Math.max(column, paired);
        main = turn || sideBySide ? column - reserve : column;
        width = 2 * PAD + map + column;
        body = badgeWidth > 0 ? 64 : turn ? TILE : 0;
        laneTop = PAD + (sideBySide ? (body - LANES) / 2 : body + (body > 0 && count > 0 ? GAP : 0));
        int left = PAD + map;
        int rows = sideBySide ? PAD + body : laneTop + (count > 0 ? LANES : 0);
        warningLeft = share ? left + column - warningWidth : left;
        laneRight = share ? warningLeft - GAP : left + (sideBySide ? main : column);
        warningTop = share ? laneTop + (LANES - WARNING) / 2 : rows + (rows > PAD && warningWidth > 0 ? GAP : 0);
        int end = share ? rows : warningTop + (warningWidth > 0 ? WARNING : 0);
        tripTop = end + (tripWidth > 0 && end > PAD ? GAP : 0);
        height = tripTop + (tripWidth > 0 ? TRIP : 0) + PAD;
    }

    /** The DF dials leave one horizontal band free. Omit both the cell and its gutter for absent data. */
    static final class Ribbon {
        static final int HEIGHT = 2 * PAD + LANES + 2 + WARNING;
        final int width, map, turn, turnWidth, road, roadWidth, badge, trip;

        Ribbon(int room, boolean hasMap, int text, int count, int sign, int warning, int summary) {
            map = hasMap && (text > 0 || count > 0) ? 68 : 0;
            int x = PAD + (map > 0 ? map + GAP : 0);
            turn = x;
            int preferred = text > 0 ? TEXT + Math.min(238, Math.max(138, text)) : 0;
            roadWidth = Math.max(Math.min(224, warning), count > 0 ? Math.max(78, count * (count > 5 ? 32 : 42)) : 0);
            int cells = (preferred > 0 ? 1 : 0) + (roadWidth > 0 ? 1 : 0) + (sign > 0 ? 1 : 0) + (summary > 0 ? 1 : 0);
            int fixed = x + roadWidth + sign + summary + 2 * GAP * Math.max(0, cells - 1) + PAD;
            turnWidth = text > 0 ? Math.min(preferred, Math.max(TEXT + 104, room - fixed)) : 0;
            if (turnWidth > 0) x += turnWidth + 2 * GAP;
            road = x;
            if (roadWidth > 0) x += roadWidth + 2 * GAP;
            badge = x;
            if (sign > 0) x += sign + 2 * GAP;
            trip = x;
            width = fixed + turnWidth;
        }
    }

    /** Reserve the docked edge for the strip, in the dials' 800 x 480 coordinate system. */
    public static int dialInset(int screenHeight, int overlayHeight) {
        return screenHeight <= 0 ? 0 : Math.min(180, (int) Math.ceil(480.0 * overlayHeight / screenHeight));
    }

    /** Reused every frame. Leave the original dial row alone if it already clears the guidance. */
    static final class Dials {
        float center, radius;

        void layout(boolean full, float cellWidth, int above, int below) {
            float top = (full ? 0 : 52) + above;
            float bottom = (full ? 480 : 419) - below;
            radius = Math.min(Math.min(cellWidth * .472f, full ? 229 : 172), (bottom - top) / 2 - 8);
            center = Math.max(top + radius + 8, Math.min(full ? 240 : 233, bottom - radius - 8));
        }
    }

    /** A fractional position inside the available area keeps an edge pinned as the card grows or shrinks. */
    public static final class Bounds {
        public final int right, top, bottom;

        public Bounds(int screenW, int screenH, int cardW, int cardH) {
            this(screenW, screenH, cardW, cardH, false, false);
        }

        public Bounds(int screenW, int screenH, int cardW, int cardH, boolean df, boolean full) {
            right = Math.max(0, screenW - cardW);
            int controls = df && !full ? Math.round(61f * screenH / 480) : 0;
            bottom = Math.max(0, screenH - controls - cardH);
            top = df && full ? 0 : Math.min(bottom, Math.round(52f * screenH / 480));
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
