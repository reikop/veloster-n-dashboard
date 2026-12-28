"""Run the actual EQ service against simulated playback routes and Android effects."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
VEHICLE = ROOT / "shared/src/com/veloster/vehicle"
HUB = ROOT / "apps/hub/src/com/veloster/carplayhub"

STUBS = {
    "IBinder": "package android.os; public interface IBinder {}",
    "Log": """package android.util; public class Log {
        public static void w(String tag,String message,Throwable e){}
    }""",
    "Context": """package android.content; public class Context {
        public Object startService(Intent i){return this;}
    }""",
    "Intent": """package android.content; public class Intent {
        private int[] curve;
        public Intent(Context c,Class<?> cls){}
        public void putExtra(String key,int[] value){curve=value;}
        public int[] getIntArrayExtra(String key){return curve;}
    }""",
    "Service": """package android.app; public class Service extends android.content.Context {
        public static final int START_NOT_STICKY=2;
        public void stopSelf(int id){}
        public void onDestroy(){}
    }""",
    "MicomAudioManager": """package com.hkmc.media; public class MicomAudioManager {
        public MicomAudioManager(android.content.Context ctx){}
        public int getCurrentStreamType(){return 5;}
        public boolean isAvStream(int id){return id==5;}
        public StreamTypeParameter getStreamTypeParameter(int id){return new StreamTypeParameter();}
    }""",
    "StreamTypeParameter": """package com.hkmc.media; public class StreamTypeParameter {
        public static volatile String name="BTSTREAM";
        public int getChannel(){return 1;}
        public int getTypeGroup(){return 20;}
        public int getType(){return 21;}
        public String getName(){return name;}
    }""",
    "Equalizer": """package android.media.audiofx;
    public class Equalizer {
        public static final int SUCCESS=0;
        public static volatile boolean busy,ignore,unsupported;
        public static volatile Equalizer current;
        public short[] levels={100,200,300,400,500};
        public int writes;
        public boolean enabled=busy,control=true;
        public Equalizer(int priority,int session){
            if(unsupported&&session!=0)throw new UnsupportedOperationException();
            assert current==null:"effects must never stack";
            current=this;
        }
        public short getNumberOfBands(){return 5;}
        public short getBandLevel(short i){return levels[i];}
        public void setBandLevel(short i,short x){writes++;if(!ignore)levels[i]=x;}
        public int getCenterFreq(short i){return new int[]{60000,230000,910000,3600000,14000000}[i];}
        public short[] getBandLevelRange(){return new short[]{-1500,1500};}
        public boolean hasControl(){return control;}
        public boolean getEnabled(){return enabled;}
        public int setEnabled(boolean value){enabled=value;return SUCCESS;}
        public void release(){
            if(busy)assert enabled&&writes==0;
            if(!control)assert enabled&&writes==5;
            current=null;
        }
    }""",
}

HARNESS = """package com.veloster.carplayhub;
import android.content.Intent;
import android.media.audiofx.Equalizer;
import com.hkmc.media.StreamTypeParameter;
import static com.veloster.vehicle.EqCurve.*;
import java.util.Arrays;

public class Check {
    static final EqualizerService service=new EqualizerService();
    static int id;
    static void send(int[] curve){
        Intent i=new Intent(service,EqualizerService.class);
        i.putExtra("curve",curve);
        service.onStartCommand(i,0,++id);
    }
    static void await(int code,int session,int[] curve)throws Exception{
        long limit=System.nanoTime()+3000000000L;
        while(System.nanoTime()<limit){
            EqualizerService.Status s=EqualizerService.status;
            if(s.code==code&&s.session==session&&Arrays.equals(s.curve,curve))return;
            Thread.sleep(5);
        }
        throw new AssertionError("expected code "+code+" session "+session);
    }
    static void run()throws Exception{
        assert EqualizerService.status.code==OFF&&Equalizer.current==null;
        int[] edit={5,0,0,0,0,0,0,0,0,0};
        send(edit);await(ACTIVE,13,edit);
        Equalizer first=Equalizer.current;
        assert first.enabled&&first.levels[0]==300;
        send(PRESETS[1]);await(ACTIVE,13,PRESETS[1]);
        assert first==Equalizer.current;
        assert Arrays.equals(first.levels,new short[]{400,100,-100,200,400});
        StreamTypeParameter.name="USB MUSIC";await(ACTIVE,11,PRESETS[1]);
        assert !first.enabled&&Arrays.equals(first.levels,new short[]{100,200,300,400,500});
        StreamTypeParameter.name="IPOD";await(ACTIVE,15,PRESETS[1]);
        StreamTypeParameter.name="FM";await(ACTIVE,0,PRESETS[1]);
        send(null);await(OFF,0,null);
        assert Equalizer.current==null;
        StreamTypeParameter.name="BTSTREAM";
        Equalizer.unsupported=true;
        send(edit);await(ACTIVE,0,edit);
        send(null);await(OFF,0,null);
        Equalizer.unsupported=false;Equalizer.busy=true;
        send(edit);await(BUSY,0,null);
        assert Equalizer.current==null;
        Equalizer.busy=false;Equalizer.ignore=true;
        send(edit);await(UNAVAILABLE,0,null);
        assert Equalizer.current==null;
        Equalizer.ignore=false;
        send(edit);await(ACTIVE,13,edit);
        Equalizer.current.control=false;
        send(PRESETS[0]);await(BUSY,0,null);
        assert Equalizer.current==null;
    }
    public static void main(String[] args){
        try{run();System.exit(0);}catch(Throwable e){e.printStackTrace();System.exit(1);}
    }
}"""


class EqualizerServiceTest(unittest.TestCase):
    def test_active_player_edit_handoff_restore_and_ownership(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory() as tmp:
            sources = [VEHICLE / "EqCurve.java", VEHICLE / "PlaybackSession.java", HUB / "EqualizerService.java"]
            for name, data in {**STUBS, "Check": HARNESS}.items():
                path = Path(tmp) / (name + ".java")
                path.write_text(data, encoding="utf-8")
                sources.append(path)
            subprocess.run([javac, "-d", tmp, *sources], check=True)
            subprocess.run([java, "-ea", "-cp", tmp, "com.veloster.carplayhub.Check"], check=True, timeout=20)
