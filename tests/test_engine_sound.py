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
    'android/content/Context.java': 'package android.content; public class Context {public String getPackageName(){return "com.veloster.dashboard";}public Context getAssets(){return this;} public java.io.InputStream open(String name)throws java.io.IOException{return new java.io.FileInputStream("apps/dashboard/assets/"+name);}}',
    'android/media/AudioFormat.java': 'package android.media; public class AudioFormat {public static final int CHANNEL_OUT_MONO=4,ENCODING_PCM_16BIT=2;}',
    'android/media/AudioManager.java': 'package android.media; public class AudioManager {public static final int STREAM_MUSIC=3;}',
    'android/media/AudioTrack.java': '''package android.media;
import java.util.concurrent.*;
public class AudioTrack {
 public static final int MODE_STREAM=1,MODE_STATIC=0,STATE_NO_STATIC_DATA=2,STATE_INITIALIZED=1,SUCCESS=0;
 public static boolean badSession,stalled,failWrite,denyLoop;
 public static volatile AudioTrack media;
 public int session,head;public short[] samples;public boolean looping;
 public AudioTrack(int s,int r,int c,int e,int b,int mode,int id){
  if(s!=3||mode!=MODE_STATIC||id<=0)throw new AssertionError("music must use a prefilled static track on the selected session");
  stream=s;requested=b;frames=b/2;initialized=true;session=id;tracks.add(this);media=this;
 }
 public int getAudioSessionId(){return badSession?session+1:session;}
 public int setLoopPoints(int start,int end,int count){
  if(start!=0||end!=frames||count!=-1||samples==null)throw new AssertionError("whole static loop");
  looping=true;return denyLoop?-1:0;
 }
 public int getPlaybackHeadPosition(){if(!stalled)head=(head+256)%frames;return head;}
 public static volatile AudioTrack current;public final int stream,requested,frames;
 public static int nativeFloor=512;public static boolean refuseSmall;
 public static final java.util.List<AudioTrack> tracks=new CopyOnWriteArrayList<AudioTrack>();
 private final boolean initialized;
 public volatile boolean stopped,released;
 public final BlockingQueue<short[]> blocks=new LinkedBlockingQueue<short[]>();
 public final Semaphore next=new Semaphore(0);
 public AudioTrack(int s,int r,int c,int e,int b,int mode){if(s==3)throw new AssertionError("no streaming on music");stream=s;requested=b;frames=Math.max(nativeFloor,b/2);initialized=!refuseSmall||b>=4096;tracks.add(this);current=this;}
 public static int getMinBufferSize(int r,int c,int e){return 4096;}
 protected int getNativeFrameCount(){return frames;}
 public int getState(){return session>0&&samples==null?STATE_NO_STATIC_DATA:initialized?STATE_INITIALIZED:0;}
 public void play(){if(session>0&&!looping)throw new AssertionError("loop not ready");}
 public int write(short[] pcm,int off,int n){
  if(session>0){
   if(samples!=null&&failWrite)return -1;
   samples=pcm.clone();return n;
  }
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
 public static volatile String engineStart="";
 public static int i(String a,String b){if(b.startsWith("Engine sound on:"))engineStart=b;return 0;}public static int w(String a,String b){return 0;}
 public static int w(String a,String b,Throwable t){return 0;}public static int e(String a,String b,Throwable t){return 0;}
}''',
    'com/hkmc/media/MicomAudioManager.java': '''package com.hkmc.media;
import android.os.ServiceManager;
public class MicomAudioManager {
 public static final java.util.List<Integer> starts=new java.util.concurrent.CopyOnWriteArrayList<Integer>();
 public static final java.util.List<Integer> ends=new java.util.concurrent.CopyOnWriteArrayList<Integer>();
 public static boolean ignorePosition,resetPosition,missingPosition;
 public static int mode=14;
 public int getAudioMode(){return mode;}
 public static boolean allowAlarm,allow=true,dropSettings,denyGroup,resetOnStart,badIdentity;
 public static int allocated=0x44,created,configured,mainSource=15,mainVolume=17;
 public static StreamTypeParameter state;
 public MicomAudioManager(android.content.Context c){}
 public int createStreamType(String owner,int channel,int type){
  created++;if(channel!=4||type!=1000)throw new AssertionError("private alert request");
  state=new StreamTypeParameter();state.name=owner;return allocated;
 }
 public StreamTypeParameter getStreamTypeParameter(int type){
  if(type!=allocated)throw new AssertionError("only read own channel");
  StreamTypeParameter p=state.copy();if(badIdentity)p.name="another-app";return p;
 }
 public void setStreamTypeParameter(int type,StreamTypeParameter p){
  if(type<0x44||type!=allocated)throw new AssertionError("do not modify a built-in source");
  configured++;if(!dropSettings)state=p.copy();
  if(ignorePosition)state.position=-1;
 }
 public boolean setStreamTypeVolumeGroup(int type,int group){
  if(type!=allocated||group!=0x26)throw new AssertionError("V141 voice group, not Gen5W 0x27");
  if(denyGroup)return false;state.volumeGroup=group;return true;
 }
 public boolean startAudio(int type){
  starts.add(type);if(allowAlarm&&type==0x41)return true;
  if(type!=allocated)throw new AssertionError("no built-in navigation/alarm/music fallback");
  if(state.name.endsWith(".engineRear")&&state.position!=4)throw new AssertionError("position required before startAudio");
  if(!allow)return false;if(resetOnStart)state.priority=1;if(resetPosition)state.position=-1;
  event(true,type);return true;
 }
 public boolean endAudio(int type){
  if(allowAlarm&&type==0x41){ends.add(type);return true;}
  if(type!=allocated)throw new AssertionError("never close music or another navigation source");
  ends.add(type);event(false,type);return true;
 }
 public static void event(boolean start,int type){
  if(type==3)ServiceManager.event(start?0xf:0x10,0);
  ServiceManager.event(start?0x20:0x21,type);
 }
}''',
    'com/hkmc/media/StreamTypeParameter.java': '''package com.hkmc.media;
public class StreamTypeParameter {
 public String name;public int channel=4,type=0x3c,group=0x32,priority=1,volumeGroup=-1,position=-1;
 public boolean muteMain=true;
 public StreamTypeParameter copy(){StreamTypeParameter p=new StreamTypeParameter();p.name=name;p.channel=channel;p.type=type;p.group=group;p.priority=priority;p.volumeGroup=volumeGroup;p.position=position;p.muteMain=muteMain;return p;}
 public String getName(){return name;}public int getChannel(){return channel;}public int getType(){return type;}
 public int getTypeGroup(){return group;}public int getVolumeGroup(){return volumeGroup;}
 public int getSoundPriority(){return priority;}public boolean isMuteMain(){return muteMain;}
 public int getSoundPosition(){if(MicomAudioManager.missingPosition)throw new NoSuchMethodError();return position;}
 public void setSoundPosition(int p){if(MicomAudioManager.missingPosition)throw new NoSuchMethodError();position=p;}
 public void setSoundPriority(int p){priority=p;}public void setMuteMain(boolean m){muteMain=m;}
}''',
    'com/veloster/vehicle/PitRenderer.java': 'package com.veloster.vehicle; public class PitRenderer {}',
    'com/veloster/vehicle/Telemetry.java': '''package com.veloster.vehicle; public class Telemetry {
 public static final int BOOST=17,GEAR_SELECTOR=30;public volatile boolean fresh=true,reverse;
 public static class Sample {public boolean valid;public float value;public long ageMs;
  Sample(boolean v,float f){valid=v;value=f;}}
 public volatile float speed=60;
 public boolean factoryView(){return reverse;}
 public Sample sample(int i,long now){return new Sample(i==GEAR_SELECTOR||fresh,i==0?2500:i==9?40:i==7?speed:i==BOOST?.5f:i==GEAR_SELECTOR?(reverse?1:3):3);}
}''',
}

HARNESS = '''package com.veloster.vehicle;
import android.media.AudioTrack;import android.os.*;import android.content.Context;
import com.hkmc.media.MicomAudioManager;import java.util.concurrent.TimeUnit;
public class EngineSoundRuntime {
 static void check(boolean b,String s){if(!b)throw new AssertionError(s);}
 static int cases;
 static void reset()throws Exception{
  check(ServiceManager.listener==null,"listener released");AudioTrack.current=null;
  AudioTrack.media=null;AudioTrack.badSession=AudioTrack.stalled=AudioTrack.failWrite=AudioTrack.denyLoop=false;
  MicomAudioManager.mode=14;
  AudioTrack.tracks.clear();AudioTrack.nativeFloor=512;AudioTrack.refuseSmall=false;android.util.Log.engineStart="";
  MicomAudioManager.starts.clear();MicomAudioManager.ends.clear();MicomAudioManager.allow=true;
  MicomAudioManager.dropSettings=MicomAudioManager.denyGroup=MicomAudioManager.resetOnStart=MicomAudioManager.badIdentity=false;
  MicomAudioManager.ignorePosition=MicomAudioManager.resetPosition=MicomAudioManager.missingPosition=false;
  MicomAudioManager.allocated=0x44;MicomAudioManager.created=MicomAudioManager.configured=0;MicomAudioManager.state=null;
  check(MicomAudioManager.mainSource==15&&MicomAudioManager.mainVolume==17,"music source/volume preserved");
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
 static void music(){check(MicomAudioManager.mainSource==15&&MicomAudioManager.mainVolume==17,"music source/volume preserved");}
 static void closed(EngineSound sound,AudioTrack t){sound.play(-1);check(t.stopped&&t.released,"track closed");music();cases++;}
 static void stopped(EngineSound sound)throws Exception{
  java.lang.reflect.Field f=EngineSound.class.getDeclaredField("thread");f.setAccessible(true);Thread t=(Thread)f.get(sound);
  t.join(2000);check(!sound.canMix(),"failed stream cannot consume an alert");check(!t.isAlive(),"unsupported route stops without fallback");sound.play(-1);music();cases++;
 }
 static void defaultRoute()throws Exception{
  for(int mode:new int[]{SoundYield.OFF,SoundYield.DUCK,SoundYield.STOP}){
   reset();EngineSound.yieldMode=mode;Telemetry data=new Telemetry();EngineSound sound=new EngineSound(new Context(),data);
   sound.play(0);AudioTrack t=track();block(t);short[] pcm=next(t,50);
   check(t.stream==5,"engine PCM uses notification mix");
   check(t.requested==2048&&t.frames==1024&&pcm.length==256,"private output avoids the unrelated music minimum and uses short blocks");
   check(android.util.Log.engineStart.contains("ahead 116 ms"),"queue estimate uses the actual notification buffer");
   check(MicomAudioManager.starts.size()==1&&MicomAudioManager.starts.get(0)==0x44,"continuous engine uses its private channel");
   check(MicomAudioManager.state.priority==3&&!MicomAudioManager.state.muteMain&&MicomAudioManager.state.volumeGroup==0x26,"same-mix priority and V141 guidance volume are read back");
   check(MicomAudioManager.state.position==-1,"firmware speaker position retained");
   check(audible(pcm),"own channel callbacks do not silence engine, mode="+mode);
   next(t,50);check(MicomAudioManager.starts.size()==1,"does not repeatedly grab route");
   closed(sound,t);check(MicomAudioManager.ends.size()==1&&MicomAudioManager.ends.get(0)==0x44,"closes own route once");
  }
 }
 static void foreignNavigation()throws Exception{
  for(int mode:new int[]{SoundYield.OFF,SoundYield.DUCK,SoundYield.STOP}){
   reset();EngineSound.yieldMode=mode;EngineSound sound=new EngineSound(new Context(),new Telemetry());
   sound.play(0);AudioTrack t=track();block(t);next(t,50);
   SystemClock.now+=1500;MicomAudioManager.event(true,0x44);
   next(t,200);closed(sound,t);
   check(MicomAudioManager.ends.isEmpty(),"stopping engine cannot close another navigation owner's route, mode="+mode);
  }
 }
 static void refused(boolean listener)throws Exception{
  reset();EngineSound.yieldMode=SoundYield.OFF;ServiceManager.available=listener;MicomAudioManager.allow=false;
  EngineSound sound=new EngineSound(new Context(),new Telemetry());sound.play(0);
  if(listener){AudioTrack t=track();block(t);t.next.release();stopped(sound);}
  else stopped(sound);
  check(MicomAudioManager.starts.size()==(listener?1:0),"no fallback or open without an ownership listener");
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
 static void navigationAlongside()throws Exception{
  for(int mode:new int[]{SoundYield.OFF,SoundYield.DUCK,SoundYield.STOP}){
   reset();EngineSound.yieldMode=mode;EngineSound sound=new EngineSound(new Context(),new Telemetry());
   sound.play(0);AudioTrack t=track();block(t);next(t,50);
   SystemClock.now+=1600;MicomAudioManager.event(true,SoundYield.NAVI);next(t,200);
   closed(sound,t);check(MicomAudioManager.ends.size()==1&&MicomAudioManager.ends.get(0)==0x44,"only private stream closes during real navigation");
  }
 }
 static void configurationFailures()throws Exception{
  for(int fault=0;fault<5;fault++){
   reset();EngineSound.yieldMode=SoundYield.OFF;
   if(fault==0)MicomAudioManager.allocated=3;
   if(fault==1)MicomAudioManager.allocated=-1;
   if(fault==2)MicomAudioManager.dropSettings=true;
   if(fault==3)MicomAudioManager.denyGroup=true;
   if(fault==4)MicomAudioManager.badIdentity=true;
   EngineSound sound=new EngineSound(new Context(),new Telemetry());sound.play(0);stopped(sound);
   check(MicomAudioManager.starts.isEmpty()&&MicomAudioManager.ends.isEmpty(),"bad configuration never opens or closes anything, fault="+fault);
   if(fault<2)check(MicomAudioManager.configured==0,"invalid allocation never configures a built-in source");
  }
 }
 static void changedDuringStart()throws Exception{
  reset();EngineSound.yieldMode=SoundYield.OFF;MicomAudioManager.resetOnStart=true;
  EngineSound sound=new EngineSound(new Context(),new Telemetry());sound.play(0);AudioTrack t=track();block(t);t.next.release();stopped(sound);
  check(t.stopped&&t.released&&!sound.canMix(),"failed route releases track");
  check(MicomAudioManager.ends.size()==1,"bad post-start settings close a confirmed own start");
 }
 static void lostIdentity()throws Exception{
  reset();EngineAudioRoute r=EngineAudioRoute.prepare(new Context(),false);check(r!=null&&r.start(),"route opened");
  MicomAudioManager.badIdentity=true;r.close();
  check(MicomAudioManager.ends.isEmpty(),"changed owner is never closed");music();cases++;
 }
 static void bufferCompatibility()throws Exception{
  for(boolean refuse:new boolean[]{false,true}){
   reset();EngineSound.yieldMode=SoundYield.OFF;AudioTrack.nativeFloor=2048;AudioTrack.refuseSmall=refuse;
   EngineSound sound=new EngineSound(new Context(),new Telemetry());sound.play(0);
   long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
   while(AudioTrack.tracks.size()<(refuse?2:1)&&System.nanoTime()<until)Thread.sleep(1);
   AudioTrack t=track();block(t);check(audible(next(t,50)),"PCM survives native enlargement or small-buffer refusal");
   if(refuse){
    check(AudioTrack.tracks.size()==2&&AudioTrack.tracks.get(0).released,"refused small track is released");
    check(t.requested==4096&&android.util.Log.engineStart.contains("ahead 208 ms"),"refusal falls back once to the advertised minimum");
   }else check(t.requested==2048&&android.util.Log.engineStart.contains("ahead 208 ms"),"native enlargement is included in timing");
   closed(sound,t);check(MicomAudioManager.starts.size()==1&&MicomAudioManager.ends.size()==1,"buffer selection opens and closes only its own channel once");
  }
 }
 static void shiftMix()throws Exception{
  reset();Telemetry data=new Telemetry();data.fresh=false;
  EngineSound sound=new EngineSound(new Context(),data);
  check(!sound.canMix(),"no engine stream yet");
  sound.play(0);AudioTrack t=track();block(t);check(sound.canMix(),"live engine stream can carry a beep");
  short[] clip=new short[512];java.util.Arrays.fill(clip,(short)16000);
  sound.mixBeep(clip,3);check(!sound.mixChime(clip,1),"chime waits for the shift beep");
  short[] first=next(t,50);
  check(first[0]==(short)Math.round(ShiftGuide.Beep.soft(1.5f)*32000),"300% beep through soft limiter");
  sound.mixBeep(new short[]{-8000},1);short[] second=next(t,50);
  check(second[0]==-8000&&second[1]==0,"replacement starts at sample zero");
  check(sound.mixChime(clip,1),"chime can now start");
  closed(sound,t);check(!sound.canMix(),"stopped stream cannot consume an alert");
 }
 static void engineBank()throws Exception{
  java.util.Set<Integer> hashes=new java.util.HashSet<Integer>();
  for(int tile=0;tile<SoundSettings.ENGINES.length;tile++){
   reset();EngineSound.yieldMode=SoundYield.OFF;EngineSound sound=new EngineSound(new Context(),new Telemetry());
   SoundSettings cfg=new SoundSettings();cfg.engine=SoundSettings.engineAt(tile);sound.configure(cfg);sound.play(0);
   AudioTrack t=track();block(t);short[] pcm=next(t,50);
   check(audible(pcm)&&hashes.add(java.util.Arrays.hashCode(pcm)),"distinct PCM from engine "+tile);
   cfg.step(SoundSettings.VOLUME,2);sound.configure(cfg);
   check(audible(next(t,50))&&AudioTrack.tracks.size()==1,"live volume change without track restart");
   closed(sound,t);
  }
 }
 static void speakerChange()throws Exception{
  for(boolean preview:new boolean[]{false,true}){
   reset();Telemetry data=new Telemetry();data.fresh=!preview;RevPreview.held=preview;
   EngineSound sound=new EngineSound(new Context(),data);
   SoundSettings cfg=new SoundSettings();if(preview)cfg.engine=SoundSettings.CALM;
   sound.configure(cfg);check(AudioTrack.tracks.isEmpty(),"settings alone never enable the engine");
   sound.play(0);AudioTrack original=track();block(original);
   check(audible(next(original,50)),"active original route");
   check(sound.canMix()&&MicomAudioManager.state.name.endsWith(".engine"),"normal engine can mix alerts");
   AudioTrack.current=null;cfg.speakers=SoundSettings.REAR;sound.configure(cfg);
   AudioTrack rear=track();block(rear);
   check(original.released&&MicomAudioManager.ends.size()==1,"release original before opening rear");
   check(MicomAudioManager.state.name.endsWith(".engineRear")&&MicomAudioManager.state.position==4,"dedicated rear position");
   check(!sound.canMix()&&!sound.rearUnavailable(),"keep alerts separate");
   check(audible(next(rear,50)),"rear PCM during live playback and preview");
   sound.configure(cfg);check(AudioTrack.tracks.size()==2,"same speaker selection keeps playing");
   AudioTrack.current=null;cfg.reset();sound.configure(cfg);
   AudioTrack normal=track();block(normal);
   check(rear.released&&sound.canMix()&&MicomAudioManager.state.position==-1,"reset returns to firmware position");
   check(MicomAudioManager.state.name.endsWith(".engine")&&audible(next(normal,50)),"normal path resumes");
   RevPreview.held=false;closed(sound,normal);
   check(MicomAudioManager.starts.size()==3&&MicomAudioManager.ends.size()==3,"balanced starts and ends");
  }
 }
 static void speakerFailures()throws Exception{
  for(int fault=0;fault<3;fault++){
   reset();MicomAudioManager.ignorePosition=fault==0;MicomAudioManager.resetPosition=fault==1;MicomAudioManager.missingPosition=fault==2;
   EngineSound sound=new EngineSound(new Context(),new Telemetry());SoundSettings cfg=new SoundSettings();
   cfg.speakers=SoundSettings.REAR;sound.configure(cfg);sound.play(0);
   if(fault==1){
    AudioTrack t=track();block(t);t.next.release();
   }
   long until=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
   while(!sound.rearUnavailable()&&System.nanoTime()<until)Thread.sleep(1);
   check(sound.rearUnavailable()&&!sound.canMix(),"report rejected rear route");
   if(fault==1)check(AudioTrack.current.blocks.isEmpty(),"no PCM on reset route");
   int starts=fault==1?1:0;
   check(MicomAudioManager.starts.size()==starts&&MicomAudioManager.ends.size()==starts,"no fallback to front or music");
   AudioTrack.current=null;cfg.speakers=SoundSettings.NORMAL;sound.configure(cfg);
   AudioTrack normal=track();block(normal);
   check(audible(next(normal,50))&&sound.canMix()&&!sound.rearUnavailable(),"default recovers without position API");
   closed(sound,normal);
  }
 }
 static EngineSound split(Telemetry data,int tile){
  EngineSound.yieldMode=SoundYield.OFF;
  EngineSound sound=new EngineSound(new Context(),data);SoundSettings cfg=new SoundSettings();
  cfg.speakers=SoundSettings.SPLIT;cfg.engine=SoundSettings.engineAt(tile);
  sound.configure(cfg);sound.play(0);return sound;
 }
 static void splitLevel()throws Exception{
  reset();
  MusicEngineTrack engine=new MusicEngineTrack(new MicomAudioManager(new Context()));
  check(engine.ready(1000),"media session opened");
  float[] direct=new float[256];direct[0]=1;direct[1]=-.5f;direct[2]=.25f;
  engine.put(direct,1,1);
  short[] samples=AudioTrack.media.samples;
  int at=0;while(at<samples.length&&samples[at]==0)at++;
  check(at+2<samples.length&&samples[at]==32000&&samples[at+1]==-16000&&samples[at+2]==8000,
        "split preserves full PCM scale, sign and level");
  check(engine.ready(1023),"media session still available");
  engine.put(direct,.5,.5);
  check(AudioTrack.media.samples[at+256]==16000,"prompt ducking still applies once");
  engine.close();music();cases++;
 }
 static void splitBank()throws Exception{
  for(int tile=0;tile<SoundSettings.ENGINES.length;tile++){
   reset();EngineSound sound=split(new Telemetry(),tile);
   AudioTrack rear=track();block(rear);next(rear,25);
   short[] pipe=next(rear,25);AudioTrack av=AudioTrack.media;
   check(av!=null&&av.session==13&&av.looping&&audible(av.samples),"engine on Bluetooth session "+tile);
   check(audible(pipe)&&MicomAudioManager.state.position==4&&rear.stream==5,"rear exhaust "+tile);
   check(!sound.canMix()&&!sound.splitFallback,"split ready "+tile);
   check(MicomAudioManager.starts.size()==1&&MicomAudioManager.starts.get(0)==0x44,"only the owned rear route is opened");
   closed(sound,rear);check(av.stopped&&av.released&&MicomAudioManager.ends.size()==1,"release both paths");
  }
 }
 static void sourceSwitch()throws Exception{
  reset();Telemetry data=new Telemetry();data.fresh=false;
  EngineSound sound=split(data,5);AudioTrack rear=track();block(rear);next(rear,25);
  check(AudioTrack.media==null,"no media track without playback");
  RevPreview.held=true;next(rear,25);next(rear,25);
  AudioTrack bt=AudioTrack.media;check(audible(bt.samples),"split preview");
  for(int i=0;i<130;i++)next(rear,23);
  int count=0;for(short sample:bt.samples)if(sample!=0)count++;
  check(count>0&&count<=1280,"ring wraps without replaying stale samples");
  MicomAudioManager.mode=9;next(rear,300);
  AudioTrack usb=AudioTrack.media;
  check(bt.released&&usb!=bt&&usb.session==11&&audible(usb.samples),"BT to USB without selecting a source");
  MicomAudioManager.mode=1;
  check(audible(next(rear,300))&&usb.released&&sound.splitFallback,"radio keeps combined rear sound");
  MicomAudioManager.mode=14;next(rear,300);AudioTrack resume=AudioTrack.media;
  check(!sound.splitFallback&&audible(resume.samples)&&resume.session==13,"resume split");
  RevPreview.held=false;next(rear,25);
  check(resume.released,"silence releases the media track");
  closed(sound,rear);
  check(MicomAudioManager.starts.size()==1&&MicomAudioManager.ends.size()==1,"no music route start or close");
 }
 static void splitFailure()throws Exception{
  for(int fault=0;fault<4;fault++){
   reset();AudioTrack.badSession=fault==0;AudioTrack.stalled=fault==1;
   AudioTrack.denyLoop=fault==2;AudioTrack.failWrite=fault==3;
   EngineSound sound=split(new Telemetry(),0);AudioTrack rear=track();block(rear);
   next(rear,25);next(rear,25);next(rear,800);
   check(audible(next(rear,300))&&sound.splitFallback,"failed media track keeps combined rear "+fault);
   check(AudioTrack.media.released&&AudioTrack.tracks.size()==2,"no stream fallback or retry loop "+fault);
   closed(sound,rear);
  }
  reset();MicomAudioManager.ignorePosition=true;EngineSound sound=split(new Telemetry(),0);
  stopped(sound);check(AudioTrack.media==null,"no music track when rear unavailable");
 }
 static void stemIsolation(){
  EngineSynth turbo=new EngineSynth(),dry=new EngineSynth();
  turbo.use(EngineSynth.voice(0,0));dry.use(EngineSynth.voice(0,0));
  dry.turboVol=0;turbo.turboVol=1;
  float[] pipe=new float[256],motor=new float[256],otherPipe=new float[256],otherMotor=new float[256];
  for(int i=0;i<40;i++){
   turbo.set(3200,.8,1);dry.set(3200,.8,1);
   turbo.render(pipe,0,256,1,motor);dry.render(otherPipe,0,256,1,otherMotor);
   check(java.util.Arrays.equals(pipe,otherPipe),"turbo does not leak into the pipe");
  }
  check(!java.util.Arrays.equals(motor,otherMotor),"turbo remains in direct engine");
  turbo.engineVol=0;
  turbo.render(pipe,0,256,1,motor);
  for(float x:pipe)check(x==0,"induction only never goes to the pipe");
  cases++;
 }
 static void preview()throws Exception{
  reset();Telemetry data=new Telemetry();data.fresh=false;data.speed=0;RevPreview.held=true;
  EngineSound sound=new EngineSound(new Context(),data);sound.play(0);AudioTrack t=track();block(t);
  check(audible(next(t,50))&&RevPreview.held,"preview without live speed or rpm");
  data.fresh=true;data.speed=60;
  check(audible(next(t,50))&&RevPreview.held,"motion leaves the preview running");
  data.reverse=true;
  check(audible(next(t,50))&&RevPreview.held,"preview is independent of the vehicle data");
  RevPreview.held=false;
  closed(sound,t);
 }
 public static void main(String[] args)throws Exception{
  try{
   defaultRoute();foreignNavigation();refused(true);refused(false);idleAndReverse();optionalYield();
   navigationAlongside();configurationFailures();changedDuringStart();lostIdentity();bufferCompatibility();engineBank();preview();shiftMix();speakerChange();speakerFailures();splitLevel();splitBank();sourceSwitch();splitFailure();stemIsolation();
  }catch(Throwable failure){failure.printStackTrace();System.exit(1);}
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
                                    for name in ('EngineSound', 'MusicEngineTrack', 'ShiftGuide', 'VehicleProfile', 'RpmProjection', 'EngineSynth', 'SoundSettings', 'SourceTone', 'RevPreview', 'ExhaustEngine', 'LoopEngine', 'EngineSamplePack', 'SoundYield', 'EngineAudioRoute')]
            result = subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(root), *map(str, sources)], capture_output=True, text=True)
            self.assertEqual(result.returncode, 0, result.stderr)
            result = subprocess.run([java, '-cp', str(root), 'com.veloster.vehicle.EngineSoundRuntime'],
                                    cwd=ROOT, capture_output=True, text=True, timeout=20)
            self.assertEqual(result.returncode, 0, result.stdout + result.stderr)
            self.assertIn('PASS 61 engine audio lifecycle cases', result.stdout)


if __name__ == '__main__':
    unittest.main()
