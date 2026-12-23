package com.veloster.carplayhub;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;

/** Line icons for the head unit. Draw at the requested size without bitmap scaling. */
final class HubIcon extends Drawable {
    enum Kind { BRAND, EQ, SUN, BACK, NEXT, CLOSE, HELP, WORLD, EDIT, APPS, EDGE, STAR, RADIO, BT,
        UPDATE, USB, ENGINEER, POWER, SETTINGS, STORAGE, CODE, ADD, CHECK }

    private final Kind kind;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();

    HubIcon(Kind kind, int color, int size) {
        this.kind = kind;
        setBounds(0, 0, size, size);
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1.9f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setStrokeJoin(Paint.Join.ROUND);
    }

    private void line(Canvas c, float x, float y, float xx, float yy) {
        c.drawLine(x, y, xx, yy, paint);
    }
    private void box(Canvas c, float l, float t, float r, float b, float radius) {
        rect.set(l, t, r, b);
        c.drawRoundRect(rect, radius, radius, paint);
    }
    private void dot(Canvas c, float x, float y, float r) {
        paint.setStyle(Paint.Style.FILL);
        c.drawCircle(x, y, r, paint);
        paint.setStyle(Paint.Style.STROKE);
    }
    private void arc(Canvas c, float x, float y, float r, float start, float sweep) {
        rect.set(x-r, y-r, x+r, y+r);
        c.drawArc(rect, start, sweep, false, paint);
    }

    @Override public void draw(Canvas c) {
        c.save();
        c.translate(getBounds().left, getBounds().top);
        c.scale(getBounds().width()/32f, getBounds().height()/32f);
        path.rewind();
        switch (kind) {
            case EQ:
                for(int i=0;i<3;i++){int x=6+i*10;line(c,x,5,x,27);dot(c,x,i==1?11:20,3);}
                break;
            case SUN:
                c.drawCircle(16,16,6,paint);
                for(int i=0;i<8;i++){
                    line(c,16,3,16,6);
                    c.rotate(45,16,16);
                }
                break;
            case BRAND:
                paint.setStyle(Paint.Style.FILL);
                for (int i=0; i<3; i++) {
                    paint.setColor(i==0 ? Look.RED : i==1 ? Look.ICE : Look.TXT);
                    path.rewind();
                    path.moveTo(0, 26); path.lineTo(9, 6); path.lineTo(15, 6); path.lineTo(6, 26);
                    path.close(); c.drawPath(path, paint); c.translate(8, 0);
                }
                break;
            case BACK: case NEXT:
                if (kind==Kind.BACK) c.rotate(180, 16, 16);
                path.moveTo(11, 6); path.lineTo(21, 16); path.lineTo(11, 26); c.drawPath(path, paint);
                break;
            case CLOSE:
                line(c, 6, 6, 26, 26); line(c, 26, 6, 6, 26); break;
            case HELP:
                c.drawCircle(16, 16, 13, paint);
                arc(c,16,13,4,-165,255); line(c,16,17,16,19); dot(c,16,23,1.35f); break;
            case WORLD:
                c.drawCircle(16,16,13,paint); rect.set(10,3,22,29); c.drawOval(rect,paint);
                line(c,4,12,28,12); line(c,4,20,28,20); break;
            case EDIT:
                path.moveTo(4,28); path.lineTo(6,20); path.lineTo(22,4); path.lineTo(28,10);
                path.lineTo(12,26); path.close(); c.drawPath(path,paint);
                line(c,18,8,24,14); line(c,19,28,28,28); break;
            case APPS:
                for(int x=4;x<=18;x+=14)for(int y=4;y<=18;y+=14)box(c,x,y,x+10,y+10,2);
                break;
            case EDGE:
                box(c,3,6,29,26,4); box(c,18,11,29,21,4); dot(c,23.5f,16,1.6f);
                line(c,8,14,8,18); break;
            case STAR:
                for(int i=0;i<10;i++){
                    double a=i*Math.PI/5; float r=(i%2==0)?14:7.6f;
                    float x=16+r*(float)Math.sin(a), y=16-r*(float)Math.cos(a);
                    if(i==0) path.moveTo(x,y); else path.lineTo(x,y);
                }
                path.close(); c.drawPath(path,paint); break;
            case RADIO:
                dot(c,16,16,3);
                for(int side=0; side<2; side++){
                    arc(c,16,16,8,-45,90); arc(c,16,16,13,-48,96);
                    c.rotate(180,16,16);
                }
                break;
            case BT:
                path.moveTo(7,8); path.lineTo(24,22); path.lineTo(16,29);
                path.lineTo(16,3); path.lineTo(24,10); path.lineTo(7,24); c.drawPath(path,paint); break;
            case UPDATE:
                line(c,16,3,16,20); line(c,9,13,16,20); line(c,16,20,23,13);
                path.moveTo(4,19); path.lineTo(4,26); path.lineTo(28,26); path.lineTo(28,19);
                c.drawPath(path,paint); break;
            case USB:
                line(c,16,4,16,24); line(c,12,8,16,3); line(c,20,8,16,3);
                line(c,16,22,7,17); line(c,7,17,7,13); dot(c,7,12,2.4f);
                line(c,16,18,25,13); line(c,25,13,25,10); box(c,23,6,27,10,0);
                c.drawCircle(16,26,2.8f,paint); break;
            case ENGINEER:
                for(int i=0; i<3; i++){
                    float x=6+i*10, y=i==1?21:11;
                    line(c,x,5,x,y-4); line(c,x,y+4,x,27); c.drawCircle(x,y,3.5f,paint);
                }
                break;
            case POWER:
                arc(c,16,17,11.7f,-53,286); line(c,16,3,16,15); break;
            case SETTINGS:
                c.drawCircle(16,16,10,paint); c.drawCircle(16,16,4,paint);
                for(int i=0; i<8; i++){line(c,16,3,16,6);c.rotate(45,16,16);} break;
            case STORAGE:
                box(c,3,5,29,27,4); line(c,3,16,29,16);dot(c,9,10.5f,1.5f);dot(c,9,21.5f,1.5f); break;
            case CODE:
                line(c,9,9,2,16); line(c,2,16,9,23); line(c,23,9,30,16);
                line(c,30,16,23,23); line(c,19,5,13,27); break;
            case ADD:
                line(c,16,5,16,27); line(c,5,16,27,16); break;
            case CHECK:
                line(c,4,16,12,24);line(c,12,24,28,8);break;
        }
        c.restore();
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); invalidateSelf(); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
