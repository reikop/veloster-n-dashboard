package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;

/** A low-luminance dial with one sweeping tach and fixed locations for the three primary readings. */
final class NightCluster extends ClusterKit {
    private static final int SP=0xffb1c4d0,DIM=0xff647988,ACC=0xffa4d9ef;
    { themed=true; }
    @Override protected void draw(Canvas c){
        float rpm=v(0),cool=v(2);
        fill(c,0,52,800,480,0xff000000);
        float f=Float.isNaN(rpm)?0:clamp(rpm/prof.maxRpm,0,1);
        int tint=col(rpm>=prof.redline-500?0xffd17847:ACC);
        DialArt.halo(c,400,237,195);
        DialArt.arc(c,400,237,163,134,272,2,0xff213d4c);
        DialArt.ticks(c,400,237,157,134,272,48,6,11,0xff375666);
        DialArt.sweep(c,400,237,163,134,272*f,4,tint);
        if(!Float.isNaN(rpm)){
            double angle=Math.toRadians(134+272*f);
            dot(c,400+163*(float)Math.cos(angle),237+163*(float)Math.sin(angle),5,tint);
        }
        DialArt.label(c,fmt("%.0f",v(7)),400,272,142,col(SP),272);
        DialArt.label(c,"km/h",400,309,20,DIM,100);
        for(int x=135;x<=665;x+=530){
            DialArt.arc(c,x,238,69,30,300,1,0xff203440);
            DialArt.arc(c,x,238,72,254,32,2,col(DIM));
        }
        DialArt.label(c,gear(),135,249,64,col(ACC),105);
        DialArt.label(c,"GEAR",135,278,15,DIM,100);
        DialArt.label(c,fmt("%.0f",rpm),665,248,42,col(ACC),118);
        DialArt.label(c,"RPM",665,278,15,DIM,100);
        temperature(c,90,"오일",v(1),1);
        temperature(c,538,"냉각수",cool,2);
        DialArt.label(c,fmt("%.1f",v(Telemetry.BAT_VOLTAGE))+" V",400,410,21,DIM,146);
        if(v(Telemetry.MIL)>0)MilLamp.draw(c,686,81,18,MilLamp.AMBER);
        if(v(Telemetry.TURN_LEFT)>0)arrow(c,30,1,blink(now,800));
        if(v(Telemetry.TURN_RIGHT)>0)arrow(c,770,-1,blink(now,800));
        String warn=warning(cool);
        if(warn!=null){fill(c,250,448,550,472,danger());bold(c,warn,400,466,15,0xff000000,Paint.Align.CENTER);}
    }
    private void temperature(Canvas c,float x,String name,float val,int id){
        int color=Tiles.level(id,val)>0?0xffda754d:0xff829eaf;
        bold(c,t(name),x,407,16,DIM,Paint.Align.LEFT);
        bold(c,fmt("%.0f",val)+" °C",x+172,407,20,color,Paint.Align.RIGHT);
        fill(c,x,419,x+172,422,0xff182128);
        if(!Float.isNaN(val))fill(c,x,419,x+172*clamp((val-40)/(id==1?110:80),0,1),422,color);
    }
    private String warning(float cool){
        if(v(Telemetry.DOOR_DRIVER)>0||v(Telemetry.DOOR_PASSENGER)>0)return t("문 열림");
        if(v(Telemetry.TRUNK)>0)return t("트렁크 열림");
        if(v(Telemetry.HOOD)>0)return t("후드 열림");
        for(int i=Telemetry.TPMS_FL;i<=Telemetry.TPMS_RR;i++){float t=v(i);if(!Float.isNaN(t)&&t<30)return t("타이어 공기압 낮음");}
        if(!Float.isNaN(cool)&&cool>=110)return t("냉각수 과열");
        float co=v(Telemetry.CLUTCH_ODD),ce=v(Telemetry.CLUTCH_EVEN);boolean even=Float.isNaN(co)||!Float.isNaN(ce)&&ce>co;
        float hot=even?ce:co;int lv=Telemetry.clutchLevel(hot);   // 7DCT: the hotter clutch, only once it runs warm
        if(lv>0)return t(lv==2?"클러치 과열":"클러치 온도 높음")+" · "+t(even?"짝수단":"홀수단")+" "+fmt("%.0f",hot)+"°C";
        if(v(Telemetry.PARK_BRAKE)>0&&v(7)>3)return t("주차 브레이크");
        if(v(Telemetry.DPF_REGEN)>0)return t("DPF 재생 중");
        return null;
    }
    private void arrow(Canvas c,float x,int dir,boolean on){
        path.reset();path.moveTo(x,268);path.lineTo(x+dir*24,252);path.lineTo(x+dir*24,284);path.close();poly(c,on?0xff2f8f5a:0xff0b0f0d);
    }
}
