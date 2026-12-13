package com.veloster.vehicle;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import java.io.IOException;
import java.io.InputStream;

/** Material and instrument openings, in RetroCluster.NAMES order. Only the selected face is resident. */
final class RetroFascia {
    private static final class Mount {
        final String asset;
        final float scaleX, scaleY, top;
        Mount(String name, float sx, float sy, float top) {
            asset = "retro/"+name+".jpg";
            scaleX = sx;
            scaleY = sy;
            this.top = top;
        }
    }

    // Origin of the instruments is (400,52). The stepped hoods leave different amounts of space
    // above and below the glass. Both circular layouts need uniform scaling to keep true circles.
    private static final Mount[] MOUNTS = {
        new Mount("blue",     .88f,.86f,102),
        new Mount("graphite", .91f,.91f, 72),
        new Mount("sport",    .93f,.83f,125),
        new Mount("alloy",    .90f,.89f, 77),
        new Mount("prism",    .92f,.83f, 94),
        new Mount("road",     .90f,.78f,100),
        new Mount("gold",     .91f,.91f, 85),
        new Mount("walnut",   .90f,.90f, 80),
        new Mount("teal",     .93f,.80f,105)
    };

    /** The fixed dial marks, live telemetry and entry lights must use precisely the same transform. */
    static void align(Canvas c, int style) {
        Mount m=MOUNTS[style];
        c.translate(400*(1-m.scaleX),m.top-52*m.scaleY);
        c.scale(m.scaleX,m.scaleY);
    }

    // Only the glass opens. The dashboard, side keys and surrounding gauges stay in place.
    static final class Screen {
        final float x,y,rx,ry;
        Screen(float x,float y,float rx,float ry){this.x=x;this.y=y;this.rx=rx;this.ry=ry;}
        void clip(Canvas c){c.clipRect(x-rx,y-ry,x+rx,y+ry);}
        static final float SETTLED=.51f;
        static float ease(float t,float start,float duration){
            float f=Math.min(1,Math.max(0,(t-start)/duration));
            return f*f*(3-2*f);
        }
        // The horizontal deflection comes up first. A small overscan settles back into the bezel.
        static float width(float t){return .008f+1.011f*ease(t,.065f,.23f)-.019f*ease(t,.295f,.215f);}
        static float height(float t){return .012f+1.031f*ease(t,.113f,.23f)-.043f*ease(t,.343f,.167f);}
    }
    static final Screen RAINBOW=new Screen(400,240,248,176);
    static final Screen ROAD=new Screen(301,241,263,177);
    static final Screen VFD=new Screen(400,258,380,205);
    static Screen screen(int style){
        return style==4?RAINBOW:style==5?ROAD:style==DashboardPage.RETRO_VFD?VFD:null;
    }

    // The cached plate is already in mounted coordinates. Undo just that mount for the glass pass.
    static void unalign(Canvas c,int style){
        Mount m=MOUNTS[style];
        c.scale(1/m.scaleX,1/m.scaleY);
        c.translate(400*(m.scaleX-1),52*m.scaleY-m.top);
    }

    /** Decode directly into the writable unlit layer. No additional full-size texture is kept. */
    static Bitmap plate(AssetManager assets, int style) {
        if (assets != null) {
            String path=MOUNTS[style].asset;
            try {
                BitmapFactory.Options opts=new BitmapFactory.Options();
                opts.inMutable=true;
                InputStream in=assets.open(path);
                Bitmap face;
                try { face=BitmapFactory.decodeStream(in,null,opts); }
                finally { in.close(); }
                if (face!=null && face.getWidth()==800 && face.getHeight()==428) return face;
                ClusterKit.recycle(face);
            } catch(IOException e) {
                android.util.Log.w("Retro",path,e);
            }
        }
        Bitmap plain=ClusterKit.bitmap(800,428);
        plain.eraseColor(0xff121416);
        return plain;
    }

    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private static final int[] STEEL={0xff494c4f,0xffced2d0,0xff6b747b,0xff20242a,0xff111417,0xff606467,0xffcacac1,0xff42454a};
    private static final int[] BRASS={0xff735239,0xffffe7b2,0xff9c7752,0xff473727,0xff271b14,0xff86603a,0xffffdc95,0xff50351e};
    private static final float[] RIM={0,.06f,.17f,.41f,.58f,.80f,.955f,1};
    private static final float[] LENS={0,.12f,.45f,.48f,1};
    private static final int[] GLASS={0x01000000,0x0fbdcbd4,0x04abc8d6,0x02000000,0x0c2b4b57};
    private static final float[] KEY={0,.05f,.16f,.85f,.96f,1};
    private static final int[] RUBBER={0xff747879,0xff404347,0xff2c3033,0xff1d1f21,0xff121416,0xff08090b};

    // These are applied once on the software cache canvas, never on the animated layer.
    private void finish(float l,float t,float r,float b,int[] colors,float[] stops) {
        paint.setColor(0xffffffff);
        paint.setShader(new LinearGradient(l,t,r,b,colors,stops,Shader.TileMode.CLAMP));
    }

    private void panel(Canvas c,float l,float t,float r,float b,float rad,int color) {
        paint.setColor(color);
        rect.set(l,t,r,b);
        c.drawRoundRect(rect,rad,rad,paint);
    }

    void window(Canvas c,float l,float t,float r,float b,float rad,int glass) {
        panel(c,l-3,t-1,r+3,b+4,rad+3,0x75000000);
        panel(c,l-2,t-2,r+2,b+2,rad+2,0xff08090a);
        panel(c,l-1,t+1,r+1,b+1,rad+1,0xff505153);
        panel(c,l,t,r,b,rad,glass);
        finish(l,t,l+(b-t)*.28f,b,GLASS,LENS);
        c.drawRoundRect(rect,rad,rad,paint);
        paint.setShader(null);
    }

    void key(Canvas c,float l,float t,float r,float b) {
        panel(c,l-2,t-2,r+2,b+3,6,0xff050608);
        finish(l,t,l,b,RUBBER,KEY);
        rect.set(l,t,r,b);
        c.drawRoundRect(rect,4,4,paint);
        paint.setShader(null);
    }

    /** Rolled metal ferrule and a recessed black rubber gasket. */
    void bezel(Canvas c,float x,float y,float radius,boolean brass) {
        paint.setColor(0x88000000);
        c.drawCircle(x,y+3,radius+2,paint);
        paint.setColor(0xff0e0e0f);
        c.drawCircle(x,y,radius+1,paint);
        finish(x-radius*.28f,y-radius,x+radius*.28f,y+radius,brass?BRASS:STEEL,RIM);
        c.drawCircle(x,y,radius,paint);
        finish(x,y+radius,x,y-radius,brass?BRASS:STEEL,RIM);
        c.drawCircle(x,y,radius-3,paint);
        paint.setShader(null);
        paint.setColor(0xff050606);
        c.drawCircle(x,y,radius-5,paint);
    }
}
