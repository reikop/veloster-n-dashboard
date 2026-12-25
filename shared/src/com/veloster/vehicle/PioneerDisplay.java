package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import static com.veloster.vehicle.CarAudioFace.*;

/** White OEL entertainment displays. DEH-P940 manual p.120 gives the names,
 * but not the screen graphics. Draw the two SAs from the actual FFT history. */
final class PioneerDisplay {
    private static final String[] MODES={"SA-1","SA-2","LEVEL METER","LEVEL INDICATOR","ENT CLOCK"};
    private static final String[] DB={"-50","-40","-30","-20","-10","0 dB"};
    private static final int INK=0xffe5f6ff;
    private final Paint pen=new Paint(1);
    private final float[] lines=new float[4*64];
    private final float[][] history=new float[7][32];
    private int rows;
    private long sample=-1;

    void reset(){rows=0;sample=-1;}

    void draw(CarAudioFace f,Canvas c,int mode,float[] bars,float[] peaks,float[] db,String[] scale,String status){
        if(status!=null||mode>=2&&Float.isNaN(db[0])){
            reset();
            f.text(c,status!=null?status:"NO SIGNAL",400,108,20,INK,C,LED);
        }else if(mode==0)bars(f,c,bars,peaks);
        else if(mode==1)terrain(f,c,bars);
        else if(mode==2)meter(f,c,db);
        else indicator(f,c,db);
        int w=mode<2?60:146;
        f.fill(c,400-w/2,131,400+w/2,147,INK);
        f.text(c,MODES[mode],400,144,14,BLACK,C,LED);
        if(mode<2&&scale!=null)for(int i=0;i<scale.length;i++){
            if(i!=3)f.mono(c,scale[i],84+i*105,144,13,INK,C);
        }
        f.pixels(c,56,63,688,84);
    }

    // Each column has a bright leading edge and a fine OEL raster.
    private void bars(CarAudioFace f,Canvas c,float[] bars,float[] peaks){
        for(int i=0;i<32;i++){
            int x=74+i*21,h=Math.round(bars[i]*20)*3,peak=Math.round(peaks[i]*20)*3;
            f.fill(c,x,66,x+18,126,alpha(INK,19));
            if(h>0){
                f.fill(c,x,126-h,x+18,126,alpha(INK,161));
                f.fill(c,x,126-h,x+18,126-h+Math.min(h,9),WHITE);
            }
            if(f.hold&&peak>h)f.fill(c,x,126-peak,x+18,128-peak,WHITE);
        }
        for(int i=0;i<=20;i++){
            int y=65+i*3;
            f.fill(c,74,y,744,y+1,0x9a000000);
            f.fill(c,i%5==0?57:63,y,69,y+1,INK);
        }
    }

    // Seven slices, newest closest to the glass. No replay through signal gaps.
    private void terrain(CarAudioFace f,Canvas c,float[] bars){
        if(sample<0||f.now<sample||f.now-sample>300)reset();
        if(sample<0||f.now-sample>=60){
            sample=f.now;
            float[] oldest=history[history.length-1];
            System.arraycopy(history,0,history,1,history.length-1);
            history[0]=oldest;
            if(rows<history.length)rows++;
        }
        System.arraycopy(bars,0,history[0],0,32);
        pen.setStyle(Paint.Style.STROKE);
        for(int z=rows-1;z>=0;z--){
            float dx=21-1.12f*z,y=127-5*z;
            int n=0;
            for(int i=0;i<32;i++){
                float x=400+(i-15.5f)*dx,top=y-history[z][i]*dx*1.9f;
                if(i>0){
                    lines[n++]=x-dx;lines[n++]=y-history[z][i-1]*dx*1.9f;
                    lines[n++]=x;lines[n++]=top;
                }
                if(z>0){
                    lines[n++]=x;lines[n++]=top;
                    lines[n++]=400+(i-15.5f)*(dx+1.12f);
                    lines[n++]=y+5-history[z-1][i]*(dx+1.12f)*1.9f;
                }else if(history[0][i]>0)f.fill(c,x-1,top,x+1,y,alpha(INK,70));
            }
            pen.setColor(alpha(INK,255-32*z));pen.setStrokeWidth(z==0?2.3f:1);
            c.drawLines(lines,0,n,pen);
        }
    }

    private static float level(float db){return clamp(1+db/50,0,1);}
    private void meter(CarAudioFace f,Canvas c,float[] db){
        for(int k=0;k<2;k++){
            int y=66+40*k,n=Math.round(level(db[k])*50);
            f.text(c,k==0?"RMS":"PEAK",91,y+16,16,INK,C,LED);
            for(int i=0;i<50;i++){
                int x=134+i*12;
                f.line(c,x,y+19,x+7,y,8,i<n?INK:alpha(INK,32));
            }
        }
        for(int i=0;i<6;i++)f.mono(c,DB[i],137+i*117,101,13,INK,C);
    }

    private void indicator(CarAudioFace f,Canvas c,float[] db){
        // RMS lights the fan, the isolated outer marks indicate peak level.
        int n=Math.round(level(db[0])*31),peak=Math.round(level(db[1])*31);
        for(int sign=-1;sign<=1;sign+=2)for(int i=0;i<31;i++){
            float x=400+sign*(30+10*i),h=4+i*.86f;
            f.line(c,x-sign*3,96-h,x+sign*3,96+h,7,
                i<n||i==peak-1?INK:alpha(INK,27));
            if(i!=0&&i%6==0)f.mono(c,DB[i/6],x,144-(30-i)*.34f,11,INK,C);
        }
        f.ring(c,400,96,18,2,INK);
        f.dot(c,400,96,14*level(db[0]),INK);
    }

    void clock(CarAudioFace f,Canvas c,int hour,int minute,String time,String date){
        int x=203,y=104;
        f.ring(c,x,y,39,1.5f,INK);
        for(int i=0;i<60;i++){
            int a=i*6;
            f.line(c,px(x,36,a),py(y,36,a),px(x,i%5==0?30:34,a),py(y,i%5==0?30:34,a),
                    i%5==0?2:1,INK);
        }
        float a=hour*30+minute*.5f;
        f.line(c,x,y,px(x,20,a),py(y,20,a),4,INK);
        f.line(c,x,y,px(x,30,minute*6),py(y,30,minute*6),2,INK);
        f.dot(c,x,y,3,INK);
        f.text(c,time,376,125,65,INK,C,LED);
        f.fill(c,504,79,642,99,INK);
        f.text(c,MODES[4],573,94,16,BLACK,C,LED);
        f.mono(c,date,573,126,22,INK,C);
        f.pixels(c,153,64,500,81);
    }
}
