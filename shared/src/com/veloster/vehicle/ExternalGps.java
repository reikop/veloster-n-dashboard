package com.veloster.vehicle;

import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothSocket;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.UUID;

/**
 * 외부 GPS (test): an NMEA receiver over Bluetooth SPP, e.g. Dual XGPS160 at 10 Hz, in place of the head unit's 1 Hz GPS
 * while its fixes keep coming. Switched on from the circuit list; uses a paired device whose name has "GPS", else
 * searches for one and pairs it. Reconnects when the link drops. The phone's own Bluetooth links are not touched.
 */
public final class ExternalGps implements Runnable {
    private static final UUID SPP=UUID.fromString("00001101-0000-1000-8000-00805F9B34FB");
    private static final String PREFS="pit_vehicle_ui",KEY="external_gps";
    private static volatile ExternalGps running;
    /** What the circuit screen shows: 꺼짐, 찾는 중, 연결 중, n Hz. */
    private static void status(String s){GpsFix.externalStatus=s;}
    private static volatile long lastFix;
    private static volatile float hz;

    private final Context context;
    private final Handler ui=new Handler(Looper.getMainLooper());
    private volatile boolean stop;
    private Thread worker;
    private volatile BluetoothSocket socket;

    private ExternalGps(Context c){context=c.getApplicationContext();}

    private static Context app;
    /** The circuit view starts: remembers the context and starts the link if it is switched on. */
    public static synchronized void init(Context c){
        app=c.getApplicationContext();
        GpsFix.externalToggle=new Runnable(){public void run(){toggle();}};
        GpsFix.externalOn=enabled(app);
        resume(app);
    }
    /** The circuit list's row: on / off. */
    public static synchronized void toggle(){if(app!=null)setEnabled(app,!enabled(app));}
    public static boolean on(){return app!=null&&enabled(app);}
    public static boolean enabled(Context c){return c.getSharedPreferences(PREFS,0).getBoolean(KEY,false);}
    /** The external receiver is delivering (its fixes win over the head unit's). */
    public static boolean active(){return running!=null&&SystemClock.elapsedRealtime()-lastFix<1500;}
    public static float rate(){return active()?hz:0;}

    public static synchronized void setEnabled(Context c,boolean on){
        c.getSharedPreferences(PREFS,0).edit().putBoolean(KEY,on).apply();
        GpsFix.externalOn=on;
        if(on)resume(c);else stopNow();
    }
    /** Starts the link if it is switched on for circuit timing. */
    public static synchronized void resume(Context c){
        if(running!=null||!enabled(c))return;
        running=new ExternalGps(c);
        Thread t=new Thread(running,"external-gps");running.worker=t;t.setDaemon(true);t.start();
    }
    /** Drop the live link without changing the saved external receiver preference. */
    static synchronized void pause(){
        stopNow();
        GpsFix.externalToggle=null;
        GpsFix.externalOn=false;
        GpsFix.externalLast=lastFix=0;
        app=null;
    }
    private static synchronized void stopNow(){
        if(running==null)return;
        running.stop=true;
        running.worker.interrupt();
        try{if(running.socket!=null)running.socket.close();}catch(Exception ignored){}
        running=null;status("");
    }

    public void run(){
        status("찾는 중");
        while(!stop){
            try{
                BluetoothAdapter a=BluetoothAdapter.getDefaultAdapter();
                if(a==null||!a.isEnabled()){status("블루투스 꺼짐");pause(5000);continue;}
                BluetoothDevice d=paired(a);
                if(d==null){status("찾는 중");d=discover(a);if(stop)break;if(d==null){pause(10000);continue;}bond(d);pause(4000);continue;}
                status("연결 중");
                a.cancelDiscovery();
                socket=open(d);
                if(stop)break;
                socket.connect();
                status("연결됨");
                android.util.Log.i("VehicleDash","external GPS connected");
                read(socket);
            }catch(Exception e){
                if(stop)break;
                android.util.Log.w("VehicleDash","external GPS: "+e.getClass().getSimpleName());
                status("다시 연결 중");
            }finally{
                try{if(socket!=null)socket.close();}catch(Exception ignored){}
                socket=null;
            }
            pause(3000);
        }
    }
    private void pause(long ms){if(!stop)try{Thread.sleep(ms);}catch(InterruptedException ignored){}}
    private static boolean gps(BluetoothDevice d){String n=d.getName();return n!=null&&n.toUpperCase(java.util.Locale.US).contains("GPS");}
    private static BluetoothDevice paired(BluetoothAdapter a){
        for(BluetoothDevice d:a.getBondedDevices())if(gps(d))return d;
        return null;
    }
    /** About 12 s of discovery for a device named …GPS…; null when none answers. */
    private BluetoothDevice discover(BluetoothAdapter a){
        final BluetoothDevice[] found={null};
        BroadcastReceiver r=new BroadcastReceiver(){public void onReceive(Context c,Intent i){
            BluetoothDevice d=i.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE);
            if(d!=null&&gps(d)&&found[0]==null)found[0]=d;
        }};
        context.registerReceiver(r,new IntentFilter(BluetoothDevice.ACTION_FOUND));
        try{
            a.startDiscovery();
            for(int i=0;i<24&&found[0]==null&&!stop;i++)pause(500);
        }finally{a.cancelDiscovery();try{context.unregisterReceiver(r);}catch(RuntimeException ignored){}}
        return found[0];
    }
    /** Pairing: public from API 19, hidden on the head unit's API 17. */
    private static void bond(BluetoothDevice d){
        try{d.getClass().getMethod("createBond").invoke(d);}catch(Exception e){android.util.Log.w("VehicleDash","external GPS pairing: "+e);}
    }
    private static BluetoothSocket open(BluetoothDevice d)throws Exception{
        try{return d.createRfcommSocketToServiceRecord(SPP);}
        catch(Exception e){return (BluetoothSocket)d.getClass().getMethod("createRfcommSocket",int.class).invoke(d,1);}
    }
    private void read(BluetoothSocket s)throws Exception{
        BufferedReader in=new BufferedReader(new InputStreamReader(s.getInputStream(),"US-ASCII"),4096);
        final NmeaGps nmea=new NmeaGps();
        long windowStart=SystemClock.elapsedRealtime();int count=0;
        for(String line;!stop&&(line=in.readLine())!=null;){
            long arrival=System.nanoTime()/1000000;   // GpsFix's clock
            if(stop)break;
            if(!nmea.line(line))continue;
            final double la=nmea.lat,lo=nmea.lon;final float acc=nmea.accuracy(),kmh=nmea.kmh;final long at=nmea.clock(arrival);
            long now=SystemClock.elapsedRealtime();lastFix=now;GpsFix.externalLast=arrival;count++;
            if(now-windowStart>=2000){hz=count*1000f/(now-windowStart);count=0;windowStart=now;status(Math.round(hz)+" Hz");GpsFix.externalHz=hz;}
            ui.post(new Runnable(){public void run(){
                if(running!=ExternalGps.this||stop)return;
                GpsFix.set(la,lo,acc,kmh,at,true);
                CircuitSession.LIVE.sync();
                Telemetry.Sample speed=VehicleDash.webTelemetry().sample(7,SystemClock.elapsedRealtime());
                if(speed.valid&&speed.ageMs<2000)CircuitSession.LIVE.speed(speed.value);
            }});
        }
    }
}
