package com.veloster.car3d;

/**
 * Backdrops of the 내 차 screen: the sky / floor around the car and what the paint reflects. No Android: host-tested.
 * Colours are linear 0..1 RGB triples.
 */
public final class CarScene {
    public static final int STUDIO = 0, SUNSET = 1, GARAGE = 2, NIGHT_ROAD = 3, COUNT = 4;
    public static final String[] NAMES = {"스튜디오", "노을", "차고", "야간 도로"};

    /** The 360-degree panorama of each backdrop (scripts/car3d_backdrops.py), drawn behind the car and reflected by it. */
    public static final String[] FILES = {"car3d/bg_studio.jpg", "car3d/bg_sunset.jpg", "car3d/bg_garage.jpg", "car3d/bg_night.jpg"};
    /** List swatch: sky, horizon, floor. */
    static final float[][] SKY_TOP = {{0.03f, 0.035f, 0.05f}, {0.10f, 0.07f, 0.22f}, {0.09f, 0.09f, 0.10f}, {0.008f, 0.012f, 0.035f}};
    static final float[][] SKY_HORIZON = {{0.5f, 0.5f, 0.52f}, {1.0f, 0.50f, 0.25f}, {0.36f, 0.36f, 0.38f}, {0.9f, 0.6f, 0.3f}};
    /** Floor near the car. */
    static final float[][] FLOOR = {{0.10f, 0.105f, 0.125f}, {0.075f, 0.06f, 0.07f}, {0.24f, 0.24f, 0.25f}, {0.045f, 0.045f, 0.05f}};
    /** How mirror-like the floor is (polished studio floor, dusty road, epoxy, wet asphalt) and the reflection strength on the car. */
    static final float[] FLOOR_REFLECT = {0.35f, 0.12f, 0.16f, 0.55f};
    static final float[] ENV_GAIN = {1.0f, 1.0f, 0.9f, 1.5f};
    /** Key light colour (its direction stays) and how much ambient light there is. */
    static final float[][] KEY = {{1f, 1f, 1f}, {1.0f, 0.72f, 0.5f}, {1.0f, 0.97f, 0.9f}, {0.32f, 0.35f, 0.48f}};
    static final float[] AMBIENT = {1f, 0.9f, 1.1f, 0.7f};

    private CarScene() {}

    public static int valid(int scene) { return scene >= 0 && scene < COUNT ? scene : STUDIO; }

    /**
     * One face (GL order +X -X +Y -Y +Z -Z) of the reflection cube map, RGBA bytes, n x n, sampled (bilinear) from the
     * blurred panorama (ARGB, w x h: u = atan2(x, z) / 2pi + 0.5, v = elevation +64 (top) to -16 deg, clamped below). The
     * shader then reads the reflection with one textureCube instead of atan / asin per pixel. Face directions as in the
     * GLES 2.0 spec's cube map table; row 0 is t = 0. From the i30 PD build (fork commit 195169d by sung9155, MIT) —
     * thank you.
     */
    public static byte[] cubeFace(int[] pano, int w, int h, int face, int n) {
        byte[] out = new byte[n * n * 4];
        for (int j = 0; j < n; j++) for (int i = 0; i < n; i++) {
            float s = 2f * (i + 0.5f) / n - 1, t = 2f * (j + 0.5f) / n - 1, x, y, z;
            switch (face) {
                case 0: x = 1; y = -t; z = -s; break;
                case 1: x = -1; y = -t; z = s; break;
                case 2: x = s; y = 1; z = t; break;
                case 3: x = s; y = -1; z = -t; break;
                case 4: x = s; y = -t; z = 1; break;
                default: x = -s; y = -t; z = -1;
            }
            double len = Math.sqrt(x * x + y * y + z * z);
            double u = Math.atan2(x, z) / (2 * Math.PI) + 0.5, e = Math.toDegrees(Math.asin(y / len));
            double v = Math.max(0.004, Math.min(0.996, (64 - e) / 80));
            double px = u * w - 0.5, py = v * h - 0.5;
            int x0 = (int) Math.floor(px), y0 = (int) Math.floor(py);
            double fx = px - x0, fy = py - y0;
            int o = (j * n + i) * 4;
            for (int c = 0; c < 3; c++) {   // R, G, B
                int sh = 16 - 8 * c;
                double a = ch(pano, w, h, x0, y0, sh) * (1 - fx) + ch(pano, w, h, x0 + 1, y0, sh) * fx;
                double b = ch(pano, w, h, x0, y0 + 1, sh) * (1 - fx) + ch(pano, w, h, x0 + 1, y0 + 1, sh) * fx;
                out[o + c] = (byte) Math.round(a * (1 - fy) + b * fy);
            }
            out[o + 3] = (byte) 255;
        }
        return out;
    }

    /** One channel of a panorama pixel: wraps around in x, clamps in y. */
    private static int ch(int[] pano, int w, int h, int x, int y, int shift) {
        x = ((x % w) + w) % w; y = Math.max(0, Math.min(h - 1, y));
        return (pano[y * w + x] >> shift) & 255;
    }
}
