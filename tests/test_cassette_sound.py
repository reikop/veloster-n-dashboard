"""Check the real cassette PCM loader, both paths and alert priority on the host."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
STUBS = {
    'android/content/Context.java': '''package android.content;
public class Context {
 public Context getApplicationContext(){return this;}
 public String getPackageName(){return "demo";}
 public Context getResources(){return this;}
 String file;
 public int getIdentifier(String name,String kind,String pkg){file=name;return 1;}
 public java.io.InputStream openRawResource(int id)throws Exception{
  return new java.io.FileInputStream("apps/dashboard/res/raw/"+file+".pcm");
 }
}''',
    'android/media/AudioFormat.java': 'package android.media;public class AudioFormat{public static final int CHANNEL_OUT_MONO=4,ENCODING_PCM_16BIT=2;}',
    'android/media/AudioTrack.java': '''package android.media;
import java.util.concurrent.*;
public class AudioTrack {
 public static final int MODE_STATIC=0,STATE_INITIALIZED=1;
 public static final BlockingQueue<short[]> played=new LinkedBlockingQueue<>();
 private short[] pcm;
 public AudioTrack(int s,int rate,int c,int f,int n,int m){}
 public int write(short[] a,int off,int len){pcm=a;return len;}
 public int getState(){return STATE_INITIALIZED;}
 public void setStereoVolume(float a,float b){}
 public void play(){played.add(pcm);}
 public void stop(){}
 public void release(){}
}''',
    'android/util/Log.java': '''package android.util;
public class Log {
 public static void w(String t,String m){throw new AssertionError(m);}
 public static void w(String t,String m,Exception e){throw new AssertionError(e);}
}''',
    'DoorSound.java': '''package com.veloster.vehicle;
import android.content.Context;
import android.media.AudioTrack;
import java.util.concurrent.TimeUnit;
class EngineSound {
 short[] effect;
 void mixTransport(short[] a,float g){effect=a;}
 void mixBeep(short[] a,float g){throw new AssertionError("unexpected override");}
 static Object startMicom(Context c,int n){return new Object();}
 static void endMicom(Object o,int n){}
}
class RecordedEngine {static final int RATE=11025;}
public class DoorSound {
 static void check(boolean ok){if(!ok)throw new AssertionError("cassette sound");}
 static int peak(short[] pcm){
  int best=0;
  for(int i=1;i<pcm.length;i++)if(Math.abs(pcm[i])>Math.abs(pcm[best]))best=i;
  check(Math.abs(pcm[best])>2000&&Math.abs(pcm[best])<16384);
  return best;
 }
 public static void main(String[] args)throws Exception{
  Context ctx=new Context();
  ShiftBeep.loadTransport(ctx);
  ShiftBeep b=new ShiftBeep(ctx);
  EngineSound engine=new EngineSound();
  int[] ids={ShiftBeep.EJECT,ShiftBeep.WITHDRAW,ShiftBeep.INSERT,ShiftBeep.SHUT,ShiftBeep.REVERSE};
  // Includes the navigation path's 60 ms lead. Tolerance is one 25 fps frame.
  int[] offsets={300,270,450,240,165};
  for(int i=0;i<ids.length;i++){
   b.playCassette(engine,ids[i],.7f);
   check(Math.abs(1000*peak(engine.effect)/11025-offsets[i])<40);
   engine.effect=null;
  }
  b.playCassette(null,ShiftBeep.REVERSE,0);
  b.playCassette(null,ShiftBeep.INSERT,0);
  check(AudioTrack.played.isEmpty());
  b.playCassette(null,ShiftBeep.INSERT,.7f);
  short[] seat=AudioTrack.played.poll(2,TimeUnit.SECONDS);
  check(seat!=null&&Math.abs(1000*peak(seat)/22050-offsets[2])<40);
  b.play(null,1,.7f);
  check(AudioTrack.played.poll(2,TimeUnit.SECONDS)==ShiftBeep.pcm(1));
 }
}'''
}


class CassetteSoundTest(unittest.TestCase):
    def test_exchange_samples_and_alarm(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory(prefix='vn-cassette-') as tmp:
            src = [ROOT / 'shared/src/com/veloster/vehicle/ShiftBeep.java']
            for name, body in STUBS.items():
                path = Path(tmp) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(body)
                src.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-d', tmp, *src], check=True)
            subprocess.run([java, '-cp', tmp, 'com.veloster.vehicle.DoorSound'],
                           cwd=ROOT, check=True, timeout=10)
