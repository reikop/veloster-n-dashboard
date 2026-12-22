package com.veloster.vehicle;

import android.content.Context;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.Looper;
import android.os.SystemClock;

/**
 * The head unit's GPS into GpsFix through LocationManager "gps" (the firmware's gps.tcc893x.so HAL over /dev/ttyGPS0, a Trimble
 * receiver with dead reckoning), only while the taxi meter, circuit or phone needs it. Once a minute it
 * logs how many fixes came, their accuracy and the fare table they fall in (시·도 level, never the position), so a
 * [진단 기록] shows whether the GPS reaches the app at all on a given car.
 */
final class Gps implements LocationListener {
    private static volatile Gps running;
    private LocationManager lm;
    // The listener runs on its own thread: after each fix LocationManager reports back to the system over binder
    // (locationCallbackFinished), 2-3 ms and once 38 ms on the UI thread in the 2026-11-26 car traces, a stalled frame.
    // The fix itself is still handed to the UI thread, so GpsFix's readers never see a half-written position.
    private HandlerThread thread;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private int fixes;
    private long logAt,startAt;private boolean extrasLogged;

    // One registration, three consumers. Taxi alone must not decode road maps or start lap timing.
    private static boolean taxi,dashboardCircuit,web;
    private static volatile boolean circuit;
    static boolean circuitActive(){return circuit;}
    static void dashboard(Context c,boolean meter,boolean laps){
        if(taxi&&!meter)TaxiZones.release();
        taxi=meter;dashboardCircuit=laps;
        update(c);
    }
    static void web(Context c,boolean active){
        web=active;
        update(c);
    }
    private static void update(Context c){
        boolean laps=dashboardCircuit||web;
        if(laps!=circuit){
            if(laps){
                VehicleDash.loadCourses(c);
                ExternalGps.init(c);
                circuit=true;
            }else{
                circuit=false;
                ExternalGps.pause();
                CircuitSession.LIVE.deactivate();
                VehicleDash.releaseCourses();
                DriveBoard.LIVE.stopTracking();
            }
        }
        if(taxi||laps)ensure(c);else release();
    }
    private static void ensure(Context c){
        if(running!=null)return;
        Gps g=new Gps();g.startAt=g.logAt=SystemClock.elapsedRealtime();
        try{
            g.lm=(LocationManager)c.getSystemService(Context.LOCATION_SERVICE);
            g.thread=new HandlerThread("gps");g.thread.start();
            g.lm.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0,g,g.thread.getLooper());
            running=g;
            android.util.Log.i("VehicleDash","GPS requested (gps provider enabled="+g.lm.isProviderEnabled(LocationManager.GPS_PROVIDER)+")");
        }catch(RuntimeException e){android.util.Log.w("VehicleDash","GPS unavailable: "+e);if(g.thread!=null)g.thread.quit();}   // no permission in a host app, no provider
    }
    private static void release(){
        Gps g=running;running=null;
        if(g!=null){try{g.lm.removeUpdates(g);}catch(RuntimeException e){/* already gone */}g.thread.quit();}
    }
    @Override public void onLocationChanged(final Location l){
        // DriveBoard.fix uses the winding roads only for an accurate fix from the head unit.
        if(running!=this)return;
        if(circuit&&!GpsFix.externalActive()&&l.hasAccuracy()&&l.getAccuracy()>=0&&l.getAccuracy()<=35){
            DriveRoad.prepareNear(l.getLatitude(),l.getLongitude());
            if(!circuit)DriveRoad.releasePaths();   // last viewer left while this callback was in flight
        }
        ui.post(new Runnable(){public void run(){fix(l);}});
    }
    private void fix(Location l){
        if(running!=this)return;
        if(GpsFix.externalActive())return;   // 외부 GPS delivers: its 10 Hz fixes stand in for these
        long now=SystemClock.elapsedRealtime();
        if(!GpsFix.any())android.util.Log.i("VehicleDash","GPS first fix after "+(now-startAt)/1000+" s");
        GpsFix.set(l.getLatitude(),l.getLongitude(),l.hasAccuracy()?l.getAccuracy():Float.NaN,l.hasSpeed()?l.getSpeed()*3.6f:Float.NaN);fixes++;
        // Frames may pause or skip a fix. CircuitCluster also calls sync(), which
        // takes the same sequence only once and supports the host renderer.
        if(circuit){
            DriveBoard.LIVE.fix(GpsFix.lat,GpsFix.lon,GpsFix.accuracy,now);
            CircuitSession.LIVE.sync();
            Telemetry.Sample speed=VehicleDash.webTelemetry().sample(7,now);
            if(speed.valid&&speed.ageMs<2000)CircuitSession.LIVE.speed(speed.value);
        }
        if(!extrasLogged){extrasLogged=true;logExtras(l);}
        if(now-logAt>=60000){
            int z=taxi&&TaxiZones.ready()?TaxiZones.at(GpsFix.lat,GpsFix.lon):-1;
            android.util.Log.i("VehicleDash","GPS "+fixes+" fixes in "+(now-logAt)/1000+" s, accuracy "+Math.round(GpsFix.accuracy)+" m, speed "+(Float.isNaN(GpsFix.speedKmh)?"none":Math.round(GpsFix.speedKmh)+" km/h")+", fare table "+(z<0?"none":TaxiZones.tariff(z)));
            fixes=0;logAt=now;
        }
    }
    /** Once: the firmware's own Location getters (Hyundai adds GNSS / dead-reckoning fields), so a [진단 기록] shows whether a
     *  pure satellite speed exists beside getSpeed (the Trimble receiver may blend in the wheel speed). Values only, no position. */
    private static void logExtras(Location l){
        StringBuilder b=new StringBuilder();
        for(java.lang.reflect.Method m:l.getClass().getMethods()){String n=m.getName().toLowerCase(java.util.Locale.US);
            if(m.getParameterTypes().length!=0||!(n.contains("gnss")||n.contains("dr")||n.contains("gpsstatus")))continue;
            try{b.append(m.getName()).append('=').append(m.invoke(l)).append(' ');}catch(Exception e){b.append(m.getName()).append("=? ");}}
        android.util.Log.i("VehicleDash","GPS fields: speed "+(l.hasSpeed()?l.getSpeed()*3.6f:-1)+" km/h, "+b.toString().trim());
    }
    @Override public void onStatusChanged(String provider,int status,Bundle extras){}
    @Override public void onProviderEnabled(String provider){android.util.Log.i("VehicleDash","GPS provider enabled");}
    @Override public void onProviderDisabled(String provider){android.util.Log.i("VehicleDash","GPS provider disabled");}
}
