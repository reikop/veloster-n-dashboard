package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Common dial primitives in logical pixels. UI thread only. Callers choose the palette. */
final class DialArt {
    private static final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private static final RectF bounds=new RectF();
    private static final KeyPath plate=new KeyPath();
    private static final Shader glass=new RadialGradient(0,-18,120,
        new int[]{0xff172a39,0xff0a121b,0xff030810,0xff21313c},
        new float[]{0,.64f,.92f,1},Shader.TileMode.CLAMP);
    private static final Shader halo=new RadialGradient(0,0,100,
        new int[]{0x002880ff,0x083a8cdf,0x383da6ef,0x002479ff},
        new float[]{0,.57f,.84f,1},Shader.TileMode.CLAMP);
    private static void shade(Canvas c,float x,float y,float r,Shader shader){
        ink.setColor(0xffffffff);ink.setStyle(Paint.Style.FILL);ink.setShader(shader);
        c.save();c.translate(x,y);c.scale(r/100,r/100);c.drawCircle(0,0,100,ink);c.restore();ink.setShader(null);
    }
    static void lens(Canvas c,float x,float y,float r){shade(c,x,y,r,glass);}
    static void halo(Canvas c,float x,float y,float r){shade(c,x,y,r,halo);}
    static void arc(Canvas c,float x,float y,float r,float start,float sweep,float w,int color){
        if(Float.isNaN(sweep)||Math.abs(sweep)<.25f)return;
        bounds.set(x-r,y-r,x+r,y+r);
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(w);ink.setColor(color);
        c.drawArc(bounds,KeyPath.arc(start),KeyPath.arc(sweep),false,ink);
    }
    static void plate(Canvas c,float l,float t,float r,float b,float cut,int face,int edge){
        plate.reset();plate.moveTo(l+cut,t);plate.lineTo(r,t);plate.lineTo(r,b-cut);
        plate.lineTo(r-cut,b);plate.lineTo(l,b);plate.lineTo(l,t+cut);plate.close();
        ink.setStyle(Paint.Style.FILL);ink.setColor(face);c.drawPath(plate.kept(),ink);
        if(edge!=0){ink.setColor(edge);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(1.5f);c.drawPath(plate.kept(),ink);}
    }
    static void label(Canvas c,String s,float x,float baseline,float size,int color,float room){
        ink.setTextAlign(Paint.Align.CENTER);ink.setTypeface(Fonts.BOLD!=null?Fonts.BOLD:Typeface.DEFAULT_BOLD);
        ink.setStyle(Paint.Style.FILL);ink.setColor(color);ink.setTextSize(size);
        float w=ink.measureText(s);
        if(w>room)ink.setTextSize(size*room/w);
        c.drawText(s,x,baseline,ink);
    }
    static void ticks(Canvas c,float x,float y,float r,float start,float sweep,int n,int major,float len,int color){
        ink.setStyle(Paint.Style.STROKE);ink.setColor(color);
        for(int i=0;i<=n;i++){
            double a=Math.toRadians(start+sweep*i/n);
            float cos=(float)Math.cos(a),sin=(float)Math.sin(a),inner=r-len*(i%major==0?1:.42f);
            ink.setStrokeWidth(i%major==0?2.5f:1);
            c.drawLine(x+r*cos,y+r*sin,x+inner*cos,y+inner*sin,ink);
        }
    }
}
