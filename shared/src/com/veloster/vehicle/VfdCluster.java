package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import java.util.Calendar;
import java.util.Locale;

/** 80s digital dash: teal VFD glass with ghost segments, stepped speed bar, rising tach, TURBO lamp, gear in amber. */
final class VfdCluster extends ClusterKit {
    private static final int ON=0xff4ff3d3,GHOST=0xff0b211d,AMB=0xffffb23e,AMB_GHOST=0xff261b09,RED=0xffff4b3a,DIM=0xff44ac96,BOX=0xff163a33;

    boolean brakeNow,shiftNow,lowPressure;
    private static final String[] STATUS={"TCS ACT","ESC ACT","BRAKE","SHIFT","ABS ACT"};
    void windows(Canvas c,RetroFascia fascia){
        fascia.window(c,34,184,322,323,9,0xff031410);
        fascia.window(c,334,184,766,323,9,0xff02100e);
    }

    static float tachTop(int i){
        float f=(i+.5f)/80;
        return 156-(17+58*f*f);
    }

    @Override protected void draw(Canvas c){
        float v=v(7),rpm=v(0),boost=v(Telemetry.BOOST),top=boostTop();
        float scale=prof.maxRpm;
        for(int i=0;i<80;i++){
            float x=43+9*i,f=(i+.5f)/80,tip=tachTop(i);
            int glow=f*scale>=prof.redline?RED:f*scale>prof.redline-1000?AMB:ON;
            boolean lit=rpm>=scale*f;
            line(c,x,156,x+9,tip,6,lit?glow:glow==RED?0xff431512:GHOST);
            if(lit)line(c,x+9,tip-2,x+9,tip+3,5,0xffc2fff5);
        }
        for(int k=0;k<=scale/1000;k++)mono(c,String.valueOf(k),44+720*k*1000/scale,176,15,k*1000>=prof.redline?RED:ON,Paint.Align.CENTER);
        mono(c,"RPM × 1000",46,98,16,AMB,Paint.Align.LEFT);
        mono(c,"TURBO   /   VFD",46,119,13,DIM,Paint.Align.LEFT);
        // big speed
        String sp=Float.isNaN(v)?"---":String.valueOf(Math.round(v));while(sp.length()<3)sp=" "+sp;
        seg7(c,sp,269,193,117,ON,GHOST,false);
        mono(c,"KM/H",315,309,15,DIM,Paint.Align.RIGHT);
        // warning words, lit only while on
        boolean[] on={v(Telemetry.TCS)>0,v(Telemetry.ESC)>0,brakeNow,shiftNow,v(Telemetry.ABS)>0};
        for(int i=0;i<STATUS.length;i++)mono(c,STATUS[i],63+i*65,346,13,on[i]?AMB:0xff604830,Paint.Align.CENTER);
        mono(c,"TPMS",515,346,13,lowPressure?AMB:0xff604830,Paint.Align.CENTER);
        seg7(c,Float.isNaN(rpm)?"----":Fmt.f("%4d",Math.round(rpm/10f)*10),670,196,73,AMB,AMB_GHOST,false);
        mono(c,"RPM",736,266,18,AMB,Paint.Align.RIGHT);
        for(int i=0;i<40;i++){
            float x=347+10*i;
            fill(c,x,283,x+7,303,v>=(i+.5f)*6?i>=33?AMB:ON:GHOST);
        }
        for(int i=0;i<=6;i++)mono(c,String.valueOf(i*40),347+i*66,319,12,DIM,Paint.Align.CENTER);
        mono(c,"KM/H",745,346,14,ON,Paint.Align.RIGHT);
        // bottom boxes
        box(c,24,140,"OIL");box(c,172,140,"COOLANT");box(c,320,96,"GEAR");box(c,424,170,"BOOST");box(c,602,174,"VOLTS . TRIP");
        float oil=v(1),cool=v(2);
        hbar(c,34,Float.isNaN(oil)?0:(oil-40)/110,-1,13);mono(c,"C",34,422,12,DIM,Paint.Align.LEFT);mono(c,"H",150,422,12,DIM,Paint.Align.RIGHT);
        seg7(c,fmt("%.0f",oil).replace("—","---"),154,426,24,ON,GHOST,false);mono(c,"°C",38,448,12,DIM,Paint.Align.LEFT);
        hbar(c,182,Float.isNaN(cool)?0:(cool-40)/80,-1,13);mono(c,"C",182,422,12,DIM,Paint.Align.LEFT);mono(c,"H",298,422,12,DIM,Paint.Align.RIGHT);
        seg7(c,fmt("%.0f",cool).replace("—","--"),302,426,24,ON,GHOST,false);mono(c,"°C",186,448,12,DIM,Paint.Align.LEFT);
        String g=gear();boolean m=manualGate(g);if(m)g=g.substring(1);   // manual gate: the digit in segments, a small M beside it
        if(g.length()==0||"—".equals(g))g="-";   // seg7 lights the middle bar for a missing gear
        boolean one=g.length()==1&&"0123456789PRND-".indexOf(g.charAt(0))>=0;
        seg7(c,one?g:" ",392,386,64,AMB,AMB_GHOST,false);
        if(m)mono(c,"M",398,386,18,AMB,Paint.Align.LEFT);
        else if(!one)bold(c,g,368,446,40,AMB,Paint.Align.CENTER);
        // boost bar: -0.7 .. top, zero tick, TURBO lamp past 0.4 bar
        float span=top+0.7f,bf=Float.isNaN(boost)?0:(boost+0.7f)/span,z=434+0.7f/span*150;
        for(int i=0;i<20;i++){float val=-0.7f+(i+.5f)*span/20;boolean isOn=i<Math.round(bf*20);fill(c,434+i*7.5f,388,439.5f+i*7.5f,406,isOn?(val>top*0.8f?AMB:ON):GHOST);}
        fill(c,z-1,384,z,410,DIM);mono(c,"0",z,422,12,DIM,Paint.Align.CENTER);mono(c,Fmt.f("%.1f",top),584,422,12,DIM,Paint.Align.RIGHT);
        boolean turbo=!Float.isNaN(boost)&&boost>0.4f;
        if(turbo)round(c,434,430,504,452,4,AMB);else outline(c,434,430,504,452,4,1,AMB_GHOST);
        text(c,"TURBO",469,447,15,turbo?0xff1a0e00:AMB_GHOST,Paint.Align.CENTER,android.graphics.Typeface.DEFAULT_BOLD);
        seg7(c,Float.isNaN(boost)?"---":(boost<0?"-":" ")+Fmt.f("%.1f",Math.abs(boost)),584,428,24,ON,GHOST,false);
        float volts=v(Telemetry.BAT_VOLTAGE);
        seg7(c,fmt("%.1f",volts).replace("—","--.-"),764,384,22,ON,GHOST,false);mono(c,"V",612,400,12,DIM,Paint.Align.LEFT);
        seg7(c,st==null?"---.-":Fmt.f("%.1f",trip()),764,412,22,ON,GHOST,false);mono(c,"TRIP",612,428,12,DIM,Paint.Align.LEFT);
        Calendar k=Calendar.getInstance();
        seg7(c,Fmt.f("%02d:%02d",k.get(Calendar.HOUR_OF_DAY),k.get(Calendar.MINUTE)),764,438,18,AMB,AMB_GHOST,false);
    }
    private float tripKm;
    private long tripAt;
    /** Distance since the app started, from the speed seen between frames (every frame, whatever page shows). */
    @Override protected void tick(){
        float v=v(7);
        if(tripAt!=0&&!Float.isNaN(v)&&now-tripAt<2000)tripKm+=v*(now-tripAt)/3600000f;
        tripAt=now;
    }
    private float trip(){return tripKm;}
    private void box(Canvas c,float x,float w,String label){outline(c,x,358,x+w,462,6,1,BOX);mono(c,label,x+10,376,13,DIM,Paint.Align.LEFT);}
    /** 16-cell bar; cells below lowWarn or from highWarn up turn amber / red. */
    private void hbar(Canvas c,float x,float frac,int lowWarn,int highWarn){
        int litN=Math.round(clamp(frac,0,1)*16);
        for(int i=0;i<16;i++){int col=i<lowWarn?AMB:highWarn>=0&&i>=highWarn?RED:ON;fill(c,x+i*7.5f,388,x+5.5f+i*7.5f,406,i<litN?col:GHOST);}
    }
}
