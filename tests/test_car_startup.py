"""Restore My Car while the window is still unattached, as on an API 17 cold start."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_car_gl_lifecycle import CAR, ROOT
from test_quick_entry_runtime import java_tools


HARNESS = """package com.veloster.car3d;
import java.io.*;
import java.util.concurrent.*;

public class Startup {
    static final BlockingQueue<Runnable> main = new LinkedBlockingQueue<>();
    static class Looper { static Looper getMainLooper(){ return new Looper(); } }
    static class Handler {
        Handler(Looper loop) { assert loop != null; }
        boolean post(Runnable job) { return main.offer(job); }
    }
    // Before attachment, View.post on the loader goes to a thread-local queue that
    // the window's main-thread traversal will never drain.
    boolean post(Runnable job) { throw new AssertionError("worker posted via unattached View"); }
    static class Context {
        final File root;
        Context(String dir){ root = new File(dir); }
        Context getAssets(){ return this; }
        InputStream open(String path) throws IOException { return new FileInputStream(new File(root, path)); }
    }
    static class Bitmap { void recycle(){} }
    static Bitmap bitmap(Context app, String path) { return new Bitmap(); }
    static class SystemClock { static long elapsedRealtime(){ return 100; } }
    static class UiText { static String t(String s){ return s; } }
    final Startup renderer=this, hud=this, gl=this;
    int scene, renders;
    void invalidate(){}
    void requestRender(){ renders++; }
    void setAsphalt(Bitmap b){}
    void setModel(CarModel m, Bitmap base, Bitmap glow){ assert m.triangles > 0; }
    void setBackdrop(int which, Bitmap image, java.nio.ByteBuffer[] cube){ assert cube.length == 6; }

    // LOADER

    void run(Context app, boolean skyFirst) throws Exception {
        running = true;
        try {
            if (skyFirst) loadBackdrop(app, CarScene.TRACK); else load(app);
            Runnable first = main.poll(5, TimeUnit.SECONDS);
            assert first != null : "first completion lost";
            if (skyFirst) load(app); else loadBackdrop(app, CarScene.TRACK);
            Runnable second = main.poll(5, TimeUnit.SECONDS);
            assert second != null : "second completion lost";
            // The UI can be busy with startup until both workers have finished.
            first.run(); second.run();
            assert failure == null && meshPrepared && environmentPrepared;
            assert scene == CarScene.TRACK && renders > 0;
        } finally { backdropLoader.shutdownNow(); }
    }
    public static void main(String[] args) throws Exception {
        Context app = new Context(args[0]);
        new Startup().run(app, true);
        new Startup().run(app, false);
    }
}
"""


class CarStartupTests(unittest.TestCase):
    def test_loaders_finish_before_view_attachment(self):
        java, javac = java_tools()
        source = (CAR / 'CarView.java').read_text(encoding='utf-8')
        # Compile the two actual worker paths with just the Android-facing objects replaced.
        fields = source.split('private final SharedPreferences prefs;', 1)[1].split('private int tests,', 1)[0]
        fields += source[source.index('private final ExecutorService backdropLoader'):source.index('private long lastFrame')]
        loaders = source[source.index('private void load(final Context'):source.index('private static Bitmap bitmap(')]
        with tempfile.TemporaryDirectory() as tmp:
            files = [CAR / (name + '.java') for name in ('CarModel', 'CarScene', 'CarFrameGate')]
            for name, text in {
                'Startup': HARNESS.replace('// LOADER', fields + loaders),
                'Log': '''package android.util;
                    public class Log { public static void i(String tag,String message){}
                    public static void w(String tag,String message,Throwable t){}
                    public static void e(String tag,String message,Throwable t){} }''',
                'ErrorLog': '''package com.veloster.diagnostics;
                    public class ErrorLog { public static void record(String tag,Throwable t){throw new AssertionError(t);} }''',
            }.items():
                file = Path(tmp, name + '.java')
                file.write_text(text, encoding='utf-8')
                files.append(file)
            subprocess.run([javac, '-encoding', 'UTF-8', '-d', tmp, *map(str, files)], check=True)
            subprocess.run([java, '-ea', '-cp', tmp, 'com.veloster.car3d.Startup',
                            str(ROOT / 'apps/dashboard/assets')], check=True, timeout=25)
