package com.veloster.dashboard;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.veloster.vehicle.NaviTurn;
import com.veloster.vehicle.OsdArt;
import com.veloster.vehicle.OsdSkin;
import com.veloster.vehicle.VehicleDash;

/**
 * The navigation's next turn (arrow, distance, turn point name) as a small card in the dashboard's bottom-right
 * corner while route guidance runs, in the look of the page on screen (OsdSkin); on Neon Drive a rally game pace note
 * at the top centre instead. 설정 → 내비 → 회전 안내 turns it off.
 *
 * Needs the patched OEM navigation (VnOsdBridge), which copies the guidance it sends to the instrument cluster to
 * this app (com.veloster.navi.CLUSTER: the 0x4E message, or sendClusterData type 0 / 100). Without it nothing comes
 * and the card never shows. A tap hides the card until the next turn.
 */
final class NaviTurnCard extends View {
    static final String ACTION_CLUSTER = "com.veloster.navi.CLUSTER";
    /** Asks the patched navigation to send its latest guidance again (it sends values only when they change). */
    static final String ACTION_CLUSTER_REQUEST = "com.veloster.navi.CLUSTER_REQUEST";
    private static final int MARGIN = 8;
    /** Neon Drive: the pace note sits right under the OSD banner (RALLY_GAP below it), or where it would be under a
     *  one-line banner when none is up. */
    private static final int RALLY_TOP = 96, RALLY_GAP = 2;
    private View osd;
    private boolean rallyNow;
    /** No guidance message for this long (stopped at a light is fine): the card goes. */
    private static final long STALE_MS = 10 * 60 * 1000L;

    private NaviTurn turn;
    private String name;
    private int dismissedCode = -1;
    private long lastUpdate;
    /** When the distance reached 0 (the turn is here or passed): the card goes after ZERO_HOLD_MS, since the navigation
     *  may send nothing more until the next turn (car test 11/29: "0 m" stayed on every page). */
    private long zeroSince;
    private static final long ZERO_HOLD_MS = 3000;
    private Bitmap art;
    /** 설정 → 내비 → 투명도, applied when the banner is drawn. */
    private final android.graphics.Paint fade = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
    private int drawnAlpha = 255;
    private int artKey;
    private BroadcastReceiver receiver;

    private NaviTurnCard(Context c) {
        super(c);
        setVisibility(GONE);
    }

    static NaviTurnCard attach(Activity a) {
        FrameLayout parent = (FrameLayout) a.findViewById(android.R.id.content);
        NaviTurnCard v = new NaviTurnCard(a);
        OsdArt.init(a);
        parent.addView(v, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.RIGHT));
        return v;
    }

    void start() {
        if (receiver != null) return;
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent in) { take(in); }
        };
        try { getContext().registerReceiver(receiver, new IntentFilter(ACTION_CLUSTER)); } catch (RuntimeException e) { receiver = null; }
        try {
            Intent ask = new Intent(ACTION_CLUSTER_REQUEST);
            ask.setPackage(NaviOsd.NAVI_PACKAGE);
            getContext().sendBroadcast(ask);
        } catch (RuntimeException ignored) {}
        removeCallbacks(watch);
        post(watch);
    }

    void stop() {
        if (receiver != null) {
            try { getContext().unregisterReceiver(receiver); } catch (RuntimeException ignored) {}
            receiver = null;
        }
        removeCallbacks(watch);
        setVisibility(GONE);   // the last turn stays known for the next visit
    }

    /** One guidance message from the navigation. */
    void take(Intent in) {
        record(in);
        NaviTurn t = null;
        if (in.hasExtra("fn")) {
            if (in.getIntExtra("fn", 0) == 0x4e) t = NaviTurn.fromIl(in.getByteArrayExtra("data"));
            else return;
        } else if (in.hasExtra("type")) {
            int type = in.getIntExtra("type", -1);
            if (type == 0) t = NaviTurn.fromInts(in.getIntArrayExtra("ints"));
            else if (type == 100) {
                String n = in.getStringExtra("name");
                name = n == null || n.trim().length() == 0 ? null : n.trim();
                lastUpdate = SystemClock.elapsedRealtime();
                refresh();
                return;
            } else return;
        }
        if (t == null) return;
        if (turn == null || t.code != turn.code) {
            dismissedCode = -1;   // a new turn shows again after a tap
            if (turn != null && t.code != turn.code) name = null;   // the name comes with its turn
        }
        turn = t;
        lastUpdate = SystemClock.elapsedRealtime();
        boolean zero = t.distanceInt == 0 && (t.distanceDecimal == 0 || t.distanceDecimal == 15);
        if (!zero) zeroSince = 0;
        else if (zeroSince == 0) zeroSince = lastUpdate;
        refresh();
    }

    /**
     * Every guidance message, raw, to vndashboard/navi-cluster.log on the head unit's storage (512 KB, then .1): what the
     * engine actually sends while driving (turn codes such as merges are not all known), for the next code table.
     * Turn point names are places; the file never leaves the car.
     */
    private void record(Intent in) {
        try {
            java.io.File dir = new java.io.File(android.os.Environment.getExternalStorageDirectory(), "vndashboard");
            if (!dir.isDirectory() && !dir.mkdirs()) return;
            java.io.File f = new java.io.File(dir, "navi-cluster.log");
            if (f.length() > 512 * 1024) f.renameTo(new java.io.File(dir, "navi-cluster.log.1"));
            StringBuilder b = new StringBuilder(new java.text.SimpleDateFormat("MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date()));
            if (in.hasExtra("fn")) {
                b.append(" IL 0x").append(Integer.toHexString(in.getIntExtra("fn", 0))).append(' ');
                byte[] d = in.getByteArrayExtra("data");
                if (d != null) for (byte x : d) b.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
            } else {
                b.append(" CD ").append(in.getIntExtra("type", -1)).append(' ').append(java.util.Arrays.toString(in.getIntArrayExtra("ints")));
                double[] dd = in.getDoubleArrayExtra("doubles");
                if (dd != null) b.append(" d=").append(java.util.Arrays.toString(dd));
                String n = in.getStringExtra("name");
                if (n != null) b.append(" name=").append(n);
            }
            b.append('\n');
            java.io.FileOutputStream o = new java.io.FileOutputStream(f, true);
            try { o.write(b.toString().getBytes("UTF-8")); } finally { o.close(); }
        } catch (Exception ignored) {
            // a record is a convenience
        }
    }

    private boolean wanted() {
        if (zeroSince > 0 && SystemClock.elapsedRealtime() - zeroSince > ZERO_HOLD_MS) return false;
        return VehicleDash.naviTurn && !VehicleDash.settingsOpen() && turn != null && turn.active() && turn.code != dismissedCode
                && SystemClock.elapsedRealtime() - lastUpdate < STALE_MS;
    }

    private void refresh() {
        if (!wanted()) { setVisibility(GONE); art = null; return; }
        OsdSkin s = OsdArt.skinNow();
        View parent = (View) getParent();
        int width = parent != null && parent.getWidth() > 0 ? parent.getWidth() : 800;
        boolean rally = s.kind == OsdSkin.PIXEL;
        try {
            art = rally ? OsdArt.turnRally(s, turn, width - 2 * MARGIN) : OsdArt.turn(s, turn, name, width / 2 - 2 * MARGIN);
        } catch (RuntimeException | OutOfMemoryError e) {
            art = null;
        }
        place(rally);
        artKey = s.key();
        setVisibility(art == null ? GONE : VISIBLE);
        requestLayout();
        invalidate();
    }

    /** Neon Drive: follow the OSD banner as it comes, changes size and goes. */
    void follow(View banner) {
        osd = banner;
        banner.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (rallyNow) post(new Runnable() { public void run() { place(true); } });
            }
        });
    }

    /** Bottom right, or the top centre for Neon Drive's pace note. */
    private void place(boolean rally) {
        ViewGroup.LayoutParams l = getLayoutParams();
        if (!(l instanceof FrameLayout.LayoutParams)) return;
        FrameLayout.LayoutParams f = (FrameLayout.LayoutParams) l;
        rallyNow = rally;
        int below = osd != null && osd.getVisibility() == VISIBLE && osd.getHeight() > 0 ? osd.getBottom() - 8 + RALLY_GAP : RALLY_TOP;
        int gravity = rally ? Gravity.TOP | Gravity.CENTER_HORIZONTAL : Gravity.BOTTOM | Gravity.RIGHT, top = rally ? Math.max(0, below - MARGIN) : 0;
        if (f.gravity == gravity && f.topMargin == top) return;
        f.gravity = gravity;
        f.topMargin = top;
        setLayoutParams(f);
    }

    /** A page change redraws the card in the new look; it stays above full-screen pages; a stale turn goes. */
    private final Runnable watch = new Runnable() {
        public void run() {
            if (turn != null) {
                if (rallyNow && getVisibility() == VISIBLE) place(true);   // the banner went (no layout call for GONE)
                if (!wanted()) { if (getVisibility() == VISIBLE) refresh(); }
                else if (art == null || OsdArt.skinNow().key() != artKey) refresh();
                else if (drawnAlpha != VehicleDash.naviAlphaValue()) invalidate();
                ViewGroup parent = (ViewGroup) getParent();
                if (getVisibility() == VISIBLE && parent != null && parent.getChildAt(parent.getChildCount() - 1) != NaviTurnCard.this) bringToFront();
            }
            postDelayed(this, rallyNow ? 150 : 400);
        }
    };

    @Override protected void onMeasure(int ws, int hs) {
        Bitmap a = art;
        setMeasuredDimension(a == null ? 0 : a.getWidth() + 2 * MARGIN, a == null ? 0 : a.getHeight() + 2 * MARGIN);
    }

    @Override protected void onDraw(Canvas c) {
        Bitmap a = art;
        if (a != null) { fade.setAlpha(drawnAlpha = VehicleDash.naviAlphaValue()); c.drawBitmap(a, MARGIN, MARGIN, fade); }
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (art == null) return false;
        if (e.getAction() == MotionEvent.ACTION_UP && turn != null) {
            dismissedCode = turn.code;
            refresh();
        }
        return true;
    }
}
