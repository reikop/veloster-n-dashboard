package com.veloster.navipatch;

import android.app.IntentService;
import android.bluetooth.BluetoothAdapter;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Environment;
import android.os.SystemClock;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.zip.ZipEntry;

/**
 * 휴대폰 연결 설정 → 블루투스 패치 / 원래대로, in the navigation patch's process. Install: root (the OEM amossu) →
 * back up the Bluetooth app's data → BluetoothPatcher on the head unit's own factory Bluetooth → V1 sign with the
 * platform test key the factory Bluetooth carries → `pm install -r` (a system-app update in /data/app; /system stays)
 * → Bluetooth back on if it was on → read back. Remove: the factory versionCode first, then `pm uninstall` (keeps the
 * data, as for the navigation). Bluetooth restarts both ways, so calls and music stop for a moment.
 */
public final class BluetoothPatchService extends IntentService {
    public static final String ACTION_INSTALL = "com.veloster.dashboard.BT_PATCH_INSTALL";
    public static final String ACTION_REMOVE = "com.veloster.dashboard.BT_PATCH_REMOVE";
    public static final String ACTION_STATUS = "com.veloster.dashboard.BT_PATCH_STATUS";
    static final String PREFS = "bt_patch", STAGED = "/data/local/tmp/vn-bt-pan.apk";
    public static final String DONE = "설치했습니다", REMOVED = "원래대로 되돌렸습니다";

    public BluetoothPatchService() { super("btpatch"); }

    public static void start(Context c, boolean install) {
        c.startService(new Intent(c, BluetoothPatchService.class).setAction(install ? ACTION_INSTALL : ACTION_REMOVE));
    }

    @SuppressWarnings("deprecation")
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_MULTI_PROCESS); }
    /** Busy while the work's heartbeat is fresh: a process that went away shows as stopped within seconds. */
    public static boolean busy(Context c) {
        SharedPreferences p = prefs(c);
        long last = Math.max(p.getLong("beat", 0), p.getLong("since", 0));
        return p.getBoolean("busy", false) && Math.abs(System.currentTimeMillis() - last) < ALIVE;
    }
    /** Marked busy, but the heartbeat stopped: the process went away in the middle of the work. */
    public static boolean stopped(Context c) { return prefs(c).getBoolean("busy", false) && !busy(c); }
    public static boolean failed(Context c) { return prefs(c).getBoolean("error", false); }
    public static String step(Context c) { return prefs(c).getString("step", ""); }
    public static String detail(Context c) { return prefs(c).getString("detail", ""); }
    public static int percent(Context c) { return prefs(c).getInt("percent", -1); }
    /** 0 준비 → 1 백업 → 2 만들기 (되돌리기: 순정 번호) → 3 설치 (되돌리기: 제거) → 4 블루투스 켜기 → 5 끝. */
    public static int phase(Context c) { return prefs(c).getInt("phase", 0); }
    public static boolean removing(Context c) { return prefs(c).getBoolean("removing", false); }
    /** When the last run began (wall clock), for the elapsed time. */
    public static long started(Context c) { return prefs(c).getLong("started", 0); }
    /** The last word from the service (wall clock): an old result is not shown again. */
    public static long since(Context c) { return prefs(c).getLong("since", 0); }

    private static final long ALIVE = 20000, BEAT = 3000;
    private int percent = -1, phase;
    private long lastSent;
    /** Watchdog: when the current step must be over (elapsedRealtime), 0 when idle. */
    private volatile long deadline;
    private volatile boolean working, gaveUp;
    private volatile String current = "";

    @Override protected void onHandleIntent(Intent intent) {
        boolean install = intent != null && ACTION_INSTALL.equals(intent.getAction());
        percent = -1;
        phase = 0;
        prefs(this).edit().putBoolean("removing", !install).putLong("started", System.currentTimeMillis()).putInt("percent", -1).commit();
        working = true;
        gaveUp = false;
        Thread heart = new Thread(new Runnable() { public void run() { heartbeat(); } }, "btpatch-beat");
        heart.start();
        try {
            if (NaviPatchService.busy(this)) throw new IOException("내비 패치 작업이 끝난 뒤 다시 시도하세요");
            report("시작합니다", "", true, false);
            if (install) install(); else remove();
            progress(100);
            phase = 5;
            report(install ? DONE : REMOVED, "", false, false);
        } catch (Throwable t) {
            android.util.Log.e("BtPatch", "failed", t);
            String m = t.getMessage();
            report(install ? "설치하지 못했습니다" : "되돌리지 못했습니다", m == null ? t.getClass().getSimpleName() : m, false, true);
        } finally {
            working = false;
            heart.interrupt();
        }
    }

    /** Every few seconds while working: the heartbeat the screen reads, and the step's time limit. */
    private void heartbeat() {
        while (working) {
            long d = deadline;
            if (d > 0 && SystemClock.elapsedRealtime() > d) {
                android.util.Log.e("BtPatch", "no answer: " + current);
                report("응답이 없어 멈췄습니다", "단계: " + current, false, true);
                gaveUp = true;
                return;
            }
            prefs(this).edit().putLong("beat", System.currentTimeMillis()).commit();
            try { Thread.sleep(BEAT); } catch (InterruptedException e) { return; }
        }
    }

    private void install() throws Exception {
        File apk = new File(BluetoothPatchStatus.FACTORY_APK), code = BluetoothPatchStatus.factoryCode();
        if (!apk.isFile()) throw new IOException("순정 블루투스 파일이 없습니다 (" + BluetoothPatchStatus.FACTORY_APK + ")");
        BluetoothPatchStatus now = BluetoothPatchStatus.read(this);
        if (now.state == BluetoothPatchStatus.OTHER_UPDATE) throw new IOException("이 계기판이 설치하지 않은 블루투스 수정본이 있습니다");
        report("루트 권한 확인", "", true, false);
        if (!NaviPatchService.root("id").contains("uid=0(")) throw new IOException("루트 실행 도구(amossu)가 동작하지 않습니다");
        byte[] key = asset("platform.pk8"), cert = asset("platform.x509.pem");
        if (key == null || cert == null) throw new IOException("이 계기판 빌드에는 패치 서명 파일이 없습니다");
        progress(3);
        phase = 1;
        report("블루투스 데이터 백업", "", true, false);
        backupOrSkip();
        progress(10);

        phase = 2;
        report("순정 블루투스에서 패치 만드는 중", "", true, false);
        byte[] dex = inDalvikvm(code);
        if (dex == null) {
            android.util.Log.w("BtPatch", "dalvikvm patch unavailable, patching in this process");
            dex = BluetoothPatcher.patch(code, Collections.singletonList("/system/framework"), new NaviPatcher.Log() {
                public void line(String s) { android.util.Log.i("BtPatch", s); }
                public void progress(int p) { BluetoothPatchService.this.progress(10 + 70 * p / 100); }
            }).dex;
        }
        progress(80);

        phase = 3;
        report("서명", "", true, false);
        LinkedHashMap<String, ApkV1Signer.Entry> entries = NaviPatchService.entries(apk);
        ApkV1Signer.Entry arsc = entries.get("resources.arsc");
        if (arsc == null) throw new IOException("resources.arsc가 없습니다");
        entries.put("resources.arsc", new ApkV1Signer.Entry(BluetoothPatcher.resources(arsc.data), arsc.method));
        entries.put("classes.dex", new ApkV1Signer.Entry(dex, ZipEntry.DEFLATED));
        String marker = "version=" + BluetoothPatcher.VERSION + "\nsource_apk_sha256=" + NaviPatchStatus.sha256(apk)
                + "\nsource_code_sha256=" + NaviPatchStatus.sha256(code) + "\nmade_by=com.veloster.dashboard\n";
        entries.put(BluetoothPatchStatus.MARKER, new ApkV1Signer.Entry(marker.getBytes("UTF-8"), ZipEntry.DEFLATED));
        int factory = ManifestVersion.get(NaviPatchService.entries(apk).get(NaviPatchService.MANIFEST).data);
        NaviPatchService.raise(entries, factory + 1);   // higher than the factory copy, or Android drops it at boot
        progress(85);
        installSigned(entries, key, cert, false);
        BluetoothPatchStatus s = BluetoothPatchStatus.read(this);
        if (s.state != BluetoothPatchStatus.PATCHED) throw new IOException("설치 뒤 확인 실패 (" + s.path + ")");
        if (!s.pan) throw new IOException("설치했지만 인터넷 공유가 켜지지 않았습니다");
    }

    private void remove() throws Exception {
        report("원래대로 되돌리는 중", "", true, false);
        if (!NaviPatchService.root("id").contains("uid=0(")) throw new IOException("루트 실행 도구(amossu)가 동작하지 않습니다");
        BluetoothPatchStatus now = BluetoothPatchStatus.read(this);
        if (now.state == BluetoothPatchStatus.NOT_PATCHED) return;
        if (now.state == BluetoothPatchStatus.NO_BT || now.state == BluetoothPatchStatus.OTHER_UPDATE)
            throw new IOException("이 계기판이 설치한 블루투스 패치가 아닙니다");
        phase = 1;
        report("블루투스 데이터 백업", "", true, false);
        backupOrSkip();
        progress(20);
        // as the navigation: `pm uninstall` of an update newer than the factory copy wipes the app's data, of one with
        // the same versionCode keeps it. So the factory number first (-d), and no uninstall unless that took.
        int factory = ManifestVersion.get(NaviPatchService.entries(new File(BluetoothPatchStatus.FACTORY_APK)).get(NaviPatchService.MANIFEST).data);
        if (installedCode() > factory) {
            phase = 2;
            report("순정 버전 번호로 바꾸는 중", "", true, false);
            byte[] key = asset("platform.pk8"), cert = asset("platform.x509.pem");
            if (key == null || cert == null) throw new IOException("이 계기판 빌드에는 패치 서명 파일이 없습니다");
            LinkedHashMap<String, ApkV1Signer.Entry> entries = NaviPatchService.entries(new File(now.path));
            NaviPatchService.raise(entries, factory);
            installSigned(entries, key, cert, true);
            if (installedCode() > factory) throw new IOException("블루투스 버전을 되돌리지 못했습니다. 데이터를 지키려고 멈췄습니다");
        }
        progress(70);
        phase = 3;
        report("패치 제거 (블루투스가 잠시 꺼집니다)", "", true, false);
        boolean on = bluetoothOn();
        String out = NaviPatchService.root("pm uninstall " + BluetoothPatchStatus.PACKAGE);
        restore(on);
        if (BluetoothPatchStatus.read(this).state != BluetoothPatchStatus.NOT_PATCHED) throw new IOException("pm uninstall: " + NaviPatchService.tail(out));
    }

    private int installedCode() throws Exception { return getPackageManager().getPackageInfo(BluetoothPatchStatus.PACKAGE, 0).versionCode; }

    /** Signs, installs as root and turns Bluetooth back on when it was on (the install restarts it). */
    private void installSigned(LinkedHashMap<String, ApkV1Signer.Entry> entries, byte[] key, byte[] cert, boolean downgrade) throws Exception {
        PrivateKey pk = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(key));
        X509Certificate x = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new java.io.ByteArrayInputStream(cert));
        File signed = new File(getFilesDir(), "bt-pan.apk");
        boolean on = bluetoothOn();
        String out;
        try {
            OutputStream o = new FileOutputStream(signed);
            try { ApkV1Signer.sign(entries, pk, x, o); } finally { o.close(); }
            if (!downgrade) report("설치 (블루투스가 잠시 꺼집니다)", "", true, false);
            out = NaviPatchService.root("busybox cp " + signed.getPath() + " " + STAGED + " && chmod 644 " + STAGED + " && pm install -r "
                    + (downgrade ? "-d " : "") + STAGED + "; rm " + STAGED);
        } finally {
            signed.delete();
        }
        if (!out.contains("Success")) {
            restore(on);
            throw new IOException("pm install: " + NaviPatchService.tail(out));
        }
        progress(downgrade ? 60 : 92);
        restore(on);
    }

    private static boolean bluetoothOn() {
        BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        return a != null && a.isEnabled();
    }

    /** Bluetooth on again within about half a minute when it was on before (the restart can leave it off). */
    private void restore(boolean wasOn) {
        if (!wasOn) return;
        phase = 4;
        report("블루투스 다시 켜는 중", "", true, false);
        final BluetoothAdapter a = BluetoothAdapter.getDefaultAdapter();
        if (a == null) return;
        final boolean[] on = {false};
        // A Bluetooth process that is starting can leave these calls unanswered: wait on another thread, at most 35 s.
        Thread wait = new Thread(new Runnable() { public void run() {
            long end = SystemClock.elapsedRealtime() + 30000;
            boolean asked = false;
            SystemClock.sleep(1500);   // the old process goes first
            try {
                while (SystemClock.elapsedRealtime() < end) {
                    int state = a.getState();
                    if (state == BluetoothAdapter.STATE_ON) { on[0] = true; return; }
                    if (state == BluetoothAdapter.STATE_OFF && !asked) asked = a.enable();
                    SystemClock.sleep(500);
                }
            } catch (RuntimeException e) {
                android.util.Log.w("BtPatch", "Bluetooth state", e);
            }
        } }, "btpatch-bt-on");
        wait.setDaemon(true);
        wait.start();
        try { wait.join(35000); } catch (InterruptedException ignored) {}
        if (!on[0]) android.util.Log.w("BtPatch", "Bluetooth did not come back on");
    }

    /**
     * A backup that fails or stalls does not stop the patch (the owner's choice, 2026-12-19): the pairings live
     * elsewhere and removal keeps the data (the factory versionCode first). The log says why it was skipped.
     */
    private void backupOrSkip() {
        try {
            backup();
        } catch (Exception e) {
            android.util.Log.w("BtPatch", "backup skipped: " + e.getMessage());
            report("백업 없이 계속합니다", e.getMessage() == null ? "" : e.getMessage(), true, false);
        }
    }

    /** A backup whose file has not grown for this long is ended (seen: a car stuck in this step for minutes). */
    private static final long STALL = 60000;

    /**
     * The Bluetooth app's data, its cache left out, to the USB-visible storage (the pairings live elsewhere and are not
     * touched). The sizes go to the log, the screen shows the megabytes, and a tar that stops writing is killed.
     */
    private void backup() throws Exception {
        File dir = new File(Environment.getExternalStorageDirectory(), "vndashboard");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("백업 폴더를 만들지 못했습니다: " + dir);
        String data = "/data/data/" + BluetoothPatchStatus.PACKAGE;
        String listed = rootWithin("busybox ls -A " + data + " && echo VN_OK", 20000, "ls");
        if (!listed.contains("VN_OK")) throw new IOException("블루투스 데이터 폴더를 읽지 못했습니다: " + NaviPatchService.tail(listed));
        StringBuilder names = new StringBuilder();
        for (String n : listed.split("\n")) {
            n = n.trim();
            if (n.length() == 0 || n.equals("VN_OK") || n.equals("cache") || n.equals("lib")) continue;
            if (n.indexOf('\'') >= 0 || n.indexOf('/') >= 0) throw new IOException("블루투스 데이터 이름을 읽지 못했습니다: " + n);
            names.append(" '").append(n).append('\'');
        }
        if (names.length() == 0) { android.util.Log.i("BtPatch", "backup: nothing to keep"); return; }
        long kb = 0;
        for (String line : rootWithin("cd " + data + " && busybox du -sk" + names, 30000, "du").split("\n")) {
            android.util.Log.i("BtPatch", "backup " + line.trim());
            String[] f = line.trim().split("\\s+");
            try { kb += Long.parseLong(f[0]); } catch (RuntimeException ignored) {}
        }
        final long size = Math.max(1, kb * 1024);
        if (dir.getUsableSpace() < size + (16L << 20))
            throw new IOException("저장 공간이 부족해 블루투스 데이터를 백업하지 못했습니다 (" + mb(size) + " MB 필요)");

        final File backup = new File(dir, "bt-data-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + ".tar");
        final File pid = new File(getCacheDir(), "btpatch-tar.pid");
        pid.delete();
        // tar in the background of the root shell, its pid kept, so a stalled one can be ended from here
        final String command = "busybox tar -cf " + backup.getPath() + " -C " + data + names + " 2>&1 & echo $! > " + pid.getPath()
                + "; wait $!; echo VN_RC=$?";
        final String[] out = {""};
        Thread tar = new Thread(new Runnable() { public void run() {
            try { out[0] = NaviPatchService.root(command); } catch (Exception e) { out[0] = String.valueOf(e); }
        } }, "btpatch-tar");
        tar.setDaemon(true);
        tar.start();
        long moved = SystemClock.elapsedRealtime(), shown = 0, last = -1;
        String stuck = null;
        while (tar.isAlive()) {
            tar.join(1000);
            long now = SystemClock.elapsedRealtime(), len = backup.length();
            if (len != last) {
                last = len;
                moved = now;
                progress(3 + (int) Math.min(7, 7 * len / size));
                if (now - shown > 2000) {   // also renews the step's watchdog while the file grows
                    shown = now;
                    report("블루투스 데이터 백업", "백업 " + mb(len) + " / " + mb(size) + " MB", true, false);
                }
                if (len > 2 * size + (16L << 20)) stuck = "예상보다 커졌습니다";
            } else if (now - moved > STALL) stuck = "1분 동안 진행이 없습니다";
            if (stuck != null) {
                try { rootWithin("kill -9 $(cat " + pid.getPath() + ")", 10000, "kill"); } catch (IOException e) { android.util.Log.w("BtPatch", "backup kill: " + e.getMessage()); }
                tar.join(10000);
                break;
            }
        }
        pid.delete();
        android.util.Log.i("BtPatch", "backup tar " + backup.length() + " of " + size + ": " + NaviPatchService.tail(out[0]));
        if (stuck != null || !out[0].contains("VN_RC=0") || backup.length() < 64) {
            long len = backup.length();
            backup.delete();
            throw new IOException("블루투스 데이터를 백업하지 못했습니다 (" + (stuck != null ? stuck + ", " : "") + mb(len) + " / " + mb(size) + " MB)");
        }
        String[] files = dir.list();
        if (files == null) return;
        java.util.List<String> ours = new java.util.ArrayList<String>();
        for (String n : files) if (n.matches("bt-data-\\d{8}-\\d{6}\\.tar")) ours.add(n);
        Collections.sort(ours);
        for (String old : ours.subList(0, Math.max(0, ours.size() - 2))) new File(dir, old).delete();
    }

    /**
     * A root command that must answer within ms, else IOException (the backup is then skipped). A 1.19.8 car still
     * stopped at 블루투스 데이터 백업: the listing and the size check had no limit of their own. Also BluetoothDiag's.
     */
    static String rootWithin(final String command, long ms, String what) throws IOException {
        final String[] out = {null};
        final Exception[] failed = {null};
        Thread t = new Thread(new Runnable() { public void run() {
            try { out[0] = NaviPatchService.root(command); } catch (Exception e) { failed[0] = e; }
        } }, "btpatch-root");
        t.setDaemon(true);
        t.start();
        try { t.join(ms); } catch (InterruptedException e) { Thread.currentThread().interrupt(); }
        if (t.isAlive()) { android.util.Log.w("BtPatch", "root " + what + ": no answer in " + ms / 1000 + " s"); throw new IOException("응답 없음 (" + what + ")"); }
        if (failed[0] != null) throw new IOException(what + ": " + failed[0].getClass().getSimpleName());
        return out[0] == null ? "" : out[0];
    }

    private static String mb(long bytes) { return String.format(Locale.US, "%.1f", bytes / 1048576.0); }

    /** BluetoothPatchMain in a dalvikvm with roomy heap options (as root, as the navigation patch); null when it cannot run. */
    private byte[] inDalvikvm(File code) {
        File dir = getCacheDir();
        final File out = new File(dir, "btpatch-out.dex"), progressFile = new File(dir, "btpatch-progress");
        out.delete();
        progressFile.delete();
        final boolean[] running = {true};
        Thread watch = new Thread(new Runnable() {
            public void run() {
                while (running[0]) {
                    try {
                        byte[] b = NaviPatchService.read(new FileInputStream(progressFile));
                        progress(10 + 70 * Integer.parseInt(new String(b, "UTF-8").trim()) / 100);
                    } catch (Exception ignored) {
                        // not written yet
                    }
                    SystemClock.sleep(500);
                }
            }
        });
        try {
            dir.setExecutable(true, false);
            watch.start();
            String result = NaviPatchService.root("dalvikvm -Xms96m -Xmx192m -XX:HeapMinFree=16m -XX:HeapMaxFree=64m -cp " + getApplicationInfo().sourceDir
                    + " com.veloster.navipatch.BluetoothPatchMain " + code.getPath() + " /system/framework " + out.getPath() + " " + progressFile.getPath() + " 2>&1");
            if (!result.contains("VN_PATCH_OK") || !out.isFile()) {
                android.util.Log.w("BtPatch", "dalvikvm: " + NaviPatchService.tail(result));
                return null;
            }
            return NaviPatchService.read(new FileInputStream(out));
        } catch (Exception e) {
            android.util.Log.w("BtPatch", "dalvikvm", e);
            return null;
        } finally {
            running[0] = false;
            out.delete();
            progressFile.delete();
        }
    }

    private void progress(int value) {
        if (value <= percent) return;
        percent = Math.min(100, value);
        long now = SystemClock.elapsedRealtime();
        if (now - lastSent < 300 && percent < 100) return;
        lastSent = now;
        prefs(this).edit().putInt("percent", percent).commit();
        notifyPanel();
    }

    private void report(String step, String detail, boolean busy, boolean error) {
        if (gaveUp && busy) return;   // the watchdog already told the screen; only the final word follows
        if (busy) {
            current = step;
            // Making the patch takes about 3 minutes on the head unit; every other step is short.
            deadline = SystemClock.elapsedRealtime() + (phase == 2 && !prefs(this).getBoolean("removing", false) ? 12 : 3) * 60000L;
        } else deadline = 0;
        prefs(this).edit().putString("step", step).putString("detail", detail).putBoolean("busy", busy).putBoolean("error", error)
                .putInt("percent", percent).putInt("phase", phase).putLong("since", System.currentTimeMillis()).commit();
        notifyPanel();
    }

    private void notifyPanel() {
        Intent i = new Intent(ACTION_STATUS);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }

    private byte[] asset(String name) {
        try {
            return NaviPatchService.read(getAssets().open(NaviPatchService.ASSETS + name));
        } catch (IOException e) {
            return null;
        }
    }
}
