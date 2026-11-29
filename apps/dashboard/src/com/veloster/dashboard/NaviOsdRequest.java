package com.veloster.dashboard;

/**
 * One OSD request from the patched OEM navigation (speed camera, guidance, warning), as its broadcast carries it.
 * No Android imports: host-tested (tests/NaviOsdRequestTest).
 *
 * The navigation draws image OSDs itself (a PNG of the whole banner); text OSDs are a line or two of text with an
 * optional warning style. priority 2 is the OEM yellow warning icon, priority 1 the white icon on the red SOS
 * background, anything else plain. durationMs 0 keeps the OSD until the navigation hides it.
 */
final class NaviOsdRequest {
    static final int STYLE_PLAIN = 0, STYLE_WARNING = 1, STYLE_SOS = 2;

    final boolean image;
    final String text;
    final int style, durationMs;

    private NaviOsdRequest(boolean image, String text, int style, int durationMs) {
        this.image = image;
        this.text = text;
        this.style = style;
        this.durationMs = durationMs;
    }

    /** Null when the request cannot be shown here (the navigation then shows its own OSD). */
    static NaviOsdRequest of(String kind, String text, int priority, int durationMs, boolean hasImage) {
        int duration = Math.max(0, durationMs);
        if ("image".equals(kind)) return hasImage ? new NaviOsdRequest(true, null, STYLE_PLAIN, duration) : null;
        if (!"text".equals(kind) || text == null || text.trim().length() == 0) return null;
        int style = priority == 2 ? STYLE_WARNING : priority == 1 ? STYLE_SOS : STYLE_PLAIN;
        return new NaviOsdRequest(false, text, style, duration);
    }

    /** The text's lines, as the OEM OSD splits it (on '\n'), empty lines dropped. */
    String[] lines() {
        if (text == null) return new String[0];
        String[] raw = text.replace("\r", "").split("\n");
        int n = 0;
        for (String s : raw) if (s.trim().length() > 0) n++;
        String[] out = new String[n];
        int i = 0;
        for (String s : raw) if (s.trim().length() > 0) out[i++] = s.trim();
        return out;
    }
}
