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
import android.view.ViewConfiguration;
import com.veloster.i18n.UiText;
import com.veloster.vehicle.DashboardPage;
import com.veloster.vehicle.GuideLayout;
import com.veloster.vehicle.RoadAhead;
import android.widget.FrameLayout;
import com.veloster.vehicle.NaviLanes;
import com.veloster.vehicle.NaviSafety;
import com.veloster.vehicle.NaviTurn;
import com.veloster.vehicle.NaviTrip;
import com.veloster.vehicle.OsdArt;
import com.veloster.vehicle.OsdSkin;
import com.veloster.vehicle.VehicleDash;

/**
 * A guidance card that can be moved independently on each dashboard page. Neon Drive keeps its rally pace note
 * at the top centre instead. 설정 → 내비 → 회전 안내 turns it off.
 *
 * Needs the patched OEM navigation (VnOsdBridge), which copies the guidance it sends to the instrument cluster to
 * this app (com.veloster.navi.CLUSTER: 0x4D / 0x4E, or sendClusterData types 0 / 2 / 100). Without it nothing comes
 * and the card never shows. A tap hides the turn while keeping lane and safety information.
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
    private int page = -1, screenW, screenH, anchor = -1;
    private GuideLayout.Bounds bounds;
    private float downX, downY;
    private int startLeft, startTop;
    private boolean touching, dragging, dfFull;
    private final int slop;
    private final android.content.SharedPreferences prefs;
    /** No guidance message for this long (stopped at a light is fine): the card goes. */
    private static final long STALE_MS = 10 * 60 * 1000L;

    private final NaviTurn.Filter distances = new NaviTurn.Filter();
    private NaviTurn turn;
    private NaviTrip trip;
    private long tripAt;
    private boolean drewTrip;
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
    private String artLanguage;
    private BroadcastReceiver receiver;
    /** Lane guidance (sendClusterData 6127) and cameras / limits / warnings (types 1, 4, 40), drawn from the data. */
    private NaviLanes lanes;
    private long lanesAt, miniAt;
    private final NaviSafety safety = new NaviSafety();
    /** Warnings stay briefly after the last message. Lanes always show (lanesNow). */
    private static final long WARN_MS = 15 * 1000L;
    /** The lane count last drawn, to redraw when the road's count changes. */
    private int drawnLanes;
    private boolean drewTurn, drewAlert, drewMap;
    private final NaviSafety roadLimit = new NaviSafety();

    private NaviTurnCard(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        prefs = c.getSharedPreferences("pit_vehicle_ui", 0);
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
        VehicleDash.dfGuideInsets(0, 0);
        touching = dragging = false;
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
            else if (VehicleDash.naviMini && !neon() && getVisibility() == VISIBLE && t0 - miniAt > 500) { miniAt = t0; refresh(); }   // the mini card follows the road
            return;
        }
        NaviTurn t = null;
        if (in.hasExtra("fn")) {
            int fn = in.getIntExtra("fn", 0);
            if (fn == 0x4d) {
                updateTrip(NaviTrip.fromIl(in.getByteArrayExtra("data")), t0);
                return;
            }
            if (fn == 0x4e) t = NaviTurn.fromIl(in.getByteArrayExtra("data"));
            else return;
        } else if (in.hasExtra("type")) {
            int type = in.getIntExtra("type", -1);
            // Turn distance is updated once below, after filtering, for both cluster formats.
            if (type == 6127 || type == 1 || type == 4 || type == 40)
                RoadAhead.shared().cluster(type, in.getIntArrayExtra("ints"), in.getByteArrayExtra("bytes"), t0);
            if (type == 0) t = NaviTurn.fromInts(in.getIntArrayExtra("ints"));
            else if (type == 2) {
                updateTrip(NaviTrip.fromInts(in.getIntArrayExtra("ints")), t0);
                return;
            } else if (type == 6127) {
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
        if (t != null) updateTurn(distances.update(t, t0), t0);
    }

    private void updateTrip(NaviTrip next, long now) {
        trip = next;
        tripAt = now;
        refresh();
    }

    private void updateTurn(NaviTurn t, long now) {
        RoadAhead.shared().turn(t, now);
        if (t.code == NaviTurn.CODE_OFF || t.code == 0) trip = null;
        if (!t.sameManeuver(turn)) {
            dismissedCode = -1;   // direction-drawn turns share code 13
            zeroSince = 0;
            if (turn != null) name = null;
        }
        turn = t;
        lastUpdate = now;
        boolean zero = t.metres() == 0;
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
        if (VehicleDash.settingsOpen()) return false;
        if (neon()) return !com.veloster.neondrive.NeonRenderer.panelShown && VehicleDash.naviTurn
                && turnWanted() && turnMetres() <= RALLY_NEAR_M;
        return VehicleDash.naviTurn && (turnWanted() || lanesWanted() || tripWanted()) || VehicleDash.naviSafety && safetyWanted();
    }

    private boolean tripWanted() {
        if (trip == null || SystemClock.elapsedRealtime() - tripAt >= STALE_MS) return false;
        // Keep the destination row between maneuvers. A dismissed turn stays dismissed.
        return turn == null || turn.code == NaviTurn.CODE_HEADING || turn.code == NaviTurn.CODE_HEADING_2 || turnWanted();
    }

    private boolean turnWanted() {
        if (zeroSince > 0 && SystemClock.elapsedRealtime() - zeroSince > ZERO_HOLD_MS) return false;
        return turn != null && turn.active() && turn.code != dismissedCode && SystemClock.elapsedRealtime() - lastUpdate < STALE_MS;
    }

    /** Neon Drive keeps only its pace note (no lanes, limits or cameras there). */
    private static boolean neon() { return VehicleDash.shownPage() == DashboardPage.NEON; }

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
        return getVisibility() == VISIBLE && cameraAnnounced() && VehicleDash.naviSafety && safetyWanted();   // Neon Drive shows no camera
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
        return turn == null ? -1 : turn.metres();
    }

    /** A camera or a curve / merge warning on its own; the limit sign otherwise only next to guidance. */
    private boolean safetyWanted() {
        long now = SystemClock.elapsedRealtime();
        boolean recent = now - Math.max(safety.trapAt, safety.camAt) < WARN_MS;
        return !neon() && recent && (safety.cameraAhead() || safety.warning() != null);
    }

    private boolean hasMap() {
        RoadAhead road = RoadAhead.shared();
        return VehicleDash.naviMini && road.hasRoad(SystemClock.elapsedRealtime());
    }

    private void refresh() {
        if (!wanted()) {
            VehicleDash.dfGuideInsets(0, 0);
            setVisibility(GONE);
            art = null;
            drawnLanes = 0;
            touching = dragging = false;
            return;
        }
        OsdSkin s = OsdArt.skinNow();
        View parent = (View) getParent();
        screenW = parent != null && parent.getWidth() > 0 ? parent.getWidth() : 800;
        screenH = parent != null && parent.getHeight() > 0 ? parent.getHeight() : 480;
        boolean rally = s.kind == OsdSkin.PIXEL;
        int currentPage = VehicleDash.shownPage();
        dfFull = VehicleDash.dfFull();
        if (currentPage != page) {
            page = currentPage;
            anchor = prefs.getInt("nav_anchor_" + page, -1);
            touching = dragging = false;
        }
        try {
            int room = screenW - 2 * MARGIN;
            if (rally) art = OsdArt.turnRally(s, turn, room);
            else {
                drewTurn = VehicleDash.naviTurn && turnWanted();
                drewTrip = VehicleDash.naviTurn && tripWanted();
                drewAlert = VehicleDash.naviSafety && safetyWanted();
                drewMap = hasMap();
                NaviLanes row = VehicleDash.naviTurn ? lanesNow() : null;
                drawnLanes = row == null ? 0 : row.count;
                // After the alert expires, keep only the road limit. A continuing turn must not revive a camera.
                roadLimit.limit = safety.limit;
                roadLimit.roadLimit = safety.roadLimit;
                NaviSafety badge = !VehicleDash.naviSafety ? null : drewAlert ? safety : roadLimit;
                String warn = drewAlert && safety.warning() != null ? UiText.t(safety.warning()) : null;
                boolean ribbon = page == DashboardPage.RACER;
                art = OsdArt.guide(s, drewTurn ? turn : null, drewTurn ? name : null, drewTrip ? trip : null, row, badge, warn,
                        drewMap ? RoadAhead.shared() : null, SystemClock.elapsedRealtime(),
                        ribbon ? room : Math.min(384, room), ribbon);
            }
        } catch (RuntimeException | OutOfMemoryError e) {
            art = null;
        }
        if (art != null) {
            bounds = new GuideLayout.Bounds(screenW, screenH, art.getWidth() + 2 * MARGIN,
                    art.getHeight() + 2 * MARGIN, page == DashboardPage.RACER, dfFull);
            place(rally);
        } else VehicleDash.dfGuideInsets(0, 0);
        artKey = s.key();
        artLanguage = UiText.language();
        setVisibility(art == null ? GONE : VISIBLE);
        requestLayout();
        invalidate();
    }

    /** Neon Drive: follow the OSD banner as it comes, changes size and goes. */
    void follow(View banner) {
        osd = banner;
        banner.addOnLayoutChangeListener(new OnLayoutChangeListener() {
            public void onLayoutChange(View v, int l, int t, int r, int b, int ol, int ot, int or, int ob) {
                if (rallyNow) post(new Runnable() { public void run() { if (rallyNow) place(true); } });
            }
        });
    }

    /** Dock below the DF dials or clear of the cassette deck. A saved drag takes priority. */
    private void place(boolean rally) {
        rallyNow = rally;
        boolean df = page == DashboardPage.RACER;
        if (df && !dragging) {
            int y = anchor < 0 ? bounds.bottom : bounds.upper(anchor);
            int inset = GuideLayout.dialInset(screenH, art.getHeight() + 2 * MARGIN);
            VehicleDash.dfGuideInsets(y == bounds.top && y != bounds.bottom ? inset : 0, y == bounds.bottom ? inset : 0);
        } else if (!df) VehicleDash.dfGuideInsets(0, 0);
        if (rally) {
            int below = osd != null && osd.getVisibility() == VISIBLE && osd.getHeight() > 0
                    ? osd.getBottom() - MARGIN + RALLY_GAP : RALLY_TOP;
            move(Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, Math.max(0, below - MARGIN));
        } else if (dragging) {
            position(getLeft(), getTop());
        } else if (anchor >= 0) {
            position(bounds.left(anchor), bounds.upper(anchor));
        } else if (df) {
            position(bounds.right / 2, bounds.bottom);
        } else if (page == DashboardPage.CASSETTE) {
            position(bounds.right - screenW * 280 / 800, bounds.bottom - screenH * 132 / 480);
        } else {
            position(bounds.right, bounds.bottom);
        }
    }

    private void position(int x, int y) {
        move(Gravity.TOP | Gravity.LEFT, bounds.x(x), bounds.y(y));
    }

    private void move(int gravity, int left, int top) {
        FrameLayout.LayoutParams f = (FrameLayout.LayoutParams) getLayoutParams();
        if (f.gravity == gravity && f.leftMargin == left && f.topMargin == top) return;
        f.gravity = gravity;
        f.leftMargin = left;
        f.topMargin = top;
        setLayoutParams(f);
    }

    private boolean changed(View parent) {
        if (art == null || getVisibility() != VISIBLE || OsdArt.skinNow().key() != artKey
                || !UiText.language().equals(artLanguage)
                || VehicleDash.shownPage() != page || dfFull != VehicleDash.dfFull()
                || parent != null && (parent.getWidth() != screenW || parent.getHeight() != screenH)) return true;
        if (rallyNow) return false;
        NaviLanes row = VehicleDash.naviTurn ? lanesNow() : null;
        return drawnLanes != (row == null ? 0 : row.count) || drewTurn != (VehicleDash.naviTurn && turnWanted())
                || drewTrip != (VehicleDash.naviTurn && tripWanted()) || drewAlert != (VehicleDash.naviSafety && safetyWanted()) || drewMap != hasMap();
    }

    /** A page change redraws the card in the new look; it stays above full-screen pages; a stale turn goes. */
    private final Runnable watch = new Runnable() {
        public void run() {
            NaviTurn expired = distances.expire(SystemClock.elapsedRealtime());
            if (expired != null) updateTurn(expired, SystemClock.elapsedRealtime());
            if (turn != null || trip != null || lanes != null || safety.trapAt > 0 || safety.camAt > 0 || drawnLanes > 0 || lanesNow() != null) {
                ViewGroup parent = (ViewGroup) getParent();
                if (rallyNow && getVisibility() == VISIBLE) place(true);   // the banner went (no layout call for GONE)
                if (!wanted()) { if (getVisibility() == VISIBLE) refresh(); }
                else if (changed(parent)) refresh();
                else if (drawnAlpha != VehicleDash.naviAlphaValue()) invalidate();
                if (getVisibility() == VISIBLE && parent != null) {
                    int last = parent.getChildCount() - 1;
                    if (parent.getChildAt(last) == osd) last--;
                    if (parent.getChildAt(last) != NaviTurnCard.this) bringToFront();
                }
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
        int action = e.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            downX = e.getRawX();
            downY = e.getRawY();
            startLeft = getLeft();
            startTop = getTop();
            touching = true;
            dragging = false;
            return true;
        }
        if (!touching) return true;
        if (action == MotionEvent.ACTION_CANCEL || action == MotionEvent.ACTION_POINTER_DOWN) {
            touching = dragging = false;
            place(rallyNow);
            return true;
        }
        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
        if (dx * dx + dy * dy > slop * slop) dragging = true;
        int x = startLeft + Math.round(dx), y = startTop + Math.round(dy);
        if (dragging && !rallyNow) position(x, y);
        if (action == MotionEvent.ACTION_UP) {
            touching = false;
            if (dragging && !rallyNow) {
                anchor = bounds.anchor(x, y);
                prefs.edit().putInt("nav_anchor_" + page, anchor).apply();
                dragging = false;
                place(false);
            } else if (!dragging && turn != null) {
                dismissedCode = turn.code;
                refresh();
            }
            dragging = false;
        }
        return true;
    }
}
