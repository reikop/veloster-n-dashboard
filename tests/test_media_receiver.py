"""Cassette refresh and N-Amp iPod binding with a fake OEM context and a controllable clock."""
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
 public Intent setClassName(String pkg,String name){return this;}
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
    'android/os/IBinder.java': '''package android.os; public class IBinder {
 public String getInterfaceDescriptor(){return "com.broadcom.bt.avrcp.IBluetoothAvrcpController";}
}''',
    'com/broadcom/bt/avrcp/IBluetoothAvrcpController.java': '''package com.broadcom.bt.avrcp;
public class IBluetoothAvrcpController {
 public static boolean skip;
 public static class Stub {
  public static IBluetoothAvrcpController asInterface(android.os.IBinder service){return new IBluetoothAvrcpController();}
 }
 private int titles;
 public String getBTAudioMetaData(int key){
  if(key==1)return "Group";
  if(key==2)return ++titles>1&&skip?"Next":"Track";
  if(key==3)return "Album";
  throw new AssertionError();
 }
}''',
    'android/content/ComponentName.java': 'package android.content; public class ComponentName {}',
    'android/content/ServiceConnection.java': '''package android.content;
public interface ServiceConnection {
 void onServiceConnected(ComponentName name,android.os.IBinder binder);
 void onServiceDisconnected(ComponentName name);
}''',
    'com/tcc/iap2/Iap2DbHandler.java': 'package com.tcc.iap2; public class Iap2DbHandler { public Iap2DbHandler(int id){assert id==0;} }',
    'com/tcc/iap2/IIap2Service.java': '''package com.tcc.iap2;
import com.veloster.vehicle.AmpTest;
import com.veloster.vehicle.AmpTest.Node;
public class IIap2Service {
 public static int reads,batches,tracks;
 public static boolean reorder;
 public static class Stub {
  public static IIap2Service asInterface(android.os.IBinder binder){return new IIap2Service();}
 }
 public long[] Iap2SvcGetIdListPlayBack(){
  reads++;
  long[] ids=new long[tracks];
  for(int i=0;i<tracks;i++)ids[i]=i+1;
  if(reorder&&reads%2==0)ids[0]=900;
  return ids;
 }
 public boolean Iap2SvcDbInitHandler(Iap2DbHandler handler,int id){return id==0;}
 public Node Iap2SvcPlayBackListGetName(Iap2DbHandler h,int start,int n){
  batches++;
  assert n>0&&n<=64&&start+n<=tracks;
  Node[] groups=new Node[n];
  for(int i=0;i<n;i++){
   int id=start+n-i;
   groups[i]=new Node(3,AmpTest.row(id,"Song "+id));
  }
  return new Node(0,groups);
 }
}''',
    'android/net/Uri.java': '''package android.net;
public class Uri { public static Uri parse(String s){assert s.equals("content://media/external_udisk/audio/media");return new Uri();} }''',
    'android/database/Cursor.java': '''package android.database;
public class Cursor {
 public boolean closed;private int at=-1;
 public int getCount(){return 300;}
 public boolean moveToNext(){return ++at<300;}
 public String getString(int n){assert n==0;return "USB "+at;}
 public void close(){closed=true;}
}''',
    'android/content/ContentResolver.java': '''package android.content;
public class ContentResolver {
 public android.database.Cursor cursor;
 public android.database.Cursor query(android.net.Uri u,String[] columns,String filter,String[] args,String order){
  assert columns.length==1&&columns[0].equals("title");
  assert filter.equals("is_music=1")&&order.startsWith("title COLLATE NOCASE");
  return cursor=new android.database.Cursor();
 }
}''',
    'android/content/Context.java': '''package android.content;
public class Context {
 public final ContentResolver resolver=new ContentResolver();
 public ContentResolver getContentResolver(){return resolver;}
 public String bindResult;public ServiceConnection registered;public int unbinds;
 public boolean bindService(Intent i,ServiceConnection c,int flags){
  if("early denial".equals(bindResult))throw new SecurityException();
  registered=c; // Android can register the callback before it reports failure.
  if("denied".equals(bindResult))throw new SecurityException();
  if("unavailable".equals(bindResult))return false;
  c.onServiceConnected(null,new android.os.IBinder(){});return true;
 }
 public void unbindService(ServiceConnection c){
  unbinds++;
  if(registered==null)throw new IllegalArgumentException();
  assert registered==c;registered=null;
 }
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
 static void checkIpodBindings()throws Exception{
  // Invoke the worker operation synchronously so every check runs after its finally block.
  java.lang.reflect.Method read=IpodQueueReader.class.getDeclaredMethod("read",Context.class,String.class,AmpQueue.class);
  read.setAccessible(true);
  for(String outcome:new String[]{"unavailable","denied","early denial","connected"}){
   Context c=new Context();c.bindResult=outcome;
   boolean denied="denied".equals(outcome)||"early denial".equals(outcome);
   try{read.invoke(null,c,"Track",null);assert !denied;}
   catch(java.lang.reflect.InvocationTargetException e){assert denied&&e.getCause() instanceof SecurityException:e;}
   assert c.unbinds==1&&c.registered==null:outcome;
  }
  assert com.tcc.iap2.IIap2Service.reads==1;
  Context c=new Context();c.bindResult="connected";
  com.tcc.iap2.IIap2Service.tracks=521;
  AmpQueue q=IpodQueueReader.read(c,"Song 500",null);
  assert q.current==499&&q.titles.length==521&&q.titles[520].equals("Song 521");
  assert com.tcc.iap2.IIap2Service.batches==9;
  AmpQueue reused=IpodQueueReader.read(c,"Song 501",q);
  assert reused.current==500&&reused.titles==q.titles&&com.tcc.iap2.IIap2Service.batches==9;
  com.tcc.iap2.IIap2Service.reorder=true;
  assert IpodQueueReader.read(c,"Song 500",null)==null;
  assert c.unbinds==3;
  AmpQueue usb=AmpLibrary.index(c,"USB 270");
  assert usb.ids==null&&usb.titles.length==300&&usb.current==270&&c.resolver.cursor.closed;
  MediaState media=new MediaState();media.mode(0x31);
  AmpLibrary library=new AmpLibrary();
  MediaState.Snapshot song=media.snapshot(100);
  assert library.update(c,song,100)==null;
  for(int i=0;i<100&&library.update(c,song,100)==null;i++)Thread.sleep(5);
  assert library.update(c,song,100).titles.length==300;
  media.mode(0x36);
  assert library.update(c,media.snapshot(200),200)==null;
  library.clear();
 }
 public static void main(String[] args)throws Exception{
  checkIpodBindings();
  Context player=new Context();
  assert BluetoothAlbum.read(player,"Track","Group").equals("Album");
  assert BluetoothAlbum.read(player,"Track","Wrong")==null;
  com.broadcom.bt.avrcp.IBluetoothAvrcpController.skip=true;
  assert BluetoothAlbum.read(player,"Track","Group")==null;
  com.broadcom.bt.avrcp.IBluetoothAvrcpController.skip=false;
  player.bindResult="unavailable";
  assert BluetoothAlbum.read(player,"Track","Group")==null;
  assert player.registered==null&&player.unbinds==4;
  player.bindResult=null;
  BluetoothAlbum lookup=new BluetoothAlbum();
  MediaState bt=new MediaState();bt.mode(54);
  bt.update(1,true,"Track",true,"Group",true,0,true,100000,false,10);
  lookup.update(player,bt,bt.snapshot(10));
  for(int i=0;i<100&&bt.snapshot(10).album.isEmpty();i++)Thread.sleep(5);
  assert bt.snapshot(10).album.equals("Album");
  lookup.clear();
  bt.update(1,true,"New",true,"Group",true,0,true,100000,false,20);
  bt.bluetoothAlbum("Track","Group","Old");
  assert bt.snapshot(20).album.isEmpty();
  bt.album(1,"Widget");
  bt.bluetoothAlbum("New","Group","Old");
  assert bt.snapshot(20).album.equals("Widget");
  Context boot=new Context();MediaState startup=new MediaState();MediaReceiver receiver=new MediaReceiver(startup);
  receiver.start(boot);
  assert boot.requests==1&&boot.target.equals("com.daudio.av.app.btaudio.ui");
  receiver.onReceive(boot,track(1,"Start").put("album","First Album"));
  receiver.onReceive(boot,track(1,"Start").put("artist","Band"));
  assert startup.snapshot(100).album.equals("First Album");
  receiver.onReceive(boot,track(1,"Second"));
  assert startup.snapshot(100).album.isEmpty();
  receiver.onReceive(boot,new Intent(MediaState.ACTIONS[1]).put("album_name","Second Album"));
  assert startup.snapshot(100).album.equals("Second Album");
  MediaState.Snapshot early=startup.snapshot(100);
  assert early.recent.length==2&&early.recent[0].line.equals("Band - Start");
  receiver.onReceive(boot,mode(52));receiver.onReceive(boot,track(2,"Apple"));
  assert startup.snapshot(100).recent.length==1;
  receiver.onReceive(boot,mode(54));receiver.onReceive(boot,track(1,"Second"));
  assert startup.snapshot(100).recent.length==2;
  for(int n=0;n<150;n++)receiver.onReceive(boot,track(1,"Track "+n));
  assert startup.snapshot(100).recent.length==100&&startup.snapshot(100).recent[0].title.equals("Track 50");
  assert early.recent.length==2&&early.recent[0].line.equals("Band - Start");
  receiver.stop();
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
  r.onReceive(c,mode(49));assert c.requests==9&&Handler.pending==null;
  r.onReceive(c,track(0,"Before N-Amp"));
  r.onReceive(c,track(0,"Wheel").put("color",true));
  assert s.snapshot(100).recent.length==1&&s.snapshot(100).title.equals("Before N-Amp");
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
            files = [VEHICLE / name for name in ('BluetoothAlbum.java', 'MediaReceiver.java', 'MediaState.java', 'IpodQueueReader.java', 'AmpQueue.java', 'AmpLibrary.java', 'PlaybackSession.java', 'AmpSpectrum.java')]
            files.append(Path(__file__).with_name('AmpTest.java'))
            for name, text in {**STUBS, 'MediaReceiverHarness.java': HARNESS}.items():
                path = Path(tmp) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(text, encoding='utf-8')
                files.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-source', '7', '-target', '7', '-nowarn',
                            '-d', tmp, *map(str, files)], check=True)
            subprocess.run([java, '-ea', '-cp', tmp, 'com.veloster.vehicle.MediaReceiverHarness'],
                           check=True, timeout=20)
