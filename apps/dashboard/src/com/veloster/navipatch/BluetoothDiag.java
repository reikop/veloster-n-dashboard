package com.veloster.navipatch;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothClass;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothProfile;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.Environment;
import android.os.ParcelUuid;
import java.io.File;
import java.io.FileOutputStream;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * 블루투스 진단: everything a call, music or PAN problem on someone else's car may need, gathered in one go so no
 * second release is needed to ask for more. The Bluetooth stack's own files and state, the audio routing, crashes
 * and the logs, read as root; masked by DiagReport. Kept whole on the head unit, carried by QR pages as far as fits.
 */
public final class BluetoothDiag {
    public interface Progress { void step(String what); }

    private BluetoothDiag() {}

    private static final Pattern BT_LOG = Pattern.compile("(?i)bluetooth|bluedroid|btif|bta_|\\bbt_|bt-|hci|hfdevice|\\bhf|hfp|headset|"
        + "a2dp|avrcp|avdtp|\\bpan|bnep|\\bsco|rfcomm|l2cap|sdp|N-PAN|BtPatch|NaviPatch|micom|audio|phone|call|media");

    /** The report sections, most useful first (the last ones give way when the pages are full). */
    public static List<DiagReport.Section> collect(Context c, String extra, Progress p) {
        List<DiagReport.Section> s = new ArrayList<DiagReport.Section>();
        p.step("블루투스 상태");
        s.add(new DiagReport.Section("dashboard", extra + "\n" + ours(c), false));
        s.add(new DiagReport.Section("adapter", adapter(), false));
        p.step("블루투스 설정 파일");
        s.add(root("bt-config", "cat /data/misc/bluedroid/bt_config.xml /data/misc/bluedroid/bt_config.conf; "
            + "ls -la /data/misc/bluedroid /data/misc/bluetooth /data/misc/bluetoothd", false));
        s.add(root("bt-data", "ls -laR /data/data/com.android.bluetooth; for f in /data/data/com.android.bluetooth/shared_prefs/*.xml; "
            + "do echo \"== $f\"; busybox head -c 16000 \"$f\"; echo; done", false));
        p.step("블루투스 앱과 서비스");
        s.add(root("package", "pm path com.android.bluetooth; dumpsys package com.android.bluetooth", false));
        s.add(root("services", "dumpsys activity services com.android.bluetooth; service list", false));
        s.add(root("bt-dumpsys", "dumpsys bluetooth_manager; dumpsys bluetooth", false));
        p.step("설정과 속성");
        s.add(root("settings", "content query --uri content://settings/global; content query --uri content://settings/secure; "
            + "content query --uri content://settings/system", false));
        s.add(root("props", "getprop", false));
        s.add(root("processes", "ps", false));
        s.add(root("packages", "pm list packages -f; echo '-- disabled'; pm list packages -d", false));
        p.step("오디오 경로");
        s.add(root("audio", "dumpsys audio; dumpsys media.audio_policy; dumpsys media.audio_flinger", false));
        p.step("오류 기록");
        s.add(root("crashes", "ls -la /data/system/dropbox /data/tombstones /data/anr; cd /data/system/dropbox && "
            + "for f in $(busybox ls -t | busybox head -n 24); do echo \"== $f\"; case $f in *.gz) busybox zcat $f | busybox head -c 4000;; "
            + "*) busybox head -c 4000 $f;; esac; echo; done", false));
        s.add(root("dmesg", "dmesg", true));
        p.step("로그");
        String log = run("logcat -d -v threadtime -b main -b system -b radio -t 15000", 40000);
        StringBuilder bt = new StringBuilder();
        for (String line : log.split("\n")) if (BT_LOG.matcher(line).find()) bt.append(line).append('\n');
        s.add(new DiagReport.Section("log-bluetooth", bt.toString(), true));
        s.add(root("log-events", "logcat -d -v time -b events -t 4000", true));
        s.add(new DiagReport.Section("log-all", log, true));
        return s;
    }

    /** The whole masked report to /sdcard/vndashboard (USB), the newest five kept; null when it could not be written. */
    public static File save(String text) {
        try {
            File dir = new File(Environment.getExternalStorageDirectory(), "vndashboard");
            if (!dir.isDirectory() && !dir.mkdirs()) return null;
            File f = new File(dir, "bt-diag-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".txt");
            FileOutputStream o = new FileOutputStream(f);
            try { o.write(text.getBytes("UTF-8")); } finally { o.close(); }
            String[] names = dir.list();
            if (names != null) {
                java.util.Arrays.sort(names);
                List<String> ours = new ArrayList<String>();
                for (String n : names) if (n.matches("bt-diag-\\d{8}-\\d{6}\\.txt")) ours.add(n);
                for (String old : ours.subList(0, Math.max(0, ours.size() - 5))) new File(dir, old).delete();
            }
            return f;
        } catch (Exception e) {
            return null;
        }
    }

    public static String head(Context c) {
        StringBuilder b = new StringBuilder("VNDIAG1 bluetooth\n");
        b.append("time ").append(new SimpleDateFormat("yyyy-MM-dd HH:mm:ss Z", Locale.US).format(new Date())).append('\n');
        try {
            android.content.pm.PackageInfo i = c.getPackageManager().getPackageInfo(c.getPackageName(), 0);
            b.append("app ").append(i.versionName).append(" (").append(i.versionCode).append(")\n");
        } catch (Exception e) { b.append("app ?\n"); }
        b.append("build ").append(Build.DISPLAY).append(" / ").append(Build.VERSION.INCREMENTAL).append(" / sdk ").append(Build.VERSION.SDK_INT)
            .append(" / ").append(Build.MODEL).append(" / ").append(Build.PRODUCT).append('\n');
        return b.toString();
    }

    private static String ours(Context c) {
        StringBuilder b = new StringBuilder();
        try {
            BluetoothPatchStatus st = BluetoothPatchStatus.read(c);
            b.append("bt-patch state=").append(st.state).append(" version=").append(st.version).append(" pan=").append(st.pan)
                .append(" path=").append(st.path).append('\n');
        } catch (RuntimeException e) { b.append("bt-patch status: ").append(e).append('\n'); }
        b.append("bt-patch-service ").append(BluetoothPatchService.prefs(c).getAll()).append('\n');
        b.append("navi-patch ").append(NaviPatchService.prefs(c).getAll()).append(" busy=").append(NaviPatchService.busy(c)).append('\n');
        try { b.append("navi-patch-status state=").append(NaviPatchStatus.read(c).state).append('\n'); } catch (RuntimeException e) { b.append("navi-patch-status ").append(e).append('\n'); }
        prefs(b, c, "pit_vehicle_ui", "engine_sound|float_sound|shift_beep|float_beep|engine_|sound");
        prefs(b, c, "drive", ".*");
        prefs(b, c, "ota_settings", "auto");
        prefs(b, c, "ota_pending", ".*");
        File errors = new File(c.getFilesDir(), "diagnostics");
        File[] logs = errors.listFiles();
        if (logs != null) for (File f : logs) {
            b.append("-- error log ").append(f.getName()).append(' ').append(f.length()).append('\n');
            try { b.append(new String(NaviPatchService.read(new java.io.FileInputStream(f)), "UTF-8")).append('\n'); } catch (Exception ignored) {}
        }
        return b.toString();
    }

    private static void prefs(StringBuilder b, Context c, String file, String keys) {
        try {
            SharedPreferences p = c.getSharedPreferences(file, Context.MODE_MULTI_PROCESS);
            b.append("prefs ").append(file).append(':');
            for (Map.Entry<String, ?> e : p.getAll().entrySet())
                if (e.getKey().matches("(?:" + keys + ").*")) b.append(' ').append(e.getKey()).append('=').append(e.getValue());
            b.append('\n');
        } catch (RuntimeException e) { b.append(e).append('\n'); }
    }

    private static String adapter() {
        StringBuilder b = new StringBuilder();
        try {
            BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
            if (a == null) return "no adapter";
            b.append("enabled=").append(a.isEnabled()).append(" state=").append(a.getState()).append(" scan=").append(a.getScanMode())
                .append(" discovering=").append(a.isDiscovering()).append(" address=").append(a.getAddress()).append('\n');
            String[] names = {"headset", "a2dp", "health", "input", "pan"};
            int[] ids = {BluetoothProfile.HEADSET, BluetoothProfile.A2DP, BluetoothProfile.HEALTH, 4, 5};
            for (int i = 0; i < ids.length; i++) {
                try { b.append("profile ").append(names[i]).append('=').append(a.getProfileConnectionState(ids[i])).append('\n'); }
                catch (RuntimeException e) { b.append("profile ").append(names[i]).append(": ").append(e.getClass().getSimpleName()).append('\n'); }
            }
            for (BluetoothDevice d : a.getBondedDevices()) {
                BluetoothClass k = d.getBluetoothClass();
                b.append("bonded ").append(d.getAddress()).append(" bond=").append(d.getBondState()).append(" class=")
                    .append(k == null ? "?" : Integer.toHexString(k.getDeviceClass())).append(" type=").append(type(d)).append(" uuids=");
                ParcelUuid[] u = d.getUuids();
                if (u != null) for (ParcelUuid x : u) b.append(short16(x.toString())).append(',');
                b.append('\n');
            }
        } catch (RuntimeException e) { b.append(e).append('\n'); }
        return b.toString();
    }

    private static String type(BluetoothDevice d) {
        try { return String.valueOf(d.getClass().getMethod("getType").invoke(d)); } catch (Exception e) { return "?"; }
    }

    /** 0000110a-0000-1000-8000-00805f9b34fb → 110a */
    private static String short16(String u) {
        return u.endsWith("-0000-1000-8000-00805f9b34fb") && u.startsWith("0000") ? u.substring(4, 8) : u;
    }

    private static DiagReport.Section root(String title, String command, boolean keepTail) {
        return new DiagReport.Section(title, run(command + " 2>&1", 20000), keepTail);
    }

    /** As root, at most ms (a stalled command is left behind, its section says so), at most 4 MB kept. */
    private static String run(String command, long ms) {
        try {
            String out = BluetoothPatchService.rootWithin(command, ms, "diag");
            return out.length() > (4 << 20) ? out.substring(out.length() - (4 << 20)) : out;
        } catch (Exception e) {
            return "(" + e.getMessage() + ")";
        }
    }
}
