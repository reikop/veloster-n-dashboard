"""Run the real engine audio worker against deterministic AudioTrack/Binder doubles.

Checks route requests, PCM and ownership, without claiming physical OEM mixing.
"""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
STUBS = {
    'android/content/Context.java': 'package android.content; public class Context {}',
    'android/media/AudioFormat.java': 'package android.media; public class AudioFormat {public static final int CHANNEL_OUT_MONO=4,ENCODING_PCM_16BIT=2;}',
    'android/media/AudioManager.java': 'package android.media; public class AudioManager {public static final int STREAM_MUSIC=3;}',
    'android/media/AudioTrack.java': '''package android.media;
import java.util.concurrent.*;
public class AudioTrack {
 public static final int MODE_STREAM=1,STATE_INITIALIZED=1;
 public static volatile AudioTrack current;public final int stream;
 public volatile boolean stopped,released;
 public final BlockingQueue<short[]> blocks=new LinkedBlockingQueue<short[]>();
 public final Semaphore next=new Semaphore(0);
 public AudioTrack(int s,int r,int c,int e,int b,int mode){stream=s;current=this;}
 public static int getMinBufferSize(int r,int c,int e){return 1024;}
 public int getState(){return STATE_INITIALIZED;}public void play(){}
 public int write(short[] pcm,int off,int n){
  blocks.add(java.util.Arrays.copyOfRange(pcm,off,off+n));
  try{next.acquire();return n;}catch(InterruptedException stopped){Thread.currentThread().interrupt();return -1;}
 }
 public void stop(){stopped=true;}public void release(){released=true;}
}''',
    'android/os/SystemClock.java': '''package android.os; public class SystemClock {
 public static volatile long now=10000;public static long elapsedRealtime(){return now;}public static long uptimeMillis(){return now;}
}''',
    'android/os/Process.java': 'package android.os; public class Process {public static final int THREAD_PRIORITY_DEFAULT=0;public static void setThreadPriority(int p){}}',
    'android/os/Debug.java': 'package android.os; public class Debug {public static long threadCpuTimeNanos(){return System.nanoTime();}}',
    'android/os/IBinder.java': 'package android.os; public interface IBinder {boolean transact(int code,Parcel data,Parcel reply,int flags);}',
    'android/os/Binder.java': '''package android.os; public class Binder implements IBinder {
 public static final int INTERFACE_TRANSACTION=1598968902;public void attachInterface(Object owner,String descriptor){}
 public boolean transact(int code,Parcel d,Parcel r,int flags){return onTransact(code,d,r,flags);}
 protected boolean onTransact(int code,Parcel d,Parcel r,int flags){return false;}
}''',
    'android/os/Parcel.java': '''package android.os; public class Parcel {
 public IBinder binder;public int value;public static Parcel obtain(){return new Parcel();}
 public void writeInterfaceToken(String d){}public void enforceInterface(String d){}
 public void writeStrongBinder(IBinder b){binder=b;}public void writeInt(int v){value=v;}
 public int readInt(){return value;}public void writeString(String s){}public void readException(){}public void recycle(){}
}''',
    'android/os/ServiceManager.java': '''package android.os; public class ServiceManager {
 public static volatile IBinder listener;public static boolean available=true;
 public static IBinder getService(String s){return !available?null:new IBinder(){
  public boolean transact(int code,Parcel d,Parcel r,int f){if(code==3)listener=d.binder;else if(code==4)listener=null;return true;}
 };}
 public static void event(int code,int type){IBinder l=listener;if(l!=null){Parcel p=Parcel.obtain();p.writeInt(type);l.transact(code,p,null,1);}}
}''',
    'android/util/Log.java': '''package android.util; public class Log {
 public static int i(String a,String b){return 0;}public static int w(String a,String b){return 0;}
 public static int w(String a,String b,Throwable t){return 0;}public static int e(String a,String b,Throwable t){return 0;}
}''',
    'com/hkmc/media/MicomAudioManager.java': '''package com.hkmc.media;
import android.os.ServiceManager;
public class MicomAudioManager {
 public static final java.util.List<Integer> starts=new java.util.concurrent.CopyOnWriteArrayList<Integer>();
 public static final java.util.List<Integer> ends=new java.util.concurrent.CopyOnWriteArrayList<Integer>();
 public static boolean allow=true;
 public MicomAudioManager(android.content.Context c){}
 public boolean startAudio(int type){starts.add(type);if(!allow)return false;event(true,type);return true;}
 public boolean endAudio(int type){ends.add(type);event(false,type);return true;}
 public static void event(boolean start,int type){
  if(type==3)ServiceManager.event(start?0xf:0x10,0);
  ServiceManager.event(start?0x20:0x21,type);
 }
}''',
    'com/veloster/vehicle/PitRenderer.java': 'package com.veloster.vehicle; public class PitRenderer {}',
    'com/veloster/vehicle/Telemetry.java': '''package com.veloster.vehicle; public class Telemetry {
 public static final int BOOST=17,GEAR_SELECTOR=30;public volatile boolean fresh=true,reverse;
 public static class Sample {public boolean valid;public float value;public long ageMs;
  Sample(boolean v,float f){valid=v;value=f;}}
 public Sample sample(int i,long now){return new Sample(i==GEAR_SELECTOR||fresh,i==0?2500:i==9?40:i==7?60:i==BOOST?.5f:i==GEAR_SELECTOR?(reverse?1:3):3);}
}''',
}

HARNESS = '''package com.veloster.vehicle;
import android.media.AudioTrack;import android.os.*;import android.content.Context;
import com.hkmc.media.MicomAudioManager;import java.util.concurrent.TimeUnit;
public class EngineSoundRuntime {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static int cases;
 static void reset(){
  check(ServiceManager.listener==null,"listener released");AudioTrack.current=null;
  MicomAudioManager.starts.clear();MicomAudioManager.ends.clear();MicomAudioManager.allow=true;
  ServiceManager.available=true;SystemClock.now+=10000;
 }
 static AudioTrack track()throws Exception{
  long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
  while(AudioTrack.current==null&&System.nanoTime()<until)Thread.sleep(1);
  check(AudioTrack.current!=null,"worker made a track");return AudioTrack.current;
 }
 static short[] block(AudioTrack t)throws Exception{
  short[] p=t.blocks.poll(2,TimeUnit.SECONDS);check(p!=null,"worker wrote PCM");return p;
 }
 static short[] next(AudioTrack t,long ms)throws Exception{SystemClock.now+=ms;t.next.release();return block(t);}
 static boolean audible(short[] pcm){for(short p:pcm)if(p!=0)return true;return false;}
 static void closed(EngineSound sound,AudioTrack t){sound.play(-1);check(t.stopped&&t.released,"track closed");cases++;}
 static void defaultRoute()throws Exception{
  for(int mode:new int[]{SoundYield.OFF,SoundYield.DUCK,SoundYield.STOP}){
   reset();EngineSound.yieldMode=mode;Telemetry data=new Telemetry();EngineSound sound=new EngineSound(new Context(),data);
   sound.play(0);AudioTrack t=track();block(t);short[] pcm=next(t,50);
   check(t.stream==12,"engine PCM uses STREAM_NAVI");
   check(MicomAudioManager.starts.size()==1&&MicomAudioManager.starts.get(0)==SoundYield.NAVI,"continuous engine uses navigation, never alarm or MY_MUSIC");
   check(audible(pcm),"own navigation callbacks do not silence engine, mode="+mode);
   next(t,50);check(MicomAudioManager.starts.size()==1,"does not repeatedly grab route");
   closed(sound,t);check(MicomAudioManager.ends.size()==1&&MicomAudioManager.ends.get(0)==SoundYield.NAVI,"closes own route once");
  }
 }
 static void foreignNavigation()throws Exception{
  for(int mode:new int[]{SoundYield.OFF,SoundYield.DUCK,SoundYield.STOP}){
   reset();EngineSound.yieldMode=mode;EngineSound sound=new EngineSound(new Context(),new Telemetry());
   sound.play(0);AudioTrack t=track();block(t);next(t,50);
   SystemClock.now+=1500;MicomAudioManager.event(true,SoundYield.NAVI);
   next(t,200);closed(sound,t);
   check(MicomAudioManager.ends.isEmpty(),"stopping engine cannot close another navigation owner's route, mode="+mode);
  }
 }
 static void refused(boolean listener)throws Exception{
  reset();EngineSound.yieldMode=SoundYield.OFF;ServiceManager.available=listener;MicomAudioManager.allow=false;
  EngineSound sound=new EngineSound(new Context(),new Telemetry());sound.play(0);AudioTrack t=track();block(t);next(t,50);
  closed(sound,t);
  check(MicomAudioManager.starts.size()==1&&MicomAudioManager.starts.get(0)==SoundYield.NAVI,"no fallback to muting alarm on refusal");
  check(MicomAudioManager.ends.isEmpty(),"refused start has no matching end, listener="+listener);
 }
 static void idleAndReverse()throws Exception{
  reset();EngineSound.yieldMode=SoundYield.OFF;Telemetry data=new Telemetry();data.fresh=false;
  EngineSound sound=new EngineSound(new Context(),data);sound.play(0);AudioTrack t=track();block(t);next(t,50);
  check(MicomAudioManager.starts.isEmpty(),"turning option on without live rpm does not hold a route");
  data.fresh=true;check(audible(next(t,50)),"live rpm opens engine stream");
  data.reverse=true;next(t,50);next(t,2100);
  check(MicomAudioManager.ends.size()==1,"reverse releases silent route even with yielding off");
  data.reverse=false;next(t,600);check(MicomAudioManager.starts.size()==2,"route resumes after reverse");
  closed(sound,t);
 }
 static void optionalYield()throws Exception{
  SoundYield off=new SoundYield(SoundYield.OFF);off.source("tts",true,0);
  check(!off.yielding(500)&&off.gain(500)==1,"OFF keeps optional prompt yielding off");
  cases++;
 }
 public static void main(String[] args)throws Exception{
  defaultRoute();foreignNavigation();refused(true);refused(false);idleAndReverse();optionalYield();
  System.out.println("PASS "+cases+" engine audio lifecycle cases");
 }
}'''


class EngineSoundTests(unittest.TestCase):
    def test_audio_worker_route_and_ownership(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix='vn-engine-audio-') as tmp:
            root = Path(tmp)
            sources = []
            for name, body in STUBS.items():
                p = root / name
                p.parent.mkdir(parents=True, exist_ok=True)
                p.write_text(body)
                sources.append(p)
            harness = root / 'EngineSoundRuntime.java'
            harness.write_text(HARNESS)
            sources += [harness] + [ROOT / 'shared/src/com/veloster/vehicle' / (name + '.java')
                                    for name in ('EngineSound', 'EngineSynth', 'SoundYield')]
            result = subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(root), *map(str, sources)], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            result = subprocess.run([java, '-cp', str(root), 'com.veloster.vehicle.EngineSoundRuntime'],
                                    capture_output=True, text=True, timeout=20)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS 10 engine audio lifecycle cases', result.stdout)


if __name__ == '__main__':
    unittest.main()
