"""Cassette refresh with the production receiver, a fake OEM context and a controllable clock."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

VEHICLE = Path(__file__).resolve().parents[1] / 'shared/src/com/veloster/vehicle'
STUBS = {
    'android/os/SystemClock.java': 'package android.os; public class SystemClock {public static long elapsedRealtime(){return 100;}}',
    'android/os/Looper.java': 'package android.os; public class Looper {public static Looper getMainLooper(){return null;}}',
    'android/os/Handler.java': '''package android.os;
public class Handler {
 public static Runnable pending;
 public Handler(Looper l){}
 public void removeCallbacks(Runnable r){if(r==pending)pending=null;}
 public boolean postDelayed(Runnable r,long ms){assert pending==null && ms==1500;pending=r;return true;}
 public static void fire(){Runnable r=pending;pending=null;r.run();}
}''',
    'android/util/Log.java': '''package android.util;
public class Log {public static int i(String t,String s){return 0;}
 public static int e(String t,String s,Throwable e){throw new AssertionError(s,e);}}''',
    'android/content/Intent.java': '''package android.content;
public class Intent {
 public static final int FLAG_RECEIVER_REGISTERED_ONLY=0x40000000;
 public String action,pkg;public int flags;
 java.util.Map<String,Object> data=new java.util.HashMap<String,Object>();
 public Intent(String a){action=a;}
 public String getAction(){return action;}
 public Intent setPackage(String name){pkg=name;return this;}
 public Intent addFlags(int n){flags|=n;return this;}
 public Intent put(String k,Object v){data.put(k,v);return this;}
 public boolean hasExtra(String k){return data.containsKey(k);}
 public String getStringExtra(String k){return (String)data.get(k);}
 public byte[] getByteArrayExtra(String k){return (byte[])data.get(k);}
 public int getIntExtra(String k,int d){return hasExtra(k)?(Integer)data.get(k):d;}
 public long getLongExtra(String k,long d){return hasExtra(k)?(Long)data.get(k):d;}
 public boolean getBooleanExtra(String k,boolean d){return hasExtra(k)?(Boolean)data.get(k):d;}
}''',
    'android/content/IntentFilter.java': '''package android.content;
public class IntentFilter {public void addAction(String a){}}''',
    'android/content/BroadcastReceiver.java': '''package android.content;
public abstract class BroadcastReceiver {public boolean sticky;
 public boolean isInitialStickyBroadcast(){return sticky;}
 public abstract void onReceive(Context c,Intent i);}''',
    'android/content/Context.java': '''package android.content;
public class Context {
 public int mode=54,requests;public Intent initial;public String target;public boolean denied;
 public BroadcastReceiver receiver;
 public Intent registerReceiver(BroadcastReceiver r,IntentFilter f){assert receiver==null;receiver=r;return initial;}
 public void unregisterReceiver(BroadcastReceiver r){assert r==receiver;receiver=null;}
 public void sendBroadcast(Intent i){
  assert receiver!=null && "com.hkmc.request.widgetupdate".equals(i.action);
  assert i.flags==Intent.FLAG_RECEIVER_REGISTERED_ONLY && i.data.isEmpty();
  if(denied)throw new SecurityException();
  target=i.pkg;requests++;
 }
}''',
    'com/hkmc/mode/ModeManager.java': '''package com.hkmc.mode;
public class ModeManager {
 private int mode;
 public ModeManager(android.content.Context c){mode=c.mode;}
 public int getCurrentMode(){if(mode<0)throw new IllegalStateException();return mode;}
}''',
}

HARNESS = '''package com.veloster.vehicle;
import android.content.*;
import android.os.Handler;
public class MediaReceiverHarness {
 static Intent mode(int n){return new Intent("com.hkmc.intent.action.MODE_CHANGED").put("com.hkmc.mode.EXTRA_MODE_TYPE",n);}
 static Intent track(int n,String title){return new Intent(MediaState.ACTIONS[n]).put("filename",title);}
 public static void main(String[] args){
  Context c=new Context();MediaState s=new MediaState();MediaReceiver r=new MediaReceiver(s);
  c.initial=track(1,"Already playing").put("artist","Band");
  r.start(c);r.start(c);
  assert c.requests==0 && "Already playing".equals(s.snapshot(100).title);
  r.cassetteVisible(true);r.cassetteVisible(true);r.onReceive(c,mode(54));
  assert c.requests==1 && "com.daudio.av.app.btaudio.ui".equals(c.target);
  r.sticky=true;r.onReceive(c,track(1,"Initial"));r.onReceive(c,mode(49));r.sticky=false;
  r.onReceive(c,track(0,"Other player"));
  r.onReceive(c,new Intent(MediaState.ACTIONS[1]).put("audio_current_time",1000L));
  assert Handler.pending!=null && "Initial".equals(s.snapshot(100).title);
  r.onReceive(c,track(1,"Paused").put("playing_state",false).put("audio_current_time",83000L).put("audio_total_time",264000L));
  r.onReceive(c,new Intent(MediaState.ACTIONS[1]).put("artwork_raw_image",new byte[]{1,2}));
  MediaState.Snapshot t=s.snapshot(100);
  assert Handler.pending==null && t.playState==0 && t.positionMs==83000 && t.durationMs==264000 && t.artworkBytes.length==2;
  int[] modes={49,52,115,116};
  String[] pkgs={"com.daudio.av.app.usbmusic","com.daudio.av.app.ipodmusic","com.daudio.app.dipo","com.google.android.projection.sink"};
  for(int i=0;i<modes.length;i++){
   r.onReceive(c,mode(modes[i]));assert pkgs[i].equals(c.target) && c.requests==i+2;
   assert s.snapshot(100).title.isEmpty() && Handler.pending!=null;
  }
  r.onReceive(c,mode(1));assert Handler.pending==null && c.requests==5;
  r.onReceive(c,mode(54));Handler.fire();assert c.requests==7 && Handler.pending==null;
  r.cassetteVisible(false);r.cassetteVisible(true);assert c.requests==8;
  r.cassetteVisible(false);assert Handler.pending==null && c.receiver==r;
  r.onReceive(c,mode(49));assert c.requests==8;
  r.ampVisible(true);
  r.onReceive(c,mode(52));r.onReceive(c,track(2,"Playing"));
  r.onReceive(c,track(2,"Candidate").put("color",true));
  assert "Playing".equals(s.snapshot(100).title)&&"Candidate".equals(r.preview("iPod",100));
  assert r.preview("USB",100).isEmpty()&&r.preview("iPod",5200).isEmpty();
  r.onReceive(c,track(2,"Candidate").put("color",false));
  assert "Candidate".equals(s.snapshot(100).title)&&r.preview("iPod",100).isEmpty();
  r.ampVisible(false);r.onReceive(c,mode(49));
  c.denied=true;r.cassetteVisible(true);assert Handler.pending==null;
  r.onReceive(c,track(0,"Still listening"));assert "Still listening".equals(s.snapshot(100).title);
  r.stop();assert c.receiver==null;

  c=new Context();c.mode=-1;s=new MediaState();r=new MediaReceiver(s);r.start(c);r.cassetteVisible(true);
  assert c.requests==1 && c.target==null;
  r.onReceive(c,track(1,"Before mode"));assert Handler.pending==null;
  r.onReceive(c,mode(54));assert "Before mode".equals(s.snapshot(100).title);
  r.stop();assert Handler.pending==null;
  r.start(c);r.cassetteVisible(true);
  assert c.target==null; // A failed mode lookup after a pause must not pin the old player.
  r.onReceive(c,track(4,"Switched").put("start_time",500L).put("end_time",120000L));
  assert "Switched".equals(s.snapshot(100).title) && s.snapshot(100).durationMs==120000;
  r.stop();assert Handler.pending==null;
 }
}'''


class MediaReceiverTests(unittest.TestCase):
    def test_cassette_refresh(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory() as tmp:
            files = [VEHICLE / 'MediaReceiver.java', VEHICLE / 'MediaState.java']
            for name, text in {**STUBS, 'MediaReceiverHarness.java': HARNESS}.items():
                path = Path(tmp) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(text, encoding='utf-8')
                files.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-source', '7', '-target', '7', '-nowarn',
                            '-d', tmp, *map(str, files)], check=True)
            subprocess.run([java, '-ea', '-cp', tmp, 'com.veloster.vehicle.MediaReceiverHarness'],
                           check=True, timeout=20)
