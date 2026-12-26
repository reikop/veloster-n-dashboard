"""Exercise the actual TaxiSession across process death, power events and deep sleep."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

VEHICLE = Path(__file__).resolve().parents[1] / 'shared/src/com/veloster/vehicle'

STUBS = {
    'android/os/SystemClock.java': '''package android.os;
public class SystemClock {
    public static long now=50000;
    public static long elapsedRealtime(){return now;}
}''',
    'android/util/Base64.java': '''package android.util;
public class Base64 {
    public static final int NO_WRAP=2;
    public static byte[] decode(String s,int flags){return java.util.Base64.getDecoder().decode(s);}
    public static String encodeToString(byte[] data,int flags){return java.util.Base64.getEncoder().encodeToString(data);}
}''',
    'android/content/Intent.java': '''package android.content;
public class Intent {
    public static final String ACTION_SHUTDOWN="shutdown",ACTION_SCREEN_ON="on",ACTION_SCREEN_OFF="off";
    private final String action;
    public Intent(String action){this.action=action;}
    public String getAction(){return action;}
}''',
    'android/content/IntentFilter.java': '''package android.content;
public class IntentFilter extends java.util.HashSet<String> {
    public IntentFilter(String s){add(s);}
    public void addAction(String s){add(s);}
}''',
    'android/content/BroadcastReceiver.java': '''package android.content;
public abstract class BroadcastReceiver {
    public abstract void onReceive(Context c,Intent i);
}''',
    'android/content/SharedPreferences.java': '''package android.content;
import java.util.*;
public class SharedPreferences {
    public final Map<String,Object> data=new HashMap<String,Object>();
    public int writes,commits;
    public long getLong(String k,long d){return data.containsKey(k)?(Long)data.get(k):d;}
    public boolean getBoolean(String k,boolean d){return data.containsKey(k)?(Boolean)data.get(k):d;}
    public String getString(String k,String d){return data.containsKey(k)?(String)data.get(k):d;}
    public int getInt(String k,int d){return data.containsKey(k)?(Integer)data.get(k):d;}
    public Editor edit(){return new Editor();}
    public class Editor {
        Map<String,Object> changes=new HashMap<String,Object>();
        boolean clear;
        public Editor putString(String k,String v){changes.put(k,v);return this;}
        public Editor putBoolean(String k,boolean v){changes.put(k,v);return this;}
        public Editor putLong(String k,long v){changes.put(k,v);return this;}
        public Editor clear(){clear=true;return this;}
        public void apply(){if(clear)data.clear();data.putAll(changes);writes++;}
        public boolean commit(){apply();commits++;return true;}
    }
}''',
    'android/content/Context.java': '''package android.content;
public class Context {
    public final SharedPreferences ui=new SharedPreferences(),trip=new SharedPreferences();
    public Context getApplicationContext(){return this;}
    public SharedPreferences getSharedPreferences(String n,int m){return n.equals("pit_vehicle_ui")?ui:trip;}
    public BroadcastReceiver receiver;
    IntentFilter filter;
    public Intent registerReceiver(BroadcastReceiver r,IntentFilter f){assert receiver==null;receiver=r;filter=f;return null;}
    public void unregisterReceiver(BroadcastReceiver r){assert r==receiver;receiver=null;}
    public void send(String action){assert filter.contains(action);receiver.onReceive(this,new Intent(action));}
}''',
    'VehicleDash.java': '''package com.veloster.vehicle;
final class VehicleDash {static int hour(){return 12;}}''',
    'TaxiZones.java': '''package com.veloster.vehicle;
final class TaxiZones {
    static int at(double lat,double lon){throw new AssertionError("unexpected GPS");}
    static String tariff(int z){throw new AssertionError("unexpected GPS");}
}''',
}

HARNESS = '''package com.veloster.vehicle;
import android.content.*;
import android.os.SystemClock;
import java.util.Arrays;

public class TaxiSessionHarness {
    static void drive(TaxiSession s){
        s.tick(SystemClock.now,72,0,23);
        for(int i=0;i<1000;i++)s.tick(SystemClock.now+=100,72,0,23);
        assert s.meter.elapsedMs()==100000&&s.meter.distanceKm()==2;
    }
    static TaxiSession restart(Context c,long age){
        c.receiver=null; // process gone, only private preferences remain
        c.trip.edit().putLong("at",System.currentTimeMillis()-age).apply();
        SystemClock.now=100;
        return new TaxiSession(c,12);
    }
    public static void main(String[] args){
        Context c=new Context();
        c.ui.data.put("taxi_area","경기");
        TaxiSession s=new TaxiSession(c,23);
        drive(s);
        assert c.trip.writes==11;
        byte[] running=s.meter.snapshot();
        // Abrupt loss with no callbacks restores the periodic checkpoint.
        s=restart(c,3599000);
        assert Arrays.equals(running,s.meter.snapshot());
        s.tick(SystemClock.now+=100,72,0,12);
        assert s.meter.elapsedMs()==100000;
        s.tick(SystemClock.now+=100,72,0,12);
        assert s.meter.elapsedMs()==100100;
        c.send(Intent.ACTION_SCREEN_OFF);
        s.tick(SystemClock.now+=100,72,150,12); // cached before power loss
        s.tick(SystemClock.now+=100,72,250,12);
        assert s.meter.elapsedMs()==100100;
        s.tick(SystemClock.now+=3599799,Float.NaN,0,12);
        c.send(Intent.ACTION_SCREEN_ON);
        s.tick(SystemClock.now,36,0,12);
        assert s.meter.elapsedMs()==100100&&s.meter.distanceKm()==2.002;
        c.send(Intent.ACTION_SCREEN_OFF);
        SystemClock.now+=100;
        c.send(Intent.ACTION_SCREEN_ON);
        s.tick(SystemClock.now+=100,72,300,12);
        s.tick(SystemClock.now+=100,72,400,12);
        assert s.meter.elapsedMs()==100100;
        c.send(Intent.ACTION_SCREEN_OFF);
        SystemClock.now+=3600000;
        c.send(Intent.ACTION_SCREEN_ON);
        assert s.meter.elapsedMs()==0&&s.meter.baseCharged()==4800;
        drive(s);
        s.tick(SystemClock.now+=3600000,72,0,12); // no power broadcast during deep sleep
        assert s.meter.elapsedMs()==0&&s.meter.distanceKm()==0;
        drive(s);
        // A drive over one hour is never timed out by the age of the original trip.
        for(int i=0;i<3700;i++)s.tick(SystemClock.now+=1000,0,0,12);
        assert s.meter.elapsedMs()==3800000;
        c.send(Intent.ACTION_SHUTDOWN);
        s.tick(SystemClock.now+=100,72,0,12);
        s.tick(SystemClock.now+=100,72,0,12);
        assert s.meter.elapsedMs()==3800000;
        s=restart(c,5000);
        assert s.meter.elapsedMs()==3800000;
        s.meter.setRegion(TaxiMeter.JAPAN);
        s.meter.stop();
        s.receipt=true;
        c.send(Intent.ACTION_SHUTDOWN);
        assert c.trip.commits==2;
        s=restart(c,1200000);
        assert s.receipt&&s.meter.state()==TaxiMeter.PAID&&s.meter.region()==TaxiMeter.JAPAN;
        s.meter.reset();s.receipt=false;s.checkpoint();
        s=restart(c,4000);
        assert !s.receipt&&s.meter.state()==TaxiMeter.VACANT&&s.meter.fare()==0;
        s.meter.cycleAvailability();s.checkpoint();
        s=restart(c,10000);
        assert s.meter.state()==TaxiMeter.RESERVED;
        s=restart(c,3600000);
        assert s.meter.state()==TaxiMeter.HIRED&&s.meter.region()==TaxiMeter.KOREA;
        drive(s);
        s=restart(c,-60000);
        assert s.meter.distanceKm()==0;
        drive(s);
        c.trip.data.put("meter","not a record!");
        s=restart(c,10000);
        assert s.meter.distanceKm()==0;
        drive(s);
        s.close(true);
        assert c.receiver==null;
        s=new TaxiSession(c,12);
        assert s.meter.distanceKm()==2;
        s.close(false);
        assert c.receiver==null&&c.trip.data.isEmpty();
    }
}
'''


class TaxiSessionTests(unittest.TestCase):
    def test_power_cycle_and_fare_continuity(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory() as tmp:
            files = [VEHICLE / name for name in ('TaxiSession.java', 'TaxiMeter.java', 'TaxiTariff.java', 'GpsFix.java')]
            for name, code in {**STUBS, 'TaxiSessionHarness.java': HARNESS}.items():
                path = Path(tmp) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(code, encoding='utf-8')
                files.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-source', '7', '-target', '7', '-nowarn',
                            '-d', tmp, *map(str, files)], check=True)
            subprocess.run([java, '-ea', '-cp', tmp, 'com.veloster.vehicle.TaxiSessionHarness'],
                           check=True, timeout=10)
