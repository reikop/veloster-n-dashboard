"""Exercise Car Audio and Retro Audio volume against a simulated OEM binder."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

VEHICLE = Path(__file__).resolve().parents[1] / 'shared/src/com/veloster/vehicle'

STUBS = {
    'IBinder': '''package android.os;
public interface IBinder {}
''',
    'ServiceManager': '''package android.os;
public final class ServiceManager {
    public static volatile IBinder binder;
    public static IBinder getService(String name){
        return "com.hkmc.micom.audiosetup".equals(name)?binder:null;
    }
}
''',
    'MicomAudioStatus': 'package com.hkmc.media; public class MicomAudioStatus {}',
    'IMicomAudioStateChangeListener': '''package com.hkmc.media;
public interface IMicomAudioStateChangeListener {
    void onMute(int mute);
    void onVolume(int stream,int volume);
    void onAudioStart(int stream);
    void onAudioEnd(int stream);
    void onStatusChanged(int type,MicomAudioStatus status);
}
''',
    'MicomAudioStateChangeListener': '''package com.hkmc.media;
public class MicomAudioStateChangeListener implements IMicomAudioStateChangeListener {
    public void onMute(int mute){}
    public void onVolume(int stream,int volume){}
    public void onAudioStart(int stream){}
    public void onAudioEnd(int stream){}
    public void onStatusChanged(int type,MicomAudioStatus status){}
}
''',
    'IMicomAudioService': '''package com.hkmc.media;
public interface IMicomAudioService {
    abstract class Stub {
        public static IMicomAudioService asInterface(android.os.IBinder b){return (IMicomAudioService)b;}
    }
    int getCurStreamType();
    StreamTypeParameter getStreamTypeParameter(int stream);
    int getVolume(int stream,int flags);
    boolean getUserMuteState();
    void adjustsuggestedStreamVolume(int suggestedStream,int direction,int repeat,int flags);
    void registerListener(IMicomAudioStateChangeListener listener);
    void unregisterListener(IMicomAudioStateChangeListener listener);
}
''',
    'StreamTypeParameter': '''package com.hkmc.media;
public final class StreamTypeParameter {
    final int stream,group;
    public StreamTypeParameter(int stream,int group){this.stream=stream;this.group=group;}
    public int getChannel(){return stream==2?2:1;}
    public int getTypeGroup(){return stream==2?10:20;}
    public int getType(){return stream==2?12:stream==38?22:21;}
    public int getVolumeGroup(){return group;}
    public String getName(){return stream==2?"BLUETOOTH":stream==38?"FM":"BTSTREAM";}
    public boolean isHasNoVolume(){return false;}
    public boolean isNotAdjustVolumeByKnob(){return false;}
    public boolean isNotShowVolume(){return false;}
}
''',
}

HARNESS = '''package com.veloster.vehicle;
import android.os.*;
import com.hkmc.media.*;
import java.util.function.BooleanSupplier;

public final class CheckVolume implements IBinder, IMicomAudioService {
    volatile int frames;
    final VehicleVolume controller=new VehicleVolume(new MicomVolume(),()->frames++);
    final Thread ui=Thread.currentThread();
    volatile IMicomAudioStateChangeListener listener;
    volatile int stream=15,group=21,level=16,writes,direction;
    volatile boolean muted,invalid,events=true;

    public int getCurStreamType(){return stream;}
    public StreamTypeParameter getStreamTypeParameter(int id){return new StreamTypeParameter(id,group);}
    public boolean getUserMuteState(){return muted;}
    public int getVolume(int id,int flags){
        if(flags!=0||Thread.currentThread()==ui)invalid=true;
        return level;
    }
    public void registerListener(IMicomAudioStateChangeListener next){
        if(!events)throw new UnsupportedOperationException();
        if(listener!=null||Thread.currentThread()==ui)invalid=true;
        listener=next;
    }
    public void unregisterListener(IMicomAudioStateChangeListener old){
        if(listener!=old||Thread.currentThread()==ui)invalid=true;
        listener=null;
    }
    public void adjustsuggestedStreamVolume(int suggested,int step,int repeat,int flags){
        if(Thread.currentThread()==ui||suggested!=3||Math.abs(step)!=1||repeat!=1||flags!=9)invalid=true;
        direction=step;
        writes++;
        // The OEM state and callback arrive later. Submission is not confirmation.
    }
    void await(String what,BooleanSupplier done)throws Exception{
        long end=System.nanoTime()+3_000_000_000L;
        while(!done.getAsBoolean()){
            if(System.nanoTime()>end)throw new AssertionError(what+" value="+controller.value()+" writes="+writes);
            Thread.sleep(5);
        }
    }
    void confirm(int value)throws Exception{
        level=value;
        listener.onVolume(stream,42); // stale or differently encoded callback payload
        await("OEM level "+value,()->controller.value()==value);
    }
    void run()throws Exception{
        ServiceManager.binder=this;
        assert controller.value()==-1;
        controller.step(1);
        controller.show(true);
        await("open",()->listener!=null&&controller.value()==16);
        controller.show(true);
        confirm(18);
        await("redraw for first value and wheel event",()->frames==2);
        assert writes==0;
        controller.step(0);
        controller.step(2);
        controller.step(-2);
        confirm(16);
        assert writes==0 : "invalid detent";
        controller.step(1);
        await("one request",()->writes==1);
        assert direction==1;
        Thread.sleep(35);
        assert controller.value()==16;
        level=17; // delayed echo without a corresponding listener callback
        await("confirmed increase",()->controller.value()==17);
        listener.onStatusChanged(0,new MicomAudioStatus());
        listener.onVolume(stream,17);
        controller.step(-1);
        await("down",()->writes==2);
        assert direction==-1;
        confirm(16);

        confirm(0);
        controller.step(-1);
        confirm(45);
        controller.step(1);
        confirm(17);
        assert writes==2 : "out-of-range write";
        muted=true;
        listener.onMute(1);
        await("muted",()->controller.muted());
        assert controller.value()==17;
        controller.step(1);
        muted=false;
        listener.onMute(0);
        await("unmuted",()->!controller.muted());
        assert writes==2 : "mute must be preserved";

        // Change device or source without a callback. A gesture for the previous
        // route must be discarded when the worker checks the actual destination.
        VehicleVolume.Reading previous=controller.reading();
        group=22;
        level=12;
        controller.step(previous,1);
        await("new Bluetooth slot",()->controller.value()==12);
        previous=controller.reading();
        stream=38;
        group=26;
        level=8;
        controller.step(previous,-1);
        await("FM source",()->controller.value()==8);
        assert writes==2 : "stale gesture reached another source";
        stream=2;
        group=5;
        listener.onAudioStart(stream);
        await("phone call",()->controller.value()==-1);
        controller.step(1);
        stream=15;
        group=22;
        level=11;
        listener.onAudioEnd(2);
        await("return to music",()->controller.value()==11);

        // A held slider follows confirmed values, one detent at a time.
        controller.slide(controller.reading(),14);
        await("first slider request",()->writes==3);
        assert direction==1;
        Thread.sleep(140);
        assert writes==3&&controller.value()==11;
        confirm(12);
        await("second slider request",()->writes==4);
        controller.slide(controller.reading(),13);
        confirm(13);
        Thread.sleep(100);
        assert writes==4;
        controller.slide(controller.reading(),0);
        await("volume down",()->writes==5);
        assert direction==-1;
        controller.endSlide();
        confirm(12);
        Thread.sleep(100);
        assert writes==5 : "no backlog after release";
        controller.slide(controller.reading(),35);
        await("start another drag",()->writes==6);
        confirm(8);
        Thread.sleep(100);
        assert writes==6 : "do not fight an external change";
        controller.slide(controller.reading(),14);
        await("start without feedback",()->writes==7);
        Thread.sleep(500);
        confirm(9);
        Thread.sleep(100);
        assert writes==7 : "a late echo cannot restart a drag";
        controller.slide(controller.reading(),20);
        await("drag before mute",()->writes==8);
        muted=true;
        listener.onMute(1);
        await("muted during drag",()->controller.muted());
        controller.slide(controller.reading(),30);
        muted=false;
        listener.onMute(0);
        await("unmute during drag",()->!controller.muted());
        confirm(11);
        assert writes==8;
        previous=controller.reading();
        group=23;
        controller.slide(previous,30);
        await("slot change during drag",()->controller.reading().group==23);
        assert writes==8;

        IMicomAudioStateChangeListener old=listener;
        controller.show(false);
        await("closed",()->listener==null&&controller.value()==-1);
        old.onVolume(stream,12);
        controller.step(-1);
        assert controller.value()==-1;
        controller.show(true);
        await("reopen",()->listener!=null&&controller.value()==11);
        controller.show(false);
        await("listener released",()->listener==null);
        events=false;
        controller.show(true);
        await("polling without listener",()->controller.value()==11);
        level=22;
        await("wheel via polling",()->controller.value()==22);
        level=46;
        await("invalid reading",()->controller.value()==-1);
        controller.show(false);
        assert writes==8 : "feedback or lifecycle write";
        assert !invalid : "unexpected OEM arguments, listener lifetime or UI thread I/O";
    }
    public static void main(String[] args)throws Exception{
        CheckVolume test=new CheckVolume();
        try{test.run();}finally{test.controller.show(false);}
    }
}
'''


class VehicleVolumeTest(unittest.TestCase):
    def test_micom_receiver(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory() as tmp:
            sources = [VEHICLE / 'VehicleVolume.java', VEHICLE / 'MicomVolume.java']
            for name, data in {**STUBS, 'CheckVolume': HARNESS}.items():
                path = Path(tmp) / (name + '.java')
                path.write_text(data)
                sources.append(path)
            subprocess.run([javac, '-d', tmp, *sources], check=True)
            subprocess.run([java, '-ea', '-cp', tmp, 'com.veloster.vehicle.CheckVolume'],
                           check=True, timeout=20)
