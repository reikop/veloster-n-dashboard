package com.veloster.neondrive;

import android.graphics.Bitmap;
import java.util.Arrays;

/**
 * Old-school DOS/arcade pseudo-3D road, drawn one scanline at a time into a pixel buffer.
 *
 * Every screen row below the horizon is a slice of road at distance z = F*CAM_H/(row offset).
 * The road centre is offset sideways by 0.5*k*(z - carZ)^2, so it runs straight from the camera
 * to the car and only bends beyond it, exactly like the classic games. Asphalt, rumble strips,
 * lane dashes and the neon grid are all computed from the same per-row values, so they bend
 * together instead of being skewed. Stripes alternate with road distance for the sense of speed.
 */
final class RoadRenderer {
    /** Focal length (px) and camera height (m), derived from the car sprite: 10 deg chase camera, 3-lane road. */
    static final float F = 1068f, CAM_H = 2.69f;
    static final float ROAD_HALF = 5.4f, RUMBLE = 0.55f, EDGE = 0.12f, LANE_W = 0.13f;
    static final float STRIPE_M = 5f, DASH_M = 12f, DASH_ON = 5f, GRID_M = 10f;
    static final float Z_FAR = 1500f;

    static final int GRID_C = 0xffff4fd8;
    private int tint;
    private float tintAmount;
    /** Drive mode colour of the rumble strips, edge lines, grid and haze (amount 0 keeps the theme's). */
    void setTint(int rgb, float amount) { tint = 0xff000000 | rgb; tintAmount = amount; }

    final int width, height;
    final float horizon, carZ, centreX;
    final int[] px;
    final Bitmap bitmap;
    private final float[] rowZ;
    private float k;

    RoadRenderer(int width, float horizon, float bottom, float carY) {
        this.width = width;
        this.height = Math.max(1, Math.round(bottom - horizon));
        this.horizon = horizon;
        this.centreX = width / 2f;
        this.carZ = F * CAM_H / (carY - horizon);
        px = new int[width * height];
        bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888);
        rowZ = new float[height + 1];
        for (int r = 0; r <= height; r++) rowZ[r] = F * CAM_H / (r + 0.5f);
    }

    /** Lateral road-centre offset (m) at distance z for curvature k (1/m, + bends right). */
    float curve(float z) { float d = z - carZ; return d <= 0 ? 0 : 0.5f * k * d * d; }
    /** Screen x of a point `lateral` metres right of the road centre at distance z. */
    float x(float z, float lateral) { return centreX + F * (curve(z) + lateral) / z; }
    float yAt(float z) { return horizon + F * CAM_H / z; }
    float zAt(float y) { return F * CAM_H / Math.max(0.5f, y - horizon); }
    /** Where the road disappears: used for streaks and the light wash. */
    float vanishingX() { return x(600f, 0); }

    void setCurvature(float k) { this.k = k; }

    /**
     * Lanes (설정 → 내비 정보; the classic 3 lanes of 3.6 m otherwise). The road's left edge sits at `left` metres from
     * the centre line; lanes are LANE_M wide from there. A change of lane count is a place on the road: from world
     * metre `changeAt` over TAPER_M the right-hand lane opens (or closes) like a real lane gain or drop, so the lanes
     * already there never move. Once it is behind the car the renderer slides `left` back to centre the road.
     */
    static final float LANE_M = 3.6f, TAPER_M = 90f;
    float left = -ROAD_HALF;
    int lanesFrom = 3, lanesTo = 3;
    double changeAt = Double.NEGATIVE_INFINITY;
    /** Lanes to take (indices of lanesTo), painted with a solid guide line down their centre; null for none. */
    boolean[] guide;
    int guideColour = 0xffff5fb8;
    static final float GUIDE_W = 0.8f;
    /** A guide line starts where its lane is this much of a full lane open (about 2.5 m). */
    static final float GUIDE_OPEN = 0.7f;

    /** Road arrow places (start, metres): the guide lines leave a gap there, as painted roads do. */
    double[] gaps = new double[0];
    float gapLen = 6f;

    void setLanes(float left, int from, int to, double changeAt, boolean[] guide, int colour) {
        this.left = left; this.lanesFrom = Math.max(1, from); this.lanesTo = Math.max(1, to); this.changeAt = changeAt;
        this.guide = guide; this.guideColour = colour;
    }

    /** Lanes (fractional while one opens or closes) at world metre w. */
    float lanesAt(double w) {
        if (lanesFrom == lanesTo) return lanesTo;
        float u = (float) Math.max(0, Math.min(1, (w - changeAt) / TAPER_M));
        u = u * u * (3 - 2 * u);   // smooth taper
        return lanesFrom + (lanesTo - lanesFrom) * u;
    }

    float rightAt(double w) { return left + lanesAt(w) * LANE_M; }

    /** Lateral centre of lane i (metres from the centre line). */
    float laneCentre(int i) { return left + (i + 0.5f) * LANE_M; }

    /** Renders the neon night ground (kept for callers and tests that do not pick a theme). */
    void render(double metres) { render(metres, Theme.ROAD[Theme.NIGHT], Theme.ROAD[Theme.NIGHT], 0f); }

    private final int[] pal = new int[15];

    /**
     * Renders the ground for the car at `metres` along the road with palette `from` blending into `to`
     * by u (0..1), then uploads it to {@link #bitmap}. Palettes are {@link Theme#ROAD} rows.
     */
    void render(double metres, int[] from, int[] to, float u) {
        for (int i = 0; i < pal.length; i++) {
            boolean number = i == Theme.GRASS_W || i == Theme.GRID;
            pal[i] = number ? Math.round(from[i] + (to[i] - from[i]) * u) : NeonRenderer.mix(from[i], to[i], u);
        }
        int grid = GRID_C;
        if (tintAmount > 0.004f) {
            int deep = NeonRenderer.mix(0xff000000, tint, 0.30f);
            recolour(Theme.RUMB_A, tint, 1f); recolour(Theme.RUMB_B, deep, 1f); recolour(Theme.EDGE, tint, 0.75f); recolour(Theme.LANE, tint, 0.35f);
            recolour(Theme.HAZE, tint, 0.65f); recolour(Theme.GRASS_HAZE, tint, 0.5f);
            for (int i = Theme.G_TOP; i <= Theme.GRASS_B; i++) recolour(i, deep, 0.55f);
            recolour(Theme.ASPH_A, deep, 0.45f); recolour(Theme.ASPH_B, deep, 0.45f);
            grid = NeonRenderer.mix(GRID_C, tint, tintAmount);
        }
        float grassW = pal[Theme.GRASS_W] / 255f, gridA = pal[Theme.GRID] / 255f;
        int haze = pal[Theme.HAZE];
        for (int r = 0; r < height; r++) {
            int row = r * width;
            float z = rowZ[r], zNext = rowZ[r + 1];
            float tr = r / (float) height;
            int base = tr < 0.35f ? NeonRenderer.mix(pal[Theme.G_TOP], pal[Theme.G_MID], tr / 0.35f)
                : NeonRenderer.mix(pal[Theme.G_MID], pal[Theme.G_BOT], (tr - 0.35f) / 0.65f);
            if (z > Z_FAR) {
                Arrays.fill(px, row, row + width, NeonRenderer.mix(base, haze, 0.8f));
                continue;
            }
            double world = metres + (z - carZ), worldNext = metres + (zNext - carZ);
            float span = z - zNext;
            boolean stripe = (((long) Math.floor(world / STRIPE_M)) & 1) == 0;
            int fill = base;
            if (gridA > 0.004f) {
                if (span >= GRID_M) fill = NeonRenderer.mix(base, grid, gridA * Math.min(0.55f, 0.55f * GRID_M / span));
                else if (Math.floor(world / GRID_M) != Math.floor(worldNext / GRID_M)) fill = NeonRenderer.mix(base, grid, gridA * 0.85f);
            }
            if (grassW > 0.004f) {
                // Classic alternating grass bands (wider than the road stripes), hazier with distance.
                boolean band = (((long) Math.floor(world / (STRIPE_M * 2))) & 1) == 0;
                int grass = NeonRenderer.mix(band ? pal[Theme.GRASS_A] : pal[Theme.GRASS_B], pal[Theme.GRASS_HAZE], Math.min(0.85f, z / 900f));
                fill = NeonRenderer.mix(fill, grass, grassW);
            }
            Arrays.fill(px, row, row + width, fill);
            if (gridA > 0.004f) {
                // Neon grid lines running along the road, bending with it.
                float fade = Math.max(0.12f, 1f - z / 700f) * gridA;
                float gw = Math.max(1f, F * 0.10f / z);
                for (int i = 0; i < 26; i++) {
                    float off = 3f + i * 5.5f, ll = left - off, rl = rightAt(world) + off;
                    blendSpan(row, x(z, ll) - gw / 2, x(z, ll) + gw / 2, grid, 0.8f * fade);
                    blendSpan(row, x(z, rl) - gw / 2, x(z, rl) + gw / 2, grid, 0.8f * fade);
                }
            }
            float k = lanesAt(world);
            float lx0 = x(z, left), rx0 = x(z, left + k * LANE_M), rum = Math.max(1f, F * RUMBLE / z);
            int asphalt = stripe ? pal[Theme.ASPH_A] : pal[Theme.ASPH_B], rumble = stripe ? pal[Theme.RUMB_A] : pal[Theme.RUMB_B];
            fillSpan(row, lx0 - rum, lx0, rumble);
            fillSpan(row, rx0, rx0 + rum, rumble);
            fillSpan(row, lx0, rx0, asphalt);
            float ew = Math.max(1f, F * EDGE / z);
            fillSpan(row, lx0, lx0 + ew, pal[Theme.EDGE]);
            fillSpan(row, rx0 - ew, rx0, pal[Theme.EDGE]);
            float lanePx = F * LANE_M / z;
            boolean gap = false;
            for (double g0 : gaps) if (world > g0 - 1 && world < g0 + gapLen + 1) gap = true;
            if (guide != null && !gap) {   // neon tubes down the lanes to take: a soft glow, a bright core, a white-hot centre
                float gw = Math.max(1f, F * GUIDE_W / z) / 2;
                float far = z > 300 ? Math.min(0.7f, (z - 300) / 600f) : 0f;
                int g = NeonRenderer.mix(guideColour, haze, far), hot = NeonRenderer.mix(NeonRenderer.mix(guideColour, 0xffffffff, 0.55f), haze, far);
                for (int i = 0; i < guide.length; i++) {
                    float open = Math.min(1f, k - i);   // a lane still opening (or closing) is only partly there
                    if (!guide[i] || open < GUIDE_OPEN) continue;
                    float gx = lx0 + (i + open / 2f) * lanePx;   // the middle of what is open, never on the kerb
                    blendSpan(row, gx - gw * 3.2f, gx + gw * 3.2f, guideColour, 0.16f * (1 - far));
                    blendSpan(row, gx - gw * 1.8f, gx + gw * 1.8f, guideColour, 0.32f * (1 - far));
                    fillSpan(row, gx - gw * 0.75f, gx + gw * 0.75f, g);
                    if (gw > 1.5f) fillSpan(row, gx - gw * 0.22f, gx + gw * 0.22f, hot);
                }
            }
            double m = world - Math.floor(world / DASH_M) * DASH_M;
            if (m < DASH_ON) {
                float lw = Math.max(1f, F * LANE_W / z);
                for (int i = 1; i < k; i++) {
                    float lx = lx0 + i * lanePx;
                    fillSpan(row, lx - lw / 2, lx + lw / 2, pal[Theme.LANE]);
                }
            }
            if (r < 14) { // distance haze right under the horizon
                float h = (14 - r) / 14f * 0.65f;
                for (int i = row; i < row + width; i++) px[i] = NeonRenderer.mix(px[i], haze, h);
            }
        }
        bitmap.setPixels(px, 0, width, 0, 0, width, height);
    }

    private void recolour(int entry, int to, float k) { pal[entry] = NeonRenderer.mix(pal[entry], to, k * tintAmount); }

    private void fillSpan(int row, float x0, float x1, int color) {
        int a = Math.max(0, Math.round(x0)), b = Math.min(width, Math.round(x1));
        if (b > a) Arrays.fill(px, row + a, row + b, color);
    }

    private void blendSpan(int row, float x0, float x1, int color, float alpha) {
        int a = Math.max(0, Math.round(x0)), b = Math.min(width, Math.max(Math.round(x0) + 1, Math.round(x1)));
        for (int i = row + a; i < row + b; i++) px[i] = NeonRenderer.mix(px[i], color, alpha);
    }
}
