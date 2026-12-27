"""Render the real 설정 → 글꼴 pane (SettingsPanel) with Java2D doubles and a stand-in font list; no device, no fonts read."""
from pathlib import Path
import subprocess
import tempfile
import unittest
from graphics_test_support import GRAPHICS
from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
# FontManager and FloatPanel need Android; the pane only reads these members.
STUBS = {
'com/veloster/vehicle/FontManager.java': '''package com.veloster.vehicle; import android.graphics.Typeface; import java.util.List;
public final class FontManager {
 public static final class Entry{public final String name,detail;public final Typeface regular,bold;public final boolean usable;
  public android.graphics.Bitmap image;
  public boolean load;public Entry(String n,String d,Typeface r,Typeface b,boolean u){name=n;detail=d;regular=r;bold=b;usable=u;}public boolean needsLoad(){return load;}}
 public static final class Snapshot{public final List<Entry> entries;public final int current;public final String currentName;public final boolean pending,root;public final long free;
  public Snapshot(List<Entry> e,int c,String n,boolean p,boolean r,long f){entries=e;current=c;currentName=n;pending=p;root=r;free=f;}}
}''',
'com/veloster/vehicle/FloatPanel.java': '''package com.veloster.vehicle; public final class FloatPanel {
 public static final int OFF=-1,MUSIC=9,N_STYLE=-2;public static final String[] CONTENT_NAMES={"a","b","c","d"};public static int content,shape=OFF,lastShape=0,skin=-1,count=4,size=1,alpha=0,dn=0,skinDay=0,skinNight=0;public static boolean musicStrip;
 public static final float[] SIZES={.85f,1,1.5f,2};
 public static boolean musicOnly(int s,int n){return s==MUSIC&&n==0;}
 public static final String[] SIZE_NAMES={"a","b","c","d"},ALPHA_NAMES={"a"},SHAPE_NAMES={"a"},SKIN_NAMES={"a"};
 public static int[] counts(int s){return s==MUSIC?new int[]{0,1,2}:new int[]{4};}public static boolean round(int s){return false;}public static boolean presetMatch(int i){return false;}
 public static int width(int a,int b,int c){return 0;}public static int height(int a,int b,int c){return 0;}
 public static void drawStill(android.graphics.Canvas c,int a,int b,int d,Object e,Object f,long g){}public static Object example(){return null;}}''',
'android/util/Log.java': 'package android.util; public class Log {public static int w(String a,String b){return 0;}public static int w(String a,String b,Throwable t){return 0;}public static int i(String a,String b){return 0;}}',
}
HARNESS = '''import com.veloster.vehicle.*;import com.veloster.i18n.UiText;import android.graphics.*;import java.util.*;
public class FontPanePreview {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static class PreviewCanvas extends Canvas {
  int samples;
  PreviewCanvas(){super(800,480);}
  public void drawBitmap(Bitmap image,float x,float y,Paint p){
   check(x==488&&y==88&&x+image.getWidth()<782&&y+image.getHeight()<288,"sample outside preview");
   samples++;
   super.drawBitmap(image,x,y,p);
  }
 }
 static final Set<String> SAMPLE=new HashSet<String>(Arrays.asList("가나다라 벨로스터 N","목적지까지 12.4 km","서울특별시 강남구 테헤란로 152","ABCDEFG abcdefg 0123456789"));
 public static void main(String[] args)throws Exception{
  SpeedSettingsPreview.render(args[0]);
  SoundSettingsPreview.render(args[0]);
  int rendered=0;
  for(String language:new String[]{"ko","en"})for(int state=0;state<5;state++){
   UiText.configure(language,language);
   SettingsPanel.State s=new SettingsPanel.State();s.cat=SettingsPanel.FONT;
   List<FontManager.Entry> l=new ArrayList<FontManager.Entry>();
   l.add(new FontManager.Entry(UiText.t("순정 글꼴 (Mobis · Roboto)"),UiText.t("공장 출고 설정"),Typeface.DEFAULT,Typeface.DEFAULT_BOLD,true));
   FontManager.Entry app=new FontManager.Entry(UiText.t("부산단디고딕"),UiText.t("앱에 포함")+" · "+UiText.t("고딕")+" · R·B · "+UiText.t("한글 전체")+" · 1.4 MB",null,null,true);app.load=true;l.add(app);
   l.add(new FontManager.Entry("Asta Sans",UiText.t("내비에 설치됨")+" · R·B·L · "+UiText.t("한글 전체"),Typeface.DEFAULT,Typeface.DEFAULT_BOLD,true));
   for(int i=0;i<6;i++)l.add(new FontManager.Entry("Installed Font "+i,UiText.t("내비에 설치됨")+" · R · "+UiText.t(i==2?"한글 없음":"한글 일부"),i==4?null:Typeface.DEFAULT,null,i!=4));
   if(state==0){s.fontBusy=true;}
   else{s.fonts=new FontManager.Snapshot(l,2,"Asta Sans",state==2,state!=3,state==3?-1:12_400_000L);s.fontPick=state==3?7:state==2?1:2;s.fontTop=state==3?2:0;}
   if(state==4){app.load=false;app.image=new Bitmap(288,184);s.fontPick=1;}
   PreviewCanvas c=new PreviewCanvas();new SettingsPanel().draw(c,s,1000);
   check(c.samples==(state==4?1:0),"use one image only for the selected bundled font");
   if(state==4)check(Collections.disjoint(c.texts,SAMPLE)&&!c.texts.contains(UiText.t("이 글꼴을 열지 못했습니다")),"bundled image replaces live text");
   check(c.texts.contains(UiText.t("글꼴"))&&c.texts.contains(UiText.t("선택한 글꼴 적용"))&&c.texts.contains(UiText.t("재부팅")),"pane drawn: "+c.texts);
   if(state==0)check(c.texts.contains(UiText.t("글꼴을 찾는 중…")),"busy before the first scan");
   if(state==2)check(c.texts.contains(UiText.t("불러오는 중…")),"bundled font loading");
   if(state==1)check(c.texts.contains("● Asta Sans")&&c.texts.containsAll(SAMPLE),"installed font marked and live preview drawn");
   if(state==2)check(c.texts.contains(UiText.t("재부팅하면 화면에 반영됩니다")),"pending reboot shown");
   if(state==3)check(c.texts.contains(UiText.t("이 글꼴을 열지 못했습니다"))&&c.texts.contains("Installed Font 4"),"second page and unusable preview");
   for(String t:c.texts){check(!t.contains("NaN")&&!t.contains("null"),"bad text: "+t);if(language.equals("en")&&!SAMPLE.contains(t))check(!t.matches(".*[가-힣].*"),"English: "+t);}
   c.write(args[0]+"/fonts-"+language+"-"+state+".png");rendered++;
  }
  check(SettingsPanel.revealCat(SettingsPanel.LANGUAGE,0)==0,"Language is visible without scrolling settings");
  for(String ui:new String[]{"ko","en"})for(String selection:SettingsPanel.LANGUAGE_CODES){
   UiText.configure(ui,ui);
   SettingsPanel.State language=new SettingsPanel.State();language.cat=SettingsPanel.LANGUAGE;
   language.catScroll=SettingsPanel.revealCat(SettingsPanel.LANGUAGE,0);language.language=selection;
   Canvas choice=new Canvas(800,480);new SettingsPanel().draw(choice,language,1000);
   check(choice.texts.contains("Language")&&choice.texts.contains("System")&&choice.texts.contains("한국어")&&choice.texts.contains("English"),"language labels remain identifiable in both UI languages");
   for(int i=0;i<3;i++)check(SettingsPanel.hit(SettingsPanel.LANGUAGE,400,130+i*76)==SettingsPanel.LANGUAGE_PICK+i,"language choices match their touch targets");
   check(SettingsPanel.hit(SettingsPanel.LANGUAGE,400,195)==SettingsPanel.NONE,"gaps cannot change the language");
   choice.write(args[0]+"/language-"+ui+"-"+selection+".png");
  }
  for(String ui:new String[]{"ko","en"}){
   UiText.configure(ui,ui);
   SettingsPanel.State tyres=new SettingsPanel.State();tyres.cat=SettingsPanel.DRIVE;
   tyres.tyreTemperature=true;tyres.tyreStatus=UiText.t("온도 수신 중");
   Canvas drive=new Canvas(800,480);new SettingsPanel().draw(drive,tyres,1000);
   check(drive.texts.contains(tyres.tyreStatus),"tyre status is visible");
   check(drive.texts.contains(ui.equals("ko")?"타이어 온도":"Tyre temperature"),"standard tyre temperature setting");
   check(SettingsPanel.hit(SettingsPanel.DRIVE,660,400)==SettingsPanel.D_TYRE_ON,"tyre query on");
   check(SettingsPanel.hit(SettingsPanel.DRIVE,660,447)==SettingsPanel.D_TYRE_OFF,"tyre query off");
   drive.write(args[0]+"/tyre-settings-"+ui+".png");
  }
  // hit-testing matches the drawing
  check(SettingsPanel.hit(SettingsPanel.FONT,300,90)==SettingsPanel.FONT_PICK,"first row");
  check(SettingsPanel.hit(SettingsPanel.FONT,300,90+5*50)==SettingsPanel.FONT_PICK+5,"sixth row");
  check(SettingsPanel.hit(SettingsPanel.FONT,200,385)==SettingsPanel.FONT_UP&&SettingsPanel.hit(SettingsPanel.FONT,270,385)==SettingsPanel.FONT_DOWN&&SettingsPanel.hit(SettingsPanel.FONT,400,385)==SettingsPanel.FONT_SCAN,"list buttons");
  check(SettingsPanel.hit(SettingsPanel.FONT,560,436)==SettingsPanel.FONT_APPLY&&SettingsPanel.hit(SettingsPanel.FONT,700,436)==SettingsPanel.FONT_REBOOT,"apply and reboot");
  check(SettingsPanel.hit(SettingsPanel.FONT,600,150)==SettingsPanel.NONE,"preview is not a button");
  check(SettingsPanel.hit(SettingsPanel.FLOAT,520,327)==SettingsPanel.F_N_STYLE,"N look");
  for(int i=0;i<4;i++)check(SettingsPanel.hit(SettingsPanel.FLOAT,625+i%2*98,283+i/2*40)==SettingsPanel.F_CONTENT+i,"content button "+i);
  check(SettingsPanel.hit(SettingsPanel.FLOAT,600,180)==SettingsPanel.NONE,"floating preview");
  check(SettingsPanel.hit(SettingsPanel.FLOAT,530,120)==SettingsPanel.F_PRESET+4,"music-only preset");
  check(SettingsPanel.hit(SettingsPanel.FLOAT,744,219)==SettingsPanel.F_SIZE+2,"resize gauges in preview");
  FloatPanel.shape=FloatPanel.MUSIC;FloatPanel.count=0;
  for(int i=0;i<3;i++)check(SettingsPanel.hit(SettingsPanel.FLOAT,315+99*i,200)==SettingsPanel.F_COUNT+i,"player or combined");
  for(int z=0;z<4;z++){
   FloatPanel.size=z;
   check(SettingsPanel.hit(SettingsPanel.FLOAT,304+74*z,246)==SettingsPanel.F_SIZE+z,"choose size");
   check(SettingsPanel.hit(SettingsPanel.FLOAT,610,219)==(z==0?SettingsPanel.NONE:SettingsPanel.F_SIZE+z-1),"shrink");
   check(SettingsPanel.hit(SettingsPanel.FLOAT,744,219)==(z==3?SettingsPanel.NONE:SettingsPanel.F_SIZE+z+1),"enlarge");
  }
  check(SettingsPanel.hit(SettingsPanel.FLOAT,370,450)==SettingsPanel.NONE,"hide empty cell editor");
  check(SettingsPanel.hit(SettingsPanel.FLOAT,684,403)==SettingsPanel.NONE,"no double music strip");
  FloatPanel.count=1;
  check(SettingsPanel.hit(SettingsPanel.FLOAT,370,450)==SettingsPanel.F_CELLS,"edit mixed layout");
  float step=44;   // ten categories: the 40 px minimum + 4 px gap
  for(int i=0;i<SettingsPanel.CATS&&60+i*step+step<=468;i++)check(SettingsPanel.hit(SettingsPanel.FONT,90,60+i*step+20)==100+i,"category "+i);
  // no 완료 (every change saves at once): ten categories no longer fit at 40 px, so the column scrolls
  check(SettingsPanel.catMaxScroll()>0,"ten categories scroll");
  float sc=SettingsPanel.revealCat(SettingsPanel.CATS-1,0);
  check(sc>0&&SettingsPanel.hit(SettingsPanel.FONT,sc,90,60+(SettingsPanel.CATS-1)*step-sc+20)==100+SettingsPanel.CATS-1,"the last category is revealed by scrolling and hit where it is drawn");
  System.out.println("PASS "+rendered+" font pane renders and hit tests");
 }
}'''


def render(folder):
    java, javac = java_tools()
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='vn-fonts-render-') as tmp:
        root = Path(tmp)
        sources = []
        for name, body in GRAPHICS.items():
            if name == 'Paint':
                body = body.replace('public void setStrokeCap(', 'public void setFakeBoldText(boolean b){}public void setStrokeCap(')
            p = root / 'android/graphics' / (name + '.java')
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text('package android.graphics;\n' + body)
            sources.append(p)
        for rel, body in STUBS.items():
            q = root / rel
            q.parent.mkdir(parents=True, exist_ok=True)
            q.write_text(body)
            sources.append(q)
        p = root / 'FontPanePreview.java'
        p.write_text(HARNESS)
        sources.append(p)
        sources.append(ROOT / "tests/SpeedSettingsPreview.java")
        sources.append(ROOT / "tests/SoundSettingsPreview.java")
        sources += [ROOT / 'shared/src/com/veloster/vehicle' / (name + '.java') for name in
                    ('SettingsPanel', 'SoundPane', 'EngineSamplePack', 'RpmProjection', 'EngineSynth', 'SoundSettings', 'SourceTone', 'RevPreview', 'ExhaustEngine', 'LoopEngine', 'FloatBounds', 'DashboardPage', 'Theme', 'ThemedPaint', 'ThemeShapes', 'KeyPath', 'Fmt', 'DriveModes', 'SpeedChime', 'Records', 'DriveStats', 'VehicleProfile', 'ShiftGuide', 'Telemetry','SpeedSource', 'EcoReadings', 'GearRatios', 'ShiftCoach', 'RevMatch')]
        sources.append(ROOT / 'shared/src/com/veloster/i18n/UiText.java')
        result = subprocess.run([javac, '-encoding', 'UTF-8', '-d', str(root), *map(str, sources)], capture_output=True, text=True)
        if result.returncode:
            raise AssertionError(result.stderr)
        result = subprocess.run([java, '-Djava.awt.headless=true', '-cp', str(root), 'FontPanePreview', str(folder.resolve())], capture_output=True, text=True, timeout=40)
        if result.returncode:
            raise AssertionError(result.stdout + result.stderr)
        return result.stdout.strip()


class FontPaneTests(unittest.TestCase):
    def test_rendered_states(self):
        with tempfile.TemporaryDirectory() as tmp:
            self.assertIn('PASS 10', render(tmp))


if __name__ == '__main__':
    import sys
    if len(sys.argv) == 3 and sys.argv[1] == '--out':
        print(render(sys.argv[2]))
    else:
        unittest.main()
