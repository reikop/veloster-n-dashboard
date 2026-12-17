package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import com.veloster.i18n.UiText;

import static com.veloster.vehicle.GuideLayout.*;

/** Renders a new card only on a guidance change. Moving it and adjusting opacity reuse this bitmap. */
final class GuideArt {
    private static final int DARK = 0xff061017;
    private static final int NUMBER = 41, UNIT = 21, NAME = 17, WARNING_TEXT = 16, CAMERA = 16;
    private final OsdSkin skin;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent;
    private Canvas c;

    GuideArt(OsdSkin s) {
        skin = s;
        int color = s.kind == OsdSkin.PLAIN || s.kind == OsdSkin.PANEL ? 0xff000000 | s.edge : s.ink;
        accent = color == 0xffa4d9ef ? 0xff59d9ff : color;
        p.setTypeface(Typeface.DEFAULT_BOLD);
    }

    private int measure(String text, int size) {
        p.setTextSize(size);
        return (int) Math.ceil(p.measureText(text));
    }

    private void label(String text, float x, float y, float size, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        p.setTextSize(size);
        c.drawText(text, x, y - (p.ascent() + p.descent()) / 2, p);
    }

    private void box(float x, float y, float w, float h, float radius, int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
        c.drawRoundRect(new RectF(x, y, x + w, y + h), radius, radius, p);
    }

    private static int tint(int color, int alpha) { return (color & 0xffffff) | (alpha << 24); }

    /** A thin coloured rim and a dark, subtly lit surface that still separates from bright gauge faces. */
    static void surface(Canvas c, Paint p, int w, int h, int base, int lit) {
        RectF r = new RectF(.75f, .75f, w - .75f, h - .75f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(base);
        c.drawRoundRect(r, 13, 13, p);
        p.setColor(0xffffffff);
        p.setShader(new LinearGradient(0, 0, Math.min(w, 146), h * .4f, tint(lit, 44), tint(lit, 0), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 13, 13, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setShader(new LinearGradient(0, 0, w, h, tint(lit, 168), tint(lit, 66), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 13, 13, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
    }

    Bitmap draw(NaviTurn turn, String name, NaviTrip trip, NaviLanes lanes, NaviSafety safety, String warning,
                RoadAhead road, long now, int maxWidth, boolean ribbon) {
        boolean next = turn != null && turn.active();
        int count = lanes == null ? 0 : lanes.count;
        boolean map = road != null && road.hasRoad(now);
        int limit = safety == null ? 0 : safety.shownLimit();
        String camera = safety != null && safety.cameraAhead() ? safety.cameraText() : "";
        int badge = camera.isEmpty() ? (limit > 0 ? 56 : 0) : Math.max(76, 26 + measure(camera, CAMERA));
        int warn = warning == null || warning.isEmpty() ? 0 : 38 + measure(warning, WARNING_TEXT);
        String remaining = trip == null ? "" : trip.distance;
        String arrival = trip == null ? "" : trip.arrival;
        int distanceW = statWidth(remaining, false), arrivalW = statWidth(arrival, true);
        boolean both = distanceW > 0 && arrivalW > 0;
        int tripWidth = ribbon ? Math.max(distanceW, arrivalW) : distanceW + arrivalW + (both ? 24 : 0);
        if (!next && count == 0 && badge == 0 && warn == 0 && tripWidth == 0) return null;

        String dist = next ? turn.distanceText() : "";
        int split = dist.lastIndexOf(' ');
        String value = split < 0 ? dist : dist.substring(0, split);
        String unit = split < 0 ? "" : dist.substring(split + 1);
        String street = next ? turn.caption(name) : "";
        int distWidth = measure(value, NUMBER) + 6 + measure(unit, UNIT);
        int text = next ? Math.max(distWidth, measure(street, NAME)) + 3 : 0;
        int lit = !next && (warn > 0 || !camera.isEmpty()) ? skin.warn : accent;
        NaviSafety trap = camera.isEmpty() ? null : safety;
        if (ribbon) {
            Ribbon g = new Ribbon(maxWidth, map, text, count, badge, warn, tripWidth);
            int cy = Ribbon.HEIGHT / 2;
            Bitmap result = begin(g.width, Ribbon.HEIGHT, maxWidth, lit);
            if (g.map > 0) map(road, turn, trap, g.map, Ribbon.HEIGHT - 2 * PAD);
            if (next) maneuver(turn, value, unit, distWidth, street, g.turn, cy, g.turnWidth);
            if (g.roadWidth > 0) {
                if (next) divider(g.road, cy);
                int right = g.road + g.roadWidth;
                if (count > 0) lanes(lanes, g.road, right, warn > 0 ? PAD : cy - LANES / 2);
                if (warn > 0) warning(warning, g.road, right, count > 0 ? PAD + LANES + 2 : cy - WARNING / 2);
            }
            if (badge > 0) {
                divider(g.badge, cy);
                badge(limit, camera, g.badge + badge / 2f, cy);
            }
            if (tripWidth > 0) {
                divider(g.trip, cy);
                stat(remaining, false, g.trip, both ? cy - 14 : cy, tripWidth);
                stat(arrival, true, g.trip, both ? cy + 14 : cy, tripWidth);
            }
            return result;
        }

        int minimum = next ? TEXT + 96 + (badge == 0 ? 0 : badge + 2 * GAP) : badge;
        int room = Math.max(maxWidth, 2 * PAD + Math.max(minimum, 29 * count));
        GuideLayout g = new GuideLayout(room, map, text, count, badge, warn, tripWidth);
        Bitmap result = begin(g.width, g.height, maxWidth, lit);
        int left = PAD + g.map, right = g.width - PAD;
        if (g.map > 0) map(road, turn, trap, g.map - GAP, g.tripTop - PAD - (tripWidth > 0 ? GAP : 0));
        int cy = PAD + g.body / 2;
        if (next) maneuver(turn, value, unit, distWidth, street, left, cy, g.main);
        if (badge > 0) {
            boolean separate = next || g.sideBySide;
            if (separate) divider(right - badge, cy);
            badge(limit, camera, separate ? right - badge / 2f : (left + right) / 2f, cy);
        }
        if (count > 0) lanes(lanes, left, g.laneRight, g.laneTop);
        if (warn > 0) warning(warning, g.warningLeft, right, g.warningTop);
        if (tripWidth > 0) {
            float width = right - PAD;
            if (g.tripTop > PAD) box(PAD, g.tripTop - GAP / 2, width, 1, 0, tint(skin.ink, 40));
            float scale = Math.min(1f, width / tripWidth);
            c.save();
            c.translate(PAD, g.tripTop + TRIP / 2f + 1);
            c.scale(scale, scale);
            float space = width / scale;
            stat(remaining, false, both ? 0 : (space - distanceW) / 2, 0, distanceW);
            stat(arrival, true, both ? space - arrivalW : (space - arrivalW) / 2, 0, arrivalW);
            c.restore();
        }
        return result;
    }

    private Bitmap begin(int width, int height, int maxWidth, int lit) {
        float fit = Math.min(1, Math.max(1, maxWidth) / (float) width);
        Bitmap result = Bitmap.createBitmap(Math.max(1, Math.round(width * fit)),
                Math.max(1, Math.round(height * fit)), Bitmap.Config.ARGB_8888);
        c = new Canvas(result);
        c.scale(fit, fit);
        int base = skin.kind == OsdSkin.PLAIN ? 0xff07111c : skin.fill | 0xff000000;
        surface(c, p, width, height, base, lit);
        return result;
    }

    private void map(RoadAhead road, NaviTurn turn, NaviSafety trap, int width, int height) {
        box(PAD, PAD, width, height, 8, 0x88000000);
        p.setColor(tint(accent, 46));
        for (int x = PAD + 6; x < PAD + width - 3; x += 10)
            for (int y = PAD + 6; y < PAD + height - 3; y += 10) c.drawCircle(x, y, .9f, p);
        OsdArt.roadInto(c, p, skin, road, turn, trap, PAD, PAD, width, height);
    }

    private void divider(int x, int cy) {
        if (x > PAD) box(x - GAP, cy - 25, 1, 50, 0, tint(skin.ink, 45));
    }

    private void maneuver(NaviTurn turn, String value, String unit, int distWidth, String street,
                          int left, int cy, int width) {
        p.setShadowLayer(9, 0, 0, tint(accent, 99));
        OsdArt.turnIcon(c, p, turn, left + 2, cy - 26, 52, accent, true);
        p.clearShadowLayer();
        int x = left + TEXT, space = width - TEXT;
        float scale = Math.min(1f, (space - 1f) / distWidth);
        c.save();
        c.translate(x, cy + (street.isEmpty() ? 14 : 4));
        c.scale(scale, scale);
        p.setStyle(Paint.Style.FILL);
        p.setTextSize(NUMBER);
        p.setColor(skin.ink);
        c.drawText(value, 0, 0, p);
        float unitX = p.measureText(value) + 5;
        p.setTextSize(UNIT);
        p.setColor(accent);
        c.drawText(unit, unitX, 0, p);
        c.restore();
        if (!street.isEmpty()) {
            int size = Math.max(14, Math.min(NAME, (int) (NAME * (float) space / measure(street, NAME))));
            p.setTextSize(size);
            label(OsdArt.fit(p, street, space), x, cy + 19, size, tint(skin.ink, 232));
        }
    }

    private void badge(int limit, String camera, float x, float cy) {
        if (limit > 0) sign(c, p, x, cy - (camera.isEmpty() ? 0 : 10), camera.isEmpty() ? 26 : 21, limit, skin.kind == OsdSkin.NIGHT);
        if (!camera.isEmpty()) {
            float y = cy + (limit > 0 ? 23 : 0);
            float start = x - (measure(camera, CAMERA) + 22) / 2f;
            camera(c, p, start + 9, y, 18, skin.warn);
            label(camera, start + 22, y, CAMERA, skin.warn);
        }
    }

    private void warning(String warning, int left, int right, int top) {
        box(left, top, right - left, WARNING, 6, tint(skin.warn, 26));
        p.setTextSize(WARNING_TEXT);
        String message = OsdArt.fit(p, warning, right - left - 34);
        float x = (left + right - p.measureText(message) - 22) / 2 + 8, y = top + WARNING / 2f;
        Path triangle = new Path();
        triangle.moveTo(x, y - 8); triangle.lineTo(x + 9, y + 7); triangle.lineTo(x - 9, y + 7); triangle.close();
        p.setColor(skin.warn);
        c.drawPath(triangle, p);
        label("!", x - measure("!", 12) / 2f, y + 1, 12, DARK);
        label(message, x + 14, y, WARNING_TEXT, skin.warn);
    }

    private String title(boolean clock) {
        return clock ? UiText.t("도착") : UiText.t("남은 거리");
    }

    private int statWidth(String value, boolean clock) {
        return value.isEmpty() ? 0 : 35 + measure(title(clock), 14) + measure(value, 17);
    }

    private void stat(String value, boolean clock, float left, float y, int width) {
        if (value.isEmpty()) return;
        float x = left + 10;
        p.setColor(accent);
        if (clock) {
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(1.8f);
            c.drawCircle(x, y, 7, p);
            c.drawLine(x, y, x, y - 4, p);
            c.drawLine(x, y, x + 3, y + 2, p);
        } else {
            p.setStyle(Paint.Style.FILL);
            Path pin = new Path();
            pin.moveTo(x, y + 9); pin.lineTo(x - 5.5f, y + 1); pin.lineTo(x + 5.5f, y + 1); pin.close();
            c.drawPath(pin, p);
            c.drawCircle(x, y - 2, 6.3f, p);
            p.setColor(DARK);
            c.drawCircle(x, y - 2, 2.5f, p);
        }
        label(title(clock), left + 23, y, 14, tint(skin.ink, 180));
        label(value, left + width - 4 - measure(value, 17), y, 17, skin.ink);
    }

    private void lanes(NaviLanes lanes, int left, int right, int y) {
        float step = Math.min(55f, (right - left) / (float) lanes.count);
        float start = (right + left - step * lanes.count) / 2;
        for (int i = 0; i < lanes.count; i++) {
            float x = start + step * i;
            if (i > 0) for (int j = 5; j < LANES - 5; j += 8)
                box(x - .75f, y + j, 1.5f, 4, .75f, tint(skin.ink, 84));
            if (lanes.take(i)) {
                Path track = new Path();
                track.moveTo(x + 7, y); track.lineTo(x + step - 7, y);
                track.lineTo(x + step - 2, y + LANES); track.lineTo(x + 2, y + LANES); track.close();
                p.setStyle(Paint.Style.FILL);
                p.setColor(0xffffffff);
                p.setShader(new LinearGradient(0, y, 0, y + LANES, tint(accent, 0), tint(accent, 85), Shader.TileMode.CLAMP));
                c.drawPath(track, p);
                p.setShader(null);
                box(x + 3, y + LANES - 3, step - 6, 3, 1, accent);
            }
            // Draw the chosen direction last so a shared stem keeps its colour.
            for (int pass = 0; pass < 2; pass++) for (int k = 0; k < 3; k++) {
                int code = lanes.icons[i][k];
                boolean chosen = lanes.poss[i][k] >= 2;
                if (code < 0 || chosen != (pass == 1)) continue;
                int ink = chosen ? accent : OsdArt.blend(DARK, skin.ink, .61f);
                OsdArt.laneArrow(c, p, x + step / 2, y + LANES - 8, Math.min((step - 7) * .8f, 23), NaviLanes.angle(code), ink);
            }
            if (lanes.has(lanes.bus, i)) box(x + 5, y + LANES - 3, step - 10, 3, 1, 0xff409aff);
        }
    }

    static void sign(Canvas c, Paint p, float x, float y, float r, int limit, boolean night) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(night ? 0xffae4646 : 0xffed3741);
        c.drawCircle(x, y, r, p);
        p.setColor(night ? 0xffc1cbd0 : 0xfffafafa);
        c.drawCircle(x, y, r * .81f, p);
        p.setColor(0xff101417);
        p.setTextSize((limit >= 100 ? .78f : .98f) * r);
        p.setTextAlign(Paint.Align.CENTER);
        c.drawText(String.valueOf(limit), x, y + .36f * p.getTextSize(), p);
        p.setTextAlign(Paint.Align.LEFT);
    }

    static void camera(Canvas c, Paint p, float x, float y, float size, int ink) {
        c.save();
        c.translate(x, y);
        c.scale(size / 24, size / 24);
        p.setStyle(Paint.Style.FILL);
        p.setColor(ink);
        c.drawRoundRect(new RectF(-12, -8, 6, 6), 3, 3, p);
        Path lens = new Path();
        lens.moveTo(7, -4); lens.lineTo(12, -7); lens.lineTo(12, 5); lens.lineTo(7, 2); lens.close();
        c.drawPath(lens, p);
        c.drawRect(-5, 6, -2, 10, p);
        p.setColor(DARK);
        c.drawCircle(-3, -1, 4.5f, p);
        p.setColor(ink);
        c.drawCircle(-3, -1, 2, p);
        c.restore();
    }
}
