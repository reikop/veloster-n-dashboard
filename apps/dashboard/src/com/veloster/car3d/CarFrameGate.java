package com.veloster.car3d;

/** Publication of the first complete GL buffer to the HUD. An old surface must never release a new loading screen. */
public final class CarFrameGate {
    private volatile int surface;
    private volatile int visible = -1;
    private int queued = -1; // renderer thread only

    public void surfaceCreated() { surface++; }

    /** Call on the renderer thread after drawing. Return a ticket only once for this surface. */
    public int drawn(boolean complete) {
        if (!complete || queued == surface) return -1;
        queued = surface;
        return queued;
    }

    /** Call on the UI thread after the swap, while the page is still active. */
    public boolean present(int ticket) {
        if (ticket != surface || ticket == visible) return false;
        visible = ticket;
        return true;
    }

    public boolean ready() { return visible == surface; }
}
