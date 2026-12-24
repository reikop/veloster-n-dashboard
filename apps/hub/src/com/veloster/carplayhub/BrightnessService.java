package com.veloster.carplayhub;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.IBinder;
import android.util.Log;
import java.lang.ref.WeakReference;
import java.util.Calendar;

/** Opt-in only. One OEM listener and one delayed clock boundary, independent of the shortcut. */
public final class BrightnessService extends Service {
    // v1.20.7~1.20.8 stored the raw service value under "manual". New backups use the stock 0~100 scale.
    private static final String ORIGINAL="original",LEVEL="manual_stock",LEGACY_LEVEL="manual",RESTORING="restoring";
    private static final String ENABLE="enable",DISABLE="disable",UPDATE="update";
    private static final String TAG="VNBrightness";
    private static final long SIGNAL_DELAY=650,ADJUST_DELAY=180;
    enum Status { STOCK, ACTIVE, OVERRIDDEN, UNAVAILABLE, FAILED, RESTORE_FAILED }
    static Status status=Status.STOCK;
    static int profile=-1,level=-1;
    private static WeakReference<Runnable> observer=new WeakReference<Runnable>(null);

    static void observe(Runnable callback){observer=new WeakReference<Runnable>(callback);}
    static void unobserve(Runnable callback){if(observer.get()==callback)observer.clear();}
    private static void report(Status result,int index,int value){
        status=result;profile=index;level=value;
        Runnable callback=observer.get();
        if(callback!=null)callback.run();
    }

    private static SharedPreferences prefs(Context c){return c.getSharedPreferences("display_brightness",MODE_PRIVATE);}
    static boolean enabled(Context c){return prefs(c).contains(ORIGINAL)&&!pending(c);}
    static boolean pending(Context c){return prefs(c).getBoolean(RESTORING,false);}
    static int value(Context c,int index){
        return BrightnessProfiles.clamp(prefs(c).getInt("level"+index,BrightnessProfiles.DEFAULTS[index]));
    }
    static void adjust(Context c,int index,int value){
        prefs(c).edit().putInt("level"+index,BrightnessProfiles.clamp(value)).apply();
        if(enabled(c)&&index==profile)start(c,UPDATE);
    }
    static void choose(Context c,boolean on){start(c,on?ENABLE:DISABLE);}
    static void restore(Context c){if(prefs(c).contains(ORIGINAL))start(c,"restore");}
    private static void start(Context c,String action){
        try{
            if(c.startService(new Intent(c,BrightnessService.class).setAction(action))!=null)return;
        }catch(RuntimeException e){Log.w(TAG,"Cannot start display service",e);}
        report(DISABLE.equals(action)||pending(c)?Status.RESTORE_FAILED:Status.UNAVAILABLE,-1,-1);
    }

    private final Handler handler=new Handler();
    private BrightnessProfiles profiles;
    private BrightnessProfiles.Display display;
    private boolean registered,running;
    private int attempts,startId;
    private final Runnable refresh=new Runnable(){public void run(){if(running)apply();}};
    private final Runnable changed=new Runnable(){public void run(){if(running)schedule(SIGNAL_DELAY);}};
    private final BroadcastReceiver clock=new BroadcastReceiver(){
        public void onReceive(Context c,Intent i){changed.run();}
    };

    public IBinder onBind(Intent intent){return null;}
    public int onStartCommand(Intent intent,int flags,int id){
        startId=id;
        if(!running)profiles=new BrightnessProfiles();
        String action=intent==null?null:intent.getAction();
        attempts=0;
        if(DISABLE.equals(action)||pending(this)){
            revert(Status.STOCK);
        }else if(ENABLE.equals(action)||enabled(this)){
            running=true;
            if(UPDATE.equals(action))schedule(ADJUST_DELAY);
            else apply();
        }else finish(Status.STOCK);
        return running?START_STICKY:START_NOT_STICKY;
    }

    private void schedule(long delay){
        handler.removeCallbacks(refresh);
        handler.postDelayed(refresh,Math.max(1L,delay));
    }

    private void connect(){
        if(display==null)display=new OemDisplay(getApplicationContext(),changed);
        if(registered)return;
        IntentFilter filter=new IntentFilter(Intent.ACTION_TIME_CHANGED);
        filter.addAction(Intent.ACTION_DATE_CHANGED);
        filter.addAction(Intent.ACTION_TIMEZONE_CHANGED);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction("com.mobis.intent.action.SCREEN_ON");
        registerReceiver(clock,filter);
        registered=true;
    }

    private final BrightnessProfiles.Backup backup=new BrightnessProfiles.Backup(){
        public boolean save(int mode,int manual){
            // Persist before the first OEM write, including across a power loss or process restart.
            return prefs(BrightnessService.this).edit().putInt(ORIGINAL,mode).putInt(LEVEL,manual)
                .remove(LEGACY_LEVEL).commit();
        }
    };

    private void apply(){
        boolean first=!enabled(this);
        Calendar now=Calendar.getInstance();
        BrightnessProfiles.Result result=BrightnessProfiles.Result.UNAVAILABLE;
        try{
            connect();
            int[] values={value(this,0),value(this,1),value(this,2)};
            result=profiles.apply(display,first?backup:null,now,values);
        }catch(RuntimeException e){Log.w(TAG,"Display service unavailable",e);}
        catch(LinkageError e){Log.w(TAG,"Display interface unavailable",e);}
        switch(result){
            case APPLIED:
                attempts=0;
                schedule(BrightnessProfiles.nextChange(now));
                report(Status.ACTIVE,profiles.active,profiles.level());
                return;
            case OVERRIDDEN:
                clearBackup();
                finish(Status.OVERRIDDEN);
                return;
            case UNAVAILABLE:
                // At boot the display service can start later than My Apps. Do not poll indefinitely.
                if(!first&&attempts<3){
                    disconnect();
                    schedule(1500L << attempts++);
                    return;
                }
                if(!first){
                    finish(Status.UNAVAILABLE); // retain the saved opt-in and the original mode
                    return;
                }
                break;
            default:break;
        }
        if(prefs(this).contains(ORIGINAL))revert(Status.FAILED);
        else finish(Status.UNAVAILABLE);
    }

    static int savedLevel(SharedPreferences p){
        if(p.contains(LEVEL))return p.getInt(LEVEL,-1);
        return BrightnessProfiles.fromOem(p.getInt(LEGACY_LEVEL,-1));
    }
    private void clearBackup(){
        prefs(this).edit().remove(ORIGINAL).remove(LEVEL).remove(LEGACY_LEVEL).remove(RESTORING).commit();
    }
    private void revert(Status reason){
        running=false;
        SharedPreferences p=prefs(this);
        if(!p.contains(ORIGINAL)){finish(reason);return;}
        p.edit().putBoolean(RESTORING,true).commit();
        try{
            connect();
            if(profiles.restore(display,p.getInt(ORIGINAL,-1),savedLevel(p))){
                clearBackup();
                finish(reason);
                return;
            }
        }catch(RuntimeException e){Log.w(TAG,"Cannot restore display",e);}
        catch(LinkageError e){Log.w(TAG,"Missing display interface",e);}
        // Never restart custom brightness after an interrupted restore. Keep a retryable backup.
        finish(Status.RESTORE_FAILED);
    }
    private void disconnect(){
        handler.removeCallbacks(refresh);
        if(registered){unregisterReceiver(clock);registered=false;}
        if(display!=null){
            try{display.close();}
            catch(RuntimeException e){Log.w(TAG,"Cannot detach display listener",e);}
            catch(LinkageError e){Log.w(TAG,"Missing display listener",e);}
            display=null;
        }
    }
    private void finish(Status result){
        running=false;
        disconnect();
        report(result,-1,-1);
        stopSelfResult(startId);
    }
    public void onDestroy(){
        running=false;
        disconnect();
        super.onDestroy();
    }
}
