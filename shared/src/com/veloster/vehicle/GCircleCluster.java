package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/**
 * Friction circle: a large G circle with the last 4 s as a fading tail (telemetry history, so it survives a hidden
 * tab), session peaks per direction, and pedal, brake, steering angle and rate bars. Follows the theme.
 */
final class GCircleCluster extends ClusterKit {
    private static final int TX=0xffe6f1f6,MU=0xff91a5ae,LN=0xff335064,RING=0xff34556a,ACC=0xffa4d9ef,PEAK=0xffffd21a,PANEL=0xff101315;
    private static final float CX=236,CY=268,R=184;
    private float pkAcc,pkBrk,pkL,pkR;
    private boolean receivedG;
    private static final float[] TICKS=new float[60*4];
    static{
        for(int i=0;i<60;i++){
            double a=Math.PI*i/30;float x=(float)Math.sin(a),y=(float)Math.cos(a),length=i%5==0?12:5;
            int j=(i%5==0?i/5:12+i-1-i/5)*4;
            TICKS[j]=CX+x*(R-length);TICKS[j+1]=CY+y*(R-length);
            TICKS[j+2]=CX+x*R;TICKS[j+3]=CY+y*R;
        }
    }
    { themed=true; }

    @Override protected void draw(Canvas c){
        float lat=v(11),lon=v(12),pin=Float.isNaN(lat)||Float.isNaN(lon)?1:Telemetry.pinG(lat,lon,1),v=v(7),pedal=v(9),brake=v(10),steer=v(Telemetry.STEERING),rate=v(Telemetry.STEERING_SPEED);
        fill(c,0,52,800,480,0xff040506);
        DialArt.halo(c,CX,CY,221);
        DialArt.lens(c,CX,CY,R);
        for(int q=0;q<4;q++){
            int color=q==1?0xff42e1ba:q==3?0xffff6753:col(ACC);
            DialArt.arc(c,CX,CY,R-6,45+90*q+2,86,9,(color&0xffffff)|0x65000000);
            DialArt.arc(c,CX,CY,R-12,45+90*q+3,84,1.5f,color);
        }
        if(!Float.isNaN(lat)&&!Float.isNaN(lon)){
            float px=CX+lat*pin*R,py=CY+lon*pin*R;
            line(c,CX,CY,px,py,2,0xff6998b3);
            line(c,px,CY,px,py,1,0xff4b7d92);
            line(c,CX,py,px,py,1,0xff4b7d92);
        }
        p.setStrokeWidth(1);p.setColor(col(RING));c.drawLines(TICKS,48,TICKS.length-48,p);
        p.setStrokeWidth(2);p.setColor(col(ACC));c.drawLines(TICKS,0,48,p);
        for(float g:new float[]{0.25f,0.5f,0.75f,1f}){ring(c,CX,CY,R*g,g==1?2:1,g==1?RING:LN);
            text(c,Fmt.f("%.2f",g),CX+R*g*0.707f+4,CY-R*g*0.707f-4,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);}
        line(c,CX-R,CY,CX+R,CY,1,LN);line(c,CX,CY-R,CX,CY+R,1,LN);
        bold(c,t("제동"),CX,72,13,MU,Paint.Align.CENTER);bold(c,t("가속"),CX,476,13,MU,Paint.Align.CENTER);   // braking (-lon) up
        bold(c,t("오른쪽"),CX-R-8,CY+4,13,MU,Paint.Align.RIGHT);bold(c,t("왼쪽"),CX+R+8,CY+4,13,MU,Paint.Align.LEFT);   // the dot goes where the body is thrown: a left turn (+lat) right
        // tail: last 4 s of history, older segments fainter, colour by strength
        Telemetry.Series hl=model==null?null:model.history(11,now,4000),ho=model==null?null:model.history(12,now,4000);
        if(hl!=null&&ho!=null){
            int n=Math.min(hl.size(),ho.size());float px=Float.NaN,py=0;
            for(int i=0;i<n;i++){
                if(hl.times[i]!=ho.times[i]||!hl.valid[i]||!ho.valid[i]){px=Float.NaN;continue;}
                if(hl.breakBefore[i]||ho.breakBefore[i]||i>0&&hl.times[i]-hl.times[i-1]>500)px=Float.NaN;
                float a=hl.values[i],o=ho.values[i];peaks(a,o);
                float k=Telemetry.pinG(a,o,1),x=CX+a*k*R,y=CY+o*k*R,age=(now-hl.times[i])/4000f;
                if(!Float.isNaN(px))line(c,px,py,x,y,3+(1-age)*3,fade(heat((float)Math.hypot(a,o)),1-age));
                px=x;py=y;
            }
            if(!Float.isNaN(px)&&!Float.isNaN(lat)&&!Float.isNaN(lon))line(c,px,py,CX+lat*pin*R,CY+lon*pin*R,6,heat((float)Math.hypot(lat,lon)));
        }
        if(!Float.isNaN(lat)&&!Float.isNaN(lon))peaks(lat,lon);
        mark(c,0,pkAcc);mark(c,0,pkBrk);mark(c,pkL,0);mark(c,pkR,0);
        if(!Float.isNaN(lat)&&!Float.isNaN(lon)){float x=CX+lat*pin*R,y=CY+lon*pin*R;dot(c,x,y,9,0xffffffff);ring(c,x,y,15,2,ACC);}
        // right panel
        float x0=490,g=Float.isNaN(lat)||Float.isNaN(lon)?Float.NaN:(float)Math.hypot(lat,lon);
        DialArt.plate(c,474,64,791,159,15,0xff102330,0xff233e52);
        DialArt.arc(c,680,107,28,0,360,2,col(ACC));
        DialArt.label(c,"GEAR",680,152,12,MU,70);
        bold(c,t("합성 G"),x0,88,13,MU,Paint.Align.LEFT);
        DialArt.label(c,fmt("%.2f",g),563,146,68,col(g>.7f?0xffff8a5a:TX),143);
        bold(c,fmt("%.0f",v),781,122,40,TX,Paint.Align.RIGHT);bold(c,"km/h",781,142,13,MU,Paint.Align.RIGHT);
        String gr=gear();boolean m=manualGate(gr);   // the M sits small above the digit, clear of the big G's "g"
        bold(c,m?gr.substring(1):gr,680,121,37,ACC,Paint.Align.CENTER);if(m)bold(c,"M",650,87,13,ACC,Paint.Align.RIGHT);
        bar(c,182,t("스로틀"),Float.isNaN(pedal)?Float.NaN:pedal/100,fmt("%.0f",pedal)+" %",0xff3ddc84,false);
        bar(c,220,t("브레이크 압력"),Float.isNaN(brake)?Float.NaN:brake/60,fmt("%.0f",brake)+" bar",danger(),false);
        bar(c,258,t("조향각"),Float.isNaN(steer)?Float.NaN:steer/360,Float.isNaN(steer)?"—":(steer>0?t("오른쪽 "):steer<0?t("왼쪽 "):"")+Math.abs(Math.round(steer))+"°",ACC,true);
        bar(c,296,t("조향 속도"),rate/360,fmt("%.0f",rate)+" °/s",PEAK,false);
        bold(c,t("세션 최대"),x0,342,13,MU,Paint.Align.LEFT);
        String[] l={t("가속"),t("제동"),t("왼쪽"),t("오른쪽")};float[] pv={pkAcc,Math.abs(pkBrk),pkL,Math.abs(pkR)};
        for(int i=0;i<4;i++){float x=x0+(i%2)*152,y=354+(i/2)*56;int hue=i==0?0xff42e1ba:i==1?0xffff6753:ACC;
            fill(c,x,y,x+146,y+50,0xff101e2a);
            fill(c,x,y,x+3,y+50,hue);
            bold(c,l[i],x+10,y+20,12,MU,Paint.Align.LEFT);bold(c,(receivedG?f2(pv[i]):"—")+" g",x+136,y+43,24,TX,Paint.Align.RIGHT);}
    }
    private void peaks(float a,float o){receivedG=true;pkAcc=Math.max(pkAcc,o);pkBrk=Math.min(pkBrk,o);pkL=Math.max(pkL,a);pkR=Math.min(pkR,a);}
    /** Coordinates only here. The peak values stay in the four readouts, clear of the live cursor. */
    private void mark(Canvas c,float a,float o){
        if(Math.abs(a)<.1f&&Math.abs(o)<.1f)return;
        float k=Telemetry.pinG(a,o,1);
        dot(c,CX+a*k*R,CY+o*k*R,4,PEAK);
    }
    private void bar(Canvas c,float y,String label,float f,String txt,int color,boolean centre){
        float x0=490;bold(c,label,x0,y,13,MU,Paint.Align.LEFT);bold(c,txt,790,y,15,TX,Paint.Align.RIGHT);
        fill(c,x0,y+8,x0+300,y+18,0xff141c21);
        if(Float.isNaN(f))return;
        if(centre){float w=clamp(f,-1,1)*150;fill(c,x0+150+Math.min(0,w),y+8,x0+150+Math.max(0,w),y+18,color);fill(c,x0+149,y+5,x0+151,y+21,0xff3a4a54);}
        else fill(c,x0,y+8,x0+300*clamp(f,0,1),y+18,color);
    }
    private static String f2(float x){return Fmt.f("%.2f",x);}
    /** Green to red by strength (0..1 g). */
    private static int heat(float g){float t=clamp(g,0,1);return mix(0xffff4a3a,0xff3ddc84,t);}
    private static int fade(int c,float a){return ((int)(clamp(a,0,1)*0.9f*255)<<24)|(c&0xffffff);}
}
