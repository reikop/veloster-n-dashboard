package com.veloster.car3d;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;

/**
 * Backdrops of the 내 차 screen: the sky / floor around the car and what the paint reflects. No Android: host-tested.
 * Colours are linear 0..1 RGB triples.
 */
public final class CarScene {
    public static final int STUDIO = 0, SUNSET = 1, TRACK = 2, NIGHT_ROAD = 3, COUNT = 4;
    public static final String[] NAMES = {"블루 쇼룸", "해안 노을", "서킷 트랙", "한강 야경"};

    /** Each panorama has its own horizon and vertical field of view. The sky and reflection use the same projection. */
    static final float[] HORIZON = {.80f,.714f,.696f,.727f};
    static final float[] V_PER_DEG = {.0125f,.024f,.026f,.031f};
    public static final String[] FILES = {"car3d/bg_studio.jpg", "car3d/bg_sunset.jpg", "car3d/bg_track.jpg", "car3d/bg_night.jpg"};
    /** Preview colours and lighting match the four panorama assets. */
    static final float[][] SKY_TOP = {{0.02f,0.14f,0.42f}, {0.42f,0.35f,0.6f}, {0.14f,0.42f,0.78f}, {0.04f,0.07f,0.15f}};
    static final float[][] SKY_HORIZON = {{0.5f,0.84f,1f}, {1f,0.52f,0.2f}, {0.78f,0.90f,0.99f}, {0.96f,0.63f,0.26f}};
    static final float[][] FLOOR = {{0.045f,0.075f,0.125f}, {0.30f,0.23f,0.22f}, {0.31f,0.30f,0.31f}, {0.07f,0.075f,0.10f}};
    static final float[] FLOOR_REFLECT = {0.48f,0.11f,0.075f,0.57f};
    static final float[] ENV_GAIN = {1.05f,0.95f,0.95f,1.40f};
    static final float[][] KEY = {{0.96f,1.01f,1.1f}, {1.09f,0.83f,0.68f}, {1.08f,1.04f,0.99f}, {0.62f,0.75f,0.98f}};
    static final float[] AMBIENT = {1f,0.83f,1.10f,0.65f};

    private CarScene() {}

    // scripts/BakeCarScenes.java writes these faces in GL order. Only the selected set stays in memory.
    static final int CUBE = 128;
    public static String cubeFile(int scene) { return FILES[scene].replace(".jpg", ".cube"); }

    public static ByteBuffer[] readCube(InputStream stream) throws IOException {
        DataInputStream in = new DataInputStream(stream);
        byte[] rgba = new byte[CUBE * CUBE * 4];
        ByteBuffer[] faces = new ByteBuffer[6];
        for (int f = 0; f < faces.length; f++) {
            in.readFully(rgba);
            faces[f] = ByteBuffer.allocateDirect(rgba.length);
            faces[f].put(rgba);
            ((java.nio.Buffer)faces[f]).rewind();
        }
        if (in.read() != -1) throw new IOException("Unexpected reflection data");
        return faces;
    }

    public static int valid(int scene) { return scene >= 0 && scene < COUNT ? scene : STUDIO; }

    /**
     * One face (GL order +X -X +Y -Y +Z -Z) of the reflection cube map, RGBA bytes, n x n, sampled (bilinear) from the
     * blurred panorama (ARGB, w x h: u = atan2(x, z) / 2pi + 0.5, v = scene horizon minus elevation times V_PER_DEG). The
     * shader then reads the reflection with one textureCube instead of atan / asin per pixel. Face directions as in the
     * GLES 2.0 spec's cube map table; row 0 is t = 0. From the i30 PD build (fork commit 195169d by sung9155, MIT) —
     * thank you.
     */
    public static byte[] cubeFace(int[] pano, int w, int h, int face, int n) {
        return cubeFace(pano,w,h,face,n,STUDIO);
    }

    static byte[] cubeFace(int[] pano, int w, int h, int face, int n, int scene) {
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
            double v = Math.max(0.004, Math.min(0.996, HORIZON[scene] - e * V_PER_DEG[scene]));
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
