"""Exercise real asynchronous artwork requests with an in-memory OEM content provider."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

VEHICLE = Path(__file__).resolve().parents[1] / 'shared/src/com/veloster/vehicle'

STUBS = {
    'android/graphics/Bitmap.java': '''package android.graphics;
public class Bitmap {public final int id; Bitmap(int id){this.id=id;}}''',
    'android/graphics/BitmapFactory.java': '''package android.graphics;
public class BitmapFactory {
 public static int decoded;
 public static class Options {public boolean inJustDecodeBounds;public int outWidth,outHeight,inSampleSize;}
 public static Bitmap decodeByteArray(byte[] bytes,int off,int n,Options o){
  if(o.inJustDecodeBounds){o.outWidth=o.outHeight=bytes[0]==0?0:1024;return null;}
  assert o.inSampleSize==2;decoded++;return new Bitmap(bytes[0]);
 }
}''',
    'android/net/Uri.java': '''package android.net;
public class Uri {
 String scheme;
 public static Uri parse(String name){Uri u=new Uri();int i=name.indexOf(':');u.scheme=i<0?null:name.substring(0,i);return u;}
 public static Uri fromFile(java.io.File file){return parse("file:///test");}
 public String getScheme(){return scheme;}
}''',
    'android/media/MediaMetadataRetriever.java': '''package android.media;
public class MediaMetadataRetriever {
 public static int embedded,released;
 public void setDataSource(String path){}
 public void setDataSource(android.content.Context c,android.net.Uri u){}
 public byte[] getEmbeddedPicture(){embedded++;return new byte[]{7};}
 public void release(){released++;}
}''',
    'android/content/Context.java': '''package android.content;
import java.util.concurrent.*;
public class Context {
 private final Context app;
 public Context(){app=this;}
 public Context(Context app){this.app=app;}
 public Context getApplicationContext(){return app;}
 public final CountDownLatch reading=new CountDownLatch(1),proceed=new CountDownLatch(1);
 public int reads;
 public Context getContentResolver(){return this;}
 public java.io.InputStream openInputStream(android.net.Uri u)throws Exception{
  int n=++reads;
  if(n==1){reading.countDown();assert proceed.await(5,TimeUnit.SECONDS);}
  return new java.io.ByteArrayInputStream(new byte[]{(byte)(n==3?0:n)});
 }
}''',
    'android/view/View.java': '''package android.view;
import java.util.concurrent.*;
public class View {
 public int invalidations;
 public final BlockingQueue<Runnable> queue=new LinkedBlockingQueue<Runnable>();
 public void invalidate(){invalidations++;}
 public boolean post(Runnable work){return queue.offer(work);}
 public Runnable next()throws Exception{Runnable work=queue.poll(5,TimeUnit.SECONDS);assert work!=null;return work;}
}''',
    'android/util/Log.java': '''package android.util;
public class Log {public static int i(String t,String s){throw new AssertionError(s);}}''',
}

HARNESS = '''package com.veloster.vehicle;
import android.content.Context;
import android.graphics.BitmapFactory;
import android.media.MediaMetadataRetriever;
import android.view.View;
import java.lang.ref.WeakReference;
import java.lang.reflect.Field;
import java.util.concurrent.TimeUnit;
public class ArtworkHarness {
 public static void main(String[] args)throws Exception{
  Context c=new Context(),screen=new Context(c);View v=new View();MediaState media=new MediaState();
  ArtworkLoader art=new ArtworkLoader(screen,v);
  Field context=ArtworkLoader.class.getDeclaredField("context");context.setAccessible(true);
  Field view=ArtworkLoader.class.getDeclaredField("view");view.setAccessible(true);
  WeakReference<?> owner=(WeakReference<?>)view.get(art);
  assert context.get(art)==c && owner.get()==v;
  media.mode(0x31);
  java.lang.reflect.Field running=ArtworkLoader.class.getDeclaredField("running");running.setAccessible(true);
  synchronized(art){
   art.request(null);art.request(media.snapshot(1));
   assert !running.getBoolean(art);  // worker could not exit while we hold the monitor
  }
  media.artwork(0,true,"content://local/cover",null,false);
  MediaState.Snapshot same=media.snapshot(2);
  art.request(same);
  assert c.reading.await(5,TimeUnit.SECONDS)&&art.loading();
  art.request(null);art.request(same);art.close();
  // The worker is still blocked. It can keep the loader alive but must not own the screen.
  assert screen.reads==0 && context.get(art)==c;
  for(Field f:ArtworkLoader.class.getDeclaredFields())assert !View.class.isAssignableFrom(f.getType());
  art.request(same);art.open();art.request(same);
  // The previous worker must discard its image even though the revision number is the same.
  c.proceed.countDown();v.next().run();
  assert !art.loading() && art.bitmap().id==2 && c.reads==2 && BitmapFactory.decoded==1 && v.invalidations==1;
  art.open();art.request(same);
  assert art.bitmap().id==2;
  media.artwork(0,true,"/media/usb.mp3",null,false);
  art.request(media.snapshot(3));Runnable old=v.next();
  assert art.bitmap().id==7 && MediaMetadataRetriever.embedded==1 && MediaMetadataRetriever.released==1;
  media.artwork(0,false,null,null,true);
  art.request(media.snapshot(4));old.run();
  assert art.bitmap()==null && v.invalidations==1;
  media.artwork(0,false,null,new byte[]{9},false);
  art.request(media.snapshot(5));v.next().run();
  assert art.bitmap().id==9 && v.invalidations==2;
  art.request(null);assert art.bitmap()==null;
  art.request(media.snapshot(6));v.next().run();
  assert art.bitmap().id==9 && v.invalidations==3;
  art.close();assert art.bitmap()==null;
  media.artwork(0,true,"https://invalid.invalid",null,false);
  art.open();art.request(media.snapshot(7));v.next().run();
  assert !art.loading() && art.bitmap()==null && c.reads==3 && MediaMetadataRetriever.embedded==1;
  // Simulate losing the page between post and dispatch without depending on GC timing.
  media.artwork(0,false,null,new byte[]{8},false);
  art.request(media.snapshot(8));Runnable queued=v.next();
  for(Field f:queued.getClass().getDeclaredFields())assert !View.class.isAssignableFrom(f.getType());
  int before=v.invalidations;
  owner.clear();queued.run();
  assert v.invalidations==before;
 }
}'''


class ArtworkTests(unittest.TestCase):
    def test_empty_stale_and_resumed_requests(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory() as tmp:
            files = [VEHICLE / 'MediaState.java', VEHICLE / 'ArtworkLoader.java']
            for name, text in {**STUBS, 'ArtworkHarness.java': HARNESS}.items():
                path = Path(tmp) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(text, encoding='utf-8')
                files.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-source', '7', '-target', '7', '-nowarn',
                            '-d', tmp, *map(str, files)], check=True)
            subprocess.run([java, '-ea', '-cp', tmp, 'com.veloster.vehicle.ArtworkHarness'],
                           check=True, timeout=20)
