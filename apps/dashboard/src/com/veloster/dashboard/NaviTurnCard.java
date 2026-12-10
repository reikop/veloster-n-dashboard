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
import com.veloster.vehicle.NaviLanes;
import com.veloster.vehicle.NaviSafety;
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
    static final String ACTION_RAW = "com.veloster.navi.RAW";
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
    /** Lane guidance (sendClusterData 6127) and cameras / limits / warnings (types 1, 4, 40), drawn from the data. */
    private NaviLanes lanes;
    private long lanesAt, miniAt;
    private final NaviSafety safety = new NaviSafety();
    /** Warnings stay briefly after the last message. Lanes always show (lanesNow). */
    private static final long WARN_MS = 15 * 1000L;
    /** The lane count last drawn, to redraw when the road's count changes. */
    private int drawnLanes;

    private NaviTurnCard(Context c) {
        super(c);
        setVisibility(GONE);
    }

    /** The card on screen, for NaviOsd's camera duplicate check. */
    static NaviTurnCard current;

    static NaviTurnCard attach(Activity a) {
        FrameLayout parent = (FrameLayout) a.findViewById(android.R.id.content);
        NaviTurnCard v = new NaviTurnCard(a);
        current = v;
        OsdArt.init(a);
        parent.addView(v, new FrameLayout.LayoutParams(-2, -2, Gravity.BOTTOM | Gravity.RIGHT));
        return v;
    }

    void start() {
        if (receiver != null) return;
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent in) { take(in); }
        };
        IntentFilter filter = new IntentFilter(ACTION_CLUSTER);
        filter.addAction(ACTION_RAW);   // the ADAS horizon (patch v2): only recorded, for the code tables
        try { getContext().registerReceiver(receiver, filter); } catch (RuntimeException e) { receiver = null; }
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
        long t0 = SystemClock.elapsedRealtime();
        if (ACTION_RAW.equals(in.getAction())) {   // the ADAS horizon: the 앞길 page's road (RoadAhead)
            if ("A".equals(in.getStringExtra("src"))) com.veloster.vehicle.RoadAhead.shared().adas(in.getIntExtra("type", -1), in.getByteArrayExtra("data"), t0);
            NaviLanes l = neon() ? null : lanesNow();
            if (VehicleDash.naviTurn && !neon() && (l == null ? 0 : l.count) != drawnLanes) refresh();   // the road's lane count changed
            else if (VehicleDash.naviMini && getVisibility() == VISIBLE && t0 - miniAt > 500) { miniAt = t0; refresh(); }   // the mini card follows the road
            return;
        }
        if (!in.hasExtra("fn") && in.hasExtra("type"))
            com.veloster.vehicle.RoadAhead.shared().cluster(in.getIntExtra("type", -1), in.getIntArrayExtra("ints"), in.getByteArrayExtra("bytes"), t0);
        NaviTurn t = null;
        if (in.hasExtra("fn")) {
            if (in.getIntExtra("fn", 0) == 0x4e) t = NaviTurn.fromIl(in.getByteArrayExtra("data"));
            else return;
        } else if (in.hasExtra("type")) {
            int type = in.getIntExtra("type", -1);
            if (type == 0) t = NaviTurn.fromInts(in.getIntArrayExtra("ints"));
            else if (type == 6127) {
                lanes = NaviLanes.from(in.getByteArrayExtra("bytes"));
                lanesAt = SystemClock.elapsedRealtime();
                refresh();
                return;
            } else if (type == 1 || type == 4 || type == 40) {
                long now = SystemClock.elapsedRealtime();
                int[] w = in.getIntArrayExtra("ints");
                if (type == 1) safety.trap(w, now); else if (type == 4) safety.camera(w, now); else safety.road(w, now);
                refresh();
                return;
            } else if (type == 100) {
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
     * Every guidance message and the ADAS horizon, raw, for a connected PC (NaviTrace; never stored on the head unit):
     * what the engine actually sends while driving, for the next code table.
     */
    private void record(Intent in) {
        if (!NaviTrace.on()) return;
        try {
            StringBuilder b = new StringBuilder(new java.text.SimpleDateFormat("MM-dd HH:mm:ss.SSS", java.util.Locale.US).format(new java.util.Date()));
            if (ACTION_RAW.equals(in.getAction())) {   // ADAS (A), and the empty-in-this-build U / T paths
                b.append(" RAW ").append(in.getStringExtra("src")).append(" 0x").append(Integer.toHexString(in.getIntExtra("type", 0)));
                byte[] d = in.getByteArrayExtra("data");
                if (d != null) { b.append(' '); for (byte x : d) b.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16)); }
                int[] w = in.getIntArrayExtra("ints");
                if (w != null) b.append(" i=").append(java.util.Arrays.toString(w));
            } else if (in.hasExtra("fn")) {
                b.append(" IL 0x").append(Integer.toHexString(in.getIntExtra("fn", 0))).append(' ');
                byte[] d = in.getByteArrayExtra("data");
                if (d != null) for (byte x : d) b.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
            } else {
                b.append(" CD ").append(in.getIntExtra("type", -1)).append(' ').append(java.util.Arrays.toString(in.getIntArrayExtra("ints")));
                double[] dd = in.getDoubleArrayExtra("doubles");
                if (dd != null) b.append(" d=").append(java.util.Arrays.toString(dd));
                byte[] bb = in.getByteArrayExtra("bytes");   // 6127 lane guidance, 6130 road event, 6126, 102
                if (bb != null) {
                    b.append(" b=");
                    for (byte x : bb) b.append(Character.forDigit(x >> 4 & 15, 16)).append(Character.forDigit(x & 15, 16));
                }
                String n = in.getStringExtra("name");
                if (n != null) b.append(" name=").append(n);
            }
            NaviTrace.line(b.toString());
        } catch (Exception ignored) {
            // a record is a convenience
        }
    }

    /** 설정 → 내비: 안내 카드 (turn + lanes) and 제한속도·카메라 (the badge) are separate switches. */
    private boolean wanted() {
        if (VehicleDash.settingsOpen() || neon() && com.veloster.neondrive.NeonRenderer.panelShown) return false;
        return VehicleDash.naviTurn && (turnWanted() || lanesWanted()) || VehicleDash.naviSafety && safetyWanted();
    }

    private boolean turnWanted() {
        if (zeroSince > 0 && SystemClock.elapsedRealtime() - zeroSince > ZERO_HOLD_MS) return false;
        return turn != null && turn.active() && turn.code != dismissedCode && SystemClock.elapsedRealtime() - lastUpdate < STALE_MS;
    }

    /** Neon Drive keeps only its pace note (no lanes, limits or cameras there). */
    private static boolean neon() { return OsdArt.skinNow().kind == OsdSkin.PIXEL; }

    /** The lane row stays on screen (설정 → 내비 → 안내 카드), also after a tap and between junctions. */
    private boolean lanesWanted() {
        return !neon() && lanesNow() != null;
    }

    /**
     * The lanes to draw: the engine's lane guidance (6127, arrows and the lanes to take) until it clears it, else the
     * lane count of the road the car is on (ADAS horizon, patch v2) as plain lanes.
     */
    private NaviLanes lanesNow() {
        long now = SystemClock.elapsedRealtime();
        if (lanes != null && now - lanesAt < STALE_MS) return lanes;
        return NaviLanes.plain(com.veloster.vehicle.RoadAhead.shared().lanesHere(now));
    }

    /**
     * True while this dashboard already shows the camera the navigation is announcing: the card's badge (설정 → 내비
     * → 제한속도·카메라), or (Neon Drive shows none). NaviOsd then drops the OEM camera image OSD
     * (the engine draws camera and turn OSDs as the same kind of image, so it is matched by timing: camera data in the
     * last CAMERA_FRESH_MS, and no turn the card does not show).
     */
    boolean cameraShown() {
        return cameraAnnounced() && VehicleDash.naviSafety && safetyWanted();   // Neon Drive shows no camera
    }

    /**
     * An OEM image OSD now is most likely the camera announcement: camera data in the last CAMERA_FRESH_MS, and no
     * turn near that the card does not show (a turn OSD taken for a camera would be lost).
     */
    boolean cameraAnnounced() {
        long now = SystemClock.elapsedRealtime();
        if (!safety.cameraAhead() || now - Math.max(safety.trapAt, safety.camAt) > CAMERA_FRESH_MS) return false;
        return VehicleDash.naviTurn && !neon() || !turnWanted() || turnMetres() > TURN_NEAR_M;
    }

    /** The camera / limit data, for NaviOsd's camera banner. */
    NaviSafety safety() { return safety; }

    static final long CAMERA_FRESH_MS = 3000L;
    /** Neon Drive: the distance and arrow (pace note) only from this close to the turn. */
    static final int RALLY_NEAR_M = 300;
    static final int TURN_NEAR_M = 1000;

    private int turnMetres() {
        if (turn == null) return -1;
        switch (turn.unit) {
            case NaviTurn.KM: return turn.distanceInt * 1000 + turn.distanceDecimal * 100;
            case NaviTurn.MI: return Math.round((turn.distanceInt + turn.distanceDecimal / 10f) * 1609.3f);
            case NaviTurn.FT: return Math.round(turn.distanceInt * 0.3048f);
            default: return turn.distanceInt;
        }
    }

    /** A camera or a curve / merge warning on its own; the limit sign otherwise only next to guidance. */
    private boolean safetyWanted() {
        long now = SystemClock.elapsedRealtime();
        boolean recent = now - Math.max(safety.trapAt, safety.camAt) < WARN_MS;
        return !neon() && recent && (safety.cameraAhead() || safety.warning() != null);
    }

    private void refresh() {
        if (!wanted()) { setVisibility(GONE); art = null; drawnLanes = 0; return; }
        OsdSkin s = OsdArt.skinNow();
        View parent = (View) getParent();
        int width = parent != null && parent.getWidth() > 0 ? parent.getWidth() : 800;
        boolean rally = s.kind == OsdSkin.PIXEL;
        try {
            int room = rally ? width - 2 * MARGIN : width / 2 - 2 * MARGIN;
            if (rally) art = turnWanted() && VehicleDash.naviTurn && turnMetres() <= RALLY_NEAR_M ? OsdArt.turnRally(s, turn, room) : null;   // Neon Drive: the pace note only
            else {   // one card: road mini, turn, lanes, limit / camera / warning
                boolean showTurn = VehicleDash.naviTurn && turnWanted(), showLanes = VehicleDash.naviTurn && lanesWanted();
                NaviLanes laneRow = showLanes ? lanesNow() : null;
                drawnLanes = laneRow == null ? 0 : laneRow.count;
                boolean guiding = showTurn || showLanes;
                boolean showSafety = VehicleDash.naviSafety && (safetyWanted() || guiding && safety.shownLimit() > 0);
                String warn = VehicleDash.naviSafety && safetyWanted() && safety.warning() != null ? com.veloster.i18n.UiText.t(safety.warning()) : null;
                art = OsdArt.guide(s, showTurn ? turn : null, showTurn ? name : null, laneRow, showSafety ? safety : null, warn,
                        guiding && VehicleDash.naviMini ? com.veloster.vehicle.RoadAhead.shared() : null, SystemClock.elapsedRealtime(), Math.max(380, room));
            }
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
            if (turn != null || lanes != null || safety.trapAt > 0 || safety.camAt > 0 || drawnLanes > 0 || lanesNow() != null) {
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
