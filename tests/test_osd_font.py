"""Check lazy Galmuri selection on the real navigation banner drawing paths."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from graphics_test_support import GRAPHICS
from test_quick_entry_runtime import java_tools

VEHICLE = Path(__file__).resolve().parents[1] / 'shared/src/com/veloster/vehicle'
SOURCES = ('OsdArt', 'OsdSkin', 'Theme', 'DashboardPage', 'GuideArt', 'GuideLayout',
           'DriveModes', 'Fmt', 'NaviTurn', 'NaviLanes', 'NaviTrip', 'NaviSafety', 'RoadAhead')
STUBS = {
    'android/content/Context.java': '''package android.content;
public class Context {public android.content.res.AssetManager getAssets(){return new android.content.res.AssetManager();}}''',
    'android/content/res/AssetManager.java': 'package android.content.res;public class AssetManager {}',
    'com/veloster/vehicle/VehicleDash.java': 'package com.veloster.vehicle;class VehicleDash {static int shownPage(){return 0;}}',
    'com/veloster/vehicle/RetroCluster.java': 'package com.veloster.vehicle;class RetroCluster {static int style;}',
    'com/veloster/i18n/UiText.java': 'package com.veloster.i18n;public class UiText {public static String t(String key){return key;}}',
}
EXTRAS = {
    'Typeface': '''public static int loads;
 public static Typeface createFromAsset(android.content.res.AssetManager a,String name){
  assert a!=null && "pixel/Galmuri11-Bold.ttf".equals(name);
  loads++;if(Boolean.getBoolean("missing"))throw new RuntimeException();
  return new Typeface(true);
 }''',
    'Bitmap': '''public Bitmap extractAlpha(Paint p,int[] off){return this;}
 public static Bitmap createBitmap(int[] px,int w,int h,Config c){return new Bitmap(w,h);}''',
    'Rect': 'public int width(){return right-left;}public int height(){return bottom-top;}',
    'Canvas': 'public void drawRect(RectF r,Paint p){drawRect(r.left,r.top,r.right,r.bottom,p);}',
    'Paint': '''public void setMaskFilter(BlurMaskFilter b){}
 public void setShadowLayer(int a,int b,int c,int d){}public void clearShadowLayer(){}
 public Style getStyle(){return style;}public float getTextSize(){return size;}
 public int breakText(String s,boolean f,float n,float[] x){return s.length();}
 public static class FontMetrics {public float descent=2,ascent=-10;}
 public FontMetrics getFontMetrics(){return new FontMetrics();}''',
    'ColorMatrixColorFilter': 'public ColorMatrixColorFilter(ColorMatrix m){matrix=null;}',
}
HARNESS = '''package com.veloster.vehicle;
import android.content.Context;
import android.graphics.*;
public class OsdFontHarness {
 public static void main(String[] args){
  Context c=new Context();OsdArt.init(c);OsdArt.init(c);
  OsdSkin neon=OsdSkin.of(DashboardPage.NEON,0,null),led=OsdSkin.of(DashboardPage.RETRO,3,null);
  String[] text={"안내","500 m"};
  OsdArt.draw(OsdSkin.of(DashboardPage.OVERVIEW,0,null),null,text,0,500);
  for(OsdSkin skin:new OsdSkin[]{neon,led})OsdArt.draw(skin,new Bitmap(120,60),null,0,500);
  assert Typeface.loads==0;
  if("rally".equals(args[0])){
   OsdArt.turnRally(neon,NaviTurn.fromInts(new int[]{0x43,0,255,200,0,0,15,15}),300);
  }else{
   boolean dots="led".equals(args[0]),missing=Boolean.getBoolean("missing");
   Bitmap image=OsdArt.draw(dots?led:neon,null,text,0,500);
   // Both the first line height and text size must already use the selected font.
   int line=missing?(dots?12:14):15;
   assert image.getHeight()==(2*line+9)*(dots?3:2):image.getHeight();
  }
  assert Typeface.loads==1;
  OsdArt.init(c);
  for(OsdSkin skin:new OsdSkin[]{neon,led})OsdArt.draw(skin,null,text,0,500);
  assert Typeface.loads==1;
 }
}'''


class OsdFontTests(unittest.TestCase):
    def test_pixel_font_only_on_first_text(self):
        java, javac = java_tools()
        graphics = dict(GRAPHICS)
        for name, body in EXTRAS.items():
            graphics[name] = graphics[name].rstrip()[:-1] + body + '}'
        graphics['BlurMaskFilter'] = 'public class BlurMaskFilter{public enum Blur{NORMAL}public BlurMaskFilter(float n,Blur b){}}'
        graphics['ColorMatrix'] = '''public class ColorMatrix{public ColorMatrix(){}public ColorMatrix(float[] m){}
 public void setSaturation(float f){}public void setScale(float r,float g,float b,float a){}public void postConcat(ColorMatrix m){}}'''
        stubs = {f'android/graphics/{k}.java': 'package android.graphics;'+v for k, v in graphics.items()}
        with tempfile.TemporaryDirectory() as tmp:
            files = [VEHICLE / (name+'.java') for name in SOURCES]
            for name, text in {**STUBS, **stubs, 'OsdFontHarness.java': HARNESS}.items():
                path = Path(tmp) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(text, encoding='utf-8')
                files.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-d', tmp, *map(str, files)], check=True)
            for first, missing in [('neon', 'false'), ('led', 'false'), ('rally', 'false'), ('led', 'true')]:
                subprocess.run([java, '-Djava.awt.headless=true', '-Dmissing='+missing, '-ea',
                                '-cp', tmp, 'com.veloster.vehicle.OsdFontHarness', first], check=True, timeout=20)
