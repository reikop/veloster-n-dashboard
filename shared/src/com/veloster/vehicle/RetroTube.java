package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/** Short, silent CRT sync disturbances. Only active frames composite the glass and its live instruments. */
final class RetroTube {
    static final int MIN_GAP=25000, MAX_GAP=45000, BURST_MS=220;
    static final int COLS=14, ROWS=18;
    private RetroFascia.Screen screen;
    private long due=-1, last=-1;
    private float phase, strength;
    private int seed;
    private Raster raster;

    void trim(){
        if(raster!=null){ClusterKit.recycle(raster.image);raster=null;}
        screen=null;
        due=last=-1;
        strength=0;
    }

    private static int mix(int x){
        x^=x>>>16;x*=0x7feb352d;x^=x>>>15;x*=0x846ca68b;
        return x^(x>>>16);
    }

    void update(RetroFascia.Screen face,float entry,float speed,long now){
        if(face!=screen){trim();screen=face;}
        if(face==null)return;
        strength=0;
        if(last<0||now<last||now-last>1000)due=-1;
        last=now;
        if(entry<1){
            due=-1;
            // Noise follows the expanding image. The power-on bloom remains a single separate event.
            phase=(entry-.17f)/.34f;
            if(phase<=0||phase>=1)return;
        }else{
            if(!(speed>0)||Float.isInfinite(speed)){due=-1;return;}
            if(due<0||now>=due+BURST_MS){
                due=now+MIN_GAP+(mix((int)now)&0x7fffffff)%(MAX_GAP-MIN_GAP+1);
                return;
            }
            if(now<=due)return;
            phase=(now-due)/(float)BURST_MS;
        }
        strength=4*phase*(1-phase)*(entry<1?1f:.54f);
        seed=mix((int)(now/33));
    }

    boolean active(){return strength>0;}

    // A reusable local surface for the selected display. All four edges stay pinned to the bezel.
    private static final class Raster {
        final Bitmap image;
        final Canvas layer;
        final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
        final float[] grid=new float[(COLS+1)*(ROWS+1)*2];
        final float[] dots=new float[2*1600], flecks=new float[4*30];

        Raster(RetroFascia.Screen face){
            // openScreen fills this entire crop from the opaque plate before drawing the live digits.
            image=ClusterKit.opaqueBitmap((int)(face.rx*2),(int)(face.ry*2));
            layer=new Canvas(image);
            layer.translate(face.rx-face.x,face.ry-face.y);
        }
    }

    Canvas begin(Canvas target){
        if(!active())return target;
        if(raster==null)raster=new Raster(screen);
        return raster.layer;
    }

    /** Bow the grid slightly, then send one short horizontal sync error down the glass. */
    void mesh(float[] xy){
        int k=0;
        for(int j=0;j<=ROWS;j++){
            float v=2f*j/ROWS-1, vy=1-v*v;
            float band=Math.max(0,1-Math.abs(v+1.2f-2.4f*phase)*3.5f);
            float pull=vy*(1.6f*(float)Math.sin(5*v+phase*9)+band*(4.6f+(mix(seed+j)>>30)));
            for(int i=0;i<=COLS;i++){
                float u=2f*i/COLS-1, ux=1-u*u;
                xy[k++]=screen.x+screen.rx*u+strength*ux*(u*(6-13*v*v)+pull);
                xy[k++]=screen.y+screen.ry*v+strength*vy*v*(5-12*u*u);
            }
        }
    }

    void finish(Canvas target){
        if(!active())return;
        Raster r=raster;
        mesh(r.grid);
        r.paint.setColor(0xffffffff);
        target.drawBitmapMesh(r.image,COLS,ROWS,r.grid,0,null,0,r.paint);

        // Sparse phosphor specks and a few broken, short flecks. The pattern changes at most 30 times/s.
        int bits=seed;
        int count=Math.min(r.dots.length/2,(int)(screen.rx*screen.ry*.020f))&~1;
        for(int i=0;i<count*2;i+=2){
            bits=mix(bits+0x9e3779b9);
            r.dots[i]=screen.x+(bits>>16)*(screen.rx/32768);
            r.dots[i+1]=screen.y+(short)bits*(screen.ry/32768);
        }
        r.paint.setStrokeWidth(1.5f);
        r.paint.setColor(0x00befaea|((int)(88*strength)<<24));
        target.drawPoints(r.dots,0,count,r.paint);
        r.paint.setColor((int)(112*strength)<<24);
        target.drawPoints(r.dots,count,count,r.paint);
        for(int i=0;i<r.flecks.length;i+=4){
            float x=r.dots[i],y=r.dots[i+1];
            r.flecks[i]=x;r.flecks[i+1]=y;
            r.flecks[i+2]=x+2+(mix(seed+i)&7);r.flecks[i+3]=y;
        }
        r.paint.setStrokeWidth(1.3f);
        r.paint.setColor(0x00e5fff9|((int)(102*strength)<<24));
        target.drawLines(r.flecks,0,r.flecks.length,r.paint);
    }
}
