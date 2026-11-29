package com.veloster.navipatch;

import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.util.Properties;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/**
 * Whether the factory navigation carries the dashboard's OSD patch: the patch installs as a system-app update in
 * /data/app with a marker entry (MARKER) naming its version and the factory files it was made from; the factory copy
 * in /system/app is never touched.
 */
public final class NaviPatchStatus {
    public static final String PACKAGE = "com.mnsoft.navi";
    public static final String FACTORY_APK = "/system/app/HKMC_Navi_ExSL.apk", FACTORY_ODEX = "/system/app/HKMC_Navi_ExSL.odex";
    public static final String MARKER = "vn-navi-patch.properties";
    /** No factory navigation; the factory copy runs; ours, current; ours but older or made from other factory files;
     *  some other update. */
    public static final int NO_NAVI = 0, NOT_PATCHED = 1, PATCHED = 2, OUTDATED = 3, OTHER_UPDATE = 4;

    public final int state, version;
    /** The navigation's APK in use (sourceDir). */
    public final String path;

    private NaviPatchStatus(int state, int version, String path) { this.state = state; this.version = version; this.path = path; }

    public static NaviPatchStatus read(Context c) {
        ApplicationInfo ai;
        try {
            ai = c.getPackageManager().getApplicationInfo(PACKAGE, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return new NaviPatchStatus(NO_NAVI, 0, null);
        }
        String path = ai.sourceDir;
        if (path == null || path.startsWith("/system/")) return new NaviPatchStatus(NOT_PATCHED, 0, path);
        Properties p = marker(new File(path));
        if (p == null) return new NaviPatchStatus(OTHER_UPDATE, 0, path);
        int version = 0;
        try { version = Integer.parseInt(p.getProperty("version", "0")); } catch (NumberFormatException ignored) {}
        String odex = p.getProperty("source_odex_sha256", "");
        boolean sameFactory = odex.equals(sha256(new File(FACTORY_ODEX)));
        return new NaviPatchStatus(version >= NaviPatcher.VERSION && sameFactory ? PATCHED : OUTDATED, version, path);
    }

    static Properties marker(File apk) {
        ZipFile z = null;
        try {
            z = new ZipFile(apk);
            ZipEntry e = z.getEntry(MARKER);
            if (e == null) return null;
            Properties p = new Properties();
            InputStream in = z.getInputStream(e);
            try { p.load(in); } finally { in.close(); }
            return p;
        } catch (IOException e) {
            return null;
        } finally {
            if (z != null) try { z.close(); } catch (IOException ignored) {}
        }
    }

    static String sha256(File f) {
        try {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            InputStream in = new FileInputStream(f);
            try {
                byte[] b = new byte[65536];
                for (int n; (n = in.read(b)) > 0; ) d.update(b, 0, n);
            } finally {
                in.close();
            }
            StringBuilder s = new StringBuilder();
            for (byte x : d.digest()) s.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
            return s.toString();
        } catch (Exception e) {
            return "";
        }
    }
}
