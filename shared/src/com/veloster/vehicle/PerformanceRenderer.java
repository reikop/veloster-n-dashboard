package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;


/** Reference-inspired layout. Draws only existing received Telemetry samples; no new decoding. */
public final class PerformanceRenderer {
    private static final int BG=0xff050e15,PANEL=0xff10212b,LINE=0xff29424e,WHITE=0xffe4f1f6,BLUE=0xffa4d9ec,MUTED=0xff91aebb;
    private final ThemedPaint p=new ThemedPaint(Paint.ANTI_ALIAS_FLAG);
    private Telemetry.Sample[] samples;
    private boolean valid(int i){return samples[i].valid&&!Float.isNaN(samples[i].value)&&!Float.isInfinite(samples[i].value);}
    private float number(int i){return Telemetry.displayValue(i,samples[i].value);}
    private String value(int i,String format){return valid(i)?Fmt.f(format,number(i)):"—";}
    private float clamp(float v,float lo,float hi){return Math.max(lo,Math.min(hi,v));}
    private void text(Canvas c,String s,float x,float y,float size,int color,Paint.Align align,boolean bold){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTextAlign(align);p.setTextSize(size);p.setTypeface(size>=23&&Fonts.BOLD!=null?Fonts.BOLD:bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);c.drawText(s,x,y,p);
    }
    private void fit(Canvas c,String s,float x,float y,float size,float width,int color,Paint.Align align){
        p.setTypeface(size>=23&&Fonts.BOLD!=null?Fonts.BOLD:Typeface.DEFAULT);p.setTextSize(size);float measured=p.measureText(s);
        text(c,s,x,y,measured>width?size*width/measured:size,color,align,false);
    }
    private void line(Canvas c,float x,float y,float x2,float y2,int color,float width){p.setColor(color);p.setStrokeWidth(width);c.drawLine(x,y,x2,y2,p);}
    private void box(Canvas c,float l,float t,float r,float b){
        p.setStyle(Paint.Style.FILL);p.setColor(PANEL);c.drawRoundRect(new RectF(l,t,r,b),7,7,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(LINE);c.drawRoundRect(new RectF(l,t,r,b),7,7,p);p.setStyle(Paint.Style.FILL);
    }
    /** Called below the common header, on the already scaled canvas. */
    public void draw(Canvas c,Telemetry model,long now){
        samples=model.snapshot(now);
        p.setStyle(Paint.Style.FILL);p.setColor(BG);c.drawRect(0,52,800,480,p);
        StartupBadge.mark(c,15,63,45);
        text(c,"PERFORMANCE",72,80,19,WHITE,Paint.Align.LEFT,true);
        text(c,"VELOSTER N",233,79,13,MUTED,Paint.Align.LEFT,false);
        box(c,426,60,580,87);
        text(c,UiText.t("배터리"),438,78,13,MUTED,Paint.Align.LEFT,false);
        text(c,value(Telemetry.BAT_VOLTAGE,"%.2f")+" V",569,80,17,WHITE,Paint.Align.RIGHT,false);
        dials(c);temperatures(c);pedals(c);forces(c);tires(c);
    }
    private void dials(Canvas c){
        for(int i=0;i<2;i++){
            float x=i==0?142:449;
            int id=i==0?0:7,ink=Theme.current().map(i==0?BLUE:0xff4de9c0);
            DialArt.lens(c,x,193,99);
            DialArt.arc(c,x,193,96,127,286,2,0xff455a6a);
            DialArt.arc(c,x,193,90,127,286,7,LINE);
            DialArt.ticks(c,x,193,83,127,286,40,5,10,MUTED);
            float f=clamp(number(id)/(i==0?8000:300),0,1);
            if(valid(id))DialArt.sweep(c,x,193,90,127,f*286,7,ink);
            DialArt.label(c,i==0?"ENGINE":"SPEED",x,159,14,ink,115);
            DialArt.label(c,value(id,i==0?"%,.0f":"%.0f"),x,219,i==0?52:75,Theme.current().map(WHITE),140);
            DialArt.label(c,i==0?"rpm":"km/h",x,249,17,MUTED,115);
        }
        DialArt.plate(c,246,137,345,248,23,Theme.current().map(BLUE),0);
        DialArt.label(c,"GEAR",296,161,15,BG,90);
        DialArt.label(c,valid(8)?Telemetry.gearLabel((int)number(8)):"—",296,232,87,BG,78);
    }
    private void temperatures(Canvas c){
        int[] ids={Telemetry.AMBIENT,Telemetry.INTAKE,2,1};
        String[] labels={UiText.t("외기 온도"),UiText.t("흡기 온도"),UiText.t("냉각수 온도"),UiText.t("오일 온도")};
        for(int n=0;n<4;n++){
            float x=14+n*144;
            if(n>0)line(c,x-4,302,x-4,351,LINE,1);
            line(c,x+8,352,x+126,352,LINE,3);
            if(valid(ids[n])){
                float f=clamp((number(ids[n])+40)/200,0,1);
                line(c,x+8,352,x+8+118*f,352,Tiles.level(ids[n],number(ids[n]))>0?Theme.current().danger:BLUE,3);
            }
            fit(c,labels[n],x+10,314,13,114,MUTED,Paint.Align.LEFT);
            text(c,value(ids[n],"%.1f"),x+92,343,26,WHITE,Paint.Align.RIGHT,false);
            text(c,"°C",x+123,343,13,MUTED,Paint.Align.RIGHT,false);
        }
    }
    private void pedals(Canvas c){
        int[] ids={9,10};String[] labels={UiText.t("스로틀"),UiText.t("브레이크")};
        for(int n=0;n<2;n++){
            float x=14+n*144;box(c,x,365,x+134,466);
            text(c,labels[n],x+10,386,14,MUTED,Paint.Align.LEFT,false);
            text(c,value(ids[n],"%.1f"),x+92,423,29,WHITE,Paint.Align.RIGHT,false);
            text(c,n==0?"%":"bar",x+124,423,13,MUTED,Paint.Align.RIGHT,false);
            p.setColor(LINE);c.drawRoundRect(new RectF(x+10,446,x+124,452),3,3,p);
            if(valid(ids[n])){p.setColor(n==0?BLUE:0xffff5266);float f=clamp(number(ids[n])/100f,0,1);if(f>0)c.drawRoundRect(new RectF(x+10,446,x+10+114*f,452),3,3,p);}
        }
    }
    private void forces(Canvas c){
        box(c,302,365,580,466);text(c,"G FORCE",314,385,14,MUTED,Paint.Align.LEFT,false);
        float cx=345,cy=424;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(0xff557e91);
        c.drawCircle(cx,cy,31,p);c.drawCircle(cx,cy,19,p);
        line(c,cx-31,cy,cx+31,cy,LINE,1);line(c,cx,cy-31,cx,cy+31,LINE,1);
        if(valid(11)&&valid(12)){
            p.setStyle(Paint.Style.FILL);p.setColor(BLUE);
            float k=Telemetry.pinG(number(11),number(12),1);
            c.drawCircle(cx+number(11)*27*k,cy+number(12)*27*k,4,p);
        }
        text(c,UiText.t("종가속"),423,402,13,MUTED,Paint.Align.CENTER,false);
        text(c,UiText.t("횡가속"),526,402,13,MUTED,Paint.Align.CENTER,false);
        fit(c,value(12,"%+.2f"),423,432,25,84,WHITE,Paint.Align.CENTER);
        fit(c,value(11,"%+.2f"),526,432,25,84,WHITE,Paint.Align.CENTER);
        text(c,"G",423,451,12,MUTED,Paint.Align.CENTER,false);text(c,"G",526,451,12,MUTED,Paint.Align.CENTER,false);
    }
    private void tires(Canvas c){
        DialArt.plate(c,592,64,786,466,20,Theme.current().map(0xff0f1f2c),Theme.current().map(LINE));
        DialArt.label(c,"TPMS",689,87,17,Theme.current().map(BLUE),120);
        fit(c,UiText.t("타이어 공기압")+" · psi",689,118,14,170,MUTED,Paint.Align.CENTER);
        text(c,UiText.t("조향각"),689,140,12,MUTED,Paint.Align.CENTER,false);
        fit(c,value(Telemetry.STEERING,"%+.1f")+" °",689,165,23,170,WHITE,Paint.Align.CENTER);
        float cx=689,cy=191;
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(valid(Telemetry.STEERING)?BLUE:LINE);c.drawCircle(cx,cy,12,p);
        if(valid(Telemetry.STEERING)){
            double angle=Math.toRadians(number(Telemetry.STEERING));float dx=(float)Math.cos(angle)*10,dy=(float)Math.sin(angle)*10;
            line(c,cx-dx,cy-dy,cx+dx,cy+dy,BLUE,2);line(c,cx,cy,cx-dy,cy+dx,BLUE,2);
        }
        line(c,606,210,772,210,LINE,1);
        TpmsCar.draw(c,689,221,186);
        String[] labels={UiText.t("앞 왼쪽"),UiText.t("앞 오른쪽"),UiText.t("뒤 왼쪽"),UiText.t("뒤 오른쪽")};
        for(int n=0;n<4;n++){
            float x=n%2==0?619:759,y=n<2?244:343;
            int id=Telemetry.TPMS_FL+n;
            int level=valid(id)?Tiles.level(id,number(id)):0;
            int color=level==2?Theme.current().danger:level==1?0xffffb84d:valid(id)?WHITE:MUTED;
            fit(c,labels[n],x,y,12,49,MUTED,Paint.Align.CENTER);
            fit(c,value(id,"%.0f"),x,y+28,29,47,color,Paint.Align.CENTER);
            int temp=Telemetry.TIRE_TEMP_FL+n;
            if(valid(temp))fit(c,value(temp,"%.0f")+"°C",x,y+46,15,49,BLUE,Paint.Align.CENTER);
        }
        text(c,"VELOSTER N",689,427,14,MUTED,Paint.Align.CENTER,false);
        line(c,648,442,730,442,BLUE,2);
    }
}
