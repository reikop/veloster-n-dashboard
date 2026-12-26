package com.veloster.vehicle;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.SystemClock;
import android.util.Base64;

/** One meter for both dashboard and floating window. All calls run on the main thread. */
final class TaxiSession extends BroadcastReceiver {
    static final String PREFS="pit_taxi_trip";
    private static final long HOUR=3600000L, CHECKPOINT=10000L;
    private final Context app;
    private final SharedPreferences store,ui;
    TaxiMeter meter;
    boolean receipt;
    private long lastActive,lastSaved,lastPlace,lastTick=-1,samplesFrom;
    private boolean suspended,shuttingDown;

    TaxiSession(Context context,int hour){
        app=context.getApplicationContext();
        store=app.getSharedPreferences(PREFS,0);
        ui=app.getSharedPreferences("pit_vehicle_ui",0);
        long now=SystemClock.elapsedRealtime(),wall=System.currentTimeMillis();
        // Only wall time survives a reboot. Never compare uptime across processes.
        try{
            long saved=store.getLong("at",0);
            if(saved>0&&wall>=saved&&wall-saved<HOUR){
                String data=store.getString("meter","");
                if(data.length()<=360)meter=TaxiMeter.restore(Base64.decode(data,Base64.NO_WRAP));
                receipt=meter!=null&&meter.state()==TaxiMeter.PAID&&store.getBoolean("receipt",false);
            }
        }catch(IllegalArgumentException|ClassCastException bad){meter=null;receipt=false;}
        if(meter==null)start(now,wall,hour);
        samplesFrom=lastActive=now;
        save(now,false);
        IntentFilter filter=new IntentFilter(Intent.ACTION_SHUTDOWN);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        app.registerReceiver(this,filter);
    }

    private void start(long now,long wall,int hour){
        meter=new TaxiMeter();
        receipt=false;
        try{meter.setArea(ui.getString("taxi_area","서울"));}catch(ClassCastException ignored){}
        try{meter.setRegion(ui.getInt("taxi_region",TaxiMeter.KOREA));}catch(ClassCastException ignored){}
        place(now);
        meter.startOnLaunch(hour,wall);
    }

    private void place(long now){
        lastPlace=now;
        int z=GpsFix.fresh()?TaxiZones.at(GpsFix.lat,GpsFix.lon):-1;
        if(meter.place(z,z>=0?TaxiZones.tariff(z):null))ui.edit().putString("taxi_area",meter.area()).apply();
    }

    private void save(long now,boolean shutdown){
        lastSaved=now;
        // A late pause or service teardown must not move the shutdown deadline.
        long wall=System.currentTimeMillis()-(suspended?now-lastActive:0);
        SharedPreferences.Editor e=store.edit().putLong("at",wall).putBoolean("receipt",receipt)
                .putString("meter",Base64.encodeToString(meter.snapshot(),Base64.NO_WRAP));
        if(shutdown)e.commit();else e.apply();
    }

    void checkpoint(){save(SystemClock.elapsedRealtime(),false);}

    void suspend(boolean shutdown){
        long now=SystemClock.elapsedRealtime();
        if(!suspended)lastActive=now;
        if(shutdown)shuttingDown=true;
        suspended=true;
        lastTick=-1;
        meter.pauseLocation();
        save(now,shutdown);
    }

    void wake(long now,int hour){
        // elapsedRealtime includes deep sleep, even when Android keeps the process alive.
        boolean expired=now-lastActive>=HOUR;
        if(!suspended&&!expired)return;
        suspended=shuttingDown=false;
        lastTick=-1;
        samplesFrom=lastActive=now;
        if(expired)start(now,System.currentTimeMillis(),hour);
        save(now,false);
    }

    void tick(long now,float kmh,long ageMs,int hour){
        // The floating window may still receive live wheel data with a blank
        // display. A cached speed from before the pause cannot restart the ride.
        if(shuttingDown||suspended&&(Float.isNaN(kmh)||ageMs>=now-lastActive))return;
        wake(now,hour);
        lastActive=now;
        if(ageMs>now-samplesFrom)kmh=Float.NaN;
        if(now-lastPlace>=1000)place(now);
        boolean started=meter.autoStart(kmh,hour);
        if(started)receipt=false;
        else if(lastTick>=0)meter.update(kmh,now-lastTick,hour);
        lastTick=now;
        if(started||now-lastSaved>=CHECKPOINT)save(now,false);
    }

    @Override public void onReceive(Context context,Intent intent){
        String action=intent.getAction();
        if(Intent.ACTION_SCREEN_ON.equals(action))wake(SystemClock.elapsedRealtime(),VehicleDash.hour());
        else suspend(Intent.ACTION_SHUTDOWN.equals(action));
    }

    void close(boolean keep){
        app.unregisterReceiver(this);
        if(keep)checkpoint();else store.edit().clear().apply();
    }
}
