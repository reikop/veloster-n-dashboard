package com.veloster.carplayhub;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.AnimationUtils;
import com.veloster.i18n.UiText;

/** A decorative tachometer. Only the needle moves, once when the launcher opens. */
final class ClusterTile extends View {
    private static final String[] DIGITS={"0","1","2","3","4","5","6","7","8"};
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect=new RectF();
    private final String title=UiText.t("N 계기판"), action=Look.word("열기","Open");
    private final boolean animate;
    private long start;
    private LinearGradient base,shade;
    private RadialGradient lens;

    ClusterTile(Context context, boolean animate) {
        super(context);
        this.animate=animate;
        setContentDescription(title+" · "+UiText.t("대시보드 열기"));
        setBackgroundDrawable(Look.look(0xff132d48,0xff385678,16));
    }

    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH) {
        base=new LinearGradient(0,0,w,h,0xff204668,0xff0b2038,Shader.TileMode.CLAMP);
        shade=new LinearGradient(w*.48f,0,w*.75f,0,0xff132d48,0x00132d48,Shader.TileMode.CLAMP);
        lens=new RadialGradient(w*.86f,h*.75f,h*.72f,
            new int[]{0xff142f4b,0xff091729,0xff173a57,0x001b537d},
            new float[]{0,.7f,.91f,1},Shader.TileMode.CLAMP);
    }

    private void ring(Canvas c,float r,float width,int color,float from,float sweep) {
        rect.set(-r,-r,r,r);ink.setStyle(Paint.Style.STROKE);ink.setColor(color);
        ink.setStrokeWidth(width);c.drawArc(rect,from,sweep,false,ink);
        ink.setStyle(Paint.Style.FILL);
    }

    @Override protected void onDraw(Canvas c) {
        float w=getWidth(),h=getHeight();
        rect.set(1,1,w-1,h-1);
        ink.setShader(base);c.drawRoundRect(rect,15,15,ink);
        ink.setShader(lens);c.drawRoundRect(rect,15,15,ink);ink.setShader(null);
        c.save();
        c.clipRect(1,1,w-1,h-1);
        c.translate(w*.86f,h*.75f);
        float scale=Math.min(h/206f,w/310f);
        c.scale(scale,scale);
        ring(c,139,1,0xff4f799f,98,220);
        ring(c,132,4,0xff72caff,100,166);
        ring(c,132,5,0xffff425d,266,48);
        ring(c,80,1,0xff274b6a,100,214);
        ink.setTypeface(Typeface.DEFAULT_BOLD);ink.setTextAlign(Paint.Align.CENTER);
        ink.setTextSize(17);
        c.save();c.rotate(100);
        for(int i=0;i<=40;i++){
            boolean big=i%5==0;
            ink.setColor(i>=32?0xffff5867:big?0xffe1f7ff:0xff7199b7);
            ink.setStrokeWidth(big?3:1.25f);
            c.drawLine(big?110:119,0,126,0,ink);
            if(big){
                c.save(); c.translate(96,0); c.rotate(-100-i*5.2f);
                c.drawText(DIGITS[i/5],0,6,ink);c.restore();
            }
            c.rotate(5.2f);
        }
        c.restore();
        if(start==0)start=AnimationUtils.currentAnimationTimeMillis();
        float t=animate?Math.min(1,(AnimationUtils.currentAnimationTimeMillis()-start)/850f):1;
        float phase=t<.6f?1-t/.6f:(1-t)/.4f;
        float angle=t<.6f?278-163*phase*phase:238+40*phase*phase;
        c.rotate(angle);
        ink.setColor(0x48ff3151);ink.setStrokeWidth(8);c.drawLine(-21,0,127,0,ink);
        ink.setColor(0xffff354d);ink.setStrokeWidth(4);c.drawLine(-21,0,127,0,ink);
        ink.setColor(0xffffb2a8);ink.setStrokeWidth(1);c.drawLine(12,-1,126,-1,ink);
        ink.setColor(0xff082037);c.drawCircle(0,0,18,ink);
        ring(c,16,2,0xff6497b8,0,360);ring(c,12,1,0xff2d5372,0,360);
        c.restore();
        if(t<1)postInvalidateOnAnimation();
        rect.set(1,1,w-1,h-1);
        ink.setShader(shade);c.drawRoundRect(rect,15,15,ink);ink.setShader(null);
        ink.setTextAlign(Paint.Align.LEFT);
        ink.setTextSize(13);ink.setColor(Look.ICE);
        c.drawText("V E L O S T E R",22,h*.21f,ink);
        ink.setTextSize(33);
        ink.setTextSize(Math.min(33,33*w*.45f/ink.measureText(title)));
        ink.setColor(Look.TXT);
        c.drawText(title,21,h*.5f,ink);
        float y=h*.77f;
        rect.set(22,y-20,133,y+20);ink.setColor(Look.ICE);c.drawRoundRect(rect,10,10,ink);
        ink.setTextSize(18);ink.setColor(Look.BG);c.drawText(action,38,y+6,ink);
        ink.setStrokeWidth(2.3f);
        c.drawLine(94,y,115,y,ink);c.drawLine(108,y-7,115,y,ink);c.drawLine(108,y+7,115,y,ink);
        if(isPressed()||isFocused()){
            rect.set(2,2,w-2,h-2);ink.setColor(0x33b7e3ff);c.drawRoundRect(rect,14,14,ink);
        }
    }
}
