package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** Five fixed Pro-1 lamp patterns traced from apps/dashboard/art/pro1.png. */
final class TaxiHorse {
    static final float LEFT=69, TOP=162, SCALE=.70f;
    private static final float WIDTH = 3.5f;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int frame = -1;
    private long switchedAt;

    TaxiHorse() {
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
    }

    void reset() { frame = -1; }

    void draw(Canvas c, int state, float speed, long now) {
        draw(c,state,speed,now,1);
    }

    void draw(Canvas c, int state, float speed, long now, float light) {
        draw(c,state,speed,now,light,1);
    }

    void draw(Canvas c, int state, float speed, long now, float light, float entry) {
        int hold = state == TaxiMeter.HIRED ? TaxiMeter.horseStepMs(speed) : 0;
        if (hold == 0) {
            reset();
        } else if (frame < 0 || now < switchedAt) {
            frame = 0;
            switchedAt = now;
        } else if (now-switchedAt >= hold) {
            frame = (frame+1) % Lamps.POSES.length;
            switchedAt = now - (now-switchedAt) % hold;
        }

        // Hold the last complete pose at rest. Inactive lamps stay visible under the glass.
        Path lit = Lamps.POSES[frame < 0 ? Lamps.POSES.length-1 : frame];
        if(state!=TaxiMeter.HIRED&&entry<.65f) {
            float run=Math.max(0,Math.min(1,(entry-.12f)/.42f));
            lit=Lamps.POSES[Math.min(Lamps.POSES.length-1,(int)(run*Lamps.POSES.length))];
        }
        c.save();
        c.translate(LEFT,TOP);
        c.scale(SCALE,SCALE);
        stroke(c,Lamps.GLASS,WIDTH,0xff25373b);
        stroke(c,lit,8,dim(0x1510dcff,light));
        stroke(c,lit,5,dim(0x3623eaff,light));
        stroke(c,lit,WIDTH,dim(0xff78f6ff,light));
        c.restore();
    }

    private static int dim(int color,float light) {
        return (color&0xffffff)|(Math.round((color>>>24)*light)<<24);
    }

    private void stroke(Canvas c, Path path, float width, int color) {
        pen.setStrokeWidth(width);
        pen.setColor(color);
        c.drawPath(path,pen);
    }

    // Build once at first use. Use the panel's 180 x 135 coordinates so older Android
    // renderers never have to enlarge a path rasterized at the GIF's 72 x 54 resolution.
    private static final class Lamps {
        static final Path GLASS = new Path();
        static final Path[] POSES = { new Path(), new Path(), new Path(), new Path(), new Path() };

        static {
            Path reach = POSES[0];
            reach.moveTo(54,70); reach.lineTo(49.5f,74);
            reach.moveTo(35,84); reach.quadTo(25,95,20,103);
            reach.moveTo(144,85); reach.lineTo(149,92); reach.lineTo(150,128);
            reach.moveTo(146,46); reach.quadTo(163,45,168,38);
            hoof(reach,38.5f,107.5f);

            Path push = POSES[1];
            push.moveTo(56.5f,82); push.lineTo(51,113); push.lineTo(48,118);
            push.moveTo(138,74); push.lineTo(150,78); push.lineTo(159,96);
            hoof(push,66,114);

            Path fold = POSES[2];
            fold.moveTo(64,82); fold.lineTo(61,96); fold.quadTo(66,105,74,105);
            fold.moveTo(112,76); fold.lineTo(111,87); fold.lineTo(90,108);
            hoof(fold,122,121);

            Path tuck = POSES[3];
            tuck.moveTo(73.5f,82); tuck.lineTo(75,100); tuck.quadTo(86,101,93,96);
            tuck.moveTo(135,81); tuck.lineTo(138,86); tuck.lineTo(132.5f,109);
            hoof(tuck,95.5f,119);

            Path land = POSES[4];
            land.moveTo(48,67); land.lineTo(41,71); land.lineTo(40,96);
            land.moveTo(123,83); land.lineTo(121,100); land.lineTo(108,128);
            hoof(land,9,108.5f);

            // The lower tail lamp is shared by the last three poses.
            Path tail = new Path();
            tail.moveTo(149,57); tail.quadTo(160,63.5f,169,63);
            GLASS.addPath(tail);
            Path body = outline();
            for (int i=0;i<POSES.length;i++) {
                GLASS.addPath(POSES[i]);
                if (i>=2) POSES[i].addPath(tail);
                POSES[i].addPath(body);
            }
        }

        private static void hoof(Path path, float x, float y) {
            path.moveTo(x-1.5f,y+1.5f);
            path.lineTo(x+1.5f,y-1.5f);
        }

        // Keep the same chest, head, mane, back and belly lit even in the first exposure.
        private static Path outline() {
            Path p = new Path();
            p.moveTo(66,64);
            p.cubicTo(75,73,60,79,59,68);
            p.cubicTo(56,46,52,33,44,29);
            p.quadTo(39,32,32,31);
            p.quadTo(23,38,21,32.5f);
            p.lineTo(28,22); p.lineTo(33,19.5f);
            p.lineTo(33,11); p.lineTo(37,17.5f);
            p.cubicTo(55,12,59,40,69,39);
            p.cubicTo(83,37,95,48,110,41);
            p.quadTo(122,35,139,52);
            p.quadTo(142,62,125,73);
            p.cubicTo(113,73,117,52,104,65);
            p.quadTo(91,79,77,71);
            p.moveTo(30,24); p.lineTo(31,24);
            p.moveTo(47,17); p.lineTo(59,19);
            p.moveTo(55,24); p.quadTo(60,26,65,23.5f);
            p.moveTo(60,30); p.quadTo(65,33,70,29);
            return p;
        }
    }
}
