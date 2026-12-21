package com.veloster.neondrive;

import android.content.Context;
import android.view.View;

/** Neon Drive shares the dashboard's vehicle input and now-playing state. */
public final class NeonDrivePage {
    private final DriveFeed feed = new DriveFeed();
    private final NeonView view;
    private boolean running;

    public NeonDrivePage(Context context, Runnable onExit) { this(context, onExit, null); }

    /** media: the dashboard's now-playing state (its receiver keeps running while the page is up), or null for an own one. */
    public NeonDrivePage(Context context, Runnable onExit, com.veloster.vehicle.MediaState media) {
        view = new NeonView(context, DriveFeed.signals(), "jsn_kr".equals(android.os.Build.PRODUCT), media);
        view.setExit(onExit);
    }
    public View view() { return view; }
    public void start() { if (running) return; running = true; feed.start(); view.resume(); }
    public void stop() { if (!running) return; running = false; view.pause(); feed.stop(); }
}
