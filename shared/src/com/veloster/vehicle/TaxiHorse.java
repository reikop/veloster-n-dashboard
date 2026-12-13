package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Five switched leg patterns and a steady outline, like a Pro-1 meter. */
final class TaxiHorse {
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path outline = new Path(), unlit = new Path();
    private final Path[] legs = new Path[6]; // Rest, followed by the five running positions.
    private int pose;
    private long switchedAt;

    TaxiHorse() {
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);

        // One fixed line from the chest around the head, back and haunch to the belly.
        outline.moveTo(56,60);
        outline.cubicTo(63,66,51,71,51,62);
        outline.cubicTo(50,47,45,35,39,33);
        outline.quadTo(35,36,29,35);
        outline.quadTo(21,41,19,36);
        outline.lineTo(26,27);
        outline.lineTo(30,25);
        outline.lineTo(30,19);
        outline.lineTo(33,24);
        outline.cubicTo(47,19,51,40,59,40);
        outline.cubicTo(69,38,80,46,94,39);
        outline.quadTo(101,35,116,46);
        outline.quadTo(118,55,104,65);
        outline.cubicTo(94,65,98,48,87,59);
        outline.quadTo(76,70,65,65);
        outline.moveTo(26,29); outline.lineTo(27,29);
        outline.moveTo(41,24); outline.lineTo(51,25);
        outline.moveTo(48,29); outline.quadTo(52,31,56,29);
        outline.moveTo(52,34); outline.quadTo(56,36,60,33);

        // Only one foreleg, one hind leg and one ground mark light up per step.
        // The first position shares its outline with the others to avoid a flash.
        for (int i=0; i<legs.length; i++) legs[i] = new Path();
        Path rest = legs[0];
        plantedForeleg(rest);
        plantedHindLeg(rest);
        tail(rest);

        Path reach = legs[1];
        reach.moveTo(48,66); reach.lineTo(43,70);
        reach.moveTo(34,76); reach.quadTo(25,85,20,93);
        plantedHindLeg(reach);
        reach.moveTo(120,42); reach.quadTo(135,41,139,34);
        mark(reach,34);

        Path push = legs[2];
        plantedForeleg(push);
        push.moveTo(115,63); push.lineTo(124,66); push.lineTo(132,81);
        mark(push,57);

        // Follow the running meter: the ground marks move from nose to tail.
        Path tuck = legs[3];
        tuck.moveTo(63,71); tuck.lineTo(64,84); tuck.quadTo(74,85,79,81);
        tuck.moveTo(112,69); tuck.lineTo(115,73); tuck.lineTo(110,92);
        mark(tuck,80);
        tail(tuck);

        Path fold = legs[4];
        fold.moveTo(55,71); fold.lineTo(52,83); fold.quadTo(59,92,63,91);
        fold.moveTo(95,67); fold.lineTo(93,75); fold.lineTo(75,93);
        mark(fold,102);
        tail(fold);

        Path land = legs[5];
        land.moveTo(43,63); land.lineTo(37,66); land.lineTo(36,86);
        land.moveTo(103,70); land.lineTo(101,83); land.lineTo(90,105);
        mark(land,11);
        tail(land);

        // All electrodes remain visible under the glass. Rest reuses two of them.
        for (int i=1; i<legs.length; i++) unlit.addPath(legs[i]);
    }

    private static void plantedForeleg(Path path) {
        path.moveTo(49,71); path.lineTo(44,98); path.lineTo(41,101);
    }

    private static void plantedHindLeg(Path path) {
        path.moveTo(119,71); path.lineTo(123,76); path.lineTo(124,105);
    }

    private static void mark(Path path, int x) {
        path.moveTo(x-1,97); path.lineTo(x+1,95);
    }

    private static void tail(Path path) {
        path.moveTo(122,50); path.quadTo(135,56,140,53);
    }

    void reset() { pose = 0; }

    void draw(Canvas c, int state, float speed, long now) {
        int hold = state == TaxiMeter.HIRED ? TaxiMeter.horseStepMs(speed) : 0;
        if (hold == 0) reset();
        else if (pose == 0 || now < switchedAt) {
            pose = 1;
            switchedAt = now;
        } else if (now-switchedAt >= hold) {
            // Keep the remainder between meter ticks, but never skip a pattern.
            pose = pose % (legs.length-1) + 1;
            switchedAt = now - (now-switchedAt) % hold;
        }

        c.save();
        c.translate(60,130);
        c.scale(1.32f,1.32f);
        boolean vacant = state == TaxiMeter.VACANT;
        pen.setColor(vacant ? 0xff19282b : 0xff25373b);
        pen.setStrokeWidth(2.6f);
        c.drawPath(unlit,pen);
        if (!vacant) {
            trace(c,10,0x0b10dcff);
            trace(c,6.5f,0x1910dcff);
            trace(c,4.5f,0x3923eaff);
        }
        trace(c,2.6f,vacant ? 0xff438b98 : 0xff78f6ff);
        c.restore();
    }

    private void trace(Canvas c, float width, int color) {
        pen.setColor(color);
        pen.setStrokeWidth(width);
        c.drawPath(outline,pen);
        c.drawPath(legs[pose],pen);
    }
}
