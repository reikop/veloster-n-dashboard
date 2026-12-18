package com.veloster.navipatch;

import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import java.io.File;
import java.util.Properties;

/**
 * Whether the factory Bluetooth carries the dashboard's PAN patch: like the navigation patch, a system-app update in
 * /data/app with a marker entry (MARKER); the factory copy in /system/app is never touched.
 */
public final class BluetoothPatchStatus {
    public static final String PACKAGE = "com.android.bluetooth";
    public static final String FACTORY_APK = "/system/app/Bluetooth.apk", FACTORY_ODEX = "/system/app/Bluetooth.odex";
    public static final String MARKER = "vn-bt-patch.properties";
    /** The same states as NaviPatchStatus. */
    public static final int NO_BT = 0, NOT_PATCHED = 1, PATCHED = 2, OUTDATED = 3, OTHER_UPDATE = 4, FACTORY_CHANGED = 5;

    public final int state, version;
    public final String path;
    /** The running Bluetooth offers PAN (the dashboard's phone connection needs it). */
    public final boolean pan;

    private BluetoothPatchStatus(int state, int version, String path, boolean pan) {
        this.state = state; this.version = version; this.path = path; this.pan = pan;
    }

    public static boolean pan(Context c) {
        Intent action = new Intent("android.bluetooth.IBluetoothPan").setPackage(PACKAGE);
        return c.getPackageManager().resolveService(action, 0) != null;
    }

    public static BluetoothPatchStatus read(Context c) {
        boolean pan = pan(c);
        ApplicationInfo ai;
        try {
            ai = c.getPackageManager().getApplicationInfo(PACKAGE, 0);
        } catch (PackageManager.NameNotFoundException e) {
            return new BluetoothPatchStatus(NO_BT, 0, null, pan);
        }
        String path = ai.sourceDir;
        if (path == null || path.startsWith("/system/")) return new BluetoothPatchStatus(NOT_PATCHED, 0, path, pan);
        Properties p = NaviPatchStatus.marker(new File(path), MARKER);
        if (p == null) return new BluetoothPatchStatus(OTHER_UPDATE, 0, path, pan);
        int version = 0;
        try { version = Integer.parseInt(p.getProperty("version", "0")); } catch (NumberFormatException ignored) {}
        boolean same = p.getProperty("source_apk_sha256", "").equals(NaviPatchStatus.sha256(new File(FACTORY_APK)))
                && p.getProperty("source_code_sha256", "").equals(NaviPatchStatus.sha256(factoryCode()));
        return new BluetoothPatchStatus(!same ? FACTORY_CHANGED : version >= BluetoothPatcher.VERSION ? PATCHED : OUTDATED, version, path, pan);
    }

    /** The factory code: the odex next to the APK, or the APK itself when it carries its classes.dex. */
    static File factoryCode() {
        File odex = new File(FACTORY_ODEX);
        return odex.isFile() ? odex : new File(FACTORY_APK);
    }
}
