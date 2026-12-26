package com.veloster.navipatch;

import android.app.IntentService;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Environment;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.cert.CertificateFactory;
import java.security.cert.X509Certificate;
import java.security.spec.PKCS8EncodedKeySpec;
import java.text.SimpleDateFormat;
import java.util.Collections;
import java.util.Date;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * 설정 → 내비 → 내비 패치 설치 / 원래대로, in its own process (:navipatch, large heap: the head unit's framework odex
 * files are read whole). Install: root (the OEM amossu) → back up the navigation's data to the USB-visible storage →
 * NaviPatcher on the head unit's own files → V1 sign with the platform test key the factory navigation carries →
 * `pm install -r` (a system-app update in /data/app; /system stays as it is) → read back. Remove: `pm uninstall`
 * drops only the update, and Android keeps the data (same versionCode).
 * Progress goes to the shared preferences PREFS (multi-process) and the STATUS broadcast.
 */
public final class NaviPatchService extends IntentService {
    public static final String ACTION_INSTALL = "com.veloster.dashboard.NAVI_PATCH_INSTALL";
    public static final String ACTION_REMOVE = "com.veloster.dashboard.NAVI_PATCH_REMOVE";
    public static final String ACTION_STATUS = "com.veloster.dashboard.NAVI_PATCH_STATUS";
    public static final String PREFS = "navi_patch", KEY_STEP = "step", KEY_DETAIL = "detail", KEY_BUSY = "busy", KEY_ERROR = "error",
        KEY_PERCENT = "percent";
    /** The progress lines, the Korean UiText keys the settings pane translates. */
    public static final String[] STEPS = {"시작합니다", "루트 권한 확인", "내비 데이터 백업", "순정 내비 고치는 중 (1~2분)", "서명",
        "설치 (내비가 잠시 다시 시작됩니다)", "설치했습니다", "원래대로 되돌리는 중", "원래대로 되돌렸습니다", "설치하지 못했습니다", "되돌리지 못했습니다"};
    static final String STAGED = "/data/local/tmp/vn-navi-osd.apk";
    static final String ASSETS = "navipatch/";
    /** Backups kept after a successful install: only this one. */
    static final int BACKUPS_KEPT = 1;
    /** Room left over besides the backup: the patched APK is built and installed after it. */
    static final long BACKUP_SPARE = 100L * 1024 * 1024;

    public NaviPatchService() { super("navipatch"); }

    public static void start(Context c, boolean install) {
        Intent i = new Intent(c, NaviPatchService.class);
        i.setAction(install ? ACTION_INSTALL : ACTION_REMOVE);
        c.startService(i);
    }

    @SuppressWarnings("deprecation")
    static SharedPreferences prefs(Context c) { return c.getSharedPreferences(PREFS, Context.MODE_MULTI_PROCESS); }

    /**
     * Working right now: the flag and a fresh heartbeat. The flag alone stayed set when the process went away in the
     * middle (an update, a power cut), and the Bluetooth patch then refused to start for good.
     */
    public static boolean busy(Context c) {
        SharedPreferences p = prefs(c);
        return p.getBoolean(KEY_BUSY, false) && Math.abs(System.currentTimeMillis() - p.getLong(KEY_BEAT, 0)) < ALIVE;
    }
    static final String KEY_BEAT = "beat";
    private static final long ALIVE = 20000, BEAT = 3000;
    public static String step(Context c) { return prefs(c).getString(KEY_STEP, ""); }
    public static String detail(Context c) { return prefs(c).getString(KEY_DETAIL, ""); }
    /** 0..100 of the whole install while busy (-1 unknown). */
    public static int percent(Context c) { return prefs(c).getInt(KEY_PERCENT, -1); }

    private volatile int percent = -1;
    private long lastSent;

    /** The whole install in steps: root 0-2, backup 2-25, patch 25-85, sign 85-90, install 90-100. */
    private void progress(int value) {
        if (value <= percent) return;
        percent = Math.min(100, value);
        long now = android.os.SystemClock.elapsedRealtime();
        if (now - lastSent < 300 && percent < 100) return;   // the pane redraws a few times a second at most
        lastSent = now;
        prefs(this).edit().putInt(KEY_PERCENT, percent).commit();
        Intent i = new Intent(ACTION_STATUS);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }
    public static boolean failed(Context c) { return prefs(c).getBoolean(KEY_ERROR, false); }

    @Override protected void onHandleIntent(Intent intent) {
        boolean install = intent != null && ACTION_INSTALL.equals(intent.getAction());
        percent = -1;
        prefs(this).edit().putInt(KEY_PERCENT, 0).putLong(KEY_BEAT, System.currentTimeMillis()).commit();
        final boolean[] working = {true};
        Thread heart = new Thread(new Runnable() { public void run() {
            while (working[0]) {
                prefs(NaviPatchService.this).edit().putLong(KEY_BEAT, System.currentTimeMillis()).commit();
                try { Thread.sleep(BEAT); } catch (InterruptedException e) { return; }
            }
        } }, "navipatch-beat");
        heart.setDaemon(true);
        heart.start();
        try {
            report("시작합니다", true, false);
            if (install) install(); else remove();
            report(install ? "설치했습니다" : "원래대로 되돌렸습니다", false, false);
        } catch (Throwable t) {
            android.util.Log.e("NaviPatch", "failed", t);
            String m = t.getMessage();
            report(install ? "설치하지 못했습니다" : "되돌리지 못했습니다", m == null ? t.getClass().getSimpleName() : m, false, true);
        } finally {
            working[0] = false;
            heart.interrupt();
        }
    }

    private void install() throws Exception {
        File apk = new File(NaviPatchStatus.FACTORY_APK), odex = new File(NaviPatchStatus.FACTORY_ODEX);
        if (!apk.isFile() || !odex.isFile()) throw new IOException("순정 내비 파일이 없습니다 (" + NaviPatchStatus.FACTORY_APK + ")");
        report("루트 권한 확인", true, false);
        if (!root("id").contains("uid=0(")) throw new IOException("루트 실행 도구(amossu)가 동작하지 않습니다");
        progress(2);
        byte[] bridge = asset("bridge.dex"), key = asset("platform.pk8"), cert = asset("platform.x509.pem");
        if (bridge == null || key == null || cert == null) throw new IOException("이 계기판 빌드에는 내비 패치 파일이 없습니다");

        report("내비 데이터 백업", true, false);
        File dir = backup(2, 22);
        progress(25);

        report("순정 내비 고치는 중 (1~2분)", true, false);
        byte[] dex = patchInDalvikvm(odex, bridge);
        if (dex == null) {   // the separate VM did not work: the same patch here, slower (see NaviPatchMain)
            android.util.Log.w("NaviPatch", "dalvikvm patch unavailable, patching in this process");
            dex = NaviPatcher.patch(odex, Collections.singletonList("/system/framework"), bridge, new NaviPatcher.Log() {
                public void line(String s) { android.util.Log.i("NaviPatch", s); }
                public void progress(int p) { NaviPatchService.this.progress(25 + 60 * p / 100); }
            }).dex;
        }
        progress(85);

        report("서명", true, false);
        LinkedHashMap<String, ApkV1Signer.Entry> entries = entries(apk);
        entries.put("classes.dex", new ApkV1Signer.Entry(dex, ZipEntry.DEFLATED));
        String marker = "version=" + NaviPatcher.VERSION + "\nmap_pace=" + NaviPatcher.hasMapPace(dex)
                + "\nsource_apk_sha256=" + NaviPatchStatus.sha256(apk)
                + "\nsource_odex_sha256=" + NaviPatchStatus.sha256(odex) + "\nmade_by=com.veloster.dashboard\n";
        entries.put(NaviPatchStatus.MARKER, new ApkV1Signer.Entry(marker.getBytes("UTF-8"), ZipEntry.DEFLATED));
        // higher than the factory copy, or Android drops the update at the next boot (ManifestVersion)
        raise(entries, ManifestVersion.get(entries.get(MANIFEST).data) + 1);
        signAndInstall(entries, key, cert, 90, "설치 (내비가 잠시 다시 시작됩니다)", false);
        NaviPatchStatus s = NaviPatchStatus.read(this);
        if (s.state != NaviPatchStatus.PATCHED) throw new IOException("설치 뒤 확인 실패 (" + s.path + ")");
        for (String old : NaviPatcher.oldBackups(dir.list(), BACKUPS_KEPT)) new File(dir, old).delete();
        progress(100);
    }

    static final String MANIFEST = "AndroidManifest.xml";

    static LinkedHashMap<String, ApkV1Signer.Entry> entries(File apk) throws IOException {
        LinkedHashMap<String, ApkV1Signer.Entry> entries = new LinkedHashMap<String, ApkV1Signer.Entry>();
        ZipFile z = new ZipFile(apk);
        try {
            for (Enumeration<? extends ZipEntry> it = z.entries(); it.hasMoreElements(); ) {
                ZipEntry e = it.nextElement();
                if (e.isDirectory() || e.getName().startsWith("META-INF/")) continue;
                entries.put(e.getName(), new ApkV1Signer.Entry(read(z.getInputStream(e)), e.getMethod() == ZipEntry.STORED ? ZipEntry.STORED : ZipEntry.DEFLATED));
            }
        } finally {
            z.close();
        }
        if (!entries.containsKey(MANIFEST)) throw new IOException("AndroidManifest.xml: " + apk);
        return entries;
    }

    static void raise(LinkedHashMap<String, ApkV1Signer.Entry> entries, int code) throws IOException {
        ApkV1Signer.Entry e = entries.get(MANIFEST);
        entries.put(MANIFEST, new ApkV1Signer.Entry(ManifestVersion.with(e.data, code), e.method));
    }

    private void signAndInstall(LinkedHashMap<String, ApkV1Signer.Entry> entries, byte[] key, byte[] cert, int percent, String step, boolean downgrade) throws Exception {
        PrivateKey pk = KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(key));
        X509Certificate x = (X509Certificate) CertificateFactory.getInstance("X.509").generateCertificate(new java.io.ByteArrayInputStream(cert));
        File signed = new File(getFilesDir(), "navi-osd.apk");
        String out;
        try {   // the signed copy goes away even when signing or installing fails
            OutputStream o = new FileOutputStream(signed);
            try { ApkV1Signer.sign(entries, pk, x, o); } finally { o.close(); }
            progress(percent);
            report(step, true, false);
            out = root("busybox cp " + signed.getPath() + " " + STAGED + " && chmod 644 " + STAGED + " && pm install -r " + (downgrade ? "-d " : "") + STAGED + "; rm " + STAGED);
        } finally {
            signed.delete();
        }
        if (!out.contains("Success")) throw new IOException("pm install: " + tail(out));
    }

    private int installedCode() throws Exception { return getPackageManager().getPackageInfo(NaviPatchStatus.PACKAGE, 0).versionCode; }

    /** The navigation's data to the USB-visible storage; progress from..from+span. Returns the folder. */
    private File backup(final int from, final int span) throws Exception {
        File dir = new File(Environment.getExternalStorageDirectory(), "vndashboard");
        if (!dir.isDirectory() && !dir.mkdirs()) throw new IOException("백업 폴더를 만들지 못했습니다: " + dir);
        // Plain tar: most of the data is the engine (49 of 56 MB) and gzip took most of a minute on the car. Compressed
        // (about half the size) only when the storage is short of room.
        long size = 0;
        try { size = Long.parseLong(root("busybox du -sk /data/data/" + NaviPatchStatus.PACKAGE).trim().split("\\s+")[0]) * 1024; } catch (RuntimeException ignored) {}
        boolean plain = size > 0 && dir.getUsableSpace() > size + size / 4 + BACKUP_SPARE;
        File backup = new File(dir, "navi-data-" + new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US).format(new Date()) + (plain ? ".tar" : ".tgz"));
        // progress from the archive's growth against the data's size (compressed: about half)
        final long estimate = Math.max(1, plain ? size : size / 2);
        final File archive = backup;
        final boolean[] running = {true};
        Thread watch = new Thread(new Runnable() {
            public void run() {
                while (running[0]) {
                    progress(from + (int) Math.min(span, span * archive.length() / estimate));
                    try { Thread.sleep(500); } catch (InterruptedException e) { return; }
                }
            }
        });
        watch.start();
        String out;
        try {
            out = root("busybox tar " + (plain ? "-cf " : "-czf ") + backup.getPath() + " -C /data/data " + NaviPatchStatus.PACKAGE + " && echo VN_OK");
        } finally {
            running[0] = false;
            watch.interrupt();
        }
        if (!out.contains("VN_OK") || backup.length() < 64) {
            backup.delete();   // only the unfinished one just made
            throw new IOException("내비 데이터를 백업하지 못했습니다");
        }
        return dir;
    }

    /**
     * NaviPatchMain in a dalvikvm with roomy heap options (as root through FontManager.root, the one process start),
     * its progress file polled; null when that VM cannot run here.
     */
    private byte[] patchInDalvikvm(File odex, byte[] bridge) {
        File dir = getCacheDir();
        final File bridgeFile = new File(dir, "navipatch-bridge.dex"), out = new File(dir, "navipatch-out.dex"),
            progressFile = new File(dir, "navipatch-progress");
        out.delete();
        progressFile.delete();
        final boolean[] running = {true};
        Thread watch = null;
        try {
            OutputStream o = new FileOutputStream(bridgeFile);
            try { o.write(bridge); } finally { o.close(); }
            bridgeFile.setReadable(true, false);
            dir.setExecutable(true, false);
            watch = new Thread(new Runnable() {
                public void run() {
                    while (running[0]) {
                        try {
                            byte[] b = read(new java.io.FileInputStream(progressFile));
                            progress(25 + 60 * Integer.parseInt(new String(b, "UTF-8").trim()) / 100);
                        } catch (Exception ignored) {
                            // not written yet
                        }
                        try { Thread.sleep(500); } catch (InterruptedException e) { return; }
                    }
                }
            });
            watch.start();
            String result = root("dalvikvm -Xms160m -Xmx256m -XX:HeapMinFree=32m -XX:HeapMaxFree=96m -cp " + getApplicationInfo().sourceDir
                    + " com.veloster.navipatch.NaviPatchMain " + odex.getPath() + " /system/framework " + bridgeFile.getPath()
                    + " " + out.getPath() + " " + progressFile.getPath() + " 2>&1");
            if (!result.contains("VN_PATCH_OK") || !out.isFile()) {
                android.util.Log.w("NaviPatch", "dalvikvm: " + tail(result));
                return null;
            }
            return read(new java.io.FileInputStream(out));
        } catch (Exception e) {
            android.util.Log.w("NaviPatch", "dalvikvm", e);
            return null;
        } finally {
            running[0] = false;
            if (watch != null) watch.interrupt();
            bridgeFile.delete();
            out.delete();
            progressFile.delete();
        }
    }

    private void remove() throws Exception {
        report("원래대로 되돌리는 중", true, false);
        if (!root("id").contains("uid=0(")) throw new IOException("루트 실행 도구(amossu)가 동작하지 않습니다");
        NaviPatchStatus now = NaviPatchStatus.read(this);
        if (now.state == NaviPatchStatus.NOT_PATCHED) return;   // Android 4.2 may have dropped an old patch at boot
        if (now.state == NaviPatchStatus.NO_NAVI || now.state == NaviPatchStatus.OTHER_UPDATE) throw new IOException("이 계기판이 설치한 내비 패치가 아닙니다");
        // `pm uninstall` of an update newer than the factory copy wipes the navigation's data; of one with the same
        // versionCode it keeps it (PackageManagerService.deleteSystemPackageLI). So: the same APK with the factory
        // number first (-d: 4.2 refuses a lower number without it), and no uninstall unless that took.
        int factory = ManifestVersion.get(entries(new File(NaviPatchStatus.FACTORY_APK)).get(MANIFEST).data);
        if (installedCode() > factory) {
            byte[] key = asset("platform.pk8"), cert = asset("platform.x509.pem");
            if (key == null || cert == null) throw new IOException("이 계기판 빌드에는 내비 패치 파일이 없습니다");
            backup(5, 45);
            LinkedHashMap<String, ApkV1Signer.Entry> entries = entries(new File(now.path));
            raise(entries, factory);
            signAndInstall(entries, key, cert, 70, "원래대로 되돌리는 중", true);
            if (installedCode() > factory) throw new IOException("내비 버전을 되돌리지 못했습니다. 데이터를 지키려고 멈췄습니다");
        }
        progress(85);
        String out = root("pm uninstall " + NaviPatchStatus.PACKAGE);
        progress(100);
        NaviPatchStatus s = NaviPatchStatus.read(this);
        if (s.state != NaviPatchStatus.NOT_PATCHED) throw new IOException("pm uninstall: " + tail(out));
    }

    private void report(String step, boolean busy, boolean error) { report(step, "", busy, error); }

    private void report(String step, String detail, boolean busy, boolean error) {
        prefs(this).edit().putString(KEY_STEP, step).putString(KEY_DETAIL, detail).putBoolean(KEY_BUSY, busy).putBoolean(KEY_ERROR, error).commit();
        Intent i = new Intent(ACTION_STATUS);
        i.setPackage(getPackageName());
        sendBroadcast(i);
    }

    private byte[] asset(String name) {
        try {
            return read(getAssets().open(ASSETS + name));
        } catch (IOException e) {
            return null;
        }
    }

    /** A shell command as root through the OEM amossu (FontManager.root: the car apps' one place that starts a process). */
    static String root(String command) throws IOException, InterruptedException {
        if (!new File(com.veloster.vehicle.FontManager.AMOSSU).isFile()) throw new IOException("루트 실행 도구(amossu)가 없습니다");
        // amossu is setuid, so the kernel drops LD_LIBRARY_PATH: without it `pm` (app_process) dies with SIGSEGV and
        // busybox tar's gzip writes nothing (both seen on the car, 2026-11-29)
        return com.veloster.vehicle.FontManager.root("-c", "export LD_LIBRARY_PATH=/vendor/lib:/system/lib; " + command);
    }

    static byte[] read(InputStream in) throws IOException {
        try {
            ByteArrayOutputStream o = new ByteArrayOutputStream();
            byte[] b = new byte[65536];
            for (int n; (n = in.read(b)) > 0; ) o.write(b, 0, n);
            return o.toByteArray();
        } finally {
            in.close();
        }
    }

    static String tail(String s) {
        s = s.trim();
        return s.length() > 160 ? "…" + s.substring(s.length() - 160) : s;
    }
}
