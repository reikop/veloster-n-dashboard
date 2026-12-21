package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/** Draws six or twelve cards below the shared navigation. */
public final class GaugeRenderer {
    private final ThemedPaint p=new ThemedPaint(3);
    private static final int BLUE=0xffa4d9ef,WHITE=0xffe1edf2,MUTED=0xff8299a4,LINE=0xff293943;
    private void text(Canvas c,String s,float x,float y,float size,int color){p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTypeface(Typeface.DEFAULT);p.setTextAlign(Paint.Align.CENTER);p.setTextSize(size);c.drawText(s,x,y,p);}
    private void line(Canvas c,float x,float y,float xx,float yy,int color,float width){p.setColor(color);p.setStrokeWidth(width);c.drawLine(x,y,xx,yy,p);}
    static float min(int i,String u){return "G".equals(u)?-2:"°C".equals(u)?-40:i==Telemetry.STEERING?-540:0;}
    static float max(int i,String u){
        if(i>=Telemetry.TCS&&i<=Telemetry.ABS)return 1;
        if(i==Telemetry.ELSD)return 6553.5f;
        if(i==Telemetry.BAT_VOLTAGE)return 18;if(i==Telemetry.STEERING_SPEED)return 1020;
        if("psi".equals(u))return 60;
        if("rpm".equals(u))return 8000;if("km/h".equals(u))return 300;if("%".equals(u))return 100;
        if("°C".equals(u))return 160;if("G".equals(u))return 2;if("PS".equals(u)||"hp".equals(u))return 350;
        if("Nm".equals(u)||"N·m".equals(u))return 500;if("kPa".equals(u))return 250;
        if("bar".equals(u))return i==10?100:2.5f;if(i==Telemetry.STEERING)return 540;
        return i==8?6:100;
    }
    private static String axis(float value){return Fmt.f(value==(int)value?"%.0f":"%.1f",value);}
    private final RectF rect=new RectF();
    private static final float[] DX=new float[33],DY=new float[33];
    static{
        for(int j=0;j<DX.length;j++){
            double a=Math.toRadians(140+260*j/32f);
            DX[j]=(float)Math.cos(a);DY[j]=(float)Math.sin(a);
        }
    }
    private void number(Canvas c,String value,float x,float y,float size,float room,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextAlign(Paint.Align.CENTER);
        p.setTextSize(size);float width=p.measureText(value);
        if(width>room)p.setTextSize(size*room/width);
        c.drawText(value,x,y,p);
    }
    private void dial(Canvas c,float f,float lo,float hi,String value,String unit){
        float cx=126,cy=113,r=74;
        DialArt.lens(c,cx,cy,79);
        DialArt.arc(c,cx,cy,79,141,258,2,0xff517185);
        DialArt.arc(c,cx,cy,69,140,260,1,0xff395664);
        rect.set(cx-r,cy-r,cx+r,cy+r);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(6);p.setColor(LINE);
        c.drawArc(rect,140,260,false,p);
        if(f>0){p.setColor(BLUE);DialArt.sweep(c,cx,cy,r,140,260*f,6,p);}
        for(int j=0;j<DX.length;j++){
            float inner=j%4==0?54:60;
            line(c,cx+DX[j]*inner,cy+DY[j]*inner,cx+DX[j]*65,cy+DY[j]*65,j/32f<=f?WHITE:MUTED,j%4==0?2:1);
        }
        if(!Float.isNaN(f)){
            double a=Math.toRadians(140+260*f);
            float dx=(float)Math.cos(a),dy=(float)Math.sin(a);
            line(c,cx+42*dx,cy+42*dy,cx+78*dx,cy+78*dy,0xffff5446,4);
            line(c,cx+65*dx,cy+65*dy,cx+78*dx,cy+78*dy,0xffffe5c1,2);
        }
        DialArt.label(c,value,cx,124,40,Theme.current().map(Float.isNaN(f)?MUTED:WHITE),87);
        text(c,unit,cx,149,15,BLUE);
        text(c,axis(lo),cx-62,182,13,MUTED);text(c,axis(hi),cx+62,182,13,MUTED);
    }
    final Tiles.TyreView tyres=new Tiles.TyreView(GaugeLayout.SLOTS);
    void draw(Canvas c,Telemetry.Sample[] samples,long now,GaugeLayout layout,DashMotion motion){
        int save=c.save();c.clipRect(0,52,800,480);
        text(c,UiText.t("게이지를 길게 눌러 항목 · 모양 · 위치 편집"),300,71,13,MUTED);
        p.setColor(0xff233b46);rect.set(650,54,788,78);c.drawRoundRect(rect,5,5,p);
        text(c,layout.dense()?UiText.t("3 × 2 보기"):UiText.t("4 × 3 보기"),719,71,14,BLUE);
        for(int slot=0;slot<layout.count();slot++){
            int i=layout.signal(slot),style=layout.style(slot);
            float l=layout.left(slot),t=layout.top(slot),cx=l+layout.width()/2;
            if(motion.entering(DashboardPage.GAUGES)){
                float drop=DashMotion.remaining(motion.phase(),.02f*slot,.47f);
                c.save();c.translate(0,18*drop);
            }
            p.setStyle(Paint.Style.FILL);p.setColor(0xff101920);
            if(style==0){
                if(slot>0)line(c,l-3,t+22,l-3,t+layout.height()-22,LINE,1);
            }else DialArt.plate(c,l,t+4,l+layout.width(),t+layout.height()-3,14,Theme.current().map(0xff0e1c25),Theme.current().map(LINE));
            int cardSave=c.save();float scale=layout.dense()?124f/190:1;
            c.translate(cx-126*scale,t);c.scale(scale,scale);
            if(layout.dense())i=tyres.signal(slot,i,samples);
            face(c,i,style,samples,now,motion,layout.dense());
            c.restoreToCount(cardSave);
            if(motion.entering(DashboardPage.GAUGES))c.restore();
        }
        c.restoreToCount(save);
    }

    /** Shared by the live cards and the three shape previews, in 252 x 190 coordinates. */
    void face(Canvas c,int i,int style,Telemetry.Sample[] samples,long now,DashMotion motion){
        face(c,i,style,samples,now,motion,false);
    }
    private void face(Canvas c,int i,int style,Telemetry.Sample[] samples,long now,DashMotion motion,boolean compact){
        Telemetry.Sample s=samples[i];
        String u=Telemetry.UNITS[i],legend=compact?u:Tiles.unit(i,samples);
        if(style!=0){
            line(c,17,42,234,42,LINE,1);
            line(c,17,42,56,42,BLUE,3);
        }
        number(c,UiText.t(Telemetry.LABELS[i]),126,29,18,222,0xffc5ddeb);
        boolean ok=s.valid&&!Float.isNaN(s.value)&&!Float.isInfinite(s.value);
        float displayed=Telemetry.displayValue(i,s.value);
        String value=ok?(i==8?Telemetry.gearLabel((int)s.value):Fmt.f("rpm".equals(u)||"km/h".equals(u)||Telemetry.tyreTemperature(i)||Telemetry.tyrePressure(i)?"%.0f":"G".equals(u)?"%+.2f":i==Telemetry.STEERING?"%+.1f":"%.1f",displayed)):"—";
        float lo=min(i,u),hi=max(i,u);
        float f=ok?Math.max(0,Math.min(1,(displayed-lo)/(hi-lo))):Float.NaN;
        if(style!=2)f=motion.gauge(i,f,now);
        if(style==0)dial(c,f,lo,hi,value,legend);
        else{
            DialArt.label(c,value,126,style==1?103:126,style==1?63:78,Theme.current().map(ok?WHITE:MUTED),214);
            text(c,legend,126,style==1?127:163,18,BLUE);
            if(style==1){
                for(int j=0;j<32;j++){
                    float x=17+j*6.8f;
                    line(c,x,158,x+4,141,f>j/32f?BLUE:LINE,4);
                }
                text(c,axis(lo),28,180,13,MUTED);text(c,axis(hi),224,180,13,MUTED);
            }
        }
    }
}
