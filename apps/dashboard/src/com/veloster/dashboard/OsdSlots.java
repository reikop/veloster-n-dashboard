package com.veloster.dashboard;

/**
 * The OEM navigation's two OSDs, kept apart as it keeps them (NaviPopupManager: mOsd_view for images, mOsd for text):
 * a new image replaces the image and restarts its time, a new text replaces the text, and neither removes the other.
 * A hide request closes both. Times: images 3 s, text 3 / 5 / 10 s or until hidden (durationMs 0). The one shown is
 * the newest still open. No Android imports: host-tested (tests/OsdSlotsTest).
 */
final class OsdSlots {
    static final int NONE = -1, IMAGE = 0, TEXT = 1;
    private final NaviOsdRequest[] req = new NaviOsdRequest[2];
    private final long[] until = new long[2], at = new long[2];

    void put(NaviOsdRequest r, long now) {
        int i = r.image ? IMAGE : TEXT;
        req[i] = r;
        at[i] = now;
        until[i] = r.durationMs > 0 ? now + r.durationMs : Long.MAX_VALUE;
    }

    NaviOsdRequest get(int i) { return i == NONE ? null : req[i]; }

    void close(int i) { if (i != NONE) req[i] = null; }

    void clear() { req[IMAGE] = req[TEXT] = null; }

    /** The newest open one at `now` (expired ones are dropped), or NONE. */
    int current(long now) {
        for (int i = 0; i < 2; i++) if (req[i] != null && now >= until[i]) req[i] = null;
        if (req[IMAGE] == null) return req[TEXT] == null ? NONE : TEXT;
        if (req[TEXT] == null) return IMAGE;
        return at[TEXT] > at[IMAGE] ? TEXT : IMAGE;
    }

    /** When the next one expires (Long.MAX_VALUE: none does). */
    long next() {
        long n = Long.MAX_VALUE;
        for (int i = 0; i < 2; i++) if (req[i] != null) n = Math.min(n, until[i]);
        return n;
    }
}
