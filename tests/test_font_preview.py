"""Run the font picker with the packaged PNGs, synthetic installed fonts and a controllable UI queue."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
VEHICLE = ROOT / 'shared/src/com/veloster/vehicle'
STUBS = {
    'android/content/Context.java': '''package android.content;
public class Context {
 public Context getApplicationContext(){return this;}
 public SharedPreferences getSharedPreferences(String name,int mode){return null;}
 public Context getAssets(){return this;}
 public static boolean missing,corrupt;
 public static int attempts,streams;
 public static String last;
 public java.io.InputStream open(String path)throws java.io.IOException{
  assert path.startsWith("font-previews/")&&path.endsWith(".png"):path;
  last=path;attempts++;
  if(missing)throw new java.io.IOException("missing");
  java.io.InputStream in=corrupt?new java.io.ByteArrayInputStream(new byte[]{1,2}):
     new java.io.FileInputStream(new java.io.File(System.getProperty("assets"),path));
  streams++;
  return new java.io.FilterInputStream(in){
   public void close()throws java.io.IOException{super.close();streams--;}
  };
 }
}''',
    'android/content/SharedPreferences.java': 'package android.content; public interface SharedPreferences {}',
    'android/graphics/Bitmap.java': '''package android.graphics;
public class Bitmap {
 public static int decoded;
 public final boolean mask;
 public boolean recycled;
 Bitmap(boolean mask){this.mask=mask;if(!mask)decoded++;}
 public Bitmap extractAlpha(){assert !mask&&!recycled;return new Bitmap(true);}
 public void recycle(){assert !recycled;recycled=true;if(!mask)decoded--;}
}''',
    'android/graphics/BitmapFactory.java': '''package android.graphics;
public class BitmapFactory {
 public static Bitmap decodeStream(java.io.InputStream in){
  try{
   java.awt.image.BufferedImage image=javax.imageio.ImageIO.read(in);
   if(image==null)return null;
   assert image.getWidth()==288&&image.getHeight()==184&&image.getColorModel().hasAlpha();
   return new Bitmap(false);
  }catch(java.io.IOException e){return null;}
 }
}''',
    'android/graphics/Typeface.java': '''package android.graphics;
public class Typeface {
 public static boolean fail;public static int reads;
 public static Typeface createFromFile(String path){
  reads++;if(fail)throw new RuntimeException("unreadable");return new Typeface();
 }
}''',
    'android/os/StatFs.java': '''package android.os; public class StatFs {
 public StatFs(String ignored){} public int getAvailableBlocks(){return 1;} public int getBlockSize(){return 4096;}
}''',
    'android/util/Log.java': '''package android.util; public class Log {
 public static int i(String t,String s){return 0;} public static int w(String t,String s){return 0;}
 public static int w(String t,String s,Throwable x){throw new AssertionError(x);}
}''',
}

HARNESS = '''package com.veloster.vehicle;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Typeface;
import com.veloster.i18n.UiText;
import java.nio.file.*;
import java.util.concurrent.*;
class SettingsPanel {
 static final int FONT_ROWS=12;
 static class State {FontManager.Snapshot fonts;int fontPick=-1,fontTop,fontFilter;boolean fontBusy;}
}
class Toast {
 static final int LENGTH_SHORT=0;
 static Toast makeText(Object a,String text,int time){throw new AssertionError(text);}
 void show(){}
}
public class PreviewHarness {
 final SettingsPanel.State settingsState=new SettingsPanel.State();
 final BlockingQueue<Runnable> queue=new LinkedBlockingQueue<Runnable>();
 class Activity extends android.content.Context {void runOnUiThread(Runnable r){queue.add(r);}}
 final Activity activity=new Activity();
 void invalidate(){}
 // PICKER
 void dispatch()throws Exception{
  Runnable r=queue.poll(5,TimeUnit.SECONDS);
  assert r!=null:"missing completion";
  assert Bitmap.decoded==0&&Context.streams==0:"decoder resources retained";
  r.run();
 }
 void pick(int i){settingsState.fontPick=i;fontLoadPicked();}
 void check()throws Exception{
  Files.createDirectory(Paths.get("fonts"));
  String[] names={"Mobis-Regular","Test-Regular","Test-Bold"};
  for(String n:names){
   boolean bold=n.endsWith("Bold");
   Files.write(Paths.get("fonts",n+".ttf"),SystemFontsTest.font(0x00010000,
     SystemFontsTest.name(n.split("-")[0],bold?"Bold":"Regular",null,null),
     SystemFontsTest.os2(bold?700:400,false),SystemFontsTest.cmap4(true),false));
  }
  fontFirstScan();releaseFontPreview();dispatch();
  FontManager.Snapshot s=settingsState.fonts;
  assert s.entries.size()==BundledFonts.FONTS.length+2;
  assert Typeface.reads==0&&Context.attempts==0&&!fontLoading:"scan opened a preview after close";
  FontManager.Entry factory=s.entries.get(0),app=s.entries.get(1),file=s.entries.get(s.entries.size()-1);
  fontFirstScan();dispatch();
  assert factory.regular!=null&&Typeface.reads==1;
  pick(1);pick(s.entries.size()-1);dispatch();
  assert app.image==null&&app.regular==null&&factory.regular==null:"stale result reached the list";
  dispatch();
  assert file.regular!=null&&file.bold!=null&&file.usable;
  String detail=file.detail;
  FontManager.Entry confirmed=file.copy();
  pick(1);releaseFontPreview();dispatch();
  assert app.image==null&&file.regular==null&&file.bold==null&&!fontLoading;
  assert confirmed.regular!=null:"a confirmed installed font must stay validated";
  Context.missing=true;
  fontFirstScan();dispatch();
  assert !fontLoading&&!app.needsLoad()&&app.image==null;
  int attempts=Context.attempts;
  for(int i=0;i<20;i++)fontLoadPicked();
  assert !fontLoading&&Context.attempts==attempts:"automatic retry loop";
  releaseFontPreview();Context.missing=false;Context.corrupt=true;
  fontFirstScan();dispatch();
  assert !fontLoading&&!app.needsLoad()&&app.image==null&&Context.attempts==attempts+1;
  Context.corrupt=false;
  Typeface.fail=true;
  pick(s.entries.size()-1);dispatch();
  assert !file.usable&&!file.needsLoad()&&file.regular==null;
  assert file.detail.equals(FontManager.detail(file.family,false));
  Typeface.fail=false;
  releaseFontPreview();fontFirstScan();dispatch();
  assert file.regular!=null&&file.usable&&file.detail.equals(detail);
  pick(1);releaseFontPreview();fontFirstScan();dispatch();
  assert app.image==null:"result of closed pane reached a new visit";
  dispatch();
  assert app.image!=null&&file.regular==null;
  int opens=Typeface.reads;
  for(int i=1;i<=BundledFonts.FONTS.length;i++){
   if(i>1){pick(i);dispatch();}
   FontManager.Entry picked=s.entries.get(i);
   assert Context.last.equals("font-previews/"+picked.bundled.regular+".png");
   assert !picked.needsLoad()&&picked.image.mask&&!picked.image.recycled;
   for(FontManager.Entry e:s.entries){
    assert e.regular==null&&e.bold==null;
    if(e!=picked)assert e.image==null:"previous image retained";
   }
  }
  assert opens==Typeface.reads:"bundled preview opened a font";
  releaseFontPreview();
  for(FontManager.Entry e:s.entries)assert e.regular==null&&e.bold==null&&e.image==null;
  assert queue.isEmpty()&&!fontLoading;
 }
 public static void main(String[] args)throws Exception{new PreviewHarness().check();}
}'''


class FontPreviewTests(unittest.TestCase):
    def test_selected_only_failure_close_and_reopen(self):
        java, javac = java_tools()
        dash = (VEHICLE / 'VehicleDash.java').read_text(encoding='utf-8')
        picker = dash[dash.index('    private FontManager fontManager;'):dash.index('    private void fontAction(')]
        # Only the scan and preview code. No boot state, installation or system access.
        manager = (VEHICLE / 'FontManager.java').read_text(encoding='utf-8').split('    // ---- boots:')[0]
        manager += '''private void rememberBoot(String s){} private boolean pending(){return false;}
            private static String text(File f){return "";} }'''
        fonts = (VEHICLE / 'SystemFonts.java').read_text(encoding='utf-8').replace('"/system/fonts"', '"fonts"')
        fixtures = (ROOT / 'tests/SystemFontsTest.java').read_text(encoding='utf-8').split('    static void rejects(')[0]
        sources = {**STUBS, 'FontManager.java': manager, 'SystemFonts.java': fonts,
                   'SystemFontsTest.java': 'package com.veloster.vehicle;\n' + fixtures + '}',
                   'PreviewHarness.java': HARNESS.replace('// PICKER', picker)}
        with tempfile.TemporaryDirectory() as tmp:
            files = [VEHICLE / 'FontFile.java', VEHICLE / 'BundledFonts.java', VEHICLE.parent / 'i18n/UiText.java']
            for name, source in sources.items():
                path = Path(tmp) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(source, encoding='utf-8')
                files.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-source', '7', '-target', '7', '-nowarn',
                            '-d', tmp, *map(str, files)], check=True)
            subprocess.run([java, '-ea', '-Djava.awt.headless=true', '-Dassets=' + str(ROOT / 'apps/dashboard/assets'),
                            '-cp', tmp, 'com.veloster.vehicle.PreviewHarness'],
                           check=True, timeout=20, cwd=tmp)
