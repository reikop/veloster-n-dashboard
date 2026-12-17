package com.veloster.vehicle;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.LruCache;
import java.io.IOException;
import java.io.InputStream;

/** Draw the native pointer and light channels over a baked N Drive dial.
 * Bounded to seven plates (three live plus product thumbnails) on API 17. */
final class RacerDial {
    private final LruCache<Integer,Bitmap> plates=new LruCache<Integer,Bitmap>(7);
    private final RectF rect=new RectF();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final Path needle=new Path();
    private AssetManager assets;
    private static final float[] OFF={0,0,0,0,0};
    private static final int[] DAY_HAND={0xffff3924,0xfff6f7f8,0xffe9e3d8,0xfff6f7f8};

    void bind(AssetManager assets){this.assets=assets;}
    void trim(){plates.evictAll();}
    private Bitmap plate(int product,int color,boolean night,int id){
        if(product==RacerGauges.N2&&id==RacerGauges.WATER)id=RacerGauges.OIL;
        int key=(((product*4+color)*2+(night?1:0))*8)+id;
        Bitmap image=plates.get(key);
        if(image!=null)return image;
        try{
            InputStream in=assets.open(RacerGauges.asset(product,color,night,id));
            try{image=BitmapFactory.decodeStream(in);}finally{in.close();}
        }catch(IOException e){android.util.Log.e("Racer","Missing dial",e);}
        if(image==null)image=Bitmap.createBitmap(1,1,Bitmap.Config.ARGB_8888);
        plates.put(key,image);
        return image;
    }
    private void tint(int rgb,float alpha){
        paint.setColor(rgb);paint.setAlpha(Math.round(alpha*255));
    }
    // Unit gradients are reused at all sizes. No blur pass on each frame.
    private static Shader glow(int color){
        return new LinearGradient(0,-1,0,1,new int[]{color,0x38000000|color,0xc0000000|color,0x38000000|color,color},
            new float[]{0,.32f,.5f,.68f,1},Shader.TileMode.CLAMP);
    }
    private static Shader halo(int color){
        return new RadialGradient(0,0,1,new int[]{0xf0000000|color,0x78000000|color,0x22000000|color,color},
            new float[]{0,.27f,.53f,1},Shader.TileMode.CLAMP);
    }
    private final Shader redGlow=glow(0xff210d),whiteGlow=glow(0xc4e0ff);
    private final Shader warning=halo(0xff2007),peak=halo(0x164bff);
    private void lamp(Canvas c,float x,float y,float r,int color,float alpha,boolean bar){
        if(alpha<=0)return;
        float w=bar?r*1.8f:0;
        c.save();c.translate(x,y);c.scale(bar?r*6:r*3.4f,r*3.4f);
        tint(0xffffffff,alpha);paint.setShader(color==0xffff2a0c?warning:peak);
        c.drawCircle(0,0,1,paint);paint.setShader(null);c.restore();
        paint.setStrokeCap(Paint.Cap.ROUND);tint(color,alpha);
        if(bar){paint.setStrokeWidth(2*r);c.drawLine(x-w,y,x+w,y,paint);}
        else c.drawCircle(x,y,r,paint);
        tint(0xfffff4e8,alpha*.94f);
        if(bar){paint.setStrokeWidth(r*.78f);c.drawLine(x-w*.78f,y,x+w*.78f,y,paint);}
        else c.drawCircle(x,y,r*.47f,paint);
    }
    // A frame contains the needle fraction, dial, pointer, warning and peak intensities.
    void draw(Canvas c,float x,float y,float r,int product,int color,boolean night,int id,
              float position,float[] frame,boolean off){
        Bitmap image=plate(product,color,night,id);
        rect.set(x-r,y-r,x+r,y+r);paint.setColor(0xffffffff);
        c.drawBitmap(image,null,rect,paint);
        if(image.getWidth()<2)return;
        float R=RacerGauges.RADIUS[product]*r;
        boolean n2=product==RacerGauges.N2,rs=product==RacerGauges.RS,printed=rs&&!night;
        if(off)frame=OFF;
        float beam=1;
        if(frame!=null){
            float shade=1-frame[1];
            tint(0xff020306,shade*(printed?.12f:night?.992f:product==1?.89f:.973f));
            c.drawCircle(x,y,n2?r*.93f:R+.5f,paint);
            if(night&&!n2){
                tint(0xff010205,shade*.45f);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(r-R);
                c.drawCircle(x,y,(r+R)/2,paint);paint.setStyle(Paint.Style.FILL);
            }
            float ambient=printed?1:product==0?0:night?.13f:.4f;
            beam=ambient+(1-ambient)*frame[2];
        }
        if(!Float.isNaN(position)){
            boolean red=product==0||rs&&color>=2;
            int hand=night?(red?0xffff5935:0xfff7fcff):rs&&red?0xffed5217:DAY_HAND[product];
            c.save();c.translate(x,y);c.rotate(90+position*270);
            float w=Math.max(.85f,R*(rs?.014f:.023f));
            paint.setStrokeCap(Paint.Cap.BUTT);
            c.save();c.scale(R,w*3.8f);
            paint.setShader(red?redGlow:whiteGlow);paint.setAlpha(Math.round(beam*(night?190:68)));
            c.drawRect(0,-1,.93f,1,paint);paint.setShader(null);c.restore();
            needle.reset();needle.moveTo(-R*.027f,-w);needle.lineTo(R*.93f,-w*.42f);
            needle.lineTo(R*.93f,w*.42f);needle.lineTo(-R*.027f,w);needle.close();
            tint(hand,beam);c.drawPath(needle,paint);
            tint(0xffffffff,beam*.5f);paint.setStrokeWidth(w*.29f);c.drawLine(0,-w*.69f,R*.92f,-w*.27f,paint);
            c.restore();
        }else{
            // An absent or stale signal must not look like a live minimum reading.
            paint.setColor(0xffa8bcc9);paint.setStrokeWidth(R*.02f);
            c.drawLine(x-R*.085f,y,x+R*.085f,y,paint);
        }
        if(frame!=null){
            lamp(c,x+.275f*R,y+.685f*R,.07f*R,0xffff2a0c,frame[3],false);
            lamp(c,x+.48f*R,y+.515f*R,(rs?.057f:.04f)*R,0xff205bff,frame[4],!rs);
        }
    }
}
