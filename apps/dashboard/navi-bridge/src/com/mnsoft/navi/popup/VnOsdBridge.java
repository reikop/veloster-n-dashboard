package com.mnsoft.navi.popup;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import com.mnsoft.navi.NativeCall;
import com.mnsoft.navi.NaviDeviceManager;
import com.mnsoft.navi.util.MessageQueueVRmsg;

/**
 * Hands every navigation OSD (the banner the navigation shows over any screen: speed cameras, guidance, warnings)
 * to the N dashboard app first.
 *
 * An ordered broadcast goes only to com.veloster.dashboard. The dashboard answers RESULT_HANDLED while it is on
 * screen and shows the OSD itself; otherwise (not installed, not running, in the background) nobody answers and the
 * final receiver runs the original OEM OSD code unchanged, on the navigation's main thread.
 *
 * The dashboard asks for the latest cluster guidance with ACTION_CLUSTER_REQUEST when it comes on screen.
 *
 * A tap on the dashboard's copy of an image OSD comes back as ACTION_USER_CLOSE and is passed to the engine the way
 * the OEM OSD reports a touch close (VIT_NOTI_NAVI_GUIDANCE_OSD_USER_CLOSE), so the engine stops that guidance OSD.
 *
 * Only the latest request of each channel falls back: a newer image/text request or a hide drops the older
 * pending fallback, so a late fallback never brings back an OSD that was already replaced or hidden.
 */
public final class VnOsdBridge {
    public static final String PACKAGE = "com.veloster.dashboard";
    public static final String ACTION_SHOW = "com.veloster.navi.OSD";
    public static final String ACTION_HIDE = "com.veloster.navi.OSD_HIDE";
    public static final String ACTION_USER_CLOSE = "com.veloster.navi.OSD_USER_CLOSE";
    /** The engine's instrument-cluster guidance messages, raw (NaviClusterParser.mainParserToIL): 0x4B speed trap,
     *  0x4C / 0x4D sub info, 0x4E turn-by-turn (type, side streets, direction x7.5 deg, distance, unit, bar graph),
     *  0x4F camera distance. Sent on change only; the cluster still gets every message. */
    public static final String ACTION_CLUSTER = "com.veloster.navi.CLUSTER";
    private static final byte[][] lastCluster = new byte[8][];
    /** The engine's other cluster path (NaviClusterManager.sendClusterData): type 0 TBT, 1 speed trap, 2 / 3 sub info,
     *  4 camera distance, 100 turn point name, 101 destination name; values as int / double / String / byte arrays. */
    private static final java.util.HashMap<Integer, Integer> lastData = new java.util.HashMap<Integer, Integer>();
    /** The dashboard asks for the latest guidance when it comes on screen (values that do not change are not resent). */
    public static final String ACTION_CLUSTER_REQUEST = "com.veloster.navi.CLUSTER_REQUEST";
    /** The latest broadcast of each cluster message, by path and type, for ACTION_CLUSTER_REQUEST. */
    private static final java.util.LinkedHashMap<String, Intent> latest = new java.util.LinkedHashMap<String, Intent>();
    /** IntentActionType.VIT_NOTI_NAVI_GUIDANCE_OSD_USER_CLOSE, what NaviPopupManager$1 sends on a touch close. */
    static final int VIT_NOTI_NAVI_GUIDANCE_OSD_USER_CLOSE = 0x1395;
    public static final int RESULT_HANDLED = 1;
    /** Which OEM method the request came from (also selects the fallback). */
    public static final int FROM_POPUP_MANAGER = 0, FROM_NATIVE_IMAGE = 1, FROM_NATIVE_TEXT = 2;
    /** requestShowOSDPopup type 1 is a PNG made by the navigation engine; any other type is text. */
    public static final int TYPE_IMAGE = 1;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static int imageSeq, textSeq;
    private static boolean listening;

    private VnOsdBridge() {}

    /** NaviPopupManager.requestShowOSDPopup(type, timeout, priority, text, image). */
    public static void popup(int type, int timeout, int priority, String text, byte[] image) {
        if (!offer(FROM_POPUP_MANAGER, type, timeout, priority, text, image))
            NaviPopupManager.vnOrigRequestShowOSDPopup(type, timeout, priority, text, image);
    }

    /** NativeCall.showOSDView(image): the engine's PNG, 3 s. */
    public static void nativeImage(byte[] image) {
        if (!offer(FROM_NATIVE_IMAGE, TYPE_IMAGE, 0, 0, null, image)) NativeCall.vnOrigShowOSDView(image);
    }

    /** NativeCall.showOsd(text, timeout). */
    public static void nativeText(String text, int timeout) {
        if (!offer(FROM_NATIVE_TEXT, 0, timeout, 0, text, null)) NativeCall.vnOrigShowOsd(text, timeout);
    }

    /** Any OEM hide: the dashboard drops its copy, pending fallbacks are cancelled. The OEM hide still runs. */
    public static void hide() {
        synchronized (VnOsdBridge.class) { imageSeq++; textSeq++; }
        try {
            Context c = NaviDeviceManager.getContext();
            if (c == null) return;
            Intent i = new Intent(ACTION_HIDE);
            i.setPackage(PACKAGE);
            i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
            c.sendBroadcast(i);
        } catch (Throwable ignored) {
        }
    }

    /** NaviClusterParser.mainParserToIL(data, fn), before the OEM parser: to the dashboard and the log. */
    public static void cluster(byte[] data, int fn) {
        try {
            if (data == null || fn < 0x4b || fn > 0x4f) return;
            synchronized (VnOsdBridge.class) {
                byte[] last = lastCluster[fn - 0x4b];
                if (last != null && java.util.Arrays.equals(last, data)) return;
                lastCluster[fn - 0x4b] = data.clone();
            }
            StringBuilder hex = new StringBuilder();
            for (byte b : data) hex.append(Character.forDigit((b >> 4) & 15, 16)).append(Character.forDigit(b & 15, 16));
            Log.i("VnOsdBridge", "IL 0x" + Integer.toHexString(fn) + " " + hex);
            Context c = NaviDeviceManager.getContext();
            if (c == null) return;
            listen(c);
            Intent i = new Intent(ACTION_CLUSTER);
            i.setPackage(PACKAGE);
            i.putExtra("fn", fn);
            i.putExtra("data", data);
            synchronized (VnOsdBridge.class) { latest.put("fn" + fn, i); }
            c.sendBroadcast(i);
        } catch (Throwable ignored) {
            // never in the way of the cluster message
        }
    }

    /** NaviClusterManager.sendClusterData(type, ints, doubles, strings, bytes), before the OEM code. */
    public static void clusterData(int type, int[] ints, double[] doubles, String[] strings, byte[] bytes) {
        try {
            int h = type;
            h = h * 31 + java.util.Arrays.hashCode(ints);
            h = h * 31 + java.util.Arrays.hashCode(doubles);
            h = h * 31 + java.util.Arrays.hashCode(strings);
            h = h * 31 + java.util.Arrays.hashCode(bytes);
            synchronized (VnOsdBridge.class) {
                Integer last = lastData.get(type);
                if (last != null && last == h) return;
                lastData.put(type, h);
            }
            Log.i("VnOsdBridge", "CD " + type + " i=" + java.util.Arrays.toString(ints) + " d=" + java.util.Arrays.toString(doubles)
                    + " s=" + (strings == null ? 0 : strings.length) + " b=" + (bytes == null ? 0 : bytes.length));
            Context c = NaviDeviceManager.getContext();
            if (c == null) return;
            listen(c);
            Intent i = new Intent(ACTION_CLUSTER);
            i.setPackage(PACKAGE);
            i.putExtra("type", type);
            if (ints != null) i.putExtra("ints", ints);
            if (doubles != null) i.putExtra("doubles", doubles);
            if (strings != null) i.putExtra("strings", strings);
            if (bytes != null) i.putExtra("bytes", bytes);
            if ((type == 100 || type == 101) && strings != null && strings.length > 0 && strings[0] != null) {
                // the turn point / destination name the way the OEM code builds it for the cluster
                i.putExtra("name", new String(strings[0].getBytes("UTF-16"), "UnicodeLittle"));
            }
            synchronized (VnOsdBridge.class) { latest.put("type" + type, i); }
            c.sendBroadcast(i);
        } catch (Throwable ignored) {
            // never in the way of the cluster message
        }
    }

    /** The ADAS horizon the engine hands to the cluster, raw (patch v2): Neon Drive's lane count and the drive log. Extras: src
     *  (A sendClusterADASParser, U sendClusterADASUnited, T sendClusterADAS20), type, and data (byte[]) or ints /
     *  doubles / strings. Sent every time (the monitor counts repeats); the factory code runs after it unchanged.
     *  Lane guidance is not here: the engine sends it through sendClusterData type 6127 (bytes), already copied. */
    public static final String ACTION_RAW = "com.veloster.navi.RAW";
    private static final java.util.HashSet<String> rawSeen = new java.util.HashSet<String>();

    /** NativeCall.sendClusterADASParser(data, type): the ADAS horizon (0x6A..0x6F, 0x7A, 0x7B, 0x7C, 0x99, 0x9E). */
    public static void rawAdas(byte[] data, int type) { rawOut("A", type, data, null, null, null); }

    /** NativeCall.sendClusterADASUnited(type, ints, doubles, strings, bytes): an empty method in this build. */
    public static void adasUnited(int type, int[] ints, double[] doubles, String[] strings, byte[] bytes) {
        rawOut("U", type, bytes, ints, doubles, strings);
    }

    /** NativeCall.sendClusterADAS20(type, ints, doubles, strings): only logged by this build. */
    public static void adas20(int type, int[] ints, double[] doubles, String[] strings) {
        rawOut("T", type, null, ints, doubles, strings);
    }

    static void rawOut(String src, int type, byte[] data, int[] ints, double[] doubles, String[] strings) {
        try {
            String key = src + type;
            boolean first;
            synchronized (VnOsdBridge.class) { first = rawSeen.add(key); }
            if (first) Log.i("VnOsdBridge", "RAW " + src + " 0x" + Integer.toHexString(type) + " first, " + (data == null ? 0 : data.length) + " bytes");
            Context c = NaviDeviceManager.getContext();
            if (c == null) return;
            listen(c);
            Intent i = new Intent(ACTION_RAW);
            i.setPackage(PACKAGE);
            i.putExtra("src", src);
            i.putExtra("type", type);
            i.putExtra("at", System.currentTimeMillis());
            if (data != null) i.putExtra("data", data.clone());
            if (ints != null) i.putExtra("ints", ints.clone());
            if (doubles != null) i.putExtra("doubles", doubles.clone());
            if (strings != null) i.putExtra("strings", strings.clone());
            synchronized (VnOsdBridge.class) { latest.put("raw" + key, i); }
            c.sendBroadcast(i);
        } catch (Throwable ignored) {
            // never in the way of the cluster message
        }
    }

    /** OEM timeout code to milliseconds, as the OEM code maps it (0 = until hidden). Images always stay 3 s. */
    public static int durationMs(int type, int timeout) {
        if (type == TYPE_IMAGE) return 3000;
        switch (timeout) {
            case 0: return 3000;
            case 1: return 5000;
            case 2: return 10000;
            default: return 0;
        }
    }

    /** True when the request is on its way to the dashboard; the original then runs only if nobody handles it. */
    static boolean offer(final int from, final int type, final int timeout, final int priority, final String text,
                         final byte[] image) {
        final boolean isImage = type == TYPE_IMAGE;
        if (isImage && image == null) return false;   // the OEM code logs and ignores it
        final Context c;
        try {
            c = NaviDeviceManager.getContext();
        } catch (Throwable t) {
            return false;
        }
        if (c == null) return false;
        listen(c);
        final int seq;
        synchronized (VnOsdBridge.class) { seq = isImage ? ++imageSeq : ++textSeq; }
        Intent i = new Intent(ACTION_SHOW);
        i.setPackage(PACKAGE);
        i.addFlags(Intent.FLAG_RECEIVER_FOREGROUND);
        i.putExtra("kind", isImage ? "image" : "text");
        i.putExtra("type", type);
        i.putExtra("timeout", timeout);
        i.putExtra("priority", priority);
        i.putExtra("durationMs", durationMs(type, timeout));
        i.putExtra("from", from);
        if (text != null) i.putExtra("text", text);
        if (isImage) i.putExtra("image", image);
        BroadcastReceiver fallback = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (getResultCode() == RESULT_HANDLED) return;
                synchronized (VnOsdBridge.class) {
                    if (seq != (isImage ? imageSeq : textSeq)) return;   // replaced or hidden meanwhile
                }
                original(from, type, timeout, priority, text, image);
            }
        };
        try {
            c.sendOrderedBroadcast(i, null, fallback, MAIN, 0, null, null);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Once: the dashboard's "user closed the image OSD", as the OEM OSD's touch close. */
    static void listen(Context c) {
        synchronized (VnOsdBridge.class) {
            if (listening) return;
            listening = true;
        }
        try {
            android.content.IntentFilter filter = new android.content.IntentFilter(ACTION_USER_CLOSE);
            filter.addAction(ACTION_CLUSTER_REQUEST);
            c.getApplicationContext().registerReceiver(new BroadcastReceiver() {
                @Override public void onReceive(Context context, Intent intent) {
                    try {
                        if (ACTION_CLUSTER_REQUEST.equals(intent.getAction())) {
                            Intent[] again;
                            synchronized (VnOsdBridge.class) { again = latest.values().toArray(new Intent[0]); }
                            for (Intent i : again) context.sendBroadcast(i);
                            return;
                        }
                        MessageQueueVRmsg.MessageQueueVROffer(VIT_NOTI_NAVI_GUIDANCE_OSD_USER_CLOSE, 0, 0, 0, null);
                    } catch (Throwable ignored) {
                    }
                }
            }, filter, null, MAIN);
        } catch (Throwable t) {
            synchronized (VnOsdBridge.class) { listening = false; }
        }
    }

    static void original(int from, int type, int timeout, int priority, String text, byte[] image) {
        try {
            if (from == FROM_NATIVE_IMAGE) NativeCall.vnOrigShowOSDView(image);
            else if (from == FROM_NATIVE_TEXT) NativeCall.vnOrigShowOsd(text, timeout);
            else NaviPopupManager.vnOrigRequestShowOSDPopup(type, timeout, priority, text, image);
        } catch (Throwable ignored) {
            // the OEM methods catch their own errors; nothing may escape into the main looper
        }
    }
}
