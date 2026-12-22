package com.veloster.car3d;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.opengl.GLSurfaceView;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.MotionEvent;
import android.view.View;
import android.widget.FrameLayout;
import com.veloster.i18n.UiText;
import com.veloster.neondrive.CarPaint;
import com.veloster.neondrive.DriveSignals;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.microedition.khronos.egl.EGL10;
import javax.microedition.khronos.egl.EGLConfig;
import javax.microedition.khronos.egl.EGLContext;
import javax.microedition.khronos.opengles.GL10;

/**
 * 내 차: the 3D Veloster N over the whole screen, lamps / steering / wheels following the car (CarState), with a
 * HUD on top - back, view presets, factory colour, live readout and test buttons that light lamps by hand.
 * Drag to turn the car around, two fingers to zoom, tap to show / hide the test buttons.
 */
final class CarView extends FrameLayout implements Runnable {
    static final String PREFS = "car3d";
    static final long IDLE_MS = 200;
    private static final float DEFAULT_YAW = 35, DEFAULT_PITCH = 5, DEFAULT_DIST = 6.0f;   // a low camera, like a car photo: the backdrop shows
    private static final float[][] VIEWS = {{35, 5, 6.0f}, {215, 6, 6.0f}, {90, 3, 6.4f}, {180, 82, 10.4f}};
    private static final String[] VIEW_NAMES = {"앞", "뒤", "옆", "위"};
    private static final int[] CHIP_TESTS = {CarState.TEST_LEFT, CarState.TEST_HAZARD, CarState.TEST_TAIL, CarState.TEST_HEAD,
        CarState.TEST_STOP, CarState.TEST_REVERSE, CarState.TEST_STEER, CarState.TEST_RIGHT};
    private static final String[] CHIP_NAMES = {"좌", "비상", "미등", "전조등", "브레이크", "후진", "핸들", "우"};
    /** Second row: open / shut each hinged part in the preview, independent of vehicle switches. */
    private static final int[] OPEN_TESTS = {CarState.TEST_DOOR_L, CarState.TEST_DOOR_RF, CarState.TEST_DOOR_RR, CarState.TEST_BONNET,
        CarState.TEST_HATCH, CarState.TEST_MIRRORS};
    private static final int[] OPEN_PART = {CarModel.DOOR_L, CarModel.DOOR_RF, CarModel.DOOR_RR, CarModel.BONNET, CarModel.HATCH, CarModel.MIRROR_L};
    private static final String[] OPEN_NAMES = {"운전석 문", "조수석 문", "뒷문", "후드", "트렁크", "미러 접기"};

    private final DriveSignals signals;
    private final DriveSignals.Snapshot snap = new DriveSignals.Snapshot();
    private final CarState state = new CarState();
    private final CarRenderer renderer = new CarRenderer();
    private final GLSurfaceView gl;
    private final Hud hud;
    private final SharedPreferences prefs;
    // Restoring My Car can finish decoding before the first window traversal. On API 17,
    // View.post before attachment queues the task on the calling worker's thread-local queue.
    private final Handler ui = new Handler(Looper.getMainLooper());
    private Runnable onExit;
    private volatile boolean running, disposed;
    private boolean feedAvailable;
    private final CarFrameGate frameGate = new CarFrameGate();
    private volatile boolean meshPrepared;
    private boolean environmentPrepared;
    private volatile String failure;
    private int tests, paint;
    private final float[] readings = {Float.NaN, Float.NaN, Float.NaN, Float.NaN};
    private boolean motionDetail, cameraChanged = true, auto;
    private final CarCamera tour = new CarCamera();
    private long titleUntil, cinemaStart;
    private boolean titleVisible;
    private long settleAt;
    private final ExecutorService backdropLoader = Executors.newSingleThreadExecutor();
    private volatile int backdropRequest;
    private int loadingScene = -1;
    private long sceneProgressAt, sceneErrorUntil;
    private boolean asphaltLoaded; // loader thread only
    private long lastFrame = Long.MIN_VALUE;
    /** The factory colour list under the swatch is open. */
    private boolean paletteOpen;
    /** Test buttons: hidden until a tap on the screen. The backdrop list is open. */
    private boolean chipsShown, sceneOpen;
    private int scene;
    // camera and its fling
    private float yaw, pitch, dist, yawVel, pitchVel;
    private float lastX, lastY, pinchStart, distStart, downX, downY;
    private long downAt;
    private boolean dragging, pinching, touchDown;
    private final float[] lastGlow = new float[CarState.GROUPS], lastOpen = new float[CarState.OPENINGS];
    private float lastWheel = Float.NaN, lastHandwheel = Float.NaN, lastRoll = Float.NaN;

    CarView(Context context, DriveSignals signals, boolean feedAvailable) {
        super(context);
        this.signals = signals; this.feedAvailable = feedAvailable;
        prefs = context.getSharedPreferences(PREFS, 0);
        auto = prefs.getBoolean("automatic_camera", false);
        yaw = prefs.getFloat("yaw", DEFAULT_YAW); pitch = prefs.getFloat("pitch", DEFAULT_PITCH); dist = prefs.getFloat("dist", DEFAULT_DIST);
        paint = Math.max(0, Math.min(CarPaint.COUNT - 1, prefs.getInt("paint", 0)));
        applyPaint();
        applyPlate();
        scene = CarScene.valid(prefs.getInt("scene", CarScene.STUDIO));
        renderer.setScene(scene);
        renderer.setCamera(yaw, pitch, dist);
        gl = new GLSurfaceView(context);
        gl.setEGLContextClientVersion(2);
        gl.setEGLConfigChooser(new CarRenderer.ConfigChooser());
        gl.setPreserveEGLContextOnPause(true);
        hud = new Hud(context);
        gl.setRenderer(new Safe());
        gl.setRenderMode(GLSurfaceView.RENDERMODE_WHEN_DIRTY);
        addView(gl, new LayoutParams(-1, -1));
        addView(hud, new LayoutParams(-1, -1));
        setKeepScreenOn(true);
        loadBackdrop(context.getApplicationContext(), scene);
        load(context.getApplicationContext());
    }

    void setExit(Runnable exit) { onExit = exit; }

    /** The 3D view draws at 65 % of the screen in each direction (42 % of the pixels) and the display scales it up; the
     *  HUD on top stays sharp. The GPU's per-pixel work (the backdrop, the floor, the car's reflections) is most of a frame:
     *  in the i30 PD build's car measurements (fork commit 85ff7c7 by sung9155, 2026-11-30; thank you) a frame was about
     *  35 ms fixed + 0.11 ms per 1000 pixels, and 0.8 gave 15 frames a second. */
    static final float RENDER_SCALE = 0.65f;
    @Override protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        if (w > 0 && h > 0) gl.getHolder().setFixedSize(Math.round(w * RENDER_SCALE), Math.round(h * RENDER_SCALE));
    }

    /** The plate text and style (PlateText) from the preferences, onto both plates. */
    private void applyPlate() { renderer.setPlate(CarPlate.draw(prefs.getString("plate_text", ""), prefs.getInt("plate_style", PlateText.FILM))); }

    /** 번호판: the plate text and one of the Korean plate styles. */
    private void plateDialog() {
        final Context ctx = getContext();
        final android.widget.EditText text = new android.widget.EditText(ctx);
        text.setSingleLine(true); text.setText(prefs.getString("plate_text", "")); text.setHint(PlateText.DEFAULT);
        text.setFilters(new android.text.InputFilter[] {new android.text.InputFilter.LengthFilter(PlateText.MAX)});
        final android.widget.RadioGroup group = new android.widget.RadioGroup(ctx);
        int now = PlateText.validStyle(prefs.getInt("plate_style", PlateText.FILM));
        for (int i = 0; i < PlateText.STYLES; i++) {
            android.widget.RadioButton b = new android.widget.RadioButton(ctx);
            b.setId(1000 + i); b.setText(UiText.t(PlateText.NAMES[i])); group.addView(b);
        }
        group.check(1000 + now);
        android.widget.LinearLayout box = new android.widget.LinearLayout(ctx);
        box.setOrientation(android.widget.LinearLayout.VERTICAL); int pad = Math.round(16 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0); box.addView(text); box.addView(group);
        box.setFocusableInTouchMode(true); box.requestFocus();   // no keyboard until the text is touched: it would cover the styles
        android.widget.ScrollView scroll = new android.widget.ScrollView(ctx);   // 480 px high: the list scrolls under a keyboard
        scroll.addView(box);
        new android.app.AlertDialog.Builder(ctx).setTitle(UiText.t("번호판")).setView(scroll)
            .setPositiveButton(UiText.t("저장"), new android.content.DialogInterface.OnClickListener() { public void onClick(android.content.DialogInterface d, int w) {
                int style = Math.max(0, group.getCheckedRadioButtonId() - 1000);
                prefs.edit().putString("plate_text", text.getText().toString()).putInt("plate_style", PlateText.validStyle(style)).apply();
                applyPlate(); gl.requestRender();
            }})
            .setNegativeButton(UiText.t("취소"), null).show();
    }

    /** Shooting Star (T5R) is the matte factory colour. */
    private void applyPaint() { renderer.setPaint(paint == 0 ? 0 : CarPaint.RGB[paint], "T5R".equals(CarPaint.CODE[paint])); }

    /** Reads the mesh and lamp atlas off the UI thread. */
    private void load(final Context app) {
        Thread t = new Thread(new Runnable() { public void run() {
            try {
                InputStream in = app.getAssets().open("car3d/veloster_n.bin");
                CarModel m;
                try { m = CarModel.read(in); } finally { in.close(); }
                if (disposed) return;
                try {
                    InputStream motion = app.getAssets().open("car3d/motion.idx");
                    try { m.readMotion(motion); } finally { motion.close(); }
                } catch (java.io.IOException e) {
                    android.util.Log.w("Car3D", "Using detailed model only", e);
                }
                Bitmap base = bitmap(app, "car3d/lamp_base.png"), glow = bitmap(app, "car3d/lamp_glow.png");
                renderer.setModel(m, base, glow);
                meshPrepared = true;
                android.util.Log.i("Car3D", "mesh " + m.chunks.length + " chunks, " + m.triangles + " triangles");
            } catch (Exception e) {
                failure = UiText.t("3D 모델을 불러오지 못했습니다");
                com.veloster.diagnostics.ErrorLog.record("car3d_load", e);
                android.util.Log.e("Car3D", "model load failed", e);
            }
            ui.post(new Runnable() { public void run() {
                if (disposed) return;
                if (running) gl.requestRender();
                hud.invalidate();
            } });
        }}, "car3d-load");
        t.setDaemon(true);
        t.start();
    }

    /** Keep just one panorama decode in flight. Obsolete selections never reach GL or preferences. */
    private void loadBackdrop(final Context app, final int which) {
        if (loadingScene == which) return;
        final int request = ++backdropRequest;
        sceneErrorUntil = 0;
        if (environmentPrepared && which == scene) {
            loadingScene = -1;
            return;
        }
        loadingScene = which;
        // Highlight the selection immediately. Skip the spinner for a quick swap.
        sceneProgressAt = SystemClock.elapsedRealtime() + 100;
        hud.invalidate();
        backdropLoader.execute(new Runnable() { public void run() {
            if (request != backdropRequest) return;
            try {
                final Bitmap sharp = bitmap(app, CarScene.FILES[which]);
                if (request != backdropRequest) { sharp.recycle(); return; }
                if (which == CarScene.TRACK && !asphaltLoaded) {
                    renderer.setAsphalt(bitmap(app, "car3d/asphalt.jpg"));
                    asphaltLoaded = true;
                }
                final java.nio.ByteBuffer[] faces;
                InputStream in = app.getAssets().open(CarScene.cubeFile(which));
                try { faces = CarScene.readCube(in); } finally { in.close(); }
                if (request != backdropRequest) { sharp.recycle(); return; }
                ui.post(new Runnable() { public void run() {
                    if (request != backdropRequest) { sharp.recycle(); return; }
                    renderer.setBackdrop(which, sharp, faces);
                    environmentPrepared = true;
                    scene = which;
                    if (running) gl.requestRender();
                    hud.invalidate();
                }});
            } catch (Exception e) {
                com.veloster.diagnostics.ErrorLog.record("car3d_backdrop", e);
                ui.post(new Runnable() { public void run() {
                    if (request != backdropRequest) return;
                    loadingScene = -1;
                    if (!environmentPrepared) failure = UiText.t("3D 화면을 그릴 수 없습니다");
                    else sceneErrorUntil = SystemClock.elapsedRealtime() + 2400;
                    hud.invalidate();
                }});
            }
        }});
    }

    private static Bitmap bitmap(Context app, String name) throws java.io.IOException {
        InputStream in = app.getAssets().open(name);
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inScaled = false;
            // Opaque panorama and track surface. Keep the separate lamp maps at full precision.
            if (name.endsWith(".jpg")) {
                o.inPreferredConfig = Bitmap.Config.RGB_565;
                o.inDither = true;
            }
            Bitmap image = BitmapFactory.decodeStream(in, null, o);
            if (image == null) throw new java.io.IOException("Invalid texture " + name);
            return image;
        } finally { in.close(); }
    }

    void resume() {
        if (running) return;
        running = true; lastFrame = Long.MIN_VALUE;
        gl.onResume(); gl.requestRender();
        removeCallbacks(this); post(this);
    }

    void pause() {
        if (!running) return;
        running = false; removeCallbacks(this);
        // queueEvent runs on the GL thread even when the surface has already gone.
        gl.queueEvent(new Runnable() { public void run() {
            EGL10 egl = (EGL10) EGLContext.getEGL();
            EGLContext context = egl.eglGetCurrentContext();
            if (context != null && !EGL10.EGL_NO_CONTEXT.equals(context)) renderer.releaseMesh();
        }});
        gl.onPause();
        frameGate.paused();
        prefs.edit().putFloat("yaw", yaw).putFloat("pitch", pitch).putFloat("dist", dist).putInt("paint", paint).apply();
    }

    @Override protected void onDetachedFromWindow() {
        disposed = true;
        ++backdropRequest;
        backdropLoader.shutdownNow();
        pause();
        super.onDetachedFromWindow();
    }

    @Override public void run() {
        if (!running) return;
        long now = SystemClock.elapsedRealtime();
        float dt = lastFrame == Long.MIN_VALUE ? 0 : Math.min(0.25f, (now - lastFrame) / 1000f);
        lastFrame = now;
        signals.snapshot(now, snap);
        com.veloster.vehicle.VehicleDash.carReadings(readings, now);
        // Only fresh sensor data can start a tour. Never use the steering test's simulated speed.
        boolean signal = feedAvailable && snap.live;
        float speed = signal && !Float.isNaN(snap.speedKmh) ? snap.speedKmh : readings[2];
        // Steering can arrive independently of road speed, including while stationary.
        if (Float.isNaN(snap.steerDeg)) snap.steerDeg = readings[3];
        snap.speedKmh = speed;
        snap.live |= !Float.isNaN(speed) || !Float.isNaN(snap.steerDeg);
        int previousOpen = state.liveOpen;
        state.update(snap.live ? snap : null, readings[0], readings[1], tests, now);
        int previous = tour.shot;
        boolean tracking = tour.update(auto && frameGate.ready() && !chipsShown && !snap.parkBrake && snap.gear != DriveSignals.GEAR_R, speed, readings[1], now);
        if (previous != tour.shot) {
            if (previous < 0) cinemaStart = now;
            titleUntil = now + 1550;
            cameraChanged = hudDirty = true;
        }
        boolean moving = false;
        if (!tracking && !touchDown && (Math.abs(yawVel) > 0.5f || Math.abs(pitchVel) > 0.5f)) {   // fling
            yaw += yawVel * dt; pitch = clampPitch(pitch + pitchVel * dt);
            float decay = (float) Math.exp(-dt * 3.5);
            yawVel *= decay; pitchVel *= decay; moving = true;
        }
        boolean animating = state.animating();
        boolean changed = stateChanged() || tracking || moving || cameraChanged;
        if (tracking || moving || dragging || pinching || Math.abs(state.speedKmh) > 0.1f) settleAt = now + 280;
        boolean useMotion = now < settleAt;
        if (changed || motionDetail != useMotion) {
            motionDetail = useMotion; cameraChanged = false;
            if (tracking) renderer.track(tour); else renderer.setCamera(yaw, pitch, dist);
            renderer.setState(state, useMotion);
            if (meshPrepared && environmentPrepared) gl.requestRender();
        }
        // The GL scene can move without recreating the toolbar and text on every frame.
        boolean showTitle = now < titleUntil;
        if (previousOpen != state.liveOpen || (hudDirty && chipsShown) || titleVisible != showTitle || cinematic != cinemaReady(now) || (!tracking && now - lastHud >= 500)) {
            titleVisible = showTitle; hud.invalidate(); lastHud = now; hudDirty = false;
        }
        // At 60 Hz wait for the second vsync. A 33 ms timer after the work finishes drifts
        // across vsync boundaries and periodically misses a frame even on an idle render thread.
        if (moving || animating || touchDown || useMotion) postOnAnimationDelayed(this, 20);
        else postDelayed(this, IDLE_MS);
    }

    private boolean cinematic;
    private boolean cinemaReady(long now) {
        return tour.shot >= 0 && now - cinemaStart >= 2300 && !sceneOpen && !paletteOpen;
    }
    private long lastHud;
    private float lastPitch, lastRollBody;
    /** A lamp or an opening changed: the HUD's test chips show them. */
    private boolean hudDirty;

    private boolean stateChanged() {
        boolean tilt = Math.abs(lastPitch - state.pitchDeg) > 0.025f || Math.abs(lastRollBody - state.rollBodyDeg) > 0.025f;
        if (tilt) { lastPitch = state.pitchDeg; lastRollBody = state.rollBodyDeg; }
        boolean c = tilt || state.wheelDeg != lastWheel || state.handwheelDeg != lastHandwheel || state.rollDeg != lastRoll;
        lastWheel = state.wheelDeg; lastHandwheel = state.handwheelDeg; lastRoll = state.rollDeg;
        for (int g = 0; g < CarState.GROUPS; g++) if (state.glow[g] != lastGlow[g]) { c = true; hudDirty = true; lastGlow[g] = state.glow[g]; }
        for (int h = 0; h < CarState.OPENINGS; h++) if (state.open[h] != lastOpen[h]) { c = true; hudDirty = true; lastOpen[h] = state.open[h]; }
        return c;
    }

    private static float clampPitch(float p) { return Math.max(2f, Math.min(82f, p)); }

    /** The renderer behind a guard: a GPU or shader failure shows a message instead of taking the dashboard down. */
    private final class Safe implements GLSurfaceView.Renderer {
        private boolean broken;
        @Override public void onSurfaceCreated(GL10 g, EGLConfig c) {
            frameGate.surfaceCreated();
            hud.postInvalidate();
            if (!broken) try { renderer.onSurfaceCreated(g, c); } catch (RuntimeException e) { fail(e); }
        }
        @Override public void onSurfaceChanged(GL10 g, int w, int h) { if (!broken) try { renderer.onSurfaceChanged(g, w, h); } catch (RuntimeException e) { fail(e); } }
        @Override public void onDrawFrame(GL10 g) {
            if (!running) return;   // a pending frame must not upload the mesh again after release
            if (broken) { android.opengl.GLES20.glClearColor(0.035f, 0.04f, 0.055f, 1); android.opengl.GLES20.glClear(android.opengl.GLES20.GL_COLOR_BUFFER_BIT); return; }
            try {
                final int drawnScene = renderer.drawFrame();
                final int ticket = frameGate.drawn(drawnScene);
                if (ticket < 0) return;
                // GLSurfaceView swaps after this callback. Run on its next loop, then on the
                // next display tick. No glFinish, readback or second 3D pass on the head unit.
                gl.queueEvent(new Runnable() { public void run() {
                    hud.postOnAnimation(new Runnable() { public void run() {
                        boolean entering = !frameGate.ready();
                        if (!running || failure != null || !frameGate.present(ticket)) return;
                        if (drawnScene == loadingScene) loadingScene = -1;
                        if (scene == drawnScene) prefs.edit().putInt("scene", drawnScene).apply();
                        if (entering) com.veloster.vehicle.VehicleDash.carFrameReady(CarView.this);
                        hud.invalidate();
                    }});
                }});
            } catch (RuntimeException e) { fail(e); }
        }
        private void fail(RuntimeException e) {
            broken = true;
            failure = UiText.t("3D 화면을 그릴 수 없습니다");
            com.veloster.diagnostics.ErrorLog.record("car3d_gl", e);
            android.util.Log.e("Car3D", "GL failure", e);
            ui.post(new Runnable() { public void run() { if (!disposed) hud.invalidate(); } });
        }
    }

    // ---- HUD -----------------------------------------------------------------------------------------------------
    private static final int WHITE = 0xffffffff, MUTED = 0xffb7c7d7, BLUE = 0xff91dbff, PANEL = 0xdf0c1926, EDGE = 0x40ffffff;
    private static final int AMBER = 0xffffa41a, RED = 0xffff3b30, TAILC = 0xffff6a4d, HEADC = 0xffd6e8ff, REVC = 0xfff2f2f2;
    private static final float CHIP_Y = 420, CHIP_H = 46, CHIP_GAP = 8, CHIP_L = 12;
    // One shared layout for drawing and touch hit testing.
    private static final float BAR_H = 64, TOP = 9, KEY_H = 46;
    private static final int BACK = 0, PAINT = 1, SCENE = 2, PLATE = 3, CONTROLS = 4, CAMERA = 5, AUTO = 9;
    private static final int[] KEY_X = {8, 142, 221, 292, 369, 466, 530, 594, 658, 722};
    private static final int[] KEY_W = {46, 73, 65, 71, 84, 58, 58, 58, 58, 70};
    private static final float BGL_L = 217, BGL_R = 425, PAL_L = 138, PAL_R = 434, PAL_T = 67, PAL_ROW = 46;
    private static float paletteRow(int i) { return PAL_T + 6 + i * PAL_ROW; }

    private static int barKey(float x, float y) {
        if (y >= TOP - 4 && y <= TOP + KEY_H + 4)
            for (int i = 0; i < KEY_X.length; i++) if (x >= KEY_X[i] && x < KEY_X[i] + KEY_W[i]) return i;
        return -1;
    }

    private boolean preset(int i) {
        float[] view = VIEWS[i];
        return Math.abs(Math.IEEEremainder(yaw - view[0], 360)) < 0.5f && Math.abs(pitch - view[1]) < 0.5f
            && Math.abs(dist - view[2]) < 0.05f;
    }

    private static float chipW() { return (800 - 2 * CHIP_L - 7 * CHIP_GAP) / 8f; }
    private static float chipX(int i) { return CHIP_L + i * (chipW() + CHIP_GAP); }
    /** The second row (doors, bonnet, hatch, mirrors) above the lamp row. */
    private static final float OPEN_Y = CHIP_Y - CHIP_H - CHIP_GAP;
    private static float openW() { return (800 - 2 * CHIP_L - (OPEN_TESTS.length - 1) * CHIP_GAP) / (float) OPEN_TESTS.length; }
    private static float openX(int i) { return CHIP_L + i * (openW() + CHIP_GAP); }

    private final class Hud extends View {
        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();
        private final Path path = new Path();
        private final android.graphics.LinearGradient top = new android.graphics.LinearGradient(0, 0, 0, 90, 0x99000000, 0x00000000, android.graphics.Shader.TileMode.CLAMP);
        private final android.graphics.LinearGradient bottom = new android.graphics.LinearGradient(0, 380, 0, 480, 0x00000000, 0x88000000, android.graphics.Shader.TileMode.CLAMP);
        private com.veloster.vehicle.StartupBadge loader;
        private long loadingSince;
        Hud(Context c) { super(c); p.setTypeface(Typeface.create(Typeface.DEFAULT, Typeface.BOLD)); }

        @Override protected void onDraw(Canvas c) {
            float s = getWidth() / 800f;
            c.save(); c.scale(s, getHeight() / 480f);
            if (!frameGate.ready() || failure != null) {
                if (failure == null) {
                    long now = SystemClock.elapsedRealtime();
                    if (loader == null) {
                        loader = new com.veloster.vehicle.StartupBadge();
                        loadingSince = now;
                    }
                    loader.garage(c, now - loadingSince, meshPrepared, environmentPrepared);
                    if (running) postInvalidateDelayed(40);
                } else {
                    loader = null;
                    c.drawColor(0xff080f19);
                    text(c, failure, 400, 250, 19, RED, Paint.Align.CENTER);
                }
                back(c);
                c.restore();
                return;
            }
            loader = null;
            // scrims so the text reads over a bright sky / floor
            p.setShader(top); c.drawRect(0, 0, 800, 90, p);
            p.setShader(bottom); c.drawRect(0, 320, 800, 480, p);
            p.setShader(null);
            cinematic = cinemaReady(SystemClock.elapsedRealtime());
            if (cinematic) {
                p.setColor(0xff040609);
                c.drawRect(0, 0, 800, 28, p); c.drawRect(0, 452, 800, 480, p);
            } else toolbar(c);
            if (!chipsShown && (loadingScene < 0 || SystemClock.elapsedRealtime() < sceneProgressAt)) caption(c);
            // chips
            if (chipsShown) { for (int i = 0; i < CHIP_TESTS.length; i++) chip(c, i); for (int i = 0; i < OPEN_TESTS.length; i++) openChip(c, i); }
            if (state.liveOpen != 0 && !sceneOpen && !paletteOpen) openings(c);
            if (paletteOpen) palette(c);
            if (sceneOpen) scenes(c);
            if (!sceneOpen && !paletteOpen) sceneProgress(c, SystemClock.elapsedRealtime());
            c.restore();
            if (!paletteOpen && !sceneOpen &&
                    com.veloster.vehicle.VehicleDash.drawFullEntry(c, com.veloster.vehicle.DashboardPage.CAR3D,
                            getWidth(), getHeight(), SystemClock.elapsedRealtime())) postInvalidateDelayed(32);
        }

        /** Compact feedback over the old scene. The arc indicates work, not an estimated percentage. */
        private void sceneProgress(Canvas c, long now) {
            boolean error = loadingScene < 0;
            if (error && now >= sceneErrorUntil) return;
            if (!error && now < sceneProgressAt) {
                postInvalidateDelayed(sceneProgressAt - now);
                return;
            }
            float y = chipsShown ? 258 : 386;
            float x = 278;
            r.set(x, y, 522, y + 64);
            p.setColor(0xf5081624); c.drawRoundRect(r, 14, 14, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1);
            p.setColor(error ? AMBER : 0xff43718c); c.drawRoundRect(r, 14, 14, p);
            if (error) {
                p.setStyle(Paint.Style.FILL);
                fit(c, UiText.t("배경을 불러오지 못했습니다"), 400, y + 38, 220, WHITE);
                postInvalidateDelayed(sceneErrorUntil - now);
                return;
            }
            r.set(x + 19, y + 17, x + 49, y + 47);
            p.setStrokeWidth(3.5f); p.setColor(0xff284860); c.drawOval(r, p);
            float angle = (now % 1000) * 0.36f;
            p.setColor(BLUE); c.drawArc(r, angle, 112, false, p);
            p.setColor(RED); c.drawArc(r, angle + 134, 16, false, p);
            p.setStyle(Paint.Style.FILL);
            text(c, UiText.t("배경 전환 중"), x + 68, y + 24, 13, BLUE, Paint.Align.LEFT);
            text(c, UiText.t(CarScene.NAMES[loadingScene]), x + 68, y + 48, 20, WHITE, Paint.Align.LEFT);
            if (running) postInvalidateDelayed(40);
        }

        private void back(Canvas c) {
            panel(c, KEY_X[BACK], TOP, KEY_W[BACK], KEY_H, false);
            p.setColor(WHITE); p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(3.5f); p.setStrokeCap(Paint.Cap.ROUND);
            path.reset(); path.moveTo(39,21); path.lineTo(28,32); path.lineTo(39,43);
            c.drawPath(path,p); p.setStyle(Paint.Style.FILL);
            text(c, UiText.t("내 차"), 63, 29, 19, WHITE, Paint.Align.LEFT);
            text(c, "VELOSTER N", 63, 48, 11, BLUE, Paint.Align.LEFT);
        }

        private void toolbar(Canvas c) {
            p.setColor(0xf208121e); c.drawRect(0, 0, 800, BAR_H, p);
            p.setColor(BLUE); c.drawRect(0, 62, 107, BAR_H, p);
            p.setColor(RED); c.drawRect(107, 62, 133, BAR_H, p);
            back(c);
            key(c, PAINT, "색상", paletteOpen);
            key(c, SCENE, "배경", sceneOpen || loadingScene >= 0);
            key(c, PLATE, "번호판", false);
            key(c, CONTROLS, chipsShown ? "닫기" : "모형 조작", chipsShown);
            p.setColor(EDGE); c.drawRect(459, 15, 460, 49, p);
            for (int i = 0; i < VIEWS.length; i++) key(c, CAMERA + i, VIEW_NAMES[i], !auto && preset(i));
            key(c, AUTO, "자동", auto);
        }

        private void key(Canvas c, int index, String label, boolean active) {
            float x = KEY_X[index], width = KEY_W[index];
            if (active) {
                r.set(x, TOP, x + width, TOP + KEY_H);
                p.setColor(BLUE); c.drawRoundRect(r, 9, 9, p);
            } else panel(c, x, TOP, width, KEY_H, false);
            if (index == PAINT) {
                p.setColor(0xff0a121c); c.drawCircle(x + 19, 32, 12, p);
                p.setColor(CarPaint.RGB[paint]); c.drawCircle(x + 19, 32, 10, p);
                x += 25; width -= 25;
            }
            fit(c, UiText.t(label), x + width / 2, 38, width - 10, active ? 0xff081322 : WHITE);
            if (index == CONTROLS && tests != 0) {
                p.setColor(AMBER); c.drawCircle(x + width - 8, TOP + 8, 4, p);
            }
        }

        /** Identify a real opening even if it is on the far side of the current view. */
        private void openings(Canvas c) {
            StringBuilder names = new StringBuilder();
            for (int i = 0; i < OPEN_TESTS.length; i++) {
                if ((state.liveOpen & OPEN_TESTS[i]) == 0) continue;
                if (names.length() > 0) names.append("  ·  ");
                names.append(UiText.t(OPEN_NAMES[i]));
            }
            String label = names.toString(), status = UiText.t("열림");
            p.setTextSize(16);
            float tag = p.measureText(status) + 24, width = Math.min(754, p.measureText(label) + tag + 34);
            float x = (800 - width) / 2, y = cinematic ? 34 : BAR_H + 9;
            r.set(x, y, x + width, y + 36);
            p.setColor(0xf5091521); c.drawRoundRect(r, 10, 10, p);
            r.set(x + 4, y + 4, x + tag, y + 32);
            p.setColor(AMBER); c.drawRoundRect(r, 7, 7, p);
            text(c, status, x + (tag + 4) / 2, y + 24, 16, 0xff131921, Paint.Align.CENTER);
            fit(c, label, 400 + tag / 2, y + 24, width - tag - 20, WHITE);
        }

        private void caption(Canvas c) {
            if (auto) {
                if (tour.shot >= 0 && !titleVisible) return;
                String label = tour.shot >= 0 ? CarCamera.LABELS[tour.shot] : "주행 대기";
                p.setColor(BLUE); c.drawRect(22, 400, 26, 427, p);
                text(c, UiText.t(label), 39, 422, 21, WHITE, Paint.Align.LEFT);
                return;
            }
            String color = "ko".equals(UiText.language()) ? CarPaint.NAME_KO[paint] : CarPaint.NAME_EN[paint];
            p.setColor(CarPaint.RGB[paint]); c.drawCircle(29, 443, 9, p);
            text(c, color + "  ·  " + UiText.t(CarScene.NAMES[scene]), 49, 449, 17, WHITE, Paint.Align.LEFT);
            String status = tests != 0 ? "시험 중" : !feedAvailable ? "미리보기" : state.live ? "실시간" : "신호 없음";
            text(c, UiText.t(status), 777, 449, 16, tests != 0 ? AMBER : BLUE, Paint.Align.RIGHT);
        }

        /** The backdrops in a list under the 배경 button. */
        private void scenes(Canvas c) {
            r.set(BGL_L, PAL_T, BGL_R, PAL_T + 12 + CarScene.COUNT * PAL_ROW);
            p.setColor(0xf0101620); c.drawRoundRect(r, 12, 12, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(EDGE); c.drawRoundRect(r, 12, 12, p); p.setStyle(Paint.Style.FILL);
            for (int i = 0; i < CarScene.COUNT; i++) {
                float top = paletteRow(i), cy = top + PAL_ROW / 2;
                if (i == (loadingScene >= 0 ? loadingScene : scene)) {
                    r.set(BGL_L + 6, top + 2, BGL_R - 6, top + PAL_ROW - 2);
                    p.setColor(0x334aa3ff); c.drawRoundRect(r, 9, 9, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(BLUE); c.drawRoundRect(r, 9, 9, p); p.setStyle(Paint.Style.FILL);
                }
                float[] top3 = CarScene.SKY_TOP[i], hor = CarScene.SKY_HORIZON[i], fl = CarScene.FLOOR[i];   // a small sky / floor swatch
                r.set(BGL_L + 16, cy - 13, BGL_L + 44, cy); p.setColor(rgb(top3)); c.drawRect(r, p);
                r.set(BGL_L + 16, cy - 4, BGL_L + 44, cy + 2); p.setColor(rgb(hor)); c.drawRect(r, p);
                r.set(BGL_L + 16, cy + 2, BGL_L + 44, cy + 13); p.setColor(rgb(fl)); c.drawRect(r, p);
                text(c, UiText.t(CarScene.NAMES[i]), BGL_L + 56, cy + 6, 16, WHITE, Paint.Align.LEFT);
            }
        }

        private int rgb(float[] c) { return 0xff000000 | Math.round(Math.min(1f, c[0]) * 255) << 16 | Math.round(Math.min(1f, c[1]) * 255) << 8 | Math.round(Math.min(1f, c[2]) * 255); }

        /** The six factory colours in a list under the swatch; the current one is outlined. */
        private void palette(Canvas c) {
            r.set(PAL_L, PAL_T, PAL_R, PAL_T + 12 + CarPaint.COUNT * PAL_ROW);
            p.setColor(0xf0101620); c.drawRoundRect(r, 12, 12, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(EDGE); c.drawRoundRect(r, 12, 12, p); p.setStyle(Paint.Style.FILL);
            boolean ko = "ko".equals(UiText.language());
            for (int i = 0; i < CarPaint.COUNT; i++) {
                float top = paletteRow(i), cy = top + PAL_ROW / 2;
                if (i == paint) {
                    r.set(PAL_L + 6, top + 2, PAL_R - 6, top + PAL_ROW - 2);
                    p.setColor(0x334aa3ff); c.drawRoundRect(r, 9, 9, p);
                    p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.5f); p.setColor(BLUE); c.drawRoundRect(r, 9, 9, p); p.setStyle(Paint.Style.FILL);
                }
                p.setColor(CarPaint.RGB[i]); c.drawCircle(PAL_L + 30, cy, 13, p);
                p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(EDGE); c.drawCircle(PAL_L + 30, cy, 13, p); p.setStyle(Paint.Style.FILL);
                text(c, ko ? CarPaint.NAME_KO[i] : CarPaint.NAME_EN[i], PAL_L + 54, cy + 6, 16, WHITE, Paint.Align.LEFT);
                text(c, CarPaint.CODE[i] + ("T5R".equals(CarPaint.CODE[i]) ? (ko ? " · 무광" : " · matte") : ""), PAL_R - 14, cy + 5, 12, MUTED, Paint.Align.RIGHT);
            }
        }

        private void chip(Canvas c, int i) {
            float x = chipX(i), w = chipW();
            int test = CHIP_TESTS[i];
            boolean on; int color;
            switch (test) {
                case CarState.TEST_LEFT: on = state.left; color = AMBER; break;
                case CarState.TEST_RIGHT: on = state.right; color = AMBER; break;
                case CarState.TEST_HAZARD: on = state.hazard && (state.left || state.right); color = AMBER; break;
                case CarState.TEST_TAIL: on = state.tail; color = TAILC; break;
                case CarState.TEST_HEAD: on = state.head; color = HEADC; break;
                case CarState.TEST_STOP: on = state.stop; color = RED; break;
                case CarState.TEST_REVERSE: on = state.reverse; color = REVC; break;
                default: on = Math.abs(state.wheelDeg) > 0.5f; color = BLUE;
            }
            boolean active = test == CarState.TEST_LEFT ? state.leftActive : test == CarState.TEST_RIGHT ? state.rightActive
                : test == CarState.TEST_HAZARD ? state.hazard : on;
            r.set(x, CHIP_Y, x + w, CHIP_Y + CHIP_H);
            p.setColor(on ? (color & 0x00ffffff) | 0x38000000 : PANEL); c.drawRoundRect(r, 10, 10, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(active ? 2.5f : 1.2f); p.setColor(active ? color : EDGE);
            c.drawRoundRect(r, 10, 10, p); p.setStyle(Paint.Style.FILL);
            int fg = on ? color : active ? color : MUTED;
            float cy = CHIP_Y + CHIP_H / 2;
            if (test == CarState.TEST_LEFT || test == CarState.TEST_RIGHT) {
                boolean left = test == CarState.TEST_LEFT;
                float ax = left ? x + 20 : x + w - 20, d = left ? -1 : 1;
                path.reset(); path.moveTo(ax + d * 9, cy); path.lineTo(ax - d * 6, cy - 10); path.lineTo(ax - d * 6, cy + 10); path.close();
                p.setColor(fg); c.drawPath(path, p);
                fit(c, UiText.t(CHIP_NAMES[i]), left ? x + w / 2 + 10 : x + w / 2 - 10, cy + 6, w - 34, fg);
            } else fit(c, UiText.t(CHIP_NAMES[i]), x + w / 2, cy + 6, w - 10, fg);
            if ((tests & test) != 0) {   // a test button held on
                p.setColor(BLUE); c.drawCircle(x + w - 9, CHIP_Y + 9, 4, p);
            }
        }

        /** A door / bonnet / hatch / mirror button: lit while that part is open (or folded), outlined while it moves. */
        private void openChip(Canvas c, int i) {
            float x = openX(i), w = openW();
            float o = state.open[OPEN_PART[i]];
            boolean on = o > 0.5f, held = (tests & OPEN_TESTS[i]) != 0, moving = o > 0 && o < 1;
            r.set(x, OPEN_Y, x + w, OPEN_Y + CHIP_H);
            p.setColor(on ? 0xef133853 : PANEL); c.drawRoundRect(r, 10, 10, p);
            p.setColor(on ? BLUE : 0xff334859);
            c.drawRect(x + 14, OPEN_Y + CHIP_H - 7, x + 14 + (w - 28) * Math.max(.06f, o), OPEN_Y + CHIP_H - 4, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(held || moving ? 2.5f : 1.2f); p.setColor(held || moving ? BLUE : EDGE);
            c.drawRoundRect(r, 10, 10, p); p.setStyle(Paint.Style.FILL);
            fit(c, UiText.t(OPEN_NAMES[i]), x + w / 2, OPEN_Y + CHIP_H / 2 + 6, w - 10, on ? BLUE : held ? WHITE : MUTED);
        }

        private void panel(Canvas c, float x, float y, float w, float h, boolean lit) {
            r.set(x, y, x + w, y + h);
            p.setColor(lit ? 0xff1a4a66 : PANEL); c.drawRoundRect(r, 10, 10, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(1.2f); p.setColor(lit ? BLUE : EDGE); c.drawRoundRect(r, 10, 10, p);
            p.setStyle(Paint.Style.FILL);
        }

        /** Centred chip label, shrunk to fit its width. */
        private void fit(Canvas c, String t, float x, float y, float width, int color) {
            float size = 16; p.setTextSize(size);
            while (size > 10 && p.measureText(t) > width) { size -= 0.5f; p.setTextSize(size); }
            text(c, t, x, y, size, color, Paint.Align.CENTER);
        }

        private void text(Canvas c, String t, float x, float y, float size, int color, Paint.Align align) {
            p.setTextSize(size); p.setColor(color); p.setTextAlign(align);
            if (color != 0xff081322) p.setShadowLayer(3, 0, 1, 0xc0000000);
            c.drawText(t, x, y, p);
            p.clearShadowLayer();
        }

        @Override public boolean onTouchEvent(MotionEvent e) { return touch(e, getWidth() / 800f, getHeight() / 480f); }
    }

    // ---- touch -------------------------------------------------------------------------------------------------------
    private void automatic(boolean enable) {
        if (auto == enable) return;
        auto = enable; cameraChanged = hudDirty = true;
        if (enable) { chipsShown = false; tests = 0; }
        prefs.edit().putBoolean("automatic_camera", enable).apply();
    }

    private boolean loadingTouch;
    private boolean touch(MotionEvent e, float sx, float sy) {
        // Never let a press on the loading screen land on a newly revealed control.
        if (e.getActionMasked() == MotionEvent.ACTION_DOWN) {
            loadingTouch = !frameGate.ready() || failure != null;
            if (loadingTouch) { downX = e.getX(); downY = e.getY(); }
        }
        if (loadingTouch) {
            if (e.getActionMasked() == MotionEvent.ACTION_UP && onExit != null &&
                    barKey(downX / sx, downY / sy) == BACK && barKey(e.getX() / sx, e.getY() / sy) == BACK) onExit.run();
            return true;
        }
        long now = SystemClock.elapsedRealtime();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                touchDown = true; dragging = false; pinching = false; yawVel = pitchVel = 0;
                lastX = downX = e.getX(); lastY = downY = e.getY(); downAt = now;
                removeCallbacks(this); post(this);
                return true;
            case MotionEvent.ACTION_POINTER_DOWN:
                if (e.getPointerCount() == 2) { automatic(false); pinching = true; pinchStart = spread(e); distStart = dist; }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (pinching && e.getPointerCount() >= 2) {
                    float sp = spread(e);
                    cameraChanged = true;
                    if (pinchStart > 10) dist = Math.max(4.0f, Math.min(12f, distStart * pinchStart / sp));
                    return true;
                }
                float dx = e.getX() - lastX, dy = e.getY() - lastY;
                if (!dragging && Math.hypot(e.getX() - downX, e.getY() - downY) > 12 * sx && !onControl(downX / sx, downY / sy)) dragging = true;
                if (dragging) {
                    automatic(false); cameraChanged = true;
                    float dts = Math.max(0.008f, (now - downAt) / 1000f); downAt = now;
                    float dyaw = -dx / sx * 0.45f, dpitch = dy / sy * 0.3f;
                    yaw += dyaw; pitch = clampPitch(pitch + dpitch);
                    yawVel = yawVel * 0.5f + dyaw / dts * 0.5f; pitchVel = pitchVel * 0.5f + dpitch / dts * 0.5f;
                }
                lastX = e.getX(); lastY = e.getY();
                return true;
            case MotionEvent.ACTION_POINTER_UP:
                return true;
            case MotionEvent.ACTION_UP:
                touchDown = false;
                if (!dragging && !pinching) {
                    tap(e.getX() / sx, e.getY() / sy);
                    hud.invalidate();
                    if (running) { removeCallbacks(this); post(this); }
                    yawVel = pitchVel = 0;
                } else if (now - downAt > 80) { yawVel = pitchVel = 0; }   // released after holding still: no fling
                dragging = pinching = false;
                return true;
            case MotionEvent.ACTION_CANCEL:
                touchDown = dragging = pinching = false; yawVel = pitchVel = 0;
                return true;
        }
        return false;
    }

    private static float spread(MotionEvent e) { return (float) Math.hypot(e.getX(0) - e.getX(1), e.getY(0) - e.getY(1)); }

    private boolean onControl(float x, float y) {
        if (paletteOpen && x >= PAL_L && x <= PAL_R && y >= PAL_T && y <= PAL_T + 12 + CarPaint.COUNT * PAL_ROW) return true;
        if (sceneOpen && x >= BGL_L && x <= BGL_R && y >= PAL_T && y <= PAL_T + 12 + CarScene.COUNT * PAL_ROW) return true;
        return chipsShown && y >= OPEN_Y - 4 || y <= BAR_H;
    }

    private void tap(float x, float y) {
        if (cinematic) { automatic(false); return; }
        int key = barKey(x, y);
        if (y <= BAR_H) {
            boolean showPaint = key == PAINT && !paletteOpen, showScene = key == SCENE && !sceneOpen;
            paletteOpen = showPaint; sceneOpen = showScene;
            if (key == BACK) { if (onExit != null) onExit.run(); }
            else if (key == PLATE) plateDialog();
            else if (key == CONTROLS) { automatic(false); chipsShown = !chipsShown; }
            else if (key == AUTO) automatic(!auto);
            else if (key >= CAMERA) {
                automatic(false);
                float[] view = VIEWS[key - CAMERA];
                yaw = view[0]; pitch = view[1]; dist = view[2]; cameraChanged = true;
            }
            return;
        }
        if (sceneOpen || paletteOpen) {
            int row = (int) Math.floor((y - paletteRow(0)) / PAL_ROW);
            if (sceneOpen && x >= BGL_L && x <= BGL_R && row >= 0 && row < CarScene.COUNT) {
                loadBackdrop(getContext().getApplicationContext(), row);
            } else if (paletteOpen && x >= PAL_L && x <= PAL_R && row >= 0 && row < CarPaint.COUNT) {
                paint = row; applyPaint();
                prefs.edit().putInt("paint", paint).apply();
                gl.requestRender();
            }
            sceneOpen = paletteOpen = false;
            return;
        }
        if (chipsShown && y >= OPEN_Y && y <= OPEN_Y + CHIP_H) {
            for (int i = 0; i < OPEN_TESTS.length; i++) if (x >= openX(i) && x <= openX(i) + openW()) { tests ^= OPEN_TESTS[i]; return; }
            return;
        }
        if (chipsShown && y >= CHIP_Y && y <= CHIP_Y + CHIP_H) {
            for (int i = 0; i < CHIP_TESTS.length; i++) if (x >= chipX(i) && x <= chipX(i) + chipW()) {
                int t = CHIP_TESTS[i];
                tests ^= t;
                if ((tests & t) != 0) {   // one turn signal at a time, like the stalk
                    if (t == CarState.TEST_LEFT) tests &= ~CarState.TEST_RIGHT;
                    if (t == CarState.TEST_RIGHT) tests &= ~CarState.TEST_LEFT;
                }
                return;
            }
            return;
        }
        if (auto) { automatic(false); return; }
        chipsShown = !chipsShown;   // a tap on the car / empty screen shows or hides the test buttons
    }

    /** Test buttons are for this visit only. */
    void clearTests() { tests = 0; }
}
