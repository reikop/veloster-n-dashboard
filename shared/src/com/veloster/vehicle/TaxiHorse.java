package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;

/** Plays the five original Pro-1 display crops in GIF order. */
final class TaxiHorse {
    private static final int FRAMES = 5;
    private final Rect source = new Rect();
    private final Rect bounds = new Rect(68,145,248,280);
    private int frame = -1;
    private long switchedAt;

    void reset() { frame = -1; }

    void draw(Canvas c, Bitmap strip, Paint paint, int state, float speed, long now) {
        if (strip == null) return;
        int hold = state == TaxiMeter.HIRED ? TaxiMeter.horseStepMs(speed) : 0;
        if (hold == 0) {
            reset();
        } else if (frame < 0 || now < switchedAt) {
            frame = 0;
            switchedAt = now;
        } else if (now-switchedAt >= hold) {
            frame = (frame+1) % FRAMES;
            switchedAt = now - (now-switchedAt) % hold;
        }

        // The first frame is only partially lit. Hold the last complete frame at rest.
        int height = strip.getHeight() / FRAMES;
        int top = (frame < 0 ? FRAMES-1 : frame) * height;
        source.set(0,top,strip.getWidth(),top+height);
        c.drawBitmap(strip,source,bounds,paint);
    }
}
