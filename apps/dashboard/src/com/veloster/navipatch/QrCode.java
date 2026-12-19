package com.veloster.navipatch;

/**
 * QR Model 2 in byte mode, error correction L, the smallest version 1..40 that holds the text, the mask with the
 * lowest ISO 18004 penalty (or a given one). The caller draws the four-module quiet zone. Built after the
 * specification and Project Nayuki's description of it; used for the diagnostic pages (DiagReport).
 */
public final class QrCode {
    private static final int[] ECC = {-1, 7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28, 28,
        28, 28, 30, 30, 26, 28, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30, 30};
    private static final int[] BLOCKS = {-1, 1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8, 8, 9, 9, 10, 12,
        12, 12, 13, 14, 15, 16, 17, 18, 19, 19, 20, 21, 22, 24, 25};

    public final int version, size, mask;
    private final boolean[] dark, function;

    private QrCode(int version, int mask) {
        this.version = version;
        size = version * 4 + 17;
        this.mask = mask;
        dark = new boolean[size * size];
        function = new boolean[size * size];
    }

    public boolean dark(int x, int y) { return dark[y * size + x]; }

    /** The text as UTF-8 in the smallest version; mask -1 picks the best one. */
    public static QrCode encode(String text, int mask) {
        byte[] data;
        try { data = text.getBytes("UTF-8"); } catch (java.io.UnsupportedEncodingException e) { throw new IllegalStateException(e); }
        for (int v = 1; v <= 40; v++) {
            int count = v < 10 ? 8 : 16;
            if (4 + count + data.length * 8 <= dataCodewords(v) * 8) return make(v, data, mask);
        }
        throw new IllegalArgumentException("too long for a QR code: " + data.length + " bytes");
    }

    public static int capacity(int version) { return (dataCodewords(version) * 8 - 4 - (version < 10 ? 8 : 16)) / 8; }

    static int rawModules(int v) {
        int r = (16 * v + 128) * v + 64;
        if (v >= 2) {
            int align = v / 7 + 2;
            r -= (25 * align - 10) * align - 55;
            if (v >= 7) r -= 36;
        }
        return r;
    }

    static int dataCodewords(int v) { return rawModules(v) / 8 - ECC[v] * BLOCKS[v]; }

    private static QrCode make(int v, byte[] data, int wanted) {
        int capacity = dataCodewords(v);
        byte[] words = new byte[capacity];
        int[] at = {0};
        put(words, at, 4, 4);
        put(words, at, data.length, v < 10 ? 8 : 16);
        for (byte b : data) put(words, at, b & 255, 8);
        put(words, at, 0, Math.min(4, capacity * 8 - at[0]));
        at[0] = (at[0] + 7) / 8 * 8;
        for (int i = at[0] / 8, pad = 0xec; i < capacity; i++, pad ^= 0xec ^ 0x11) words[i] = (byte) pad;
        byte[] all = interleave(v, words);

        QrCode best = null;
        int bestScore = Integer.MAX_VALUE;
        for (int m = 0; m < 8; m++) {
            if (wanted >= 0 && m != wanted) continue;
            QrCode q = new QrCode(v, m);
            q.functions();
            q.place(all);
            q.applyMask();
            q.format();
            int score = wanted >= 0 ? 0 : q.penalty();
            if (score < bestScore) { best = q; bestScore = score; }
        }
        return best;
    }

    private static void put(byte[] words, int[] at, int value, int bits) {
        for (int i = bits - 1; i >= 0; i--, at[0]++) if (((value >>> i) & 1) != 0) words[at[0] >>> 3] |= 0x80 >>> (at[0] & 7);
    }

    private static byte[] interleave(int v, byte[] data) {
        int blocks = BLOCKS[v], ecc = ECC[v], raw = rawModules(v) / 8;
        int shortBlocks = blocks - raw % blocks, shortLen = raw / blocks;
        int[] divisor = divisor(ecc);
        byte[][] b = new byte[blocks][];
        for (int i = 0, k = 0; i < blocks; i++) {
            int len = shortLen - ecc + (i < shortBlocks ? 0 : 1);
            byte[] dat = new byte[len];
            System.arraycopy(data, k, dat, 0, len);
            k += len;
            byte[] rem = remainder(dat, divisor);
            b[i] = new byte[shortLen + 1];
            System.arraycopy(dat, 0, b[i], 0, len);
            System.arraycopy(rem, 0, b[i], shortLen + 1 - ecc, ecc);
        }
        byte[] out = new byte[raw];
        int n = 0;
        for (int i = 0; i < shortLen + 1; i++)
            for (int j = 0; j < blocks; j++)
                if (i != shortLen - ecc || j >= shortBlocks) out[n++] = b[j][i];
        return out;
    }

    private static int mul(int a, int b) {
        int r = 0;
        for (; b != 0; b >>>= 1) {
            if ((b & 1) != 0) r ^= a;
            a = (a << 1) ^ ((a & 0x80) != 0 ? 0x11d : 0);
        }
        return r & 255;
    }

    private static int[] divisor(int degree) {
        int[] r = new int[degree];
        r[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++) {
                r[j] = mul(r[j], root);
                if (j + 1 < degree) r[j] ^= r[j + 1];
            }
            root = mul(root, 2);
        }
        return r;
    }

    private static byte[] remainder(byte[] data, int[] divisor) {
        int[] r = new int[divisor.length];
        for (byte d : data) {
            int factor = (d & 255) ^ r[0];
            System.arraycopy(r, 1, r, 0, r.length - 1);
            r[r.length - 1] = 0;
            for (int i = 0; i < r.length; i++) r[i] ^= mul(divisor[i], factor);
        }
        byte[] out = new byte[r.length];
        for (int i = 0; i < r.length; i++) out[i] = (byte) r[i];
        return out;
    }

    private void set(int x, int y, boolean on) { dark[y * size + x] = on; function[y * size + x] = true; }

    private void functions() {
        for (int i = 0; i < size; i++) { set(6, i, i % 2 == 0); set(i, 6, i % 2 == 0); }
        finder(3, 3); finder(size - 4, 3); finder(3, size - 4);
        int[] align = alignment();
        int last = align.length - 1;
        for (int i = 0; i <= last; i++)
            for (int j = 0; j <= last; j++)
                if (!(i == 0 && j == 0 || i == 0 && j == last || i == last && j == 0))
                    for (int dy = -2; dy <= 2; dy++)
                        for (int dx = -2; dx <= 2; dx++)
                            set(align[i] + dx, align[j] + dy, Math.max(Math.abs(dx), Math.abs(dy)) != 1);
        formatBits(0);   // reserved now, written after the mask
        if (version >= 7) {
            int rem = version;
            for (int i = 0; i < 12; i++) rem = (rem << 1) ^ ((rem >>> 11) * 0x1f25);
            int bits = version << 12 | rem;
            for (int i = 0; i < 18; i++) {
                boolean on = ((bits >>> i) & 1) != 0;
                int a = size - 11 + i % 3, b = i / 3;
                set(a, b, on); set(b, a, on);
            }
        }
    }

    private void finder(int cx, int cy) {
        for (int dy = -4; dy <= 4; dy++)
            for (int dx = -4; dx <= 4; dx++) {
                int x = cx + dx, y = cy + dy, d = Math.max(Math.abs(dx), Math.abs(dy));
                if (x >= 0 && x < size && y >= 0 && y < size) set(x, y, d != 2 && d != 4);
            }
    }

    private int[] alignment() {
        if (version == 1) return new int[0];
        int n = version / 7 + 2;
        int step = version == 32 ? 26 : (version * 4 + n * 2 + 1) / (n * 2 - 2) * 2;
        int[] r = new int[n];
        r[0] = 6;
        for (int i = n - 1, pos = size - 7; i >= 1; i--, pos -= step) r[i] = pos;
        return r;
    }

    private void formatBits(int m) {
        int data = 1 << 3 | m;   // L = 01
        int rem = data;
        for (int i = 0; i < 10; i++) rem = (rem << 1) ^ ((rem >>> 9) * 0x537);
        int bits = (data << 10 | rem) ^ 0x5412;
        for (int i = 0; i <= 5; i++) set(8, i, bit(bits, i));
        set(8, 7, bit(bits, 6)); set(8, 8, bit(bits, 7)); set(7, 8, bit(bits, 8));
        for (int i = 9; i < 15; i++) set(14 - i, 8, bit(bits, i));
        for (int i = 0; i < 8; i++) set(size - 1 - i, 8, bit(bits, i));
        for (int i = 8; i < 15; i++) set(8, size - 15 + i, bit(bits, i));
        set(8, size - 8, true);
    }

    private static boolean bit(int v, int i) { return ((v >>> i) & 1) != 0; }

    private void format() { formatBits(mask); }

    private void place(byte[] data) {
        int i = 0;
        for (int right = size - 1; right >= 1; right -= 2) {
            if (right == 6) right = 5;
            for (int vert = 0; vert < size; vert++)
                for (int j = 0; j < 2; j++) {
                    int x = right - j;
                    boolean up = ((right + 1) & 2) == 0;
                    int y = up ? size - 1 - vert : vert;
                    if (!function[y * size + x] && i < data.length * 8) {
                        dark[y * size + x] = ((data[i >>> 3] >>> (7 - (i & 7))) & 1) != 0;
                        i++;
                    }
                }
        }
    }

    private void applyMask() {
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                boolean flip;
                switch (mask) {
                    case 0: flip = (x + y) % 2 == 0; break;
                    case 1: flip = y % 2 == 0; break;
                    case 2: flip = x % 3 == 0; break;
                    case 3: flip = (x + y) % 3 == 0; break;
                    case 4: flip = (x / 3 + y / 2) % 2 == 0; break;
                    case 5: flip = x * y % 2 + x * y % 3 == 0; break;
                    case 6: flip = (x * y % 2 + x * y % 3) % 2 == 0; break;
                    default: flip = ((x + y) % 2 + x * y % 3) % 2 == 0;
                }
                if (flip && !function[y * size + x]) dark[y * size + x] ^= true;
            }
    }

    /** ISO 18004 penalty: runs, 2x2 blocks, finder-like patterns and the dark balance. */
    private int penalty() {
        int score = 0, darkCount = 0;
        for (int pass = 0; pass < 2; pass++)
            for (int a = 0; a < size; a++) {
                int run = 1;
                for (int b = 0; b < size; b++) {
                    boolean c = pass == 0 ? dark(b, a) : dark(a, b);
                    if (b > 0) {
                        boolean p = pass == 0 ? dark(b - 1, a) : dark(a, b - 1);
                        if (c == p) run++; else run = 1;
                        if (run == 5) score += 3; else if (run > 5) score++;
                    }
                    if (b + 6 < size && finderLike(pass, a, b)) score += 40;
                }
            }
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) {
                if (dark(x, y)) darkCount++;
                if (x + 1 < size && y + 1 < size) {
                    boolean c = dark(x, y);
                    if (c == dark(x + 1, y) && c == dark(x, y + 1) && c == dark(x + 1, y + 1)) score += 3;
                }
            }
        int total = size * size;
        int k = (Math.abs(darkCount * 20 - total * 10) + total - 1) / total - 1;
        return score + k * 10;
    }

    private boolean finderLike(int pass, int a, int b) {
        int[] p = {1, 0, 1, 1, 1, 0, 1};
        for (int i = 0; i < 7; i++) if ((pass == 0 ? dark(b + i, a) : dark(a, b + i)) != (p[i] == 1)) return false;
        return light(pass, a, b - 4, b - 1) || light(pass, a, b + 7, b + 10);
    }

    private boolean light(int pass, int a, int from, int to) {
        for (int i = from; i <= to; i++) {
            if (i < 0 || i >= size) continue;   // outside is the quiet zone
            if (pass == 0 ? dark(i, a) : dark(a, i)) return false;
        }
        return true;
    }
}
