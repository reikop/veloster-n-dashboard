package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

import static com.veloster.vehicle.GuideLayout.*;

/** Renders a new card only on a guidance change. Moving it and adjusting opacity reuse this bitmap. */
final class GuideArt {
    private static final int DARK = 0xff061017;
    private static final int NUMBER = 37, UNIT = 19, NAME = 17, WARNING_TEXT = 16, CAMERA = 16;
    private final OsdSkin skin;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int accent;
    private Canvas c;

    GuideArt(OsdSkin s) {
        skin = s;
        accent = s.kind == OsdSkin.PLAIN || s.kind == OsdSkin.PANEL ? 0xff000000 | s.edge : s.ink;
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
        p.setShader(new LinearGradient(0, 0, 0, h, tint(lit, 25), tint(lit, 0), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 13, 13, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(1.5f);
        p.setShader(new LinearGradient(0, 0, w, h, tint(lit, 192), tint(lit, 68), Shader.TileMode.CLAMP));
        c.drawRoundRect(r, 13, 13, p);
        p.setShader(null);
        p.setStyle(Paint.Style.FILL);
    }

    Bitmap draw(NaviTurn turn, String name, NaviTrip trip, NaviLanes lanes, NaviSafety safety, String warning,
                RoadAhead road, long now, int maxWidth) {
        boolean next = turn != null && turn.active();
        int count = lanes == null ? 0 : lanes.count;
        boolean map = road != null && road.hasRoad(now);
        int limit = safety == null ? 0 : safety.shownLimit();
        String camera = safety != null && safety.cameraAhead() ? safety.cameraText() : "";
        int badge = camera.isEmpty() ? (limit > 0 ? 56 : 0) : Math.max(72, 23 + measure(camera, CAMERA));
        int warn = warning == null || warning.isEmpty() ? 0 : 36 + measure(warning, WARNING_TEXT);
        String summary = trip == null ? "" : trip.text();
        int tripWidth = summary.isEmpty() ? 0 : measure(summary, 16) + 12;
        if (!next && count == 0 && badge == 0 && warn == 0 && tripWidth == 0) return null;

        String dist = next ? turn.distanceText() : "";
        int split = dist.lastIndexOf(' ');
        String value = split < 0 ? dist : dist.substring(0, split);
        String unit = split < 0 ? "" : dist.substring(split + 1);
        String street = next ? turn.caption(name) : "";
        int distWidth = measure(value, NUMBER) + 6 + measure(unit, UNIT);
        int turnWidth = next ? Math.max(distWidth, measure(street, NAME)) + 3 : 0;
        // At very narrow widths lay out at the smallest legible size first, then scale the whole card.
        int minimum = next ? TEXT + 96 + (badge == 0 ? 0 : badge + 2 * GAP) : badge;
        int room = Math.max(maxWidth, 2 * PAD + Math.max(minimum, 29 * count));
        GuideLayout g = new GuideLayout(room, map, turnWidth, count, badge, warn, tripWidth);
        float fit = Math.min(1, Math.max(1, maxWidth) / (float) g.width);
        Bitmap result = Bitmap.createBitmap(Math.max(1, Math.round(g.width * fit)),
                Math.max(1, Math.round(g.height * fit)), Bitmap.Config.ARGB_8888);
        c = new Canvas(result);
        c.scale(fit, fit);
        int base = skin.kind == OsdSkin.HUD ? 0xf8051007 : skin.fill | 0xff000000;
        surface(c, p, g.width, g.height, base, !next && (warn > 0 || !camera.isEmpty()) ? skin.warn : accent);
        int left = PAD + g.map, right = g.width - PAD;
        if (g.map > 0) {
            int w = g.map - GAP, h = g.tripTop - PAD - (tripWidth > 0 ? GAP : 0);
            box(PAD, PAD, w, h, 7, 0x99000000);
            p.setColor(tint(accent, 46));
            for (int x = PAD + 6; x < PAD + w - 3; x += 10)
                for (int y = PAD + 6; y < PAD + h - 3; y += 10) c.drawCircle(x, y, .9f, p);
            OsdArt.roadInto(c, p, skin, road, turn, camera.isEmpty() ? null : safety, PAD, PAD, w, h);
        }
        float cy = PAD + g.body / 2f;
        if (next) {
            float top = cy - TILE / 2f;
            box(left, top, TILE, TILE, 9, accent);
            p.setShader(new LinearGradient(0, top, 0, top + TILE, 0x38ffffff, 0x19000000, Shader.TileMode.CLAMP));
            box(left, top, TILE, TILE, 9, 0xffffffff);
            p.setShader(null);
            OsdArt.turnIcon(c, p, turn, left + 5, top + 5, TILE - 10, DARK, true);
            int x = left + TEXT, space = g.main - TEXT;
            // Scale the distance and unit together, keeping their common baseline even with a long decimal.
            float scale = Math.min(1f, (space - 1f) / distWidth);
            c.save();
            c.translate(x, cy + (street.isEmpty() ? 13 : 3));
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
                // Keep the entire maneuver readable even beside a map and a camera badge.
                int size = Math.max(14, Math.min(NAME, (int) (NAME * (float) space / measure(street, NAME))));
                p.setTextSize(size);
                label(OsdArt.fit(p, street, space), x, cy + 17, size, tint(skin.ink, 224));
            }
        }
        if (badge > 0) {
            float x = next || g.sideBySide ? right - badge / 2f : (left + right) / 2f;
            if (next || g.sideBySide) box(right - badge - GAP, PAD + 3, 1, g.body - 6, 0, tint(skin.ink, 55));
            if (limit > 0) sign(c, p, x, cy - (camera.isEmpty() ? 0 : 10), camera.isEmpty() ? 26 : 21, limit, skin.kind == OsdSkin.NIGHT);
            if (!camera.isEmpty()) {
                float y = cy + (limit > 0 ? 23 : 0);
                float start = x - (measure(camera, CAMERA) + 22) / 2f;
                camera(c, p, start + 9, y, 18, skin.warn);
                label(camera, start + 22, y, CAMERA, skin.warn);
            }
        }
        if (count > 0) lanes(lanes, left, g.laneRight, g.laneTop);
        if (warn > 0) {
            box(left, g.warningTop, right - left, WARNING, 6, tint(skin.warn, 32));
            float y = g.warningTop + WARNING / 2f;
            p.setColor(skin.warn);
            c.drawCircle(left + 14, y, 8, p);
            label("!", left + 12, y, 14, DARK);
            p.setTextSize(WARNING_TEXT);
            label(OsdArt.fit(p, warning, right - left - 33), left + 27, y, WARNING_TEXT, skin.warn);
        }
        if (tripWidth > 0) {
            float width = g.width - 2 * PAD;
            if (g.tripTop > PAD) box(PAD, g.tripTop - GAP / 2f, width, 1, .5f, tint(skin.ink, 48));
            float scale = Math.min(1f, width / tripWidth);
            c.save();
            c.translate(g.width / 2f, g.tripTop + TRIP / 2f);
            c.scale(scale, scale);
            label(summary, -(tripWidth - 12) / 2f, 0, 16, accent);
            c.restore();
        }
        return result;
    }

    private void lanes(NaviLanes lanes, int left, int right, int y) {
        box(left, y, right - left, LANES, 7, 0x83000000);
        float step = Math.min(56f, (right - left) / (float) lanes.count);
        float start = (right + left - step * lanes.count) / 2;
        for (int i = 0; i < lanes.count; i++) {
            float x = start + step * i;
            if (i > 0) for (int j = 6; j < LANES - 5; j += 8)
                box(x - .75f, y + j, 1.5f, 4, .75f, tint(skin.ink, 70));
            boolean take = lanes.take(i);
            if (take) box(x + 3, y + 2, step - 6, LANES - 4, 5, accent);
            // Shared stems must finish in the recommended colour even on multi-direction lanes.
            for (int pass = 0; pass < 2; pass++) for (int k = 0; k < 3; k++) {
                int code = lanes.icons[i][k];
                boolean chosen = lanes.poss[i][k] >= 2;
                if (code < 0 || chosen != (pass == 1)) continue;
                int ink = chosen ? DARK : take ? OsdArt.blend(accent, DARK, .5f) : OsdArt.blend(DARK, skin.ink, .64f);
                OsdArt.laneArrow(c, p, x + step / 2, y + LANES - 7, Math.min((step - 7) * .8f, 23), NaviLanes.angle(code), ink);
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
