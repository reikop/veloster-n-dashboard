package com.veloster.carplayhub;

import com.veloster.vehicle.EqCurve;

import static com.veloster.vehicle.EqCurve.*;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.media.audiofx.Equalizer;
import android.os.IBinder;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;

/** Own the optional legacy Android output-mix effect past Activity.onPause. No boot activation. */
public final class EqualizerService extends Service {
    static final class Status {
        final int code,bands;
        final int[] curve;
        Status(int code,int bands,int[] curve){this.code=code;this.bands=bands;this.curve=curve;}
    }
    static volatile Status status=new Status(OFF,0,null);
    private static final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
    private Equalizer fx;
    private short[] before,applied;
    private ScheduledFuture<?> monitor;

    static void request(Context context,int[] curve){
        Intent intent=new Intent(context,EqualizerService.class);
        if(curve!=null)intent.putExtra("curve",curve.clone());
        try{
            if(context.startService(intent)==null)status=new Status(UNAVAILABLE,0,null);
        }catch(RuntimeException e){status=new Status(UNAVAILABLE,0,null);}
    }
    public IBinder onBind(Intent intent){return null;}
    public int onStartCommand(Intent intent,int flags,final int id){
        final int[] curve=intent==null?null:intent.getIntArrayExtra("curve");
        worker.execute(new Runnable(){public void run(){
            cancelMonitor();
            if(!EqCurve.valid(curve)){finish(id,OFF);return;}
            status=new Status(APPLYING,0,null);
            try{
                if(fx==null){
                    fx=new Equalizer(0,0);
                    if(!fx.hasControl()||fx.getEnabled()){finish(id,BUSY);return;}
                    before=levels();
                }else if(!owned()){finish(id,BUSY);return;}
                short[] range=fx.getBandLevelRange();
                if(range.length<2||range[0]>=0||range[1]<=0)throw new IllegalStateException();
                short[] next=new short[before.length];
                int last=0;
                for(short i=0;i<next.length;i++){
                    int centre=fx.getCenterFreq(i);
                    if(centre<=last)throw new IllegalStateException();
                    next[i]=EqCurve.gain(curve,centre,range[0],range[1]);
                    last=centre;
                }
                applied=next;
                for(short i=0;i<next.length;i++)fx.setBandLevel(i,next[i]);
                if(fx.setEnabled(true)!=Equalizer.SUCCESS||!owned())throw new IllegalStateException("EQ readback mismatch");
                status=new Status(ACTIVE,next.length,curve);
                monitor=worker.scheduleWithFixedDelay(new Runnable(){public void run(){
                    try{if(!owned())finish(id,BUSY);}
                    catch(RuntimeException e){finish(id,UNAVAILABLE);}
                }},2,2,TimeUnit.SECONDS);
            }catch(RuntimeException|LinkageError e){android.util.Log.w("EQ", "Unable to confirm output",e);finish(id,UNAVAILABLE);}
        }});
        return START_NOT_STICKY;
    }

    private short[] levels(){
        short count=fx.getNumberOfBands();
        if(count<1||count>128)throw new IllegalStateException();
        short[] values=new short[count];
        for(short i=0;i<count;i++)values[i]=fx.getBandLevel(i);
        return values;
    }
    private boolean owned(){
        return fx.hasControl()&&fx.getEnabled()&&java.util.Arrays.equals(applied,levels());
    }
    private void cancelMonitor(){
        if(monitor!=null){monitor.cancel(false);monitor=null;}
    }
    private void close(boolean restore){
        cancelMonitor();
        if(fx==null)return;
        try{
            // Never disable a pre-existing effect or overwrite another controller.
            if(restore&&applied!=null&&fx.hasControl()){
                fx.setEnabled(false);
                for(short i=0;i<before.length;i++)fx.setBandLevel(i,before[i]);
            }
        }catch(RuntimeException ignored){}
        finally{
            try{fx.release();}catch(RuntimeException ignored){}
            fx=null;before=applied=null;
        }
    }
    private void finish(int id,int code){
        close(code!=BUSY);
        status=new Status(code,0,null);
        stopSelf(id);
    }
    public void onDestroy(){
        worker.execute(new Runnable(){public void run(){
            if(fx!=null){close(true);status=new Status(OFF,0,null);}
        }});
        super.onDestroy();
    }
}
