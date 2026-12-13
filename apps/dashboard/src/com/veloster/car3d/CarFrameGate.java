package com.veloster.car3d;

/** Publish each change after its GL swap. Keep the previous scene visible while a replacement loads. */
public final class CarFrameGate {
    private int serial, lastScene = -1; // GL thread only
    private volatile int queued = -1, visible = -1;

    public synchronized void surfaceCreated() {
        queued = visible = lastScene = -1;
    }

    /** GL is paused. Retry an unacknowledged swap on resume without replaying a completed entry. */
    public synchronized void paused() {
        if (queued != visible) { lastScene = -1; queued = -1; }
    }

    /** A negative scene indicates a partial frame. Ordinary camera movement needs no callbacks. */
    public int drawn(int scene) {
        if (scene < 0 || lastScene == scene) return -1;
        lastScene = scene;
        queued = ++serial;
        return queued;
    }

    /** A newer scene or a new surface invalidates an outstanding swap. */
    public synchronized boolean present(int ticket) {
        if (ticket < 0 || ticket != queued || ticket == visible) return false;
        visible = ticket;
        return true;
    }

    public boolean ready() { return visible >= 0; }
}
