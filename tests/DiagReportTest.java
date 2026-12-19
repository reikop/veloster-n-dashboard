package com.veloster.dashboard;

import com.veloster.navipatch.DiagReport;
import com.veloster.navipatch.QrCode;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.zip.Inflater;

/** 블루투스 진단: the QR encoder, the masking and the pages the phone puts back together. */
public final class DiagReportTest {
    public static void main(String[] args) throws Exception {
        qr();
        masking();
        pages();
        System.out.println("PASS: diagnostic report - QR versions, masking, fitting and page reassembly");
    }

    static void check(boolean ok, String what) { if (!ok) throw new AssertionError(what); }

    static void qr() {
        // version 2 with mask 0: the same matrix as the navi's own QR (LocalQr, checked on phones)
        String url = "https://reikop.io/n-web/#nwKgsAg";
        byte[] local = LocalQr.encode(url);
        QrCode q = QrCode.encode(url, 0);
        check(q.version == 2 && q.size == 25, "version 2");
        for (int y = 0; y < 25; y++) for (int x = 0; x < 25; x++)
            check(q.dark(x, y) == (local[y * 25 + x] != 0), "module " + x + "," + y);
        check(QrCode.capacity(1) == 17 && QrCode.capacity(10) == 271 && QrCode.capacity(30) == 1732 && QrCode.capacity(40) == 2953,
            "byte capacities (ISO 18004 table 7, level L)");
        // version information of version 7 (ISO 18004 annex D: 000111110010010100)
        QrCode v7 = QrCode.encode(repeat('a', QrCode.capacity(6) + 1), -1);
        check(v7.version == 7, "version 7 " + v7.version);
        int bits = 0;
        for (int i = 0; i < 18; i++) if (v7.dark(v7.size - 11 + i % 3, i / 3)) bits |= 1 << i;
        check(bits == 0x07c94, "version 7 information " + Integer.toHexString(bits));
        check(QrCode.encode(repeat('b', 1732), -1).version == 30, "1732 bytes fit version 30");
    }

    static void masking() {
        String s = DiagReport.mask("bonded 00:1A:7D:DA:71:13 bond=12\n<N3:Pair Tag=\"Name\" Type=\"string\">Kim's Galaxy</N3:Pair>\n"
            + "<N3:Pair Tag=\"LinkKey\" Type=\"binary\">00112233445566778899aabbccddeeff</N3:Pair>\n"
            + "12-20 10:11:12.345 12345 12346 D HfDevice: CLIP +821012345678 / 010-1234-5678 x@y.com\n"
            + "<string name=\"device_name\">My Car</string>\nName = Lee phone\n"
            + "bluetooth_headset_priority_aa:bb:cc:dd:ee:ff value=100 time 1766218000000");
        check(s.contains("xx:xx:xx:xx:xx:13") && !s.contains("DA:71"), "address " + s);
        check(!s.contains("Galaxy") && !s.contains("Lee phone") && !s.contains("My Car"), "names " + s);
        check(!s.contains("8899aabb") && s.contains("<key>"), "link key " + s);
        check(!s.contains("12345678") && !s.contains("1234-5678") && !s.contains("x@y.com"), "numbers " + s);
        check(s.contains("12-20 10:11:12.345 12345 12346 D HfDevice"), "log prefix kept " + s);
        check(s.contains("value=100") && s.contains("1766218000000") && s.contains("xx:xx:xx:xx:xx:FF"), "values kept " + s);
    }

    static void pages() throws Exception {
        Random r = new Random(7);
        List<DiagReport.Section> sections = new ArrayList<DiagReport.Section>();
        sections.add(new DiagReport.Section("adapter", "enabled=true state=12", false));
        StringBuilder log = new StringBuilder();
        for (int i = 0; i < 60000; i++)   // a long, poorly compressible log
            log.append("12-20 10:").append(i % 60).append(" D Bt(").append(r.nextInt(99999)).append("): ").append(Long.toHexString(r.nextLong())).append('\n');
        sections.add(new DiagReport.Section("log-all", log.toString(), true));
        StringBuilder bt = new StringBuilder();
        for (int i = 0; i < 20000; i++) bt.append("D HfDevice: state ").append(r.nextInt(100000)).append(" s").append(Long.toHexString(r.nextLong())).append('\n');
        sections.add(new DiagReport.Section("log-bluetooth", bt.toString(), true));
        sections.add(new DiagReport.Section("bt-config", "<N1:Section Tag=\"Remote\">\n", false));
        String id = DiagReport.newId(r);
        check(id.matches("[a-hj-km-np-z2-9]{8}"), "id " + id);
        // the QR: Bluetooth first, in QR_ORDER, the Bluetooth log cut to its newest lines, the full log left out
        String text = DiagReport.fit("VNDIAG1 bluetooth\n", sections, DiagReport.QR_ORDER, DiagReport.BUDGET);
        check(text.indexOf("=== adapter\nenabled=true state=12") < text.indexOf("=== bt-config\n<N1:Section")
            && text.indexOf("=== bt-config") < text.indexOf("=== log-bluetooth (last "), "QR order " + text.substring(0, 300));
        check(text.contains(bt.substring(bt.lastIndexOf("D HfDevice", bt.length() - 2))), "the newest Bluetooth line stays");
        check(text.contains("=== log-all (last 0 of 60000 lines)"), "the full log gives way");
        check(DiagReport.deflate(text).length <= DiagReport.BUDGET && DiagReport.deflate(text).length > DiagReport.BUDGET * 9 / 10,
            "the pages are used " + DiagReport.deflate(text).length + " / " + DiagReport.BUDGET);
        // the direct upload: everything when it fits
        String whole = DiagReport.fit("VNDIAG1 bluetooth\n", sections, null, DiagReport.DIRECT);
        check(whole.contains("=== log-all\n") && whole.endsWith(bt.substring(bt.lastIndexOf("D HfDevice", bt.length() - 2)) + "\n=== bt-config\n<N1:Section Tag=\"Remote\">\n"),
            "direct keeps all");
        check(whole.equals(DiagReport.text("VNDIAG1 bluetooth\n", sections)), "fit without a limit is the saved text");
        String[] pages = DiagReport.pages(text, id);
        check(pages.length == DiagReport.MAX_PAGES && DiagReport.MAX_PAGES == 4, "pages " + pages.length);
        StringBuilder data = new StringBuilder();
        for (int i = 0; i < pages.length; i++) {
            String p = pages[i];
            check(p.startsWith(DiagReport.PAGE + id + "." + (i + 1) + "." + pages.length + "."), "page head " + i);
            check(QrCode.encode(p, -1).version <= DiagReport.VERSION, "page " + i + " fits version 30");
            data.append(p.substring(p.lastIndexOf('.') + 1));
        }
        check(inflate(base64url(data.toString())).equals(text), "pages put back together");
        String small = DiagReport.fit("VNDIAG1 bluetooth\n", sections.subList(0, 1), DiagReport.QR_ORDER, DiagReport.BUDGET);
        check(DiagReport.pages(small, id).length == 1, "a small report is one page");
    }

    static String repeat(char c, int n) { StringBuilder b = new StringBuilder(); for (int i = 0; i < n; i++) b.append(c); return b.toString(); }

    static byte[] base64url(String s) {
        return java.util.Base64.getUrlDecoder().decode(s);
    }

    static String inflate(byte[] b) throws Exception {
        Inflater i = new Inflater(true);
        i.setInput(b);
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        byte[] buf = new byte[65536];
        while (!i.finished()) {
            int n = i.inflate(buf);
            if (n == 0 && (i.needsInput() || i.needsDictionary())) break;
            o.write(buf, 0, n);
        }
        i.end();
        return o.toString("UTF-8");
    }
}
