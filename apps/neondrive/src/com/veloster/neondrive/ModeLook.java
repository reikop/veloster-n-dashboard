package com.veloster.neondrive;

/**
 * How Neon Drive looks in each drive mode, and the eased blend between two looks (about 0.7 s).
 * Codes are the dashboard's DriveModes values. Pure Java: host-tested.
 */
public final class ModeLook {
    public static final int NORMAL = 0, ECO = 1, SPORT = 2, N = 3, CUSTOM = 4, COUNT = 5;
    public static final String[] NAME = {"NORMAL", "ECO", "SPORT", "N", "N CUSTOM"};
    /** Main colour, and the brighter one used for cores and the second HUD tone. */
    static final int[] TINT = {0x4ff2ff, 0x2fe07a, 0xff6a1e, 0xff1418, 0x9a3cff};
    static final int[] HOT = {0xff5fb8, 0xb8ff6a, 0xffe04a, 0xffd24a, 0x5ce0ff};
    /** Scene: colour wash and darkening of the sky, recolouring of the road (0..1). */
    static final float[] WASH = {0f, 0.20f, 0.23f, 0.24f, 0.24f}, DARK = {0f, 0f, 0.11f, 0.44f, 0.40f}, ROAD = {0f, 0.60f, 0.65f, 0.85f, 0.85f};
    /** Apparent speed of the road (the numbers on the HUD stay real). */
    static final float[] PACE = {1f, 0.8f, 1.25f, 1.6f, 1.5f};
    /** Speed lines: speed they start at, and how many / how bright (0 none, 1 as in NORMAL). */
    static final float[] STREAK_FROM = {80f, 200f, 45f, 20f, 25f}, STREAK = {1f, 0f, 1.5f, 1.9f, 1.75f};
    static final float[] RAIL = {0f, 0.28f, 0.6f, 0.78f, 0.78f}, GATE = {0f, 0f, 0f, 0.75f, 0.75f}, UNDERGLOW = {0f, 0.4f, 0.58f, 0.78f, 0.78f}, EDGE = {0f, 0f, 0.3f, 0.7f, 0.6f};
    /** Exhaust flames: pedal (0..1) they start at, and size. */
    static final float[] FLAME_FROM = {0.55f, 1f, 0.4f, 0.2f, 0.25f}, FLAME = {1f, 0f, 1.2f, 1.5f, 1.4f};
    static final float[] SHAKE = {0f, 0f, 0.25f, 0.65f, 0.45f};
    static final float[] SPARKS = {0f, 0f, 0f, 0.75f, 0f}, FIREFLIES = {0f, 0.8f, 0f, 0f, 0f}, LIGHTNING = {0f, 0f, 0f, 0f, 0.75f};
    /** HUD tones per mode: digits top, digits bottom, labels, lines. */
    static final int[][] HUD = {
        {0xffffe24a, 0xffff8a1e, 0xffff5fb8, 0xff4ff2ff},
        {0xffeaffd0, 0xff54e87c, 0xff7cf0a0, 0xff3fe0a8},
        {0xfffff0b0, 0xffff7a1e, 0xffffa04a, 0xffff8a3a},
        {0xffffffff, 0xffff2a20, 0xffff4a3a, 0xffff3030},
        {0xfff0e4ff, 0xffa85cff, 0xffc08aff, 0xff62dcff}};

    private final float[] w = {1f, 0f, 0f, 0f, 0f};
    private int target = NORMAL;

    /** Look for a DriveModes code (0 NORMAL, 1 SPORT, 3 ECO, 4 N CUSTOM, 6 N); anything else looks like NORMAL. */
    public static int of(int code) {
        switch (code) { case 1: return SPORT; case 3: return ECO; case 4: return CUSTOM; case 6: return N; default: return NORMAL; }
    }

    /** Jumps straight to a look (the page opens in the mode the car is in). */
    public void reset(int look) { target = look; for (int i = 0; i < COUNT; i++) w[i] = i == look ? 1f : 0f; }
    /** True when this changes the look. */
    public boolean set(int look) { if (look == target) return false; target = look; return true; }
    public int target() { return target; }

    public void update(float dt) {
        float step = Math.max(0f, Math.min(1f, dt / 0.7f)), sum = 0;
        for (int i = 0; i < COUNT; i++) {
            w[i] = i == target ? Math.min(1f, w[i] + step) : Math.max(0f, w[i] - step);
            sum += w[i];
        }
        if (sum > 0) for (int i = 0; i < COUNT; i++) w[i] /= sum;
    }

    public float weight(int look) { return w[look]; }
    public float value(float[] table) { float v = 0; for (int i = 0; i < COUNT; i++) v += w[i] * table[i]; return v; }
    public int colour(int[] table) {
        float a = 0, r = 0, g = 0, b = 0;
        for (int i = 0; i < COUNT; i++) {
            int c = table[i];
            a += w[i] * (c >>> 24); r += w[i] * ((c >> 16) & 255); g += w[i] * ((c >> 8) & 255); b += w[i] * (c & 255);
        }
        return Math.round(a) << 24 | Math.round(r) << 16 | Math.round(g) << 8 | Math.round(b);
    }
    public int hud(int tone) {
        int[] t = new int[COUNT];
        for (int i = 0; i < COUNT; i++) t[i] = HUD[i][tone];
        return colour(t);
    }
}
