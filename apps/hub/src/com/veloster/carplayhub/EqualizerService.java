package com.veloster.carplayhub;

import com.veloster.vehicle.EqCurve;
import com.veloster.vehicle.PlaybackSession;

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

/** Own one music effect past Activity.onPause. No boot activation or OEM tone writes. */
public final class EqualizerService extends Service {
    static final class Status {
        final int code,bands,session;
        final int[] curve;
        Status(int code){this(code,0,null,0);}
        Status(int code,int bands,int[] curve,int session){
            this.code=code;this.bands=bands;this.curve=curve;this.session=session;
        }
    }
    static volatile Status status=new Status(OFF);
    private static final ScheduledExecutorService worker=Executors.newSingleThreadScheduledExecutor();
    private Equalizer fx;
    private short[] before,applied;
    private ScheduledFuture<?> monitor;
    private volatile int latest;
    private int source,session;
    private MusicRoute route;

    // The automotive library is optional in My Apps. Only use a dedicated
    // session when the live AV stream identifies the same player as the FFT.
    private static final class MusicRoute {
        final com.hkmc.media.MicomAudioManager manager;
        MusicRoute(Context context){manager=new com.hkmc.media.MicomAudioManager(context);}
        int read(){
            int id=manager.getCurrentStreamType();
            if(id<0||!manager.isAvStream(id))return 0;
            com.hkmc.media.StreamTypeParameter p=manager.getStreamTypeParameter(id);
            if(p==null||p.getChannel()!=1||p.getTypeGroup()!=20||p.getType()!=21)return 0;
            return PlaybackSession.stream(p.getName());
        }
    }
    private int musicSession(){
        try{
            if(route==null)route=new MusicRoute(this);
            return route.read();
        }catch(RuntimeException|LinkageError unavailable){route=null;return 0;}
    }

    static void request(Context context,int[] curve){
        Intent intent=new Intent(context,EqualizerService.class);
        if(curve!=null)intent.putExtra("curve",curve.clone());
        status=new Status(curve==null?OFF:APPLYING);
        try{
            if(context.startService(intent)==null)status=new Status(UNAVAILABLE);
        }catch(RuntimeException e){status=new Status(UNAVAILABLE);}
    }
    public IBinder onBind(Intent intent){return null;}
    public int onStartCommand(Intent intent,int flags,final int id){
        final int[] curve=intent==null?null:intent.getIntArrayExtra("curve");
        latest=id;
        worker.execute(new Runnable(){public void run(){
            if(id!=latest)return;
            if(!EqCurve.valid(curve)){finish(id,OFF);return;}
            apply(id,curve,musicSession());
        }});
        return START_NOT_STICKY;
    }

    private void apply(final int id,final int[] curve,int selected){
        cancelMonitor();
        status=new Status(APPLYING);
        try{
            if(fx!=null){
                if(!owned()){finish(id,BUSY);return;}
                if(source!=selected)close(true);
            }
            if(fx==null){
                source=session=selected;
                try{fx=new Equalizer(0,session);}
                catch(RuntimeException unsupported){
                    if(session==0)throw unsupported;
                    // Keep the previous mix option for devices without per-player effects.
                    session=0;
                    fx=new Equalizer(0,session);
                }
                if(!fx.hasControl()||fx.getEnabled()){finish(id,BUSY);return;}
                before=levels();
            }
            short[] range=fx.getBandLevelRange();
            int[] centres=new int[before.length];
            for(short i=0;i<centres.length;i++)centres[i]=fx.getCenterFreq(i);
            applied=EqCurve.levels(curve,centres,range[0],range[1]);
            for(short i=0;i<applied.length;i++)fx.setBandLevel(i,applied[i]);
            if(fx.setEnabled(true)!=Equalizer.SUCCESS||!owned())throw new IllegalStateException("EQ readback mismatch");
            if(id!=latest)return;
            status=new Status(ACTIVE,applied.length,curve,session);
            monitor=worker.scheduleWithFixedDelay(new Runnable(){public void run(){
                if(id!=latest)return;
                try{
                    int next=musicSession();
                    if(next!=source)apply(id,curve,next);
                    else if(!owned())finish(id,BUSY);
                }catch(RuntimeException|LinkageError e){finish(id,UNAVAILABLE);}
            }},750,750,TimeUnit.MILLISECONDS);
        }catch(RuntimeException|LinkageError e){
            android.util.Log.w("EQ","Unable to confirm output",e);
            finish(id,UNAVAILABLE);
        }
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
        }catch(RuntimeException|LinkageError ignored){}
        finally{
            try{fx.release();}catch(RuntimeException|LinkageError ignored){}
            fx=null;before=applied=null;
        }
    }
    private void finish(int id,int code){
        close(code!=BUSY);
        if(id==latest)status=new Status(code);
        stopSelf(id);
    }
    public void onDestroy(){
        latest=-1;
        worker.execute(new Runnable(){public void run(){
            if(fx!=null){close(true);status=new Status(OFF);}
        }});
        super.onDestroy();
    }
}
