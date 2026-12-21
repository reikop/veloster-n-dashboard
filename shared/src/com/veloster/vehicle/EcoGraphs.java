package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;
import static com.veloster.vehicle.EcoReadings.*;

/** Six vertically aligned plots. Every column is the same quarter-second across all seven traces. */
final class EcoGraphs {
    private static final int MINT=0xff62f3bc, ICE=0xff75cdff, GOLD=0xffffc478, LILAC=0xffc1a0ff,
        WHITE=0xfff1fbfc, SOFT=0xffb4c8d1, LINE=0xff243945, DIM=0xff91acb9;
    private static final int LEFT=188,RIGHT=738,TOP=108,ROW=57,END=TOP+6*ROW;
    private static final int[] SIGNAL={RATE,LOAD,RAIL,MAP,SPARK,SHORT};
    private static final int[] COLOR={MINT,0xffb2e87d,ICE,0xff60e1de,LILAC,GOLD};
    private static final String[] LABEL={"순간 연료소모","엔진 부하","연료 레일 압력","흡기 절대압","점화 시기"};
    private static final String[] UNIT={"L/h","%","bar","kPa","°"};
    private static final String[] FORMAT={"%.2f","%.1f","%.1f","%.0f","%.1f"};
    private static final String[] AGE={"−30 s","−25","−20","−15","−10","−5","0 s"};
    private static final Paint.Align L=Paint.Align.LEFT, C=Paint.Align.CENTER, R=Paint.Align.RIGHT;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fill=new Paint();   // no smoothing: the columns of a wash meet edge to edge
    private final float[] points=new float[4*POINTS],columns=new float[4*(RIGHT-LEFT)/2+8];
    private final Frame frame=new Frame();
    private final float[] v=frame.value;
    private final Shader[] wash=new Shader[5];

    EcoGraphs(){
        for(int i=0;i<wash.length;i++){
            int y=TOP+i*ROW, rgb=COLOR[i]&0xffffff;
            wash[i]=new LinearGradient(0,y,0,y+ROW,0x70000000|rgb,0x06000000|rgb,Shader.TileMode.CLAMP);
        }
    }
    private static String fmt(float x,String pattern){
        return Float.isNaN(x)?"—":Fmt.f(pattern,x);
    }
    private void text(Canvas c,String s,float x,float y,float size,int ink,float limit,Paint.Align align){
        pen.setColor(ink);pen.setTextAlign(align);
        pen.setTypeface(size>=21 && Fonts.BOLD!=null ? Fonts.BOLD : Typeface.DEFAULT_BOLD);
        pen.setTextSize(size);
        float width=pen.measureText(s);
        if(width>limit)pen.setTextSize(size*limit/width);
        c.drawText(s,x,y,pen);
    }
    private void line(Canvas c,float a,float b,float x,float y,float w,int ink){
        pen.setStrokeWidth(w);pen.setColor(ink);c.drawLine(a,b,x,y,pen);
    }
    private void summary(Canvas c,int x,int width,String label,float value,String format,String unit){
        line(c,x,62,x,98,1,LINE);
        text(c,label,x+14,73,13,SOFT,width-16,L);
        text(c,fmt(value,format),x+14,97,22,WHITE,width-62,L);
        text(c,unit,x+width-10,96,13,SOFT,39,R);
    }
    private void header(Canvas c){
        pen.setColor(0xff10232c);c.drawRect(0,52,800,106,pen);
        line(c,25,71,17,79,2.5f,MINT);
        line(c,17,79,25,87,2.5f,MINT);
        text(c,"ECO",36,87,21,MINT,52,L);
        line(c,102,62,102,98,1,LINE);
        text(c,fmt(v[SPEED],"%.0f"),144,87,23,WHITE,42,R);
        text(c,"km/h",151,86,13,SOFT,38,L);
        text(c,fmt(v[RPM],"%.0f"),252,87,22,WHITE,58,R);
        text(c,"RPM",259,86,13,SOFT,34,L);
        summary(c,304,123,UiText.t("목표 공회전"),v[IDLE],"%.0f","rpm");
        summary(c,427,128,UiText.t("순간 연비"),frame.kmPerLitre(),"%.1f","km/L");
        summary(c,555,126,UiText.t("실행 후 연비"),frame.sessionAverage,"%.1f","km/L");
        summary(c,681,112,UiText.t("주행 가능"),v[RANGE],"%.0f","km");
    }
    private static float x(int index){return LEFT+index*(RIGHT-LEFT)/(float)(POINTS-1);}
    private static float bound(float[] values,float floor,float step){
        float max=floor;
        for(float value:values)if(Math.abs(value)>max)max=Math.abs(value);
        return (float)Math.ceil(max/step)*step;
    }
    private void trace(Canvas c,int id,int row,int ink,float low,float high){
        int bottom=TOP+(row+1)*ROW-6;
        float[] data=frame.trend[id];
        // Close each contiguous run separately. Never bridge missing samples with a diagonal.
        int i=0;
        int last=POINTS-1;
        while(last>=0 && Float.isNaN(data[last]))last--;
        while(i<=last){
            if(Float.isNaN(data[i])){i++;continue;}
            int start=i;
            float y=0,py=0;
            int n=0,m=0;
            while(i<POINTS && !Float.isNaN(data[i])){
                y=bottom-(ROW-12)*(data[i]-low)/(high-low);
                if(i>start){
                    float a=x(i-1),b=x(i);
                    points[n++]=a;points[n++]=py;points[n++]=b;points[n++]=y;
                    if(row<wash.length)for(float at=LEFT+2*(float)Math.ceil((a-LEFT)/2);at<b;at+=2){
                        columns[m++]=at+1;columns[m++]=py+(y-py)*(at-a)/(b-a);columns[m++]=at+1;columns[m++]=bottom;
                    }
                }
                py=y;
                i++;
            }
            float end=x(i-1);
            pen.setColor(ink);
            if(i-start==1)c.drawCircle(end,y,1.9f,pen);
            else{
                // Every trace moves each frame. As Paths 4.2 rasterised twelve screen-wide textures a frame.
                if(row<wash.length){
                    fill.setStrokeWidth(2);fill.setShader(wash[row]);c.drawLines(columns,0,m,fill);
                }
                pen.setStrokeWidth(2.4f);c.drawLines(points,0,n,pen);
            }
            if(i-1==last && !Float.isNaN(v[id])){
                pen.setColor(ink);c.drawCircle(end,y,4,pen);
                pen.setColor(WHITE);c.drawCircle(end,y,1.7f,pen);
            }
        }
    }
    private void plot(Canvas c,int row){
        int id=SIGNAL[row], y=TOP+row*ROW, ink=COLOR[row];
        float[] data=frame.trend[id];
        float low=0,high;
        switch(id){
            case RATE: high=bound(data,2,2);break;
            case LOAD: high=100;break;
            case RAIL: high=bound(data,50,25);break;
            case MAP: high=bound(data,100,50);break;
            case SPARK: high=bound(data,20,10);low=-high;break;
            default:
                high=Math.max(bound(data,10,5),bound(frame.trend[LONG],10,5));low=-high;
        }
        line(c,12,y,788,y,1,LINE);
        line(c,LEFT,y+ROW*.5f,RIGHT,y+ROW*.5f,1,low<0?0xff354d58:0xff142630);
        if(id!=SHORT){
            line(c,14,y+11,14,y+ROW-10,3,ink);
            text(c,UiText.t(LABEL[row]),26,y+20,15,SOFT,152,L);
            text(c,fmt(v[id],FORMAT[row]),25,y+48,28,ink,108,L);
            text(c,UNIT[row],167,y+46,16,SOFT,34,R);
        }else{
            text(c,"STFT",17,y+22,15,GOLD,54,L);
            text(c,"LTFT",17,y+46,15,ICE,54,L);
            text(c,fmt(v[SHORT],"%+.1f%%"),167,y+23,20,GOLD,94,R);
            text(c,fmt(v[LONG],"%+.1f%%"),167,y+47,20,ICE,94,R);
            trace(c,LONG,row,ICE,low,high);
        }
        trace(c,id,row,ink,low,high);
        text(c,fmt(high,"%.0f"),785,y+16,13,DIM,40,R);
        text(c,fmt(low,"%.0f"),785,y+ROW-5,13,DIM,40,R);
    }
    void draw(Canvas c,Telemetry model,long now){
        model.ecoFrame(frame,now);
        pen.setColor(0xff07121a);c.drawRect(0,52,800,480,pen);
        header(c);
        for(int i=0;i<AGE.length;i++){
            float pos=x(20*i);
            line(c,pos,TOP,pos,END,1,LINE);
            text(c,AGE[i],pos,471,14,i==6?MINT:DIM,64,C);
        }
        for(int row=0;row<SIGNAL.length;row++)plot(c,row);
        line(c,12,END,788,END,1,LINE);
        text(c,UiText.t("추정값"),16,471,14,DIM,140,L);
    }
}
