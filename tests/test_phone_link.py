"""Exercise the real header phone icon across connection and lifecycle changes."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from graphics_test_support import GRAPHICS
from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
STUBS = {
    'android/content/Context.java': 'package android.content; public class Context {}',
    'android/content/Intent.java': 'package android.content; public class Intent {public Intent(Context c,Class<?> t){}}',
    'android/app/Activity.java': '''package android.app; public class Activity extends android.content.Context {
 public android.view.View overlay;public void addContentView(android.view.View v,android.widget.FrameLayout.LayoutParams p){overlay=v;}
 public void startActivity(android.content.Intent i){}
}''',
    'android/os/Bundle.java': '''package android.os; public class Bundle {
 private final java.util.Map<String,Object> values=new java.util.HashMap<String,Object>();
 public void putString(String k,String v){values.put(k,v);}public String getString(String k){return getString(k,null);}
 public String getString(String k,String d){Object v=values.get(k);return v instanceof String?(String)v:d;}
 public void putBoolean(String k,boolean v){values.put(k,v);}public boolean getBoolean(String k){return Boolean.TRUE.equals(values.get(k));}
 public void putInt(String k,int v){values.put(k,v);}public int getInt(String k){Object v=values.get(k);return v instanceof Integer?(Integer)v:0;}
 public byte[] getByteArray(String k){return null;}
}''',
    'android/os/SystemClock.java': 'package android.os; public class SystemClock {public static long now;public static long elapsedRealtime(){return now;}}',
    'android/os/Handler.java': '''package android.os; public class Handler {
 public void postDelayed(Runnable r,long delay){}public void removeCallbacks(Runnable r){}
}''',
    'android/view/View.java': '''package android.view; public class View {
 public View(android.content.Context c){}public void invalidate(){}public void requestFocus(){}
 public void setFocusableInTouchMode(boolean b){}public void setClickable(boolean b){}public void setFilterTouchesWhenObscured(boolean b){}
 public Object getParent(){return null;}public int getWidth(){return 800;}public int getHeight(){return 480;}
 protected void onDraw(android.graphics.Canvas c){}public boolean onTouchEvent(MotionEvent e){return true;}
}''',
    'android/view/ViewGroup.java': 'package android.view; public class ViewGroup extends View {public ViewGroup(android.content.Context c){super(c);}public void removeView(View v){}}',
    'android/view/MotionEvent.java': '''package android.view; public class MotionEvent {
 public static final int ACTION_DOWN=0,ACTION_UP=1,ACTION_CANCEL=3;
 public int getAction(){return 0;}public float getX(){return 0;}public float getY(){return 0;}
}''',
    'android/widget/FrameLayout.java': 'package android.widget; public class FrameLayout {public static class LayoutParams {public LayoutParams(int w,int h){}}}',
    'com/veloster/dashboard/PanPanel.java': '''package com.veloster.dashboard; public class PanPanel {
 public static android.os.Bundle next=new android.os.Bundle();public static android.os.Bundle summary(android.content.Context c,boolean details){return next;}
 public static String phoneName(android.content.Context c){return "Test phone";}
 public static void setAutomatic(android.content.Context c,boolean on){}public static void refresh(android.content.Context c){}
}''',
    'com/veloster/dashboard/WebSession.java': '''package com.veloster.dashboard; public class WebSession {
 public static android.os.Bundle next=new android.os.Bundle();public static android.os.Bundle status(){return next;}
}''',
    'com/veloster/dashboard/OtaScreen.java': 'package com.veloster.dashboard; public class OtaScreen {}',
    'com/veloster/vehicle/PitRenderer.java': '''package com.veloster.vehicle; public class PitRenderer {
 interface PhoneIcon {void icon(android.graphics.Canvas c,float x,float y,long now);void badge(android.graphics.Canvas c,float x,float y,long now);}
}''',
    'android/graphics/Color.java': 'package android.graphics; public class Color {public static final int WHITE=0xffffffff,BLACK=0xff000000;}',
}

HARNESS = '''package com.veloster.vehicle;
import android.app.Activity;import android.os.*;import android.graphics.*;import android.view.View;
import com.veloster.dashboard.*;
public class PhoneLinkPreview {
 static final int GREY=0xff91a5ae,RED=0xffff6773,AMBER=0xffffb754,ICE=0xff97d8ff;
 static int frames;
 static void check(boolean b,String why){if(!b)throw new AssertionError(why);}
 static PhoneLink link(){Activity a=new Activity();return new PhoneLink(a,new View(a));}
 static void state(String stage,boolean selected,boolean online,String internet,int web){
  Bundle n=new Bundle();n.putString("stage",stage);n.putBoolean("selected",selected);n.putBoolean("online",online);n.putString("internet",internet);PanPanel.next=n;
  Bundle w=new Bundle();w.putString("stage","WAIT");w.putInt("web",web);w.putBoolean("online",online);WebSession.next=w;
 }
 static void tick(PhoneLink p,long now){SystemClock.now=now;p.run();}
 static void frame(String label,PhoneLink p,int color,int arcs,boolean badge,String out)throws Exception{
  Canvas c=new Canvas(48,48);p.icon(c,24,24,SystemClock.now);
  check(c.pixel(14,24)==color,label+" uses the expected header colour");
  check(c.arcs==arcs,label+" has "+arcs+" loading arc(s), got "+c.arcs);
  check((c.pixel(36,30)!=0)==badge,label+" notification badge");
  check(c.save()==1,label+" restores the canvas");c.restore();
  Canvas grid=new Canvas(48,48);p.badge(grid,24,24,SystemClock.now);
  check(grid.pixel(14,24)==0&&grid.arcs==arcs&&grid.pixel(36,30)==c.pixel(36,30),label+" notification on grid without phone outline");
  for(int y=0;y<48;y++)for(int x=0;x<48;x++)if(c.pixel(x,y)!=0)check(x>=10&&x<43&&y>=8&&y<43,label+" fits the button");
  c.write(out+"/"+label+".png");frames++;
 }
 public static void main(String[] args)throws Exception{
  String out=args[0];
  state("PAN_CONNECT",true,false,"",1);PhoneLink p=link();SystemClock.now=0;p.resume();
  frame("initial-connect",p,GREY,1,true,out);
  state("PAN_IP",true,true,"CHECKING",2);tick(p,1000);frame("initial-check",p,GREY,1,true,out);
  state("PAN_IP",true,true,"GITHUB_OK",3);tick(p,2000);frame("connected",p,GREY,0,false,out);
  // Background checks, page overlays and Activity pause/resume never restart the loading ring.
  state("PAN_IP",true,true,"CHECKING",3);tick(p,3000);frame("routine-check",p,GREY,0,false,out);
  p.pause();p.resume();frame("resumed",p,GREY,0,false,out);
  p.show();p.closeSheet();frame("sheet-closed",p,GREY,0,false,out);
  state("RETRY",true,false,"",0);tick(p,4000);frame("connection-error",p,RED,0,true,out);
  state("PAN_CONNECT",true,false,"",1);tick(p,5000);frame("recovering",p,RED,0,true,out);
  state("PAN_IP",true,true,"CHECKING",2);tick(p,6000);frame("recovery-check",p,RED,0,true,out);
  state("PAN_IP",true,true,"GITHUB_OK",3);tick(p,7000);frame("recovered",p,GREY,0,false,out);
  state("PAN_IP",true,true,"OTA_TLS",3);tick(p,8000);frame("internet-warning",p,AMBER,0,true,out);
  state("PAN_IP",true,true,"CHECKING",3);tick(p,9000);frame("warning-recheck",p,AMBER,0,true,out);
  state("PAN_IP",true,true,"HTTPS_OK",3);tick(p,10000);frame("internet-recovered",p,GREY,0,false,out);
  PanPanel.next.putBoolean("updateReady",true);tick(p,11000);frame("update-ready",p,ICE,0,true,out);
  state("LOST",true,false,"",0);PanPanel.next.putBoolean("updateReady",true);tick(p,12000);
  frame("error-before-update",p,RED,0,true,out);
  for(String s:new String[]{"BT_WAIT","BOND_WAIT","PAN_DISABLED","BUSY"}){
   state(s,true,false,"",0);tick(p,13000);frame(s.toLowerCase(),p,AMBER,0,true,out);
  }
  for(String s:new String[]{"MANUAL","OFF","NO_IGN","CHOOSE"}){
   state(s,!s.equals("CHOOSE"),false,"",0);tick(p,14000);frame(s.toLowerCase(),p,GREY,0,false,out);
  }
  state("PAN_IP",true,true,"GITHUB_OK",3);tick(p,15000);
  WebSession.next.putString("stage","RETRY");tick(p,16000);frame("web-server-error",p,RED,0,true,out);
  WebSession.next.putString("stage","WAIT");tick(p,17000);frame("web-server-recovered",p,GREY,0,false,out);
  // A direct viewer without a selected PAN phone also stays monochrome while streaming.
  state("WAIT",false,true,"",3);tick(p,18000);frame("direct-viewer",p,GREY,0,false,out);
  // Stalled startup stops animating after 30 seconds and does not resume on later probes.
  state("PAN_CONNECT",true,false,"",1);PhoneLink slow=link();SystemClock.now=20000;slow.resume();
  tick(slow,49999);frame("initial-last-moment",slow,GREY,1,true,out);
  tick(slow,50000);frame("initial-timeout",slow,GREY,0,false,out);
  state("PAN_IP",true,true,"CHECKING",2);tick(slow,51000);frame("late-check",slow,GREY,0,false,out);
  state("PAN_IP",true,true,"GITHUB_OK",3);PhoneLink ready=link();ready.resume();
  state("PAN_IP",true,true,"CHECKING",3);tick(ready,52000);frame("already-connected",ready,GREY,0,false,out);
  state("BT_WAIT",true,false,"",0);PhoneLink blocked=link();blocked.resume();
  state("PAN_CONNECT",true,false,"",1);tick(blocked,53000);frame("startup-error-recovery",blocked,AMBER,0,true,out);
  for(String theme:Theme.IDS){
   Theme.select(theme);state("PAN_IP",true,true,"GITHUB_OK",3);tick(p,54000);
   frame("theme-"+theme,p,Theme.current().map(GREY),0,false,out);
  }
  Theme.select("n");System.out.println("PASS "+frames+" phone icon states");
 }
}'''


def render(folder):
    java, javac = java_tools()
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='vn-phone-link-') as tmp:
        root = Path(tmp)
        sources = []
        stubs = dict(STUBS)
        for name, body in GRAPHICS.items():
            if name == 'Paint':
                body = body.replace('public void setTextSize(float s)', 'public void setTextScaleX(float scale){}public void setTextSize(float s)')
            if name == 'Canvas':
                body = body.replace('public class Canvas {', 'public class Canvas {public int arcs;')
                body = body.replace('boolean center,Paint p){shape(', 'boolean center,Paint p){arcs++;shape(')
            stubs['android/graphics/' + name + '.java'] = 'package android.graphics;\n' + body
        stubs['com/veloster/vehicle/PhoneLinkPreview.java'] = HARNESS
        for name, body in stubs.items():
            source = root / name
            source.parent.mkdir(parents=True, exist_ok=True)
            source.write_text(body)
            sources.append(source)
        sources += [ROOT / 'shared/src/com/veloster/vehicle' / (name + '.java')
                    for name in ('PhoneLink', 'Theme', 'DriveModes', 'DashboardPage')]
        sources.append(ROOT / 'shared/src/com/veloster/i18n/UiText.java')
        result = subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(root), *map(str, sources)], capture_output=True, text=True)
        if result.returncode:
            raise AssertionError(result.stderr)
        result = subprocess.run([java, '-Djava.awt.headless=true', '-cp', str(root),
                                 'com.veloster.vehicle.PhoneLinkPreview', str(folder.resolve())],
                                capture_output=True, text=True, timeout=30)
        if result.returncode:
            raise AssertionError(result.stdout + result.stderr)
        return result.stdout.strip()


class PhoneLinkTests(unittest.TestCase):
    def test_connection_lifecycle_and_rendering(self):
        with tempfile.TemporaryDirectory() as tmp:
            self.assertIn('phone icon states', render(tmp))


if __name__ == '__main__':
    import sys
    if len(sys.argv) == 3 and sys.argv[1] == '--out':
        print(render(sys.argv[2]))
    else:
        unittest.main()
