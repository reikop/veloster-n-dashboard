package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Path;
import android.graphics.Shader;

import static com.veloster.vehicle.TapePalette.mix;

/** Screen-printed cassette stocks. Compose the fixed parts at native size only when the selected inks change. */
final class TapePrint {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Canvas c;
    private final TapePalette colors;

    TapePrint(Bitmap output,Bitmap shell,TapePalette colors){
        c=new Canvas(output);
        this.colors=colors;
        Shader texture=new BitmapShader(shell,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
        paint.setShader(texture);
        // Keep the mould seams, embossed lettering and reflections of the original translucent plastic.
        paint.setColorFilter(tone(mix(0xff131319,colors.stripe,38),58,1.04f));
        c.drawRect(0,0,480,282,paint);
        paint.setColorFilter(null);
        for(int x:new int[]{16,463})for(int y:new int[]{15,267})c.drawCircle(x,y,10,paint);
        c.drawCircle(240,241,10,paint);
        // The paper's measured white is around 230. Use its grain as the lightness variation in the new print.
        RectF label=new RectF(22,22,457,205);
        paint.setColorFilter(tone(colors.paper,230,.84f));
        c.drawRoundRect(label,19,19,paint);
        paint.setColorFilter(null);
        paint.setShader(null);
        c.save();
        c.clipRect(22,22,457,44);
        paint.setColor(colors.trim);
        c.drawRoundRect(label,19,19,paint);
        c.restore();
        bar(22,42,457,44,colors.accent);
        bar(57,28,58,38,0x66ffffff);
        for(int i=0;i<4;i++){
            int x=68+i*8;
            stroke(x,38,x+5,28,5,i==3?colors.accent:colors.stripe);
        }
        bar(106,32,337,33,0x55ffffff);
        bar(22,93,457,171,colors.trim);
        wing(false);
        wing(true);
        // Original reel cut-outs, hubs, screws and the moving tape retain their own materials.
        paint.setShader(texture);
        paint.setColor(0xffffffff);
        c.drawRoundRect(new RectF(92,94,387,170),38,38,paint);
        paint.setShader(null);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(1);
        paint.setColor(0x60ffffff);
        c.drawRoundRect(new RectF(22.5f,22.5f,456.5f,204.5f),18,18,paint);
    }

    private static ColorMatrixColorFilter tone(int rgb,float base,float gain){
        float r=.30f*gain,g=.59f*gain,b=.11f*gain,zero=base*gain;
        return new ColorMatrixColorFilter(new float[]{
            r,g,b,0,((rgb>>16)&255)-zero,
            r,g,b,0,((rgb>>8)&255)-zero,
            r,g,b,0,(rgb&255)-zero,
            0,0,0,1,0
        });
    }

    private void bar(float l,float t,float r,float b,int ink){
        paint.setColor(ink);
        c.drawRect(l,t,r,b,paint);
    }
    private void stroke(float x,float y,float endX,float endY,float width,int ink){
        paint.setStrokeWidth(width);
        paint.setColor(ink);
        c.drawLine(x,y,endX,endY,paint);
    }
    private void wing(boolean right){
        int dye=colors.stripe,accent=colors.accent,dark=colors.trim;
        c.save();
        if(right){c.translate(479,0);c.scale(-1,1);}
        c.clipRect(22,93,131,171);
        switch(colors.stock.motif){
            case STRIPES:
                for(int i=0;i<5;i++){
                    int x=2+i*21;
                    int ink=i==0?accent:i==1?mix(dye,accent,50):i==2?dye:mix(dye,dark,i==3?30:64);
                    stroke(x,178,x+43,86,15,ink);
                }
                break;
            case SUN:
                paint.setColor(accent);
                c.drawCircle(59,131,29,paint);
                c.save();
                c.clipRect(22,130,130,170);
                paint.setColor(dye);
                c.drawCircle(59,131,29,paint);
                c.restore();
                for(int i=0;i<5;i++)bar(24,128+i*7,101,129+i*8,dark);
                break;
            case BARS:
                int[] lengths={10,20,34,57,39,17,30,46,26,16,8};
                for(int j=0;j<lengths.length;j++){
                    int x=29+j*6,h=lengths[j];
                    bar(x,132-h/2,x+4,132+h/2,j<5?accent:dye);
                }
                for(int y=107;y<161;y+=5)bar(24,y,92,y+1,dark);
                break;
            case WAVE:
                Path wave=new Path();
                for(int i=0;i<6;i++){
                    wave.reset();
                    int start=105+i*8;
                    for(int x=21;x<107;x+=2){
                        float y=start+(float)Math.sin((x-34)*.076)*12;
                        if(x==21)wave.moveTo(x,y);else wave.lineTo(x,y);
                    }
                    paint.setColor(i<2?accent:i==2?mix(dye,accent,45):dye);
                    paint.setStrokeWidth(4);
                    paint.setStyle(Paint.Style.STROKE);
                    c.drawPath(wave,paint);
                }
                paint.setStyle(Paint.Style.FILL);
                break;
            case ORBIT:
                for(int i=0;i<6;i++){
                    paint.setStyle(Paint.Style.STROKE);
                    paint.setStrokeWidth(4);
                    paint.setColor(i<3?accent:dye);
                    c.drawCircle(79,132,50-i*8,paint);
                }
                paint.setStyle(Paint.Style.FILL);
                break;
            case CHROME:
                for(int i=0;i<11;i++){
                    int end=96-i*6;
                    bar(22,98+i*6,end,102+i*6,i==3?0xffe84c32:i<3?accent:dye);
                }
                break;
        }
        c.restore();
    }
}
