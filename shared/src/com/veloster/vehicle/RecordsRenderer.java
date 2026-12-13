package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;

/**
 * 기록 page: the three acceleration runs (this drive's last and best, and the all-time best kept by Records) on top,
 * this drive's peaks below. Layout follows the i30 PD build's records page (sung9155/i30-pd-dashboard, MIT), drawn
 * with the N / PIT panels. A tap on a run box opens the kept records (RecordsDialog, VehicleDash).
 */
final class RecordsRenderer {
    static final float RUN_TOP=60,RUN_BOTTOM=250;
    private static final int PANEL=0xff101315,LINE=0xff303638,BLUE=0xffa4d9ef,WHITE=0xffe1edf2,MUTED=0xff91a5ae,GREEN=0xff3ddc84,AMBER=0xffffb347;
    private static final int[] PEAK_INK={BLUE,0xffff7182,AMBER,0xff9fafff,0xff52dfba};
    private static final float[] PEAK_SCALE={1.5f,1.5f,2,8000,260};
    private final ThemedPaint p=new ThemedPaint(3);
    private final KeyPath path=new KeyPath();   // draw path.kept(): the panel outlines repeat every frame
    private final RectF rect=new RectF();
    private static String fmt(String f,float x){return Float.isNaN(x)?"—":Telemetry.format(f,x);}
    private static String run(int i){return Fmt.f("%.0f→%.0f",DriveStats.RUNS[i][0],DriveStats.RUNS[i][1]);}
    void draw(Canvas c,DriveStats st,long now){
        float l0=18,r0=782,w=(r0-l0-16)/3;
        for(int i=0;i<3;i++){
            float l=l0+i*(w+8),r=l+w;boolean live=st!=null&&st.running[i];
            int tint=live?AMBER:i==0?BLUE:i==1?0xff52dfba:0xffbca5ff;
            panel(c,l,RUN_TOP,r-l,RUN_BOTTOM-RUN_TOP,live?0xff172634:0xff0f1a24,live?AMBER:LINE);
            p.setColor(tint);c.drawRect(l+12,70,r-20,100,p);
            for(int j=0;j<3;j++)for(int k=0;k<6;k++)if((j+k)%2==0){
                float x=r-80+10*k,y=70+10*j;p.setColor(0xff0f1a24);c.drawRect(x,y,x+10,y+10,p);
            }
            text(c,run(i)+" km/h",l+22,91,18,0xff04111a,true,Paint.Align.LEFT);
            float best=st==null?Float.NaN:st.best[i];
            float shown=st==null?Float.NaN:live?(now-st.runStart[i])/1000f:st.last[i];
            DialArt.label(c,fmt(live?"%.1f":"%.2f",shown),l+w/2,162,68,Theme.current().map(live?AMBER:WHITE),193);
            text(c,"s",r-13,160,18,MUTED,false,Paint.Align.RIGHT);
            text(c,"BEST "+fmt("%.2f",best),l+14,197,15,Float.isNaN(best)?MUTED:GREEN,true,Paint.Align.LEFT);
            text(c,UiText.t("역대")+" "+fmt("%.2f",Records.best(Records.runKey(i))),r-14,197,13,MUTED,false,Paint.Align.RIGHT);
            p.setColor(LINE);c.drawRect(l+12,208,r-12,209,p);
            DialArt.label(c,live?UiText.t("측정 중"):i==0?UiText.t("정차 후 출발하면 측정"):UiText.t("가속해 들어가면 측정"),l+w/2,235,14,live?AMBER:MUTED,w-18);
        }
        String[] name={UiText.t("최대 횡G"),UiText.t("최대 감속G"),UiText.t("최대 부스트"),UiText.t("최고 RPM"),UiText.t("최고 속도")};
        String[] val=st==null?new String[]{"—","—","—","—","—"}:new String[]{fmt("%.2f",st.maxLat),fmt("%.2f",st.maxDecel),fmt("%+.2f",st.maxBoost),fmt("%.0f",st.maxRpm),fmt("%.0f",st.maxSpeed)};
        float[] peak=st==null?null:new float[]{st.maxLat,st.maxDecel,st.maxBoost,st.maxRpm,st.maxSpeed};
        String[] unit={"G","G","bar","rpm","km/h"};
        float w5=(r0-l0-8*4)/5;
        for(int i=0;i<5;i++){
            float l=l0+i*(w5+8);
            int ink=Theme.current().map(PEAK_INK[i]);
            float x=l+w5/2;
            DialArt.label(c,name[i],x,285,16,ink,w5-6);
            DialArt.lens(c,x,367,66);
            DialArt.arc(c,x,367,61,135,270,6,LINE);
            if(peak!=null)DialArt.arc(c,x,367,61,135,270*Math.max(0,Math.min(1,peak[i]/PEAK_SCALE[i])),6,ink);
            DialArt.ticks(c,x,367,54,135,270,24,4,8,MUTED);
            DialArt.label(c,val[i],x,381,36,Theme.current().map(WHITE),95);
            DialArt.label(c,unit[i],x,409,15,ink,82);
        }
        text(c,UiText.t("BEST·최대값은 이번 주행 기준 · 측정 칸을 누르면 기록실"),r0,470,12,MUTED,false,Paint.Align.RIGHT);
    }
    private void panel(Canvas c,float x,float y,float w,float h,int fill,int edge){
        if(ThemeShapes.cell(c,p,path,rect,x,y,x+w,y+h,fill,edge))return;
        path.reset();path.moveTo(x,y);path.lineTo(x+w-12,y);path.lineTo(x+w,y+12);
        path.lineTo(x+w,y+h);path.lineTo(x+12,y+h);path.lineTo(x,y+h-12);path.close();
        p.setStyle(Paint.Style.FILL);p.setColor(fill);c.drawPath(path.kept(),p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(edge);c.drawPath(path.kept(),p);p.setStyle(Paint.Style.FILL);
    }
    private void text(Canvas c,String t,float x,float y,float size,int color,boolean bold,Paint.Align align){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);p.setTextSize(size);
        if(bold&&size>=30&&Fonts.BOLD!=null)p.setTypeface(Fonts.BOLD);
        if(size>=30){float max=size>50?197:125;float w=p.measureText(t);if(w>max)p.setTextSize(size*max/w);}
        p.setTextAlign(align);c.drawText(t,x,y,p);p.setTextAlign(Paint.Align.LEFT);
    }
}
