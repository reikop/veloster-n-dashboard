package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.RectF;
import android.graphics.Typeface;

/** N floating instruments. The service caches the frame, labels, logo and unlit ticks.
 * Only the readings, warnings and lit portions move with the samples. */
final class FloatN {
    private static final int ICE=0xffa5e2ff,WHITE=0xfff7fcff,MUTE=0xffaac0d1,
        LINE=0xff304758,BAR=0xff70d3ff,RED=0xffff4055;
    private static final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF r=new RectF();
    private static final String[] WHEEL={"FL","FR","RL","RR"};
    private FloatN(){}
    private static boolean fixed(){return FloatPanel.PASS!=FloatPanel.DYN;}
    private static boolean live(){return FloatPanel.PASS!=FloatPanel.STAT;}
    private static int warn(int level,int color){return FloatSkin.warn(level,color,false);}
    private static void text(Canvas c,String s,float x,float y,float size,float max,int color,Paint.Align align,boolean digits){
        if(s==null||s.length()==0)return;
        p.setTypeface(digits&&Fonts.BOLD!=null?Fonts.BOLD:Typeface.DEFAULT_BOLD);
        p.setTextAlign(align);p.setColor(color);p.setTextSize(size);
        float w=p.measureText(s);if(w>max)p.setTextSize(size*max/w);
        c.drawText(s,x,y,p);
    }
    private static void line(Canvas c,float x,float y,float x1,float y1,float weight,int color){
        p.setColor(color);p.setStrokeWidth(weight);c.drawLine(x,y,x1,y1,p);
    }
    private static LinearGradient face;
    private static float faceHeight;
    private static int faceAlpha;
    static void body(Canvas c,float w,float h,float k,float alpha){
        int a=Math.min(255,Math.round(240*alpha))<<24;
        if(face==null||faceHeight!=h||faceAlpha!=a){
            faceHeight=h;faceAlpha=a;
            face=new LinearGradient(0,0,0,h,a|0x192d3e,a|0x060f1b,Shader.TileMode.CLAMP);
        }
        float rad=Math.min(12*k,h/2);
        r.set(.6f,.6f,w-.6f,h-.6f);
        p.setStyle(Paint.Style.FILL);p.setColor(WHITE);p.setShader(face);
        c.drawRoundRect(r,rad,rad,p);p.setShader(null);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.2f);p.setColor(0xff537181);
        c.drawRoundRect(r,rad,rad,p);p.setStyle(Paint.Style.FILL);
        // A short, split racing stripe follows the top bevel, clear of the values.
        line(c,12*k,1.4f*k,w-38*k,1.4f*k,1,0x555f879e);
        line(c,w-35*k,1.6f*k,w-21*k,1.6f*k,2*k,ICE);
        line(c,w-19*k,1.6f*k,w-12*k,1.6f*k,2*k,RED);
    }
    static void grid(Canvas c,int n,int cols,int cw,int ch,float k,FloatSkin.Cell[] cells){
        int rows=(n+cols-1)/cols,w=cols*cw,h=rows*ch;
        if(fixed()){
            body(c,w,h,k,FloatPanel.alphaF());
            for(int i=1;i<cols;i++)line(c,i*cw,6*k,i*cw,h-6*k,k,LINE);
            for(int i=1;i<rows;i++)line(c,7*k,i*ch,w-7*k,i*ch,k,LINE);
        }
        for(int i=0;i<n;i++){
            c.save();c.translate(i%cols*cw,i/cols*ch);c.scale(cw/124f,ch/64f);
            cell(c,cells[i],i==0);
            c.restore();
        }
    }
    private static void cell(Canvas c,FloatSkin.Cell d,boolean lead){
        if(fixed()){
            if(lead)StartupBadge.mark(c,10,8,23);
            float x=lead?37:10;
            float unit=d.unit.isEmpty()?0:Math.min(34,8+d.unit.length()*5.6f);
            text(c,d.name,x,17,11.5f,114-unit-x,lead?ICE:MUTE,Paint.Align.LEFT,false);
            text(c,d.unit,114,17,10.5f,unit-3,MUTE,Paint.Align.RIGHT,false);
        }
        if(d.quad!=null){
            if(fixed())TpmsCar.draw(c,62,22,40);
            if(live())for(int j=0;j<4;j++){
                float x=6+69*(j%2),y=37+19*(j/2);
                text(c,WHEEL[j],x,y,10,14,MUTE,Paint.Align.LEFT,true);
                text(c,d.q4[j],x+43,y,18,29,warn(d.l4[j],WHITE),Paint.Align.RIGHT,true);
            }
            return;
        }
        boolean bar=d.bar&&!Float.isNaN(d.f);
        if(live()){
            text(c,d.val,9,bar?48:54,bar?33:37,106,warn(d.lv,lead?ICE:WHITE),Paint.Align.LEFT,true);
        }
        if(!bar)return;
        float f=Math.min(1,Math.max(0,d.f));
        if(fixed()){
            line(c,10,56,114,56,3,LINE);
            for(int j=1;j<4;j++){float x=10+26*j;line(c,x,53,x,59,1,0xff53697a);}
        }
        if(live()){
            float zero=10+104*d.zero,tip=10+104*f;
            line(c,zero,56,tip,56,3,warn(d.lv,lead?BAR:ICE));
            line(c,tip,59,tip+2,53,2,warn(d.lv,WHITE));
        }
        if(live()&&!Float.isNaN(d.pf)){
            float x=10+104*Math.min(1,Math.max(0,d.pf));
            line(c,x,59,x+2,53,1.5f,WHITE);
        }
    }
    static void pill(Canvas c,int n,float k,FloatSkin.Cell[] cells,float rpm,String gear){
        c.save();c.scale(k,k);
        if(fixed()){
            body(c,44+n*81,40,1,FloatPanel.alphaF());
            p.setColor(0xff07131f);c.drawCircle(20,20,16,p);
            arc(c,1,LINE);
        }
        if(live()){
            if(!Float.isNaN(rpm))arc(c,Math.max(0,Math.min(1,rpm)),rpm>.85f?RED:BAR);
            text(c,gear,20,26,18,21,WHITE,Paint.Align.CENTER,true);
        }
        for(int i=0;i<n;i++){
            FloatSkin.Cell d=cells[i];float x=41+81*i;
            if(fixed()&&i>0)line(c,x-4,6,x-4,34,1,LINE);
            if(d.quad!=null){
                if(live())for(int j=0;j<4;j++)
                    text(c,d.q4[j]+("°C".equals(d.unit)&&!"—".equals(d.q4[j])?"°":""),x+11+46*(j%2),18+15*(j/2),15,34,warn(d.l4[j],WHITE),Paint.Align.CENTER,true);
                if(fixed()){
                    line(c,x+34,6,x+34,14,1,LINE);line(c,x+34,26,x+34,34,1,LINE);
                    text(c,d.unit,x+34,23,9,16,MUTE,Paint.Align.CENTER,false);
                }
            }else{
                if(fixed()){
                    if(i==0)StartupBadge.mark(c,x,6,18);
                    text(c,d.name,x+(i==0?22:0),14,10,i==0?51:72,MUTE,Paint.Align.LEFT,false);
                }
                if(live()){
                    text(c,d.val,x,34,22,d.unit.length()>0?48:71,warn(d.lv,WHITE),Paint.Align.LEFT,true);
                    text(c,d.unit,x+73,33,9,23,MUTE,Paint.Align.RIGHT,false);
                }
            }
        }
        c.restore();
    }
    private static void arc(Canvas c,float f,int color){
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(3);p.setColor(color);r.set(6,6,34,34);
        c.drawArc(r,135,KeyPath.arc(270*f),false,p);p.setStyle(Paint.Style.FILL);
    }
}
