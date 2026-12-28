"""Render the real 설정 → 글꼴 pane (SettingsPanel) with Java2D doubles and a stand-in font list; no device, no fonts read."""
from pathlib import Path
import tempfile
import unittest
from graphics_test_support import GRAPHICS
import test_performance_renderer as renderer

ROOT = Path(__file__).resolve().parents[1]
# Font scans require the head unit. All page layouts and floating windows use the app renderers.
STUBS = {
'com/veloster/vehicle/FontManager.java': '''package com.veloster.vehicle; import android.graphics.Typeface; import java.util.List;
public final class FontManager {
 public static final class Entry{public final String name,detail;public final Typeface regular,bold;public final boolean usable;
  public android.graphics.Bitmap image;
  public static class Bundle {public int kind;}public Bundle bundled;
  public boolean stock(){return name.contains("Mobis");}
  public boolean load;public Entry(String n,String d,Typeface r,Typeface b,boolean u){name=n;detail=d;regular=r;bold=b;usable=u;}public boolean needsLoad(){return load;}}
 public static final class Snapshot{public final List<Entry> entries;public final int current;public final String currentName;public final boolean pending,root;public final long free;
  public Snapshot(List<Entry> e,int c,String n,boolean p,boolean r,long f){entries=e;current=c;currentName=n;pending=p;root=r;free=f;}}
}''',
}
HARNESS = '''package com.veloster.vehicle; import com.veloster.vehicle.*;import com.veloster.i18n.UiText;import android.graphics.*;import java.util.*;
public class FontPanePreview {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static class PreviewCanvas extends Canvas {
  int samples;
  PreviewCanvas(){super(800,480);}
  public void drawBitmap(Bitmap image,float x,float y,Paint p){
   check(x==488&&y==133&&x+image.getWidth()<782&&y+image.getHeight()<330,"sample outside preview");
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
   FontManager.Entry app=new FontManager.Entry(UiText.t("부산단디고딕"),UiText.t("앱에 포함")+" · "+UiText.t("고딕")+" · R·B · "+UiText.t("한글 전체")+" · 1.4 MB",null,null,true);app.bundled=new FontManager.Entry.Bundle();app.load=true;l.add(app);
   l.add(new FontManager.Entry("Asta Sans",UiText.t("내비에 설치됨")+" · R·B·L · "+UiText.t("한글 전체"),Typeface.DEFAULT,Typeface.DEFAULT_BOLD,true));
   for(int i=0;i<310;i++)l.add(new FontManager.Entry("Installed Font "+i,UiText.t("내비에 설치됨")+" · R · "+UiText.t(i==2?"한글 없음":"한글 일부"),i==14?null:Typeface.DEFAULT,null,i!=14));
   if(state==0){s.fontBusy=true;}
   else{s.fonts=new FontManager.Snapshot(l,2,"Asta Sans",state==2,state!=3,state==3?-1:12_400_000L);s.fontPick=state==3?17:state==2?1:2;s.fontTop=state==3?12:0;}
   if(state==4){app.load=false;app.image=new Bitmap(288,184);s.fontPick=1;}
   PreviewCanvas c=new PreviewCanvas();new SettingsPanel().draw(c,s,1000);
   check(c.samples==(state==4?1:0),"use one image only for the selected bundled font");
   if(state==4)check(Collections.disjoint(c.texts,SAMPLE)&&!c.texts.contains(UiText.t("이 글꼴을 열지 못했습니다")),"bundled image replaces live text");
   check(c.texts.contains(UiText.t("글꼴"))&&c.texts.contains(UiText.t("선택한 글꼴 적용"))&&c.texts.contains(UiText.t("재부팅")),"pane drawn: "+c.texts);
   if(state==0)check(c.texts.contains(UiText.t("글꼴을 찾는 중…")),"busy before the first scan");
   if(state==2)check(c.texts.contains(UiText.t("불러오는 중…")),"bundled font loading");
   if(state==1)check(c.texts.contains("Asta Sans")&&c.texts.containsAll(SAMPLE),"installed font marked and live preview drawn");
   if(state==2)check(c.texts.contains(UiText.t("재부팅하면 화면에 반영됩니다")),"pending reboot shown");
   if(state==3)check(c.texts.contains(UiText.t("이 글꼴을 열지 못했습니다"))&&c.texts.contains("Installed Font 14"),"second page and unusable preview");
   for(String t:c.texts){check(!t.contains("NaN")&&!t.contains("null"),"bad text: "+t);if(language.equals("en")&&!SAMPLE.contains(t))check(!t.matches(".*[가-힣].*"),"English: "+t);}
   if(state==1){
    check(s.fontRows.size==313,"hundreds of families");
    check(SettingsPanel.hit(s,231,440)==SettingsPanel.FONT_JUMP,"jump to any page of a large collection");
    for(int i=0;i<12;i++)check(SettingsPanel.hit(s,108+i/6*232,134+i%6*50)==SettingsPanel.FONT_PICK+i,"font row "+i);
    check(SettingsPanel.hit(s,316,443)==SettingsPanel.FONT_DOWN&&SettingsPanel.hit(s,396,441)==SettingsPanel.FONT_SCAN,"page down and refresh");
    s.fontTop=312;
    check(SettingsPanel.hit(s,145,442)==SettingsPanel.FONT_UP&&SettingsPanel.hit(s,316,443)==SettingsPanel.NONE,"last page");
    check(SettingsPanel.hit(s,100,134)==SettingsPanel.FONT_PICK&&SettingsPanel.hit(s,100,184)==SettingsPanel.NONE,"partial page");
    s.fontTop=0;s.fontFilter=1;s.fontRows.update(s);
    check(s.fontRows.size==1&&s.fontRows.index(0)==1,"bundled category");
    s.fontFilter=4;s.fontRows.update(s);
    check(s.fontRows.size==311&&s.fontRows.index(310)==312,"installed indices exclude factory and bundled families");
    s.fontFilter=0;
    s.fonts=new FontManager.Snapshot(l.subList(0,50),2,"Asta Sans",false,true,1000000L);
    for(int page=0;page<5;page++)check(SettingsPanel.hit(s,134+47*page,444)==SettingsPanel.FONT_PAGE+page,"direct page jump");
   }
   c.write(args[0]+"/fonts-"+language+"-"+state+".png");rendered++;
  }
  for(String ui:new String[]{"ko","en"})for(String selection:SettingsPanel.LANGUAGE_CODES){
   UiText.configure(ui,ui);
   SettingsPanel.State language=new SettingsPanel.State();language.cat=SettingsPanel.LANGUAGE;
   language.language=selection;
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
   check(drive.texts.contains(ui.equals("ko")?"주행":"Drive"),"drive settings use the driving label, not the taxi meter state");
   tyres.tyreStatus=UiText.t("자동 재시도 대기 중");
   Canvas retry=new Canvas(800,480);new SettingsPanel().draw(retry,tyres,1000);
   check(retry.texts.contains(ui.equals("ko")?"자동 재시도 대기 중":"Waiting to retry automatically"),"retry state in both languages");
   retry.write(args[0]+"/tyre-retry-"+ui+".png");
   check(drive.texts.contains(ui.equals("ko")?"타이어 온도":"Tyre temperature"),"standard tyre temperature setting");
   check(SettingsPanel.hit(SettingsPanel.DRIVE,660,400)==SettingsPanel.D_TYRE_ON,"tyre query on");
   check(SettingsPanel.hit(SettingsPanel.DRIVE,660,447)==SettingsPanel.D_TYRE_OFF,"tyre query off");
   drive.write(args[0]+"/tyre-settings-"+ui+".png");
  }
  check(SettingsPanel.hit(SettingsPanel.FONT,560,436)==SettingsPanel.FONT_APPLY&&SettingsPanel.hit(SettingsPanel.FONT,700,436)==SettingsPanel.FONT_REBOOT,"apply and reboot");
  check(SettingsPanel.hit(SettingsPanel.FONT,600,150)==SettingsPanel.NONE,"font preview is not a button");
  SettingsPanel.State m=new SettingsPanel.State();
  for(String lang:new String[]{"ko","en"}){
   UiText.configure(lang,lang);
   int mask=0;
   m.cat=SettingsPanel.MENU;
   for(int i=0;i<12;i++){
    int cat=SettingsPanel.hit(m,130+260*(i/4),176+83*(i%4))-SettingsPanel.CAT;
    check(cat>=0&&cat<12,"category "+i);mask|=1<<cat;
   }
   check(mask==4095,"all twelve categories visible without scrolling");
   for(int k=-1;k<SettingsPanel.CATS;k++){
    m.cat=k;
    for(int i=0;i<(k==SettingsPanel.FLOAT?3:k==SettingsPanel.SCREENS?2:1);i++){
     m.section=i;Canvas screen=new Canvas(800,480);
     PitRenderer header=new PitRenderer();header.setSettingsOpen(true);
     header.draw(screen,800,480,false,new Telemetry(),1000);
     new SettingsPanel().draw(screen,m,1000);
     screen.write(args[0]+"/menu-"+lang+"-"+k+"-"+i+".png");
     if(k==SettingsPanel.INFO){
      check(screen.texts.contains("ko".equals(lang)?"내 앱 열기":"Open My Apps"),"localized My Apps button");
      check(SettingsPanel.hit(m,674,89)==SettingsPanel.OPEN_MY_APPS,"open My Apps from About");
      check(SettingsPanel.hit(m,565,89)==SettingsPanel.NONE&&SettingsPanel.hit(m,674,118)==SettingsPanel.NONE,"outside My Apps");
      check(SettingsPanel.hit(m,481,370)==SettingsPanel.SETUP_GUIDE,"installation guide");
      check(SettingsPanel.hit(m,520,424)==SettingsPanel.U_ON&&SettingsPanel.hit(m,697,424)==SettingsPanel.U_OFF,"USB controls");
     }
     if(k!=SettingsPanel.MENU)check(SettingsPanel.hit(m,40,77)==SettingsPanel.BACK,"settings back");
    }
   }
  }
  m.cat=SettingsPanel.SCREENS;m.section=0;
  MenuArt art=new MenuArt();
  for(String id:Theme.IDS){
   Theme.select(id);
   Canvas bar=new Canvas(800,480);new SettingsPanel().draw(bar,m,1000);
   check(bar.pixel(672,167)==Theme.current().accent,"shortcut count follows theme "+id);
   check(Theme.contrast(art.ink(),art.accent())>=4.5,"selected label contrast "+id);
  }
  Theme.select("n");
  check(SettingsPanel.hit(m,697,163)==SettingsPanel.COUNT+1,"two slots");
  for(int i=0;i<4;i++)check(SettingsPanel.hit(m,110+185*i,254)==SettingsPanel.PIN+i,"pin");
  m.section=1;m.screenTop=20;
  check(SettingsPanel.hit(m,604,145)==SettingsPanel.STAR+25,"last screen star");
  check(SettingsPanel.hit(m,654,145)==SettingsPanel.SCREEN_TOGGLE+25,"last screen visibility");
  m.cat=SettingsPanel.FLOAT;m.section=2;
  check(SettingsPanel.hit(m,339,145)==SettingsPanel.F_N_STYLE,"N look");
  m.section=1;
  for(int i=0;i<4;i++)check(SettingsPanel.hit(m,104+i%2*176,150+i/2*72)==SettingsPanel.F_CONTENT+i,"content button "+i);
  m.section=0;
  check(SettingsPanel.hit(m,600,180)==SettingsPanel.FULL,"expand floating preview");
  check(SettingsPanel.hit(m,355,196)==SettingsPanel.F_PRESET+4,"music-only preset");
  FloatPanel.shape=FloatPanel.MUSIC;FloatPanel.count=0;
  for(int i=0;i<3;i++)check(SettingsPanel.hit(m,150+87*i,310)==SettingsPanel.F_COUNT+i,"player or combined");
  for(int z=0;z<4;z++){
   check(SettingsPanel.hit(m,440+97*z,427)==SettingsPanel.F_SIZE+z,"choose size");
   m.floatFull=true;
   check(SettingsPanel.hit(m,296+93*z,434)==SettingsPanel.F_SIZE+z,"choose actual size");
   check(SettingsPanel.hit(m,673,434)==SettingsPanel.FULL,"close preview");
   check(SettingsPanel.hit(m,25,25)==SettingsPanel.NONE,"covered header");
   m.floatFull=false;
  }
  check(SettingsPanel.hit(m,170,429)==SettingsPanel.NONE,"no double music strip");
  FloatPanel.shape=FloatPanel.CARD;FloatPanel.count=4;m.floatFull=true;
  Canvas actual=new Canvas(800,480);new SettingsPanel().draw(actual,m,1000);
  check(actual.texts.contains("88"),"sample coolant reading in the expanded window");
  actual.write(args[0]+"/floating-expanded.png");
  m.floatFull=false;FloatPanel.shape=FloatPanel.MUSIC;FloatPanel.count=0;
  m.section=1;check(SettingsPanel.hit(m,220,325)==SettingsPanel.NONE,"hide empty cell editor");
  FloatPanel.count=1;
  check(SettingsPanel.hit(m,220,325)==SettingsPanel.F_CELLS,"edit mixed layout");
  System.out.println("PASS "+rendered+" font pane renders and hit tests");
 }
}'''


def render(folder):
    sources = [ROOT / "tests/SpeedSettingsPreview.java", ROOT / "tests/SoundSettingsPreview.java"]
    sources += [ROOT / 'shared/src/com/veloster/vehicle' / (name + '.java') for name in
                ('SettingsPanel', 'SettingsMenu', 'SoundPane', 'EngineSamplePack', 'RpmProjection',
                 'EngineSynth', 'SoundSettings', 'SourceTone', 'RevPreview', 'ExhaustEngine',
                 'LoopEngine', 'FloatBounds', 'SpeedChime', 'BundledFonts', 'SystemFonts', 'FontFile')]
    graphics = dict(GRAPHICS)
    graphics['Paint'] = graphics['Paint'].replace('public void setStrokeCap(', 'public void setFakeBoldText(boolean b){}public void setStrokeCap(')
    return renderer.render(folder, graphics, HARNESS, 'com.veloster.vehicle.FontPanePreview',
                           extra_sources=sources, stubs=STUBS)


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
