package com.veloster.navipatch;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.zip.Deflater;

/**
 * The diagnostic report for the developer's server (webapp/search/diag.php): masked (addresses, numbers, keys,
 * names) and deflated. Sent whole by the head unit over the phone's internet, or else split into QR pages of PAGE +
 * "id.page.pages.data" that the phone opens; diag.php collects them in the browser and posts once all were seen.
 * Pure Java (host-tested).
 */
public final class DiagReport {
    public static final String PAGE = "https://reikop.io/n-web/diag.php#";
    /** Version 30-L (137 modules, 1732 bytes): 3 px a module on the 480 px screen. At most four to scan: the QR is the
     *  fallback for a head unit without internet; with it the whole report goes up directly (DIRECT). */
    public static final int VERSION = 30, MAX_PAGES = 4;
    /** Deflated bytes the direct upload carries at most (diag.php's limit). */
    public static final int DIRECT = 2 << 20;
    static final int PER_PAGE = QrCode.capacity(VERSION) - PAGE.length() - 8 - 7;
    /** Deflated bytes the pages can carry (base64url: 4 characters for 3 bytes). */
    public static final int BUDGET = MAX_PAGES * PER_PAGE / 4 * 3;
    static final String ID = "abcdefghjkmnpqrstuvwxyz23456789";

    private DiagReport() {}

    /** One part of the report. keepTail: a log, trimmed from its start; otherwise trimmed from its end. */
    public static final class Section {
        public final String title;
        final boolean keepTail;
        final String[] lines;
        int kept;
        public Section(String title, String body, boolean keepTail) {
            this.title = title;
            this.keepTail = keepTail;
            if (body.endsWith("\n")) body = body.substring(0, body.length() - 1);
            lines = body.length() == 0 ? new String[0] : body.split("\n", -1);
            kept = lines.length;
        }
        void write(StringBuilder b) {
            b.append("\n=== ").append(title);
            if (kept < lines.length) b.append(" (").append(keepTail ? "last " : "first ").append(kept).append(" of ").append(lines.length).append(" lines)");
            b.append('\n');
            int from = keepTail ? lines.length - kept : 0;
            for (int i = from; i < from + kept; i++) b.append(lines[i]).append('\n');
        }
    }

    private static final Pattern MAC = Pattern.compile("(?i)(?<![0-9a-f:])(?:[0-9a-f]{2}[:-]){5}([0-9a-f]{2})(?![0-9a-f:])");
    private static final Pattern HEX = Pattern.compile("(?i)\\b[0-9a-f]{32,}\\b");
    private static final Pattern NUMBER = Pattern.compile("(?<![\\w:.+-])\\+?\\d(?:-?\\d){7,11}(?![\\w:-])");
    private static final Pattern MAIL = Pattern.compile("[\\w.+-]+@[\\w-]+\\.[\\w.-]+");
    /** name = value lines of bt_config and the prefs' device names */
    private static final Pattern NAME = Pattern.compile("(?im)^(\\s*(?:Name|Alias|DevName|FriendlyName|RemoteName|DeviceName)\\s*=\\s*).+$");
    private static final Pattern XML_NAME = Pattern.compile("(?i)(<string name=\"[^\"]*(?:name|alias|number|phone|contact)[^\"]*\">)[^<]*(</string>)");
    /** bt_config.xml: <N3:Pair Tag="Name" Type="string">…</N3:Pair> */
    private static final Pattern PAIR = Pattern.compile("(?i)(Tag=\"(?:Name|Alias|PinCode|DevName|RemoteName)\"[^>]*>)[^<]*(<)");
    private static final Pattern ANDROID_ID = Pattern.compile("(?im)(android_id\\S*\\s*value=)\\S+");

    /**
     * Device addresses keep only their last octet (enough to tell two devices apart); phone-number-like runs of 8 to
     * 12 digits (log pids and millisecond times stay), keys, mail and names go.
     */
    public static String mask(String s) {
        s = NAME.matcher(s).replaceAll("$1<name>");
        s = XML_NAME.matcher(s).replaceAll("$1<hidden>$2");
        s = PAIR.matcher(s).replaceAll("$1<name>$2");
        s = ANDROID_ID.matcher(s).replaceAll("$1<hidden>");
        Matcher m = MAC.matcher(s);
        StringBuffer out = new StringBuffer();
        while (m.find()) m.appendReplacement(out, "xx:xx:xx:xx:xx:" + m.group(1).toUpperCase(java.util.Locale.US));
        m.appendTail(out);
        s = out.toString();
        s = HEX.matcher(s).replaceAll("<key>");
        s = MAIL.matcher(s).replaceAll("<mail>");
        return NUMBER.matcher(s).replaceAll("<number>");
    }

    /** The masked text in full: the copy kept on the head unit. */
    public static String text(String head, List<Section> sections) {
        StringBuilder b = new StringBuilder(mask(head));
        for (Section s : sections) {
            Section m = new Section(s.title, mask(join(s)), s.keepTail);
            m.write(b);
        }
        return b.toString();
    }

    private static String join(Section s) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < s.lines.length; i++) { if (i > 0) b.append('\n'); b.append(s.lines[i]); }
        return b.toString();
    }

    /** The QR pages' order: what a call, music or PAN problem needs first; anything not listed comes last. */
    public static final String[] QR_ORDER = {"dashboard", "adapter", "bt-config", "log-bluetooth", "services", "package",
        "bt-data", "settings", "crashes", "audio", "props", "bt-dumpsys", "processes", "packages", "dmesg", "log-events", "log-all"};

    /**
     * The masked text that deflates to at most budget bytes: the sections in the given order (null: as listed), each
     * whole while it fits, the first that does not cut to what still fits (a log keeps its newest lines), the rest
     * named with no lines.
     */
    public static String fit(String head, List<Section> sections, String[] order, int budget) {
        List<Section> ranked = new ArrayList<Section>();
        if (order != null) for (String t : order) for (Section s : sections) if (s.title.equals(t)) ranked.add(s);
        for (Section s : sections) if (!ranked.contains(s)) ranked.add(s);
        List<Section> masked = new ArrayList<Section>();
        for (Section s : ranked) {
            Section m = new Section(s.title, mask(join(s)), s.keepTail);
            // no section deflates much better than tenfold: cut what could never fit before deflating it
            long chars = 0;
            int k = 0;
            for (; k < m.lines.length && chars < budget * 12L; k++) chars += m.lines[m.keepTail ? m.lines.length - 1 - k : k].length() + 1;
            m.kept = k;
            masked.add(m);
        }
        String h = mask(head);
        int used = deflate(h).length;
        boolean full = false;
        Section partial = null;
        int most = 0;
        for (Section m : masked) {
            if (full) { m.kept = 0; continue; }
            int whole = size(m);
            if (used + whole <= budget) { used += whole; continue; }
            int lo = 0, hi = m.kept;   // the most lines that still fit
            while (lo < hi) {
                int mid = (lo + hi + 1) / 2;
                m.kept = mid;
                if (used + size(m) <= budget) lo = mid; else hi = mid - 1;
            }
            m.kept = lo;
            used += size(m);
            full = true;
            partial = m;
        }
        if (partial != null) {
            // the pieces deflate differently apart: fit the cut section against the whole text
            int lo = 0, hi = Math.min(partial.lines.length, partial.kept * 2 + 64);
            while (lo < hi) {
                int mid = (lo + hi + 1) / 2;
                partial.kept = mid;
                if (deflate(write(h, masked)).length <= budget) lo = mid; else hi = mid - 1;
            }
            partial.kept = lo;
        }
        while (true) {
            String text = write(h, masked);
            if (deflate(text).length <= budget) return text;
            Section last = null;
            for (int i = masked.size() - 1; i >= 0; i--) if (masked.get(i).kept > 0) { last = masked.get(i); break; }
            if (last == null) return h.substring(0, Math.min(h.length(), budget));   // the head alone is too big
            last.kept = last.kept > 16 ? last.kept * 4 / 5 : 0;
        }
    }

    private static int size(Section s) {
        StringBuilder b = new StringBuilder();
        s.write(b);
        return deflate(b.toString()).length;
    }

    private static String write(String head, List<Section> sections) {
        StringBuilder b = new StringBuilder(head);
        for (Section s : sections) s.write(b);
        return b.toString();
    }

    public static byte[] deflate(String text) {
        Deflater d = new Deflater(Deflater.BEST_COMPRESSION, true);
        try {
            d.setInput(text.getBytes("UTF-8"));
            d.finish();
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] buf = new byte[65536];
            while (!d.finished()) o.write(buf, 0, d.deflate(buf));
            return o.toByteArray();
        } catch (java.io.UnsupportedEncodingException e) {
            throw new IllegalStateException(e);
        } finally {
            d.end();
        }
    }

    public static String newId(Random r) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < 8; i++) b.append(ID.charAt(r.nextInt(ID.length())));
        return b.toString();
    }

    /** The page URLs: the deflated text in base64url, split evenly. */
    public static String[] pages(String text, String id) {
        String data = base64url(deflate(text));
        int n = Math.max(1, (data.length() + PER_PAGE - 1) / PER_PAGE);
        if (n > MAX_PAGES) throw new IllegalArgumentException("report too big: " + n + " pages");
        int each = (data.length() + n - 1) / n;
        String[] out = new String[n];
        for (int i = 0; i < n; i++)
            out[i] = PAGE + id + "." + (i + 1) + "." + n + "." + data.substring(Math.min(data.length(), i * each), Math.min(data.length(), (i + 1) * each));
        return out;
    }

    static String base64url(byte[] b) {
        String abc = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < b.length; i += 3) {
            int v = (b[i] & 255) << 16 | (i + 1 < b.length ? (b[i + 1] & 255) << 8 : 0) | (i + 2 < b.length ? b[i + 2] & 255 : 0);
            int chars = i + 2 < b.length ? 4 : i + 1 < b.length ? 3 : 2;
            for (int k = 0; k < chars; k++) s.append(abc.charAt((v >>> (18 - 6 * k)) & 63));
        }
        return s.toString();
    }
}
