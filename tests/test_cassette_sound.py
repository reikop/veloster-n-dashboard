"""Check the real cassette PCM loader, both paths and alert priority on the host."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_engine_sound import STUBS as ENGINE_STUBS
from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
STUBS = {
    **ENGINE_STUBS,
    'android/content/Context.java': '''package android.content;
public class Context {
 public Context getAssets(){throw new AssertionError("no engine needed");}
 public java.io.InputStream open(String name){throw new AssertionError("no engine needed");}
 public Context getApplicationContext(){return this;}
 public String getPackageName(){return "demo";}
 public Context getResources(){return this;}
 String file;
 public int getIdentifier(String name,String kind,String pkg){file=name;return 1;}
 public java.io.InputStream openRawResource(int id)throws Exception{
  return new java.io.FileInputStream("apps/dashboard/res/raw/"+file+".pcm");
 }
}''',
    'android/media/AudioTrack.java': '''package android.media;
import java.util.concurrent.*;
public class AudioTrack {
 public static final int MODE_STATIC=0,MODE_STREAM=1,STATE_INITIALIZED=1,STATE_NO_STATIC_DATA=2,SUCCESS=0;
 public AudioTrack(int s,int r,int c,int e,int b,int mode,int id){throw new AssertionError("no media on cassette");}
 public int getAudioSessionId(){return 0;}public int setLoopPoints(int a,int b,int c){return -1;}
 public int getPlaybackHeadPosition(){return 0;}
 public static final BlockingQueue<AudioTrack> played=new LinkedBlockingQueue<>();
 public static int created,released;
 public final int stream;
 public short[] pcm;
 public float volume;
 public AudioTrack(int s,int rate,int c,int f,int n,int m){
  if(m!=MODE_STATIC||rate!=22050)throw new AssertionError("expected one-shot PCM");
  stream=s;created++;
 }
 public static int getMinBufferSize(int r,int c,int f){return 4096;}
 public int write(short[] a,int off,int len){pcm=a;return len;}
 public int getState(){return STATE_INITIALIZED;}
 public void setStereoVolume(float a,float b){volume=a;}
 public void play(){played.add(this);}
 public void stop(){}
 public void release(){released++;}
}''',
    'DoorSound.java': '''package com.veloster.vehicle;
import android.content.Context;
import android.media.AudioTrack;
import android.os.ServiceManager;
import com.hkmc.media.MicomAudioManager;
import java.util.concurrent.TimeUnit;
public class DoorSound {
 static void check(boolean ok){if(!ok)throw new AssertionError("cassette sound");}
 static Object field(Object obj,String key)throws Exception{
  java.lang.reflect.Field f=obj.getClass().getDeclaredField(key);
  f.setAccessible(true);return f.get(obj);
 }
 static short[] queued(EngineSound engine)throws Exception{
  Object clip=((java.util.concurrent.atomic.AtomicReference<?>)field(engine,"beep")).get();
  return clip==null?null:(short[])field(clip,"pcm");
 }
 static void idle(ShiftBeep b)throws Exception{
  long until=System.nanoTime()+2000000000L;
  while((Boolean)field(b,"busy")&&System.nanoTime()<until)Thread.sleep(1);
  check(!(Boolean)field(b,"busy")&&AudioTrack.created==AudioTrack.released);
  check(ServiceManager.listener==null&&AudioTrack.played.isEmpty());
  check(MicomAudioManager.mainSource==15&&MicomAudioManager.mainVolume==17);
 }
 static AudioTrack next()throws Exception{
  AudioTrack t=AudioTrack.played.poll(2,TimeUnit.SECONDS);
  check(t!=null);return t;
 }
 static int peak(short[] pcm){
  int best=0;
  for(int i=1;i<pcm.length;i++)if(Math.abs(pcm[i])>Math.abs(pcm[best]))best=i;
  check(Math.abs(pcm[best])>2000&&Math.abs(pcm[best])<16384);
  return best;
 }
 public static void main(String[] args)throws Exception{
  Context ctx=new Context();
  ShiftBeep.loadCassette(ctx);ShiftBeep.loadTransport(ctx);
  ShiftBeep b=new ShiftBeep(ctx);
  // Includes the transport animation's 60 ms lead. Tolerance is one 25 fps frame.
  int[] offsets={300,270,450,240,165};
  for(int cue=ShiftBeep.LATCH;cue<=ShiftBeep.REVERSE;cue++){
   EngineSound engine=new EngineSound(ctx,null);
   b.playCassette(engine,cue,.7f);
   short[] pcm=queued(engine);
   check(pcm!=null);
   if(cue>=ShiftBeep.EJECT)check(Math.abs(1000*peak(pcm)/11025-offsets[cue-ShiftBeep.EJECT])<40);
   b.play(engine,1,.7f);
   b.playCassette(engine,cue,.7f);
   check(!b.playChime(engine,0,.7f));
   check(queued(engine)==ShiftBeep.pcmMix(1)); // never replace an alert
  }
  b.playCassette(null,ShiftBeep.REVERSE,0);
  b.playCassette(null,ShiftBeep.INSERT,0);
  check(!b.play(null,0,0)&&!b.playChime(null,1,0));
  check(AudioTrack.created==0&&MicomAudioManager.created==0);
  // The music source must never be displaced by a built-in alarm, including for keys.
  int channel=MicomAudioManager.allocated;
  for(int cue=ShiftBeep.LATCH;cue<=ShiftBeep.REVERSE;cue++){
   b.playCassette(null,cue,.7f);
   AudioTrack t=next();
   check(t.stream==5&&t.volume==.7f);
   check("demo.cassette".equals(MicomAudioManager.state.name)&&MicomAudioManager.state.position==-1);
   check(MicomAudioManager.state.priority==3&&!MicomAudioManager.state.muteMain);
   check(MicomAudioManager.starts.size()==cue&&MicomAudioManager.starts.get(cue-1)==channel);
   if(cue>=ShiftBeep.EJECT)check(Math.abs(1000*peak(t.pcm)/22050-offsets[cue-ShiftBeep.EJECT])<40);
   idle(b);
   check(MicomAudioManager.ends.size()==cue&&MicomAudioManager.ends.get(cue-1)==channel);
  }
  // A missing or rejected mix must drop the effect, even on a post-start settings change.
  int starts=MicomAudioManager.starts.size(),ends=MicomAudioManager.ends.size();
  MicomAudioManager.denyGroup=true;
  b.playCassette(null,ShiftBeep.LATCH,.7f);idle(b);
  MicomAudioManager.denyGroup=false;ServiceManager.available=false;
  b.playCassette(null,ShiftBeep.REVERSE,.7f);idle(b);
  ServiceManager.available=true;
  check(MicomAudioManager.starts.size()==starts&&MicomAudioManager.ends.size()==ends);
  MicomAudioManager.allow=false;
  b.playCassette(null,ShiftBeep.EJECT,.7f);idle(b);
  check(MicomAudioManager.starts.size()==starts+1&&MicomAudioManager.ends.size()==ends);
  MicomAudioManager.allow=true;MicomAudioManager.resetOnStart=true;
  b.playCassette(null,ShiftBeep.INSERT,.7f);idle(b);
  check(MicomAudioManager.starts.size()==starts+2&&MicomAudioManager.ends.size()==ends+1);
  MicomAudioManager.resetOnStart=false;
  b.playCassette(null,ShiftBeep.REVERSE,.7f);next();
  MicomAudioManager.event(true,channel);idle(b);
  check(MicomAudioManager.ends.size()==ends+1); // another owner took the route
  // Real shift and speed alerts can still interrupt a cassette effect.
  for(boolean shift:new boolean[]{true,false}){
   ends=MicomAudioManager.ends.size();
   b.playCassette(null,ShiftBeep.INSERT,.7f);
   check(next().stream==5);
   MicomAudioManager.allowAlarm=true;
   if(shift)b.play(null,1,.7f);else check(b.playChime(null,5,.7f));
   AudioTrack alert=next();
   check(alert.stream==12&&alert.pcm==(shift?ShiftBeep.pcm(1):ShiftBeep.chimePcm(5,false)));
   check(MicomAudioManager.ends.get(ends)==channel);
   idle(b);check(MicomAudioManager.ends.get(ends+1)==0x41);
   MicomAudioManager.allowAlarm=false;
  }
  MicomAudioManager.allowAlarm=true;
  b.play(null,1,3);
  AudioTrack loud=next();
  short[] original=ShiftBeep.pcm(1);
  check(loud.volume==1&&loud.pcm!=original);
  for(int i=0;i<original.length;i++)
   check(loud.pcm[i]==(short)Math.round(ShiftGuide.Beep.soft(original[i]/32767f*3)*32767));
  idle(b);
 }
}'''
}


class CassetteSoundTest(unittest.TestCase):
    def test_exchange_samples_and_alarm(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix='vn-cassette-') as tmp:
            src = [ROOT / 'shared/src/com/veloster/vehicle' / (name + '.java') for name in
                   ('ShiftBeep', 'ShiftGuide', 'VehicleProfile', 'EngineAudioRoute', 'SoundYield', 'EngineSound', 'MusicEngineTrack', 'RpmProjection', 'EngineSynth', 'SoundSettings', 'SourceTone', 'RevPreview', 'ExhaustEngine', 'LoopEngine', 'EngineSamplePack')]
            for name, body in STUBS.items():
                path = Path(tmp) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(body)
                src.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-d', tmp, *src], check=True)
            subprocess.run([java, '-cp', tmp, 'com.veloster.vehicle.DoorSound'],
                           cwd=ROOT, check=True, timeout=20)
