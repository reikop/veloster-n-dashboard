package com.veloster.dashboard;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.SystemClock;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import com.veloster.vehicle.OsdArt;
import com.veloster.vehicle.OsdSkin;
import com.veloster.vehicle.VehicleDash;

/**
 * The navigation's OSD banners (speed cameras, guidance, warnings) shown on the dashboard instead of over it.
 *
 * Needs the patched OEM navigation (HKMC_Navi_ExSL with VnOsdBridge): it offers every OSD to this app with an
 * ordered broadcast and shows its own OSD only when nobody answers. The receiver is registered only while the
 * dashboard is on screen, so with the dashboard away (or this app not installed) the navigation behaves as before.
 * Each banner takes the look of the page on screen (OsdSkin): the navigation's own PNG as is on plain pages, in
 * pixels on Neon Drive, as phosphor on VFD / 레트로 and so on; text OSDs keep the OEM line breaks, warning style
 * and timeout. A tap closes the copy; for an image OSD the navigation is told, as for a touch on its own OSD. A drag
 * moves it instead, like the guidance card, and the place is kept for the page (it used to close on the release).
 */
final class NaviOsd extends View {
    static final String ACTION_SHOW = "com.veloster.navi.OSD";
    static final String ACTION_HIDE = "com.veloster.navi.OSD_HIDE";
    static final String ACTION_USER_CLOSE = "com.veloster.navi.OSD_USER_CLOSE";
    static final String NAVI_PACKAGE = "com.mnsoft.navi";
    static final int RESULT_HANDLED = 1;

    /** Gap around the banner, and the extra gap from the top edge of the screen. */
    private static final int MARGIN = 8, TOP_GAP = 48;   // leave the 52 px tab strip clear
    private final OsdSlots slots = new OsdSlots();
    /** The one drawn now (OsdSlots.IMAGE / TEXT), its request, and the image slot's picture. */
    private int shown = OsdSlots.NONE;
    private NaviOsdRequest request;
    private Bitmap image, slotImage;
    /** The image slot holds the camera banner drawn from the data (showCamera), and the distance it was drawn with. */
    private boolean slotCamera;
    private String cameraDrawn;
    private String[] lines = new String[0];
    private Bitmap art;
    /** 설정 → 내비 → 투명도, applied when the banner is drawn. */
    private final android.graphics.Paint fade = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
    private int drawnAlpha = 255;
    private int artKey;
    private BroadcastReceiver receiver;
    private final Runnable expire = new Runnable() { public void run() { refresh(); } };

    /** Dragging: where the finger and the banner started; the saved place for the page on screen (-1: the default). */
    private float downX, downY;
    private int startLeft, startTop, page = -2, anchor = -1;
    private boolean touching, dragging;
    private final int slop;
    private final android.content.SharedPreferences prefs;

    private NaviOsd(Context c) {
        super(c);
        slop = ViewConfiguration.get(c).getScaledTouchSlop();
        prefs = c.getSharedPreferences("pit_vehicle_ui", 0);
        setVisibility(GONE);
    }

    /** Top centre over everything the dashboard shows. */
    static NaviOsd attach(Activity a) {
        FrameLayout parent = (FrameLayout) a.findViewById(android.R.id.content);
        NaviOsd v = new NaviOsd(a);
        OsdArt.init(a);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(-2, -2, Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        lp.topMargin = TOP_GAP;
        parent.addView(v, lp);
        return v;
    }

    /** On screen: take the navigation's OSDs. */
    void start() {
        if (receiver != null) return;
        receiver = new BroadcastReceiver() {
            @Override public void onReceive(Context context, Intent intent) {
                if (ACTION_HIDE.equals(intent.getAction())) { clear(); return; }
                boolean handled;
                if (cameraImage(intent)) handled = VehicleDash.naviOsd ? showCamera(intent) : cameraDuplicate(intent);
                else handled = VehicleDash.naviOsd && show(intent);   // 설정 → 순정 알림 off: the navigation shows its own OSD
                if (handled && isOrderedBroadcast()) setResultCode(RESULT_HANDLED);
            }
        };
        IntentFilter f = new IntentFilter(ACTION_SHOW);
        f.addAction(ACTION_HIDE);
        try { getContext().registerReceiver(receiver, f); } catch (RuntimeException e) { receiver = null; }
    }

    /**
     * An image OSD that is most likely the camera announcement (NaviTurnCard.cameraAnnounced: the engine draws camera
     * and turn OSDs as the same kind of PNG, so it is matched by timing with the camera data). A connected PC gets each
     * one (NaviTrace), to check on a drive that only camera OSDs were taken.
     */
    private boolean cameraImage(Intent in) {
        if (!"image".equals(in.getStringExtra("kind"))) return false;
        NaviTurnCard card = NaviTurnCard.current;
        if (card == null || !card.cameraAnnounced()) return false;
        byte[] png = null;
        try { png = in.getByteArrayExtra("image"); } catch (RuntimeException ignored) {}
        keep(png, in.getIntExtra("priority", 0), in.getIntExtra("durationMs", 0));
        return true;
    }

    /**
     * 순정 알림 on: the camera banner drawn from the data (OsdArt.cameraBanner) in the image OSD's place, with its time
     * and touch rules (OsdSlots). False (the OEM image as usual) when it cannot be drawn.
     */
    private boolean showCamera(Intent in) {
        Bitmap b = cameraBanner();
        if (b == null) return show(in);
        NaviOsdRequest r = NaviOsdRequest.of("image", null, 0, in.getIntExtra("durationMs", 3000), true);
        slotImage = b;
        slotCamera = true;
        slots.put(r, SystemClock.elapsedRealtime());
        return refresh();
    }

    /** The camera banner from the card's latest data (null without a camera ahead). */
    private Bitmap cameraBanner() {
        NaviTurnCard card = NaviTurnCard.current;
        if (card == null) return null;
        try {
            Bitmap b = OsdArt.cameraBanner(card.safety(), com.veloster.i18n.UiText.t(card.safety().cameraKind()));
            cameraDrawn = card.safety().cameraText() + "/" + card.safety().shownLimit();
            return b;
        } catch (RuntimeException | OutOfMemoryError e) {
            return null;
        }
    }

    /** 순정 알림 off: the camera already on the card's badge is not shown twice (neither copy nor OEM OSD). */
    private boolean cameraDuplicate(Intent in) {
        NaviTurnCard card = NaviTurnCard.current;
        return card != null && card.cameraShown();
    }

    private void keep(byte[] png, int priority, int durationMs) {
        if (!NaviTrace.on()) return;
        String name = new java.text.SimpleDateFormat("MMdd-HHmmss-SSS", java.util.Locale.US).format(new java.util.Date());
        NaviTrace.line(name + " OSD camera (drawn from data) priority=" + priority + " durationMs=" + durationMs + " png=" + (png == null ? 0 : png.length));
        NaviTrace.png(name, png);
    }

    /** Away: the navigation shows its own OSDs again. */
    void stop() {
        if (receiver != null) {
            try { getContext().unregisterReceiver(receiver); } catch (RuntimeException ignored) {}
            receiver = null;
        }
        clear();
    }

    /** False when it cannot be shown here: the navigation then shows its own OSD. */
    boolean show(Intent in) {
        byte[] png = null;
        try { png = in.getByteArrayExtra("image"); } catch (RuntimeException ignored) {}
        NaviOsdRequest r = NaviOsdRequest.of(in.getStringExtra("kind"), in.getStringExtra("text"),
                in.getIntExtra("priority", 0), in.getIntExtra("durationMs", 3000), png != null && png.length > 0);
        if (r == null) return false;
        Bitmap b = null;
        if (r.image) {
            try { b = BitmapFactory.decodeByteArray(png, 0, png.length); } catch (RuntimeException | OutOfMemoryError e) { b = null; }
            if (b == null) return false;
        }
        if (r.image) { slotImage = b; slotCamera = false; }
        slots.put(r, SystemClock.elapsedRealtime());
        return refresh();
    }

    /** Shows the newest open OSD (OsdSlots), or nothing; schedules the next expiry. False when nothing could be drawn. */
    private boolean refresh() {
        long now = SystemClock.elapsedRealtime();
        shown = slots.current(now);
        removeCallbacks(expire);
        if (shown == OsdSlots.NONE) { clear(); return false; }
        request = slots.get(shown);
        image = shown == OsdSlots.IMAGE ? slotImage : null;
        lines = request.lines();
        long next = slots.next();
        if (next != Long.MAX_VALUE) postDelayed(expire, Math.max(1, next - now));
        render();
        if (art == null) { clear(); return false; }
        setVisibility(VISIBLE);
        bringToFront();
        removeCallbacks(watch);
        postDelayed(watch, 300);
        return true;
    }

    /** Both OSDs away (the navigation's hide, leaving the dashboard, the setting turned off). */
    void clear() {
        slots.clear();
        slotImage = null;
        slotCamera = false;
        shown = OsdSlots.NONE;
        removeCallbacks(expire);
        removeCallbacks(watch);
        art = null;
        request = null;
        image = null;
        lines = new String[0];
        touching = dragging = false;
        setVisibility(GONE);
    }

    /** Draws the banner in the look of the page on screen (OsdSkin / OsdArt). */
    private void render() {
        if (request == null) return;
        OsdSkin s = OsdArt.skinNow();
        View parent = (View) getParent();
        int max = (parent != null && parent.getWidth() > 0 ? parent.getWidth() : 800) - 2 * MARGIN;
        try {
            art = OsdArt.draw(s, image, lines, request.style, max);
        } catch (RuntimeException | OutOfMemoryError e) {
            art = null;
        }
        artKey = s.key();
        placeBanner();
        requestLayout();
        invalidate();
    }

    /** Fit short alerts over the overview scale, clear of the speed, gear and RPM numbers. */
    private void placeBanner() {
        View parent = (View) getParent();
        if (parent == null || art == null || dragging) return;
        FrameLayout.LayoutParams f = (FrameLayout.LayoutParams) getLayoutParams();
        int w = parent.getWidth(), h = parent.getHeight();
        int now = VehicleDash.shownPage();
        if (now != page) { page = now; anchor = prefs.getInt("osd_anchor_" + page, -1); }
        int top = TOP_GAP, left = 0, gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        if (anchor >= 0 && w > 0 && h > 0) {
            com.veloster.vehicle.GuideLayout.Bounds b = bounds(w, h);
            gravity = Gravity.TOP | Gravity.LEFT;
            left = b.left(anchor);
            top = b.upper(anchor);
        } else if (VehicleDash.overviewRpmBar() && art.getWidth() <= 280 * w / 800 && art.getHeight() <= 84 * h / 480) {
            gravity = Gravity.TOP | Gravity.LEFT;
            left = 453 * w / 800 - art.getWidth() / 2 - MARGIN;
            top = 128 * h / 480 - MARGIN;
        }
        if (f.leftMargin == left && f.topMargin == top && f.gravity == gravity) return;
        f.gravity = gravity;
        f.leftMargin = left;
        f.topMargin = top;
        setLayoutParams(f);
    }

    /** While shown: a page change redraws the banner in the new look, and it stays above full-screen pages. */
    private final Runnable watch = new Runnable() {
        public void run() {
            if (request == null) return;
            if (!VehicleDash.naviOsd) { clear(); return; }
            NaviTurnCard card = NaviTurnCard.current;
            if (slotCamera && shown == OsdSlots.IMAGE && card != null
                    && !(card.safety().cameraText() + "/" + card.safety().shownLimit()).equals(cameraDrawn)) {   // the distance counts down
                Bitmap b = cameraBanner();
                if (b != null) { slotImage = image = b; render(); }
            }
            else if (OsdArt.skinNow().key() != artKey) render();
            else if (drawnAlpha != VehicleDash.naviAlphaValue()) invalidate();
            placeBanner();
            ViewGroup parent = (ViewGroup) getParent();
            if (parent != null && parent.getChildAt(parent.getChildCount() - 1) != NaviOsd.this) bringToFront();
            postDelayed(this, 300);
        }
    };

    @Override protected void onMeasure(int ws, int hs) {
        Bitmap a = art;
        setMeasuredDimension(a == null ? 0 : a.getWidth() + 2 * MARGIN, a == null ? 0 : a.getHeight() + 2 * MARGIN);
    }

    @Override protected void onDraw(Canvas c) {
        Bitmap a = art;
        if (request != null && a != null) { fade.setAlpha(drawnAlpha = VehicleDash.naviAlphaValue()); c.drawBitmap(a, MARGIN, MARGIN, fade); }
    }

    private com.veloster.vehicle.GuideLayout.Bounds bounds(int w, int h) {
        return new com.veloster.vehicle.GuideLayout.Bounds(w, h, art.getWidth() + 2 * MARGIN, art.getHeight() + 2 * MARGIN);
    }

    private void moveTo(int left, int top) {
        FrameLayout.LayoutParams f = (FrameLayout.LayoutParams) getLayoutParams();
        if (f.gravity == (Gravity.TOP | Gravity.LEFT) && f.leftMargin == left && f.topMargin == top) return;
        f.gravity = Gravity.TOP | Gravity.LEFT;
        f.leftMargin = left;
        f.topMargin = top;
        setLayoutParams(f);
    }

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (request == null || art == null) return false;
        View parent = (View) getParent();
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
            placeBanner();
            return true;
        }
        float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
        if (dx * dx + dy * dy > slop * slop) dragging = true;
        if (dragging && parent != null && parent.getWidth() > 0) {
            com.veloster.vehicle.GuideLayout.Bounds b = bounds(parent.getWidth(), parent.getHeight());
            int x = b.x(startLeft + Math.round(dx)), y = b.y(startTop + Math.round(dy));
            moveTo(x, y);
            if (action == MotionEvent.ACTION_UP) {
                touching = dragging = false;
                anchor = b.anchor(x, y);
                page = VehicleDash.shownPage();
                prefs.edit().putInt("osd_anchor_" + page, anchor).apply();
                placeBanner();
            }
            return true;
        }
        if (action == MotionEvent.ACTION_UP) {
            touching = false;
            // as the OEM: a touch closes the text OSD, and the image OSD (always timed) telling the engine; the other stays
            if (request.image) {
                Intent i = new Intent(ACTION_USER_CLOSE);
                i.setPackage(NAVI_PACKAGE);
                try { getContext().sendBroadcast(i); } catch (RuntimeException ignored) {}
                slotImage = null;
            }
            slots.close(shown);
            refresh();
        }
        return true;
    }
}
