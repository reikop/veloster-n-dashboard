package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;

/** Only the circular inlay moves. The bezel, illumination and surrounding keys stay fixed. */
final class ReceiverKnob {
    private static final class Dial {
        final int x,y,radius,touch;
        Dial(int x,int y,int radius,int touch){this.x=x;this.y=y;this.radius=radius;this.touch=touch;}
    }
    // Same order as CarAudioFace.DECKS. Kenwood uses a vertical rocker.
    private static final Dial[] DIALS={
        new Dial(94,282,38,53),new Dial(100,322,41,60),new Dial(156,306,51,60),
        new Dial(35,192,0,0),new Dial(78,369,33,47),new Dial(83,363,37,46)
    };
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private Bitmap rotor;
    private Dial dial;
    private float position;
    private long last=-1,rockerUntil;
    private int target=-1,rocker;
    private float startX,startY;
    private double angle,travel;
    private boolean vertical,moved,tracking;

    void clear(){
        rotor=ClusterKit.recycle(rotor);
        tracking=false;
    }
    void reset(){
        clear();target=-1;last=-1;rockerUntil=0;
    }
    void build(Bitmap panel,int skin,int lamp){
        dial=DIALS[skin];
        if(dial.radius==0)return;
        int r=dial.radius,size=r*2;
        int[] pixels=new int[size*size];
        panel.getPixels(pixels,0,size,dial.x-r,dial.y-r,size,size);
        for(int y=0;y<size;y++)for(int x=0;x<size;x++){
            float dx=x+.5f-r,dy=y+.5f-r;
            if(dx*dx+dy*dy>r*r)pixels[y*size+x]=0;
        }
        rotor=ClusterKit.bitmap(size,size);
        rotor.setPixels(pixels,0,size,0,0,size,size);
        // NIGHTWAVE already has a white index, at -69 degrees on the source plate.
        if(skin==CarAudioFace.SILVER)return;
        Canvas c=new Canvas(rotor);
        paint.setColor(0xbb000000);paint.setStrokeWidth(6);
        c.drawLine(r,2,r,15,paint);
        paint.setColor(skin==CarAudioFace.MCINTOSH?0xffffe3a1:lamp);paint.setStrokeWidth(3);
        c.drawLine(r,3,r,14,paint);
        paint.setStrokeWidth(1);paint.setColor(0xdcffffff);
        c.drawLine(r-1,3,r-1,12,paint);
    }
    void draw(Canvas c,int skin,int level,long now){
        if(level!=target){
            if(target>=0&&level>=0){rocker=level>target?1:-1;rockerUntil=now+175;}
            else rockerUntil=0;
            target=level;
        }
        if(level<0){last=-1;return;}
        if(rotor==null){
            if(now<rockerUntil){
                paint.setColor(0x6660dcff);
                c.drawCircle(dial.x,dial.y-rocker*26,14,paint);
            }
            return;
        }
        long dt=now-last;
        if(last<0||dt<0||dt>300)position=level;
        else position+=(level-position)*(1-(float)Math.exp(-dt/56f));
        if(Math.abs(position-level)<.015f)position=level;
        last=now;
        float degrees=-135+270*position/VehicleVolume.MAX;
        c.save();
        c.rotate(degrees+(skin==CarAudioFace.SILVER?69:0),dial.x,dial.y);
        paint.setColor(0xffffffff);
        c.drawBitmap(rotor,dial.x-dial.radius,dial.y-dial.radius,paint);
        c.restore();
    }

    boolean begin(int skin,float x,float y){
        dial=DIALS[skin];
        startX=x-dial.x;startY=y-52-dial.y;
        float distance=startX*startX+startY*startY;
        tracking=dial.radius==0?Math.abs(startX)<=26&&Math.abs(startY)<=54:distance<=dial.touch*dial.touch;
        vertical=distance<dial.radius*dial.radius*.32f;
        angle=Math.atan2(startY,startX);travel=0;moved=false;
        return tracking;
    }
    void cancel(){tracking=false;}
    int drag(float x,float y,boolean up){
        if(!tracking)return 0;
        x-=dial.x;y-=52+dial.y;
        if(up)tracking=false;
        if(!moved&&Math.abs(x-startX)<8&&Math.abs(y-startY)<8){
            if(!up)return 0;
            float side=dial.radius==0?-startY:startX;
            return side>4?1:side< -4?-1:0;
        }
        moved=true;
        if(dial.radius==0)return 0;
        if(vertical){
            // A drag starting near the shaft has no stable angle.
            travel+=(startY-y)/13f;
            startY=y;
        }else{
            if(x*x+y*y<144){tracking=false;return 0;}
            double next=Math.atan2(y,x),delta=next-angle;
            if(delta>Math.PI)delta-=2*Math.PI;
            if(delta< -Math.PI)delta+=2*Math.PI;
            angle=next;
            if(Math.abs(delta)>Math.PI/2){travel=0;return 0;}
            travel+=delta*4.77; // approx. 12 degrees per step
        }
        if(Math.abs(travel)<1)return 0;
        int step=travel>0?1:-1;
        // A discontinuous touch sample must not turn into multiple delayed writes.
        travel%=1;
        return step;
    }
}
