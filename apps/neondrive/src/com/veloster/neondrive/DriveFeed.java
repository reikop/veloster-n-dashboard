package com.veloster.neondrive;

/**
 * Page interest in the dashboard's single, ignition-gated vehicle input. Only start/stop run on
 * the UI thread. The reader observes active() and DriveSignals synchronizes delivery with snapshots.
 * No view or Context is held by the process-wide input.
 */
public final class DriveFeed {
    private static final DriveSignals SIGNALS = new DriveSignals();
    private static volatile int viewers;
    private boolean running;

    public static boolean active() { return viewers != 0; }
    public static DriveSignals signals() { return SIGNALS; }

    public void start() {
        if (!running) { running = true; viewers++; }
    }

    public void stop() {
        if (running) { running = false; viewers--; }
    }

    /** Gear and rear camera are change notifications, so retain them even between visits.
     * HSCAN is periodic. Decode its extra fields only while a page needs them. */
    public static void record(int function, byte[] data, long receivedAt) {
        if (active() && data != null && DriveSignals.accepts(function, data.length))
            SIGNALS.record(function, data, receivedAt);
    }
}
