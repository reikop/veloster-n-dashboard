package com.veloster.vehicle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.Log;
import java.io.IOException;
import java.io.InputStream;

/** Shared dashboard artwork. These are fixed cutouts, independent of the interactive 3D model.
 * Only the small top view is needed by the floating service. UI thread only. */
public final class TpmsCar {
    private static final Paint FILTER=new Paint(Paint.FILTER_BITMAP_FLAG);
    private static final RectF dst=new RectF();
    private static Bitmap car,mini,side;
    private static boolean dashboard,floating;
    static void dashboard(Context context,boolean on){
        dashboard=on;refresh(context);
    }
    public static void floating(Context context,boolean on){
        floating=on;refresh(context);
    }
    private static void refresh(Context context){
        if(dashboard||floating)load(context);
        else car=mini=null;
    }
    private TpmsCar(){}

    /** Called when a dashboard or floating view is created, never in the drawing loop. */
    public static void load(Context context){
        if(car!=null)return;
        car=loadImage(context,"tyres/top.png");
        if(car!=null)mini=Bitmap.createScaledBitmap(car,40,80,true);
    }

    private static Bitmap loadImage(Context context,String path){
        try{
            InputStream in=context.getAssets().open(path);
            try{
                Bitmap result=BitmapFactory.decodeStream(in);
                if(result==null)throw new IOException("Invalid artwork");
                return result;
            }finally{in.close();}
        }catch(IOException e){Log.w("VehicleDash",path,e);return null;}
    }

    /** Only Apex needs the side view. Drop it when the page is closed. */
    public static void showSide(Context context,boolean needed){
        if(!needed)side=null;
        else if(side==null)side=loadImage(context,"tyres/side.png");
    }
    public static boolean hasSide(){return side!=null;}
    static void drawSide(Canvas c,float cx,float cy,float width){
        if(side==null||width<=0)return;
        float half=width*.5f,h=half*side.getHeight()/side.getWidth();
        dst.set(cx-half,cy-h,cx+half,cy+h);
        c.drawBitmap(side,null,dst,FILTER);
    }

    /** Render thread is the UI thread. If the asset is missing, leave the four readings in place. */
    static void draw(Canvas c,float cx,float top,float height){
        Bitmap image=height<=96&&mini!=null?mini:car;
        if(image==null||height<=0)return;
        float half=height*.25f;
        dst.set(cx-half,top,cx+half,top+height);
        c.drawBitmap(image,null,dst,FILTER);
    }
}
