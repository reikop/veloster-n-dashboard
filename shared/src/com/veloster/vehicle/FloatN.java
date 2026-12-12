package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;

/** N floating instruments. The service caches the frame, labels, logo and unlit ticks.
 * Only the readings, warnings and lit portions move with the samples. */
final class FloatN {
    private static final int ICE=0xffa4dfff,WHITE=0xfff5fbff,MUTE=0xffb3c9d8,
        LINE=0xff304858,BAR=0xff78d2ff,RED=0xffff3a51;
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
    static void body(Canvas c,float w,float h,float k,float alpha){
        int a=Math.min(255,Math.round(241*alpha));
        float rad=Math.min(10*k,h/2);
        r.set(.6f,.6f,w-.6f,h-.6f);
        p.setColor((a<<24)|0x07121e);c.drawRoundRect(r,rad,rad,p);
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.2f);p.setColor(0xff456073);
        c.drawRoundRect(r,rad,rad,p);p.setStyle(Paint.Style.FILL);
        line(c,10*k,1.5f*k,33*k,1.5f*k,2*k,ICE);
        line(c,35*k,1.5f*k,46*k,1.5f*k,2*k,RED);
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
            if(lead)StartupBadge.mark(c,10,8,26);
            float x=lead?41:10;
            text(c,d.name,x,18,12,(d.quad==null?115:93)-x,lead?ICE:MUTE,Paint.Align.LEFT,false);
            if(d.quad!=null)text(c,d.unit,114,18,10,19,MUTE,Paint.Align.RIGHT,false);
        }
        if(d.quad!=null){
            if(fixed())TpmsCar.draw(c,62,22,40);
            if(live())for(int j=0;j<4;j++){
                float x=6+69*(j%2),y=37+19*(j/2);
                text(c,WHEEL[j],x,y,10,14,MUTE,Paint.Align.LEFT,true);
                text(c,d.q4[j],x+43,y,18,28,warn(d.l4[j],WHITE),Paint.Align.RIGHT,true);
            }
            return;
        }
        boolean bar=d.bar&&!Float.isNaN(d.f);
        if(live()){
            float y=bar?47:51;
            text(c,d.val,10,y,bar?29:32,d.unit.length()>0?76:104,warn(d.lv,lead?ICE:WHITE),Paint.Align.LEFT,true);
            text(c,d.unit,114,y,11,27,MUTE,Paint.Align.RIGHT,false);
        }
        if(!bar)return;
        float f=Math.min(1,Math.max(0,d.f));
        for(int j=0;j<18;j++){
            float x=10+j*5.83f;
            if(fixed())line(c,x,59,x+2,53,4,LINE);
            if(live()&&FloatSkin.lit(j,18,f,d.zero,true))
                line(c,x,59,x+2,53,4,warn(d.lv,BAR));
        }
        if(live()&&!Float.isNaN(d.pf)){
            float x=10+100*Math.min(1,Math.max(0,d.pf));
            line(c,x,60,x+2.5f,52,1.3f,WHITE);
        }
    }
    static void pill(Canvas c,int n,float k,FloatSkin.Cell[] cells,float rpm,String gear){
        c.save();c.scale(k,k);
        if(fixed()){
            body(c,44+n*81,40,1,FloatPanel.alphaF());
            arc(c,1,LINE);
        }
        if(live()){
            if(!Float.isNaN(rpm))arc(c,Math.max(0,Math.min(1,rpm)),rpm>.85f?RED:BAR);
            text(c,gear,20,26,17,21,WHITE,Paint.Align.CENTER,true);
        }
        for(int i=0;i<n;i++){
            FloatSkin.Cell d=cells[i];float x=41+81*i;
            if(fixed()&&i>0)line(c,x-4,6,x-4,34,1,LINE);
            if(d.quad!=null){
                if(live())for(int j=0;j<4;j++)
                    text(c,d.q4[j],x+11+46*(j%2),18+15*(j/2),15,30,warn(d.l4[j],WHITE),Paint.Align.CENTER,true);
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
                    text(c,d.val,x,34,20,d.unit.length()>0?48:71,warn(d.lv,ICE),Paint.Align.LEFT,true);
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
