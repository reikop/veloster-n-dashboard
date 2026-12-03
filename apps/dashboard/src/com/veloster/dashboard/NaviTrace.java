package com.veloster.dashboard;

import android.util.Base64;
import android.util.Log;

/**
 * What the navigation sends, for a connected PC only: nothing is stored on the head unit. The PC turns it on
 * (adb shell setprop log.tag.VnNavi DEBUG) and reads it live (adb logcat -s VnNavi:D); the property is gone after a
 * reboot, so it is off on every start.
 */
final class NaviTrace {
    static final String TAG = "VnNavi";
    private static final int CHUNK = 3000;   // a logcat line holds about 4000 bytes
    private static boolean sending;

    static boolean on() { return Log.isLoggable(TAG, Log.DEBUG); }

    static void line(String s) { if (on()) Log.d(TAG, s); }

    /** An image as "PNG name part/parts base64", slowly enough for logcat's small buffer; one at a time. */
    static void png(final String name, final byte[] png) {
        if (png == null || !on()) return;
        synchronized (NaviTrace.class) { if (sending) return; sending = true; }
        new Thread("navi-trace") { @Override public void run() {
            try {
                String b = Base64.encodeToString(png, Base64.NO_WRAP);
                int parts = (b.length() + CHUNK - 1) / CHUNK;
                for (int i = 0; i < parts && on(); i++) {
                    Log.d(TAG, "PNG " + name + " " + (i + 1) + "/" + parts + " " + b.substring(i * CHUNK, Math.min(b.length(), (i + 1) * CHUNK)));
                    Thread.sleep(30);
                }
            } catch (InterruptedException ignored) {
            } finally {
                synchronized (NaviTrace.class) { sending = false; }
            }
        } }.start();
    }
}
