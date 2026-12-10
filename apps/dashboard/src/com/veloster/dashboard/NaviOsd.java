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
 * and timeout. A tap closes the copy; for an image OSD the navigation is told, as for a touch on its own OSD.
 */
final class NaviOsd extends View {
    static final String ACTION_SHOW = "com.veloster.navi.OSD";
    static final String ACTION_HIDE = "com.veloster.navi.OSD_HIDE";
    static final String ACTION_USER_CLOSE = "com.veloster.navi.OSD_USER_CLOSE";
    static final String NAVI_PACKAGE = "com.mnsoft.navi";
    static final int RESULT_HANDLED = 1;

    /** Gap around the banner, and the extra gap from the top edge of the screen. */
    private static final int MARGIN = 8, TOP_GAP = 42;   // banner starts 50 px below the top edge
    private final OsdSlots slots = new OsdSlots();
    /** The one drawn now (OsdSlots.IMAGE / TEXT), its request, and the image slot's picture. */
    private int shown = OsdSlots.NONE;
    private NaviOsdRequest request;
    private Bitmap image, slotImage;
    private String[] lines = new String[0];
    private Bitmap art;
    /** 설정 → 내비 → 투명도, applied when the banner is drawn. */
    private final android.graphics.Paint fade = new android.graphics.Paint(android.graphics.Paint.FILTER_BITMAP_FLAG);
    private int drawnAlpha = 255;
    private int artKey;
    private BroadcastReceiver receiver;
    private final Runnable expire = new Runnable() { public void run() { refresh(); } };

    private NaviOsd(Context c) {
        super(c);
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
                if (cameraDuplicate(intent)) {   // the dashboard already shows this camera: neither copy nor OEM OSD
                    if (isOrderedBroadcast()) setResultCode(RESULT_HANDLED);
                    return;
                }
                if (!VehicleDash.naviOsd) return;   // 설정 → 내비 알림 off: the navigation shows its own OSD
                if (show(intent) && isOrderedBroadcast()) setResultCode(RESULT_HANDLED);
            }
        };
        IntentFilter f = new IntentFilter(ACTION_SHOW);
        f.addAction(ACTION_HIDE);
        try { getContext().registerReceiver(receiver, f); } catch (RuntimeException e) { receiver = null; }
    }

    /**
     * An image OSD while the card or Neon Drive shows the camera being announced (NaviTurnCard.cameraShown): taken
     * and not drawn. A connected PC gets each
     * one (NaviTrace), to check on a drive that only camera OSDs were hidden.
     */
    private boolean cameraDuplicate(Intent in) {
        if (!"image".equals(in.getStringExtra("kind"))) return false;
        NaviTurnCard card = NaviTurnCard.current;
        if (card == null || !card.cameraShown()) return false;
        byte[] png = null;
        try { png = in.getByteArrayExtra("image"); } catch (RuntimeException ignored) {}
        keep(png, in.getIntExtra("priority", 0), in.getIntExtra("timeout", 0));
        return true;
    }

    private void keep(byte[] png, int priority, int timeout) {
        if (!NaviTrace.on()) return;
        String name = new java.text.SimpleDateFormat("MMdd-HHmmss-SSS", java.util.Locale.US).format(new java.util.Date());
        NaviTrace.line(name + " OSD hidden (camera duplicate) priority=" + priority + " timeout=" + timeout + " png=" + (png == null ? 0 : png.length));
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
        if (r.image) slotImage = b;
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
        shown = OsdSlots.NONE;
        removeCallbacks(expire);
        removeCallbacks(watch);
        art = null;
        request = null;
        image = null;
        lines = new String[0];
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
        requestLayout();
        invalidate();
    }

    /** While shown: a page change redraws the banner in the new look, and it stays above full-screen pages. */
    private final Runnable watch = new Runnable() {
        public void run() {
            if (request == null) return;
            if (!VehicleDash.naviOsd) { clear(); return; }
            if (OsdArt.skinNow().key() != artKey) render();
            else if (drawnAlpha != VehicleDash.naviAlphaValue()) invalidate();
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

    @Override public boolean onTouchEvent(MotionEvent e) {
        if (request == null) return false;
        if (e.getAction() == MotionEvent.ACTION_UP) {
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
