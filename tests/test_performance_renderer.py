"""Render the actual new dashboard page; fixtures never enter the APK."""
from pathlib import Path
import subprocess
import tempfile
import unittest
from graphics_test_support import GRAPHICS
from test_quick_entry_runtime import java_tools

ROOT = Path(__file__).resolve().parents[1]
HARNESS = '''import com.veloster.vehicle.*;import com.veloster.i18n.UiText;import android.graphics.Canvas;
public class PerformancePreview {
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static void checkWon(Canvas c,String price){
  // Read the seven lamps in each slot, including leading unlit digits and commas.
  String[] masks={"abcdef","bc","abdeg","abcdg","bcfg","acdfg","acdefg","abc","abcdefg","abcdfg"};
  String digits=price.replace(",","");
  while(digits.length()<6)digits=" "+digits;
  float h=Math.min(78,301/(digits.length()*.67f-.17f));
  float[] x={.25f,.44f,.44f,.25f,.06f,.06f,.25f},y={.06f,.25f,.75f,.94f,.75f,.25f,.50f};
  for(int i=0;i<digits.length();i++){
   float left=534-h*((digits.length()-1-i)*.67f+.5f);
   char ch=digits.charAt(i);
   String mask=ch==' '?"":masks[ch-'0'];
   for(int j=0;j<7;j++){
    int rgb=c.pixel((int)(left+h*(x[j]+.1f*(1-y[j]))),(int)(211+h*(y[j]-.5f)));
    check(((rgb&255)>150)==(mask.indexOf('a'+j)>=0),"fare "+price+" slot "+i+" lamp "+j);
   }
   if(i>0&&(digits.length()-i)%3==0){
    int rgb=c.pixel((int)(left-h*.085f),(int)(211+h/2-2));
    check(((rgb&255)>150)==(digits.charAt(i-1)!=' '),"fare comma "+price);
   }
  }
 }
 static Telemetry fixture(){
  Telemetry t=new Telemetry();t.speed(75,1000);t.units(new byte[]{2,60,108},1000);
  t.rpm(new byte[]{0,0x22,0x38,0,0,0,0,0},1000);t.temperatures(new byte[]{(byte)176,(byte)185},1000);
  byte[] a=new byte[40];a[4]=3;a[7]=55;a[1]=10;a[20]=(byte)0xff;a[21]=(byte)0x79;a[22]=1;a[29]=35;a[31]=37;a[33]=36;a[35]=35;t.additional(a,1000);
  t.gforce(new byte[]{(byte)0x89,0x31,0,0,0x7d,0x1f,0,0},1000);
  t.hscanJsn(0xc7,7,new byte[]{0,0,74,8,32,0,0,0},1000);t.hscanJsn(0xc7,0x23,new byte[]{0,0,100,0,0,0,0,0},1000);return t;
 }
 static Canvas tapeFrame(PitRenderer deck,MediaState audio,long now){
  Canvas c=new Canvas(800,480);
  deck.draw(c,800,480,false,fixture(),now,6500,false,audio.snapshot(now));
  return c;
 }
 // The scrolling title starts at x=60. Sample the unprinted left margin on every host font.
 static int tapePaper(Canvas frame){return frame.pixel(54,129);}
 // Java2D texture paint and the direct bitmap path round premultiplied colours differently.
 static boolean sameMaterial(int a,int b){
  for(int shift=0;shift<24;shift+=8)if(Math.abs((a>>shift&255)-(b>>shift&255))>2)return false;
  return true;
 }
 static boolean sameReel(Canvas a,Canvas b,int x){
  // The square corners lie on the shell, which is reprinted when artwork arrives.
  for(int i=x-15;i<=x+15;i++)for(int y=165;y<=195;y++)
   if((i-x)*(i-x)+(y-180)*(y-180)<=225&&a.pixel(i,y)!=b.pixel(i,y))return false;
  return true;
 }
 static void cassette(String folder)throws Exception{
  PitRenderer deck=new PitRenderer();
  deck.setPage(DashboardPage.CASSETTE);
  DriveStats stats=new DriveStats();
  deck.setRecords(stats);
  int reads=android.graphics.BitmapFactory.reads;
  android.content.Context context=new android.content.Context();
  deck.loadDeck(context);deck.loadDeck(context);
  MediaState audio=new MediaState();
  Canvas idle=tapeFrame(deck,audio,900);
  check(idle.texts.contains("STOP")&&!idle.texts.contains("km/h")&&!idle.texts.contains("RPM"),"audio-only counter");
  audio.update(1,true,"Midnight Run",true,"Neon Drive Band",true,0,true,100000,false,1000);
  audio.playback(1,1);
  Canvas start=tapeFrame(deck,audio,1000),moving=tapeFrame(deck,audio,1100);
  check(start.texts.contains("PLAY")&&start.texts.contains("Bluetooth")&&start.texts.contains("-1:40"),"playback display");
  check(!sameReel(start,moving,130)&&!sameReel(start,moving,290),"both spindles rotate");
  audio.playback(1,0);
  Canvas pause=tapeFrame(deck,audio,1200),hold=tapeFrame(deck,audio,1500);
  check(hold.texts.contains("PAUSE")&&sameReel(moving,pause,130)&&sameReel(pause,hold,290),"paused reels");
  audio.update(1,false,null,false,null,true,100000,false,0,false,1600);
  Canvas end=tapeFrame(deck,audio,1600);
  check(end.texts.contains("END")&&end.texts.contains("-0:00"),"end of track");
  check(start.pixel(185,168)==end.pixel(234,168)&&start.pixel(234,168)==end.pixel(185,168)
    &&start.pixel(185,168)!=start.pixel(234,168),"the tape transfers between the two reels");
  start.write(folder+"/tape-start.png");end.write(folder+"/tape-end.png");
  stats.maxBoost=1.7f;
  Canvas unchanged=tapeFrame(deck,audio,1700);
  for(int x=416;x<782;x++)for(int y=71;y<198;y++)
   check(unchanged.pixel(x,y)==end.pixel(x,y),"vehicle readings never drive the audio meters");
  audio.update(1,true,"Extended mix with a long title across the entire cassette",true,
    "Long artist name that needs its own scrolling lane on the label",false,-1,false,-1,false,1800);
  deck.setArtwork(new android.graphics.Bitmap(180,180));
  Canvas shortScreen=new Canvas(800,425);
  deck.draw(shortScreen,800,425,false,fixture(),1800,6500,false,audio.snapshot(1800));
  check(shortScreen.texts.contains("--:--")&&!shortScreen.texts.contains("-0:00"),"no borrowed timing");
  shortScreen.write(folder+"/tape-cover.png");
  // Both ends of the shell and the hubs must remain mounted throughout auto-reverse.
  for(int delay:new int[]{0,100,200,230,300,440,520}){
   Canvas frame=tapeFrame(deck,audio,1800+delay);
   check(frame.texts.contains(delay<230?"A":"B")&&frame.texts.contains(delay<230?"SIDE A":"SIDE B"),"side indication "+delay);
   for(int x:new int[]{42,378})for(int y:new int[]{93,281})
    check(sameMaterial(frame.pixel(x,y),end.pixel(x,y)),"screw moved at "+delay);
   check(sameReel(frame,end,130)&&sameReel(frame,end,290),"paused spindle moved at "+delay);
   if(delay==200)frame.write(folder+"/tape-braked.png");
  }
  Canvas turned=tapeFrame(deck,audio,2400);
  turned.write(folder+"/tape-side-b.png");
  check(turned.texts.contains("B")&&!turned.texts.contains("A")&&turned.pixel(185,168)!=end.pixel(185,168),"side B with unknown progress");
  Canvas cover=tapeFrame(deck,audio,2420);
  for(String layer:new String[]{"pocket","panel","meterFace","tapeWindow"})
   EntryChecks.checkLayer(deck,"cassette",layer,android.graphics.Bitmap.Config.RGB_565);
  for(String layer:new String[]{"shell","printed"})
   EntryChecks.checkLayer(deck,"cassette",layer,android.graphics.Bitmap.Config.ARGB_8888);
  deck.setArtwork(null);
  audio.artwork(1,false,null,null,true);
  Canvas noCover=tapeFrame(deck,audio,2420);
  check(cover.pixel(719,400)!=noCover.pixel(719,400),"cover on the lower right");
  check(tapePaper(cover)!=tapePaper(noCover),"the paper changes with the cover");
  check(cover.pixel(201,270)!=noCover.pixel(201,270),"the plastic shell takes the same dye");
  check(sameMaterial(cover.pixel(42,92),noCover.pixel(42,92)),"the mounting screws stay metallic");
  check(cover.pixel(150,400)==noCover.pixel(150,400),"deck controls keep their own material");
  android.graphics.Bitmap red=new android.graphics.Bitmap(32,32);
  red.eraseColor(0xffdf2332);
  deck.setArtwork(red);
  Canvas crimson=tapeFrame(deck,audio,2420);
  check(!red.isRecycled(),"do not recycle a borrowed 32-pixel cover");
  android.graphics.Bitmap blue=new android.graphics.Bitmap(210,130);
  blue.eraseColor(0xff1554de);
  deck.setArtwork(blue);
  Canvas cobalt=tapeFrame(deck,audio,2420);
  int redPaper=tapePaper(crimson),bluePaper=tapePaper(cobalt);
  check((redPaper>>16&255)>(redPaper&255)+80&&(bluePaper&255)>(bluePaper>>16&255)+80,"red to blue cover change");
  check(crimson.pixel(75,171)!=cobalt.pixel(75,171),"the wing print follows the dye");
  check(crimson.pixel(290,180)==cobalt.pixel(290,180),"reel spindle is not recoloured");
  check(tapePaper(tapeFrame(deck,audio,2470))==bluePaper,"steady stock on the next frame");
  deck.setArtwork(null);
  audio.artwork(1,true,"file:///next-cover",null,false);
  deck.setArtwork(null,true);
  Canvas decoding=tapeFrame(deck,audio,2480);
  check(tapePaper(decoding)==bluePaper,"no flash of cream stock during asynchronous decode");
  check(decoding.pixel(719,400)!=cobalt.pixel(719,400),"do not show an old cover while waiting");
  deck.setArtwork(null,false);
  check(tapePaper(tapeFrame(deck,audio,2750))==tapePaper(noCover),"failed decode resets to cream");
  deck.setArtwork(blue);
  check(tapePaper(tapeFrame(deck,audio,2810))==bluePaper,"late artwork still wins");
  deck.setArtwork(null);
  audio.artwork(1,false,null,null,true);
  check(tapePaper(tapeFrame(deck,audio,2820))==tapePaper(noCover),"explicit clear resets immediately");
  check(noCover.texts.contains("PAUSE")&&noCover.texts.contains("--:--"),"counter survives loss of cover");
  for(int i=0;i<5;i++)check(deck.screenTap(DashboardPage.CASSETTE,60+i*75,408),"transport key");
  check(!deck.screenTap(DashboardPage.CASSETTE,97,408)&&!deck.screenTap(DashboardPage.CASSETTE,60,355),"key gaps");
  check(android.graphics.BitmapFactory.reads==reads+5,"cache the five deck textures");
  deck.trim(-1);
  deck.loadDeck(context);
  check(android.graphics.BitmapFactory.reads==reads+10,"reload on re-entry");
  deck.trim(-1);
  Canvas scale=tapeFrame(deck,audio,1900);
  check(scale.texts.contains("VU")&&scale.texts.contains("PEAK")&&scale.texts.contains("-36")
    &&scale.texts.contains("-6")&&scale.texts.contains("0")&&!scale.texts.contains("bar"),"audio meter scale");
 }
 static void checkEcoCircle(Canvas c,int height){
  // Measure the outer bezel in screen pixels, after the dashboard viewport transform.
  int cy=Math.round(189*height/480f),radius=Math.round(127*height/480f);
  for(int i=0;i<16;i++){
   double angle=i*Math.PI/8;
   int edge=0;
   for(int r=radius+6;r>=radius-3;r--){
    int x=272+(int)Math.round(r*Math.cos(angle)),y=cy+(int)Math.round(r*Math.sin(angle));
    if(c.pixel(x,y)!=c.pixel(3,cy)){edge=r;break;}
   }
   check(Math.abs(edge-radius)<=2,"ECO dial radius at "+height+" angle "+i+" was "+edge);
  }
 }
 static void eco(String folder)throws Exception{
  PitRenderer r=new PitRenderer();
  r.setPage(DashboardPage.ECO);
  DashboardPage.setCurrent(DashboardPage.ECO);
  r.setTabScroll(DashboardPage.reveal(DashboardPage.ECO,0));
  Telemetry t=new Telemetry();
  // Simulated cruise followed by stop-and-go. Each history bucket uses actual decoded inputs.
  for(int i=0;i<9600;i++){
   int raw=96;
   if(i>=9240){
    double x=(i-9240)*.25;
    raw=(int)(21+290*Math.pow(Math.max(0,Math.sin(.18*x)),4)+38*Math.pow(Math.sin(.72*x),2));
   }
   for(int n=0;n<25;n++)t.hscanJsn(0xc7,0x76,new byte[]{(byte)raw,(byte)(raw>>8),0,0,0,0},i*250);
   boolean stopped=(i>=9312&&i<9368)||(i>=9448&&i<9508);
   t.hscanJsn(0xc7,0x10,new byte[]{0,(byte)(stopped?0:112),0,0},i*250);
  }
  byte[] drive=new byte[40];drive[4]=5;drive[7]=78;t.additional(drive,2430000);
  for(int i=0;i<=120;i++){
   double sec=i*.25, accel=.27+.15*Math.sin(sec*.7)+.068*Math.cos(1.9*sec)
      +.46*Math.exp(-Math.pow((sec-12)/1.3,2))+.31*Math.exp(-Math.pow((sec-23)/1.2,2));
   int raw=(int)(360*accel),rail=(int)(340+accel*1240+65*Math.sin(3*sec)),at=2400000+i*250;
   for(int n=0;n<25;n++)t.hscanJsn(0xc7,0x76,new byte[]{(byte)raw,(byte)(raw>>8),0,0,0,0},at);
   t.hscanJsn(0xc7,0x10,new byte[]{0,(byte)164,0,0},at);
   t.hscanJsn(0xc7,0x2d,new byte[]{(byte)(128+5*Math.sin(1.6*sec)),(byte)(133+2*Math.sin(sec*.3)),0,0,
     (byte)(31+accel*140+7*Math.sin(2.2*sec)),(byte)rail,(byte)(rail>>8),0},at);
   t.hscanJsn(0xc7,0x24,new byte[]{0,0,0,0,0,0,(byte)(162-69*accel+11*Math.cos(1.3*sec)),0},at);
   t.hscanJsn(0xc7,0x2c,new byte[]{(byte)(255*accel),0,0,34,0,0,0,0},at);
  }
  t.hscanJsn(0xc7,0x10,new byte[]{0,(byte)164,0,0},2430000);
  t.hscanJsn(0xc7,0x20,new byte[]{0,0,0,34,0,0,0,0},2430000);
  t.hscanJsn(0xc7,0x12,new byte[]{64,30,0,122,5,0,0,0},2430000);
  t.hscanJsn(0xc7,0x2d,new byte[]{126,-124,0,0,88,50,3,0},2430000);
  t.hscanJsn(0xc7,0x2b,new byte[]{0,0,0,0,0,70,0,0},2430000);
  t.hscanJsn(0xc7,0x24,new byte[]{0,0,0,0,0,0,(byte)149,0},2430000);
  t.hscanJsn(0xc7,0x2c,new byte[]{89,0,0,34,0,0,0,0},2430000);
  for(String lang:new String[]{"ko","en"}){
   UiText.configure(lang,lang);
   for(int height:new int[]{480,425}){
    Canvas c=new Canvas(800,height);
    r.draw(c,800,height,false,t,2430100);
    check(c.texts.contains("82")&&c.texts.contains("2176")&&c.texts.contains("12.5")&&c.texts.contains("km/L")
       &&c.texts.contains("5")&&c.texts.contains(UiText.t("나쁨"))&&c.texts.contains("10.6")
       &&c.texts.contains("−120 s")&&c.texts.contains("378 km")&&c.texts.contains("34.9%")
       &&c.texts.contains(UiText.t("주행 연료비")),"ECO gauge and details "+c.texts);
    check(c.texts.toString().contains(UiText.t("주행 중")+" ")&&c.texts.toString().contains(UiText.t("정차 중")+" ")
      &&!c.texts.toString().contains("2 L ×"),"moving and stopped consumption");
    checkEcoCircle(c,height);
    c.write(folder+"/eco-"+lang+"-"+height+".png");
    check(c.texts.contains("85%")&&c.texts.contains("100%")&&c.texts.contains(UiText.t("효율 지수")),
      "instant vs average "+c.texts);
    check(r.screenTap(DashboardPage.ECO,180,350),"switch to fuel rate");
    Canvas flow=new Canvas(800,height);
    r.draw(flow,800,height,false,t,2430100);
    check(flow.texts.toString().contains("L/h")&&!flow.texts.contains("100%"),"fuel rate graph");
    flow.write(folder+"/eco-rate-"+lang+"-"+height+".png");
    check(r.screenTap(DashboardPage.ECO,80,350),"switch to percentage");
    check(!r.screenTap(DashboardPage.ECO,470,94),"speed readout is passive");
    check(r.screenTap(DashboardPage.ECO,74,185),"open goal");
    check(r.screenTap(DashboardPage.ECO,760,211)&&r.screenTap(DashboardPage.ECO,760,211)
       &&r.screenTap(DashboardPage.ECO,700,211),"adjust goal");
    Canvas draft=new Canvas(800,height);
    r.draw(draft,800,height,false,t,2430100);
    check(draft.texts.contains("14.6 km/L")&&draft.texts.contains("86%")&&draft.texts.contains(UiText.t("완료")),"edit goal "+draft.texts);
    draft.write(folder+"/eco-goal-editor-"+lang+"-"+height+".png");
    check(r.screenTap(DashboardPage.ECO,730,270),"save goal");
    Canvas saved=new Canvas(800,height);
    r.draw(saved,800,height,false,t,2430100);
    check(saved.texts.contains("14.6")&&saved.texts.contains(UiText.t("달성률"))&&saved.texts.contains("86%")
       &&saved.texts.contains("85%")&&saved.texts.contains("100%")&&saved.texts.contains(UiText.t("나쁨")),
       "target independent of comparison "+saved.texts);
    saved.write(folder+"/eco-goal-"+lang+"-"+height+".png");
    check(r.screenTap(DashboardPage.ECO,74,185)&&r.screenTap(DashboardPage.ECO,600,270),"disable goal");
    Canvas off=new Canvas(800,height);
    r.draw(off,800,height,false,t,2430100);
    check(off.texts.contains(UiText.t("설정하기"))&&!off.texts.contains("14.6"),"goal off");
    check(!r.screenTap(DashboardPage.ECO,41,75),"gauge is not a back button");
    check(r.screenTap(DashboardPage.ECO,700,440),"open engine graph");
    c=new Canvas(800,height);
    r.draw(c,800,height,false,t,2430100);
    check(c.texts.contains("82")&&c.texts.contains("2176")&&c.texts.contains("81.8")
      &&c.texts.contains("12.5")&&c.texts.contains("−30 s")&&c.texts.contains("34.9"),"ECO readings "+c.texts);
    c.write(folder+"/eco-engine-"+lang+"-"+height+".png");
    check(r.screenTap(DashboardPage.ECO,41,75),"back to ECO");
   }
  }
  UiText.configure("ko","ko");
  // Reuse one cruise fixture and change only its fuel flow to check the whole ring.
  int[] rates={110,147,185};
  String[] grades={"좋음","중간","나쁨"};
  String[] keys={"good","fair","poor"};
  Canvas comparison=new Canvas(816,270);
  for(int k=0;k<3;k++){
   for(int j=0;j<100;j++)t.hscanJsn(0xc7,0x76,new byte[]{(byte)rates[k],0,0,0,0,0},2430100);
   Canvas graded=new Canvas(800,480);
   r.draw(graded,800,480,false,t,2430100);
   check(graded.texts.contains(grades[k]),"efficiency grade "+graded.texts);
   for(int x:new int[]{155,389}){
    int rgb=graded.pixel(x,189),red=(rgb>>16)&255,green=(rgb>>8)&255,blue=rgb&255;
    check(k==0?green>red+80:k==1?red>220&&green>185&&blue<145:red>green+65&&green>blue,
       "efficiency colour "+k+" at "+x);
   }
   graded.write(folder+"/eco-"+keys[k]+".png");
   comparison.save();
   comparison.translate(k*272-136,-54);
   comparison.clipRect(136,54,408,324);
   r.draw(comparison,800,480,false,t,2430100);
   comparison.restore();
  }
  comparison.write(folder+"/eco-grades.png");
  Telemetry cut=new Telemetry();
  for(int i=0;i<100;i++)cut.hscanJsn(0xc7,0x76,new byte[6],0);
  cut.hscanJsn(0xc7,0x10,new byte[]{0,120,0,0},0);
  Canvas missing=new Canvas(800,480);
  r.draw(missing,800,480,false,cut,100);
  check(missing.texts.contains("평균 연비 대기")&&!missing.texts.contains("좋음"),"no comparison without average");
  cut.hscanJsn(0xc7,0x12,new byte[]{64,30,0,122,5,0,0,0},100);
  Canvas oemOnly=new Canvas(800,480);
  r.draw(oemOnly,800,480,false,cut,100);
  check(oemOnly.texts.contains("평균 연비 대기"),"factory average cannot supply the session average");
  for(int j=0;j<100;j++)cut.hscanJsn(0xc7,0x76,new byte[]{100,0,0,0,0,0},105);
  cut.hscanJsn(0xc7,0x10,new byte[]{0,120,0,0},105);
  for(int j=0;j<100;j++)cut.hscanJsn(0xc7,0x76,new byte[6],110);
  Canvas coast=new Canvas(800,480);
  r.draw(coast,800,480,false,cut,110);
  check(coast.texts.contains("∞")&&coast.texts.contains("좋음"),"fuel cut");
  coast.write(folder+"/eco-coast.png");
  cut.hscanJsn(0xc7,0x10,new byte[4],120);
  Canvas stopped=new Canvas(800,480);
  r.draw(stopped,800,480,false,cut,120);
  for(String grade:grades)check(!stopped.texts.contains(grade),"idle must clear grade");
  int blueRim=stopped.pixel(155,189);
  check((blueRim&255)>((blueRim>>16)&255),"idle gauge returns to blue");
  Canvas expired=new Canvas(800,480);
  r.draw(expired,800,480,false,cut,2000);
  check(!expired.texts.contains("∞")&&!expired.texts.contains("좋음"),"stale gauge");
  check(!r.screenTap(DashboardPage.ECO,700,334),"trip stats are not buttons");
  check(!r.screenTap(DashboardPage.ECO,230,440),"fuel chart stays on gauge");
  check(r.screenTap(DashboardPage.ECO,610,130),"open fuel price");
  check(r.screenTap(DashboardPage.ECO,745,207),"increase fuel price");
  Canvas editor=new Canvas(800,480);
  r.draw(editor,800,480,false,t,2430100);
  check(editor.texts.contains("₩1,750/L")&&editor.texts.contains("나쁨")&&editor.texts.contains("−120 s"),"edit price alongside gauge");
  editor.write(folder+"/eco-editor.png");
  check(r.screenTap(DashboardPage.ECO,701,265),"close editor");
  check(!r.screenTap(DashboardPage.ECO,745,207),"fuel summary does not reopen the price editor");
  check(r.screenTap(DashboardPage.ECO,700,440),"open graph after editing");
  Canvas stale=new Canvas(800,480);
  r.draw(stale,800,480,false,t,2432000);
  check(stale.texts.contains("—")&&!stale.texts.contains("81.8")&&!stale.texts.contains("2176"),"ECO expiry");
  stale.write(folder+"/eco-expired.png");
  Canvas empty=new Canvas(800,480);
  r.draw(empty,800,480,false,t,2461000);
  check(!empty.texts.contains("81.8") && !empty.texts.contains("34.9"),"empty ECO page");
  int changed=0;
  for(int y=109;y<450;y++)for(int x=189;x<738;x++)if(stale.pixel(x,y)!=empty.pixel(x,y))changed++;
  check(changed>2000,"recent chart remains visible while the live fields expire");
  t.clear();
  Canvas reset=new Canvas(800,480);
  r.draw(reset,800,480,false,t,2432000);
  for(int y=109;y<450;y++)for(int x=189;x<738;x++)
   check(reset.pixel(x,y)==empty.pixel(x,y),"ignition reset clears all traces");
  DashboardPage.setCurrent(DashboardPage.OVERVIEW);
 }
 public static void main(String[] args)throws Exception{
  {
   PitRenderer nav=new PitRenderer();
   for(String lang:new String[]{"ko","en","ko","en"}){
    UiText.configure(lang,lang);
    for(boolean twelve:new boolean[]{false,true,true,false}){
     Canvas header=new Canvas(800,480);nav.setClock12(twelve);
     nav.draw(header,800,480,false,new Telemetry(),1000);
     check(!header.texts.contains("KO")&&!header.texts.contains("EN"),"language choice lives in settings, not the header");
     check(header.texts.contains(UiText.t("게이지")),"tab follows language changes");
     header.write(args[0]+"/top-"+lang+"-"+twelve+".png");
     for(int count=1;count<=2;count++){
      DashboardPage.shortcuts(count,DashboardPage.REAR,DashboardPage.REAR,DashboardPage.HOME);
      nav.setListOpen(true);Canvas menu=new Canvas(800,480);
      nav.draw(menu,800,480,false,new Telemetry(),1000);
      check(menu.texts.contains(UiText.t("설정"))&&menu.texts.contains(UiText.t("휴대폰")),"unpinning preserves controls");
      check(menu.texts.contains(UiText.t("홈"))==(count==1),"only secondary buttons have labels");
      for(int id:DashboardPage.shown())check(java.util.Collections.frequency(menu.texts,UiText.t(DashboardPage.NAMES[id]))==1,"one tile per page "+id);
      menu.write(args[0]+"/picker-"+lang+"-"+count+".png");
      nav.setListOpen(false);
     }
     check((header.texts.contains("AM")||header.texts.contains("PM"))==twelve,"clock responds immediately to format switch");
    }
   }
  }
  EntryChecks.lazyOverview();
  eco(args[0]);
  check(android.graphics.BitmapFactory.reads==0&&!TpmsCar.hasSide(),"ECO works without car artwork");
  UiText.configure("en","en");
  TpmsCar.load(new android.content.Context());TpmsCar.load(new android.content.Context());
  check(android.graphics.BitmapFactory.reads==1,"car artwork shared across displays");
  TpmsCar.showSide(new android.content.Context(),true);TpmsCar.showSide(new android.content.Context(),true);
  check(android.graphics.BitmapFactory.reads==2&&TpmsCar.hasSide(),"load side artwork once on demand");
  PitRenderer intro=new PitRenderer();
  for(int height:new int[]{480,425}){
   float scale=height/480f;
   int x=400+Math.round(31*scale),y=Math.round(163*scale);
   Canvas c=new Canvas(800,height);
   intro.drawIntro(c,800,height,0);
   check(c.pixel(x,y)==0xff020509,"start dark");
   intro.drawIntro(c,800,height,.67f);
   int inset=c.pixel(x,y);
   check(((inset>>16)&255)>190&&(inset&255)<80,"red N inset");
   check((c.pixel(400-Math.round(85*scale),y)&255)>170,"chrome face");
   check((c.pixel(400,Math.round(335*scale))&255)>110,"connected script baseline");
   check((c.pixel(400-Math.round(26*scale),Math.round(328*scale))&255)<90,"open o counter");
   check(c.texts.isEmpty(),"badge is independent of font and locale");
   check(c.save()==1,"balanced startup canvas");c.restore();
   c.write(args[0]+"/startup-"+height+".png");
   Canvas live=new Canvas(800,height);
   live.drawColor(0xffffffff);intro.drawIntro(live,800,height,.905f);
   int mid=live.pixel(x,y)&255;
   check(mid>110&&mid<150,"dashboard fade");
   live.drawColor(0xffffffff);intro.drawIntro(live,800,height,1);
   check(live.pixel(x,y)==0xffffffff,"live page uncovered");
  }
  UiText.configure("ko","ko");
  VehicleProfile prof=VehicleProfile.VELOSTER_N;
  FloatPanel.skin=FloatPanel.N_STYLE;
  Canvas oneCell=new Canvas(248,128);
  FloatPanel.drawCell(oneCell,FloatPanel.CARD,3,FloatPanel.example(),FloatPanel.QUAD_P,FloatPanel.NUM,0,1000);
  check(oneCell.texts.contains("37")&&oneCell.texts.contains("35")&&!oneCell.texts.contains("32°"),"compact tyre readings");
  oneCell.write(args[0]+"/tpms-card.png");
  check((oneCell.pixel(124,53)&255)>160&&(oneCell.pixel(124,88)&255)<120,"compact tyre illustration");
  int oldShape=FloatPanel.shape,oldN=FloatPanel.count,oldSize=FloatPanel.size,oldContent=FloatPanel.content;
  FloatPanel.shape=FloatPanel.CARD;FloatPanel.count=1;FloatPanel.size=3;FloatPanel.content=FloatPanel.CUSTOM;
  FloatPanel.cells[0]=FloatPanel.QUAD_P;
  Telemetry.Sample[] testTyres=FloatPanel.example();
  check(!FloatPanel.tapTyre(50,4,prof,testTyres)&&FloatPanel.tapTyre(50,69,prof,testTyres),"tap float readings only");
  check(FloatPanel.shownSignal(0,prof,testTyres)==FloatPanel.QUAD_T,"float heat");
  Canvas compactHeat=new Canvas(248,128);
  FloatPanel.draw(compactHeat,FloatPanel.CARD,1,3,testTyres,prof,1000);
  check(compactHeat.texts.contains("32")&&compactHeat.texts.contains("28"),"float temperature grid");
  compactHeat.write(args[0]+"/tpms-temperature.png");
  check(FloatPanel.tapTyre(50,69,prof,testTyres)&&FloatPanel.shownSignal(0,prof,testTyres)==FloatPanel.QUAD_P,"float back");
  FloatPanel.shape=oldShape;FloatPanel.count=oldN;FloatPanel.size=oldSize;FloatPanel.content=oldContent;
  FloatPanel.cells[0]=Telemetry.BAT_VOLTAGE;
  int[][] presets={{Telemetry.BAT_VOLTAGE},{7,0,8,Telemetry.BOOST},{1,2,Telemetry.INTAKE,Telemetry.AMBIENT},
                   {Telemetry.TPMS_FL,Telemetry.TPMS_FR,Telemetry.TPMS_RL,Telemetry.TPMS_RR}};
  for(int i=0;i<4;i++){
   FloatPanel.applyPreset(0);
   FloatPanel.selectContent(i);
   check(FloatPanel.skin==FloatPanel.N_STYLE,"N look retained");
   for(int k=0;k<presets[i].length;k++)check(FloatPanel.signal(k,prof)==presets[i][k],"content "+i+" slot "+k);
   for(int layout=0;layout<3;layout++){
    FloatPanel.applyPreset(layout);
    int n=FloatPanel.count,shape=FloatPanel.shape;
    for(int z=0;z<4;z++){
     int w=FloatPanel.width(shape,n,z),h=FloatPanel.height(shape,n,z);
     Canvas preview=new Canvas(w,h);
     FloatPanel.drawStill(preview,shape,n,z,FloatPanel.example(),prof,1000);
     check(preview.save()==1,"balanced floating canvas");preview.restore();
     if(i==FloatPanel.TYRES){
      check(preview.texts.toString().contains("35")&&preview.texts.toString().contains("37"),"all wheel pressures");
      if(n==1)check(FloatPanel.signal(0,prof)==FloatPanel.QUAD_P,"mini fits four wheels");
     }
     Canvas live=new Canvas(w,h);
     FloatPanel.tick(n,z,FloatPanel.example(),prof,1050);
     FloatPanel.draw(live,shape,n,z,FloatPanel.example(),prof,1050);
     int built=FloatPanel.layerBuilds;
     FloatPanel.draw(live,shape,n,z,FloatPanel.example(),prof,1150);
     check(FloatPanel.layerBuilds==built,"reuse static artwork");
     Canvas empty=new Canvas(w,h);
     FloatPanel.draw(empty,shape,n,z,new Telemetry.Sample[Telemetry.LABELS.length],prof,2000);
     check(empty.texts.contains("—")&&!empty.texts.contains("35"),"no cached samples");
    }
   }
  }
  for(int shape:FloatPanel.FORMS){
   FloatPanel.shape=shape;
   int n=FloatPanel.count=FloatPanel.fitCount(shape,4);
   for(int id=0;id<4;id++){
    FloatPanel.selectContent(id);
    Canvas c=new Canvas(FloatPanel.width(shape,n,1),FloatPanel.height(shape,n,1));
    FloatPanel.drawStill(c,shape,n,1,FloatPanel.example(),prof,1000);
    for(String text:c.texts)check(!text.contains("NaN")&&!text.contains("Infinity"),"finite floating labels");
   }
  }
  FloatPanel.selectContent(999);
  check(FloatPanel.content==FloatPanel.CUSTOM&&FloatPanel.signal(0,prof)==Telemetry.BAT_VOLTAGE,"restore custom");
  FloatPanel.applyPreset(4);
  check(FloatPanel.skin==FloatPanel.N_STYLE,"music retains the N look");
  check(FloatPanel.musicShown()&&FloatPanel.musicOnly(FloatPanel.shape,FloatPanel.count),"music preset without telemetry");
  check(FloatPanel.restoredCount(FloatPanel.CARD,0)==4,"only music accepts zero cells");
  for(int n=0;n<=2;n++){
   check(FloatPanel.restoredCount(FloatPanel.MUSIC,n)==n,"restore player or mixed card");
   check(FloatPanel.cellRects(FloatPanel.MUSIC,n,1).length==n,"only real cells are editable");
  }
  check(FloatPanel.rows(FloatPanel.MUSIC,0)==0,"no gauge rows");
  FloatPanel.musicStrip=true;
  Telemetry.Sample[] high=FloatPanel.example().clone();
  high[0]=new Telemetry.Sample(7900,true,false,true,false,0);
  high[8]=new Telemetry.Sample(2,true,false,true,false,0);
  MediaState solo=new MediaState();
  solo.update(1,true,"Drive",true,"Artist",true,12000,true,190000,false,100);
  solo.playback(1,1);
  FloatPanel.music(solo.snapshot(1100),new android.graphics.Bitmap(180,90));
  for(int z=0;z<FloatPanel.SIZES.length;z++){
   FloatPanel.size=z;
   int w=FloatPanel.width(FloatPanel.MUSIC,0,z),h=FloatPanel.height(FloatPanel.MUSIC,0,z);
   check(w==Math.round(276*FloatPanel.SIZES[z])&&h==Math.round(92*FloatPanel.SIZES[z]),"player scales without extra strip");
   check(FloatPanel.presetMatch(4),"player remains selected after resize");
   Canvas preview=new Canvas(w,h),player=new Canvas(w,h);
   FloatPanel.drawStill(preview,FloatPanel.MUSIC,0,z,FloatPanel.example(),prof,1100);
   FloatPanel.draw(player,FloatPanel.MUSIC,0,z,high,prof,1100);
   check(player.texts.size()==4&&player.texts.contains("Drive")&&player.texts.contains("Artist")&&
       player.texts.contains("Bluetooth")&&player.texts.contains("0:12 / 3:10"),"only song information");
   check(player.texts.equals(preview.texts),"player preview matches live information");
   for(int x=0;x<w;x++)for(int y=0;y<h;y++)
    check(preview.pixel(x,y)==player.pixel(x,y),"no shift border or vehicle overlay");
   FloatPanel.tick(0,z,high,prof,1100);
   check(!FloatPanel.tick(0,z,FloatPanel.example(),prof,1210),"ignore shift flash when only music is visible");
  }
  solo.playback(1,0);FloatPanel.music(solo.snapshot(1300),null);
  check(FloatPanel.tick(0,3,high,prof,1300),"pause refresh");
  solo.update(1,false,null,false,null,false,-1,true,200000,false,1400);
  FloatPanel.music(solo.snapshot(1400),null);
  check(FloatPanel.tick(0,3,high,prof,1400),"duration update without changing position");
  solo.update(1,true,"A very long song name which has to scroll",false,null,false,-1,false,-1,false,1500);
  FloatPanel.music(solo.snapshot(1500),null);
  Canvas longSong=new Canvas(276,92);
  FloatPanel.draw(longSong,FloatPanel.MUSIC,0,1,high,prof,1500);
  check(!longSong.texts.contains("Artist")&&!longSong.texts.contains("0:12 / 3:20"),"clear stale fields");
  check(longSong.save()==1,"restore clip after scrolling");longSong.restore();
  FloatPanel.tick(0,1,high,prof,1500);
  check(FloatPanel.tick(0,1,high,prof,3200),"long titles keep scrolling");
  FloatPanel.music(null,null);
  Canvas idlePlayer=new Canvas(276,92);
  FloatPanel.draw(idlePlayer,FloatPanel.MUSIC,0,1,high,prof,3500);
  check(idlePlayer.texts.contains("재생 중인 곡 없음")&&!idlePlayer.texts.contains("Bluetooth"),"empty player");
  FloatPanel.musicStrip=false;
  for(int source=0;source<MediaState.ACTIONS.length;source++){
   MediaState audio=new MediaState();
   audio.update(source,true,"Studio",true,"Veloster",true,7000,true,48000,false,100);
   android.graphics.Bitmap art=new android.graphics.Bitmap(200,100);
   for(int state:new int[]{1,0,1}){
    audio.playback(source,state);
    MediaState.Snapshot snap=audio.snapshot(state==0?3100:5100);
    check(snap.playState==state,"player state");
    FloatPanel.music(snap,art);
    Canvas song=new Canvas(262,118);
    FloatPanel.drawStill(song,FloatPanel.MUSIC,2,1,FloatPanel.example(),prof,5100);
    check(song.texts.contains("Studio")&&song.texts.contains("Veloster"),"artist and title");
    check(song.texts.contains("0:07 / 0:48"),"no clock jump on state-only update");
   }
   audio.update(source,true,"Second",false,null,false,-1,false,-1,false,6100);
   MediaState.Snapshot next=audio.snapshot(6300);
   check(next.title.equals("Second")&&next.artist.isEmpty()&&!next.hasProgress(),"track change clears old timing");
   audio.update(source,false,null,false,null,false,-1,false,-1,true,7000);
   FloatPanel.music(audio.snapshot(7100),null);
   Canvas stopped=new Canvas(262,118);
   FloatPanel.drawStill(stopped,FloatPanel.MUSIC,2,1,FloatPanel.example(),prof,7100);
   check(stopped.texts.contains("재생 중인 곡 없음"),"inactive player");
  }
  FloatPanel.music(null,null);
  for(String language:new String[]{"ko","en"})for(int height:new int[]{480,425}){
   UiText.configure(language,language);
   PitRenderer apex=new PitRenderer();apex.setPage(DashboardPage.APEX);
   check(!apex.screenTap(DashboardPage.APEX,414,87)&&!apex.screenTap(DashboardPage.APEX,787,87)
       &&!apex.screenTap(DashboardPage.APEX,601,115),"only tab strip responds");
   Telemetry data=fixture();
   for(int i=0;i<3;i++){
    check(apex.screenTap(DashboardPage.APEX,477+i*124,87),"apex tab tap");
    if(i==2)check(apex.screenTap(DashboardPage.APEX,656,143),"select top view");
    for(int time:new int[]{1000,2101,61000}){
     Canvas c=new Canvas(800,height);apex.draw(c,800,height,false,data,time);
     for(String t:c.texts){
      if(language.equals("en"))check(!t.matches(".*[가-힣].*"),"Apex English: "+t);
      check(!t.contains("NaN")&&!t.contains("Infinity"),"Apex suppresses invalid numbers");
     }
     if(time==1000){
      check(c.texts.contains("75")&&c.texts.contains("2190")&&c.texts.contains("3"),"Apex primary values");
      if(i==0)check(c.texts.contains("+13.5")&&c.texts.contains("21"),"Apex wheel angle and throttle");
      if(i==1)check(c.texts.contains("−10 s")&&c.texts.contains("PS"),"Apex engine history");
      if(i==2&&height==480){
       check((c.pixel(601,192)&255)>160&&(c.pixel(601,260)&255)<120,"paint and windscreen in Tyres");
       check(c.pixel(540,216)==0xff96e6ff&&c.pixel(662,325)==0xff96e6ff,"live pressure indicators");
      }
      if(i==2)check(c.texts.contains("14.20 V")&&c.texts.contains("37")&&c.texts.contains("RR"),"Apex battery and tyres");
     }else{
      check(!c.texts.contains("2190")&&!c.texts.contains("+13.5"),"Apex continuous streams time out");
      if(time==61000)check(c.texts.contains("75")&&(i!=2||c.texts.contains("14.20 V")&&c.texts.contains("37")),"Apex holds speed, battery and tyres");
     }
    }
    apex.trim(-1);
   }
   Canvas empty=new Canvas(800,height);apex.draw(empty,800,height,false,new Telemetry(),80000);
   check(empty.texts.contains("RR")&&empty.texts.contains("—")&&!empty.texts.contains("75"),"panel survives cache trim, no placeholder measurements");
  }
  PitRenderer tyreView=new PitRenderer();tyreView.setPage(DashboardPage.APEX);
  tyreView.screenTap(DashboardPage.APEX,725,87);
  Telemetry low=fixture();
  byte[] a=new byte[40];a[22]=1;a[29]=24;a[31]=29;a[33]=35;a[35]=(byte)255;
  low.additional(a,1000);
  Canvas side=new Canvas(800,480);tyreView.draw(side,800,480,false,low,1000);
  side.write(args[0]+"/side-warning.png");
  check(side.pixel(438,182)==0xffff3956&&side.pixel(619,182)==0xffffb94a
     &&side.pixel(438,337)==0xff96e6ff&&side.pixel(619,337)==0xff9eb7ca,"side warning positions");
  check((side.pixel(600,267)&255)>150,"side illustration");
  check(tyreView.screenTap(DashboardPage.APEX,738,143),"select numbers");
  tyreView.trim(-1);
  Canvas numbers=new Canvas(800,480);tyreView.draw(numbers,800,480,false,low,1000);
  numbers.write(args[0]+"/numbers-warning.png");
  check(numbers.pixel(445,183)==0xffff3956&&numbers.pixel(630,183)==0xffffb94a
     &&numbers.pixel(445,292)==0xff96e6ff&&numbers.pixel(630,292)==0xff9eb7ca,"numeric warning positions survive trim");
  for(Canvas c:new Canvas[]{side,numbers})check(c.texts.contains("24")&&c.texts.contains("29")&&c.texts.contains("35")
     &&c.texts.contains("—")&&!c.texts.contains("255"),"valid readings with missing rear tyre");
  check(tyreView.screenTap(DashboardPage.APEX,656,143),"select overhead");
  Canvas alert=new Canvas(800,480);tyreView.draw(alert,800,480,false,low,1000);
  check(alert.pixel(540,216)==0xffff3956&&alert.pixel(662,216)==0xffffb94a,"different front warnings");
  check(alert.pixel(540,325)==0xff96e6ff&&alert.pixel(662,325)==0xff9eb7ca,"normal and unknown rear tyre");
  check(!alert.texts.contains("255")&&alert.texts.contains("24")&&alert.texts.contains("29"),"only valid pressure values");
  alert.write(args[0]+"/tpms-warning.png");
  TpmsCar.showSide(new android.content.Context(),false);
  check(!TpmsCar.hasSide(),"release the side illustration on page exit");
  check(tyreView.screenTap(DashboardPage.APEX,574,143),"select side view");
  Canvas fallback=new Canvas(800,480);tyreView.draw(fallback,800,480,false,low,1000);
  check(fallback.pixel(540,216)==0xffff3956&&fallback.texts.contains("29"),"fallback to overhead if side is unavailable");
  TpmsCar.showSide(new android.content.Context(),true);
  for(int x:new int[]{574,656,738}){
   check(tyreView.screenTap(DashboardPage.APEX,x,143),"each tyre layout responds");
   Canvas missing=new Canvas(800,480);tyreView.draw(missing,800,480,false,new Telemetry(),80000);
   check(missing.texts.contains("—")&&!missing.texts.contains("24")&&!missing.texts.contains("29"),"no invented tyre data");
  }
  Telemetry warm=fixture();
  warm.enableTyreTemperature(true);
  byte[] heat=new byte[23];heat[0]=98;heat[1]=(byte)192;heat[2]=11;
  heat[3]=heat[4]=(byte)255;
  for(int k=0;k<4;k++){heat[7+k*4]=(byte)165;heat[8+k*4]=(byte)(84-2*k);heat[9+k*4]=1;}
  check(warm.tyreReply(warm.tyreSession(),heat,1000),"temperature sample");
  UiText.configure("ko","ko");
  for(int x:new int[]{574,656,738}){
   tyreView.screenTap(DashboardPage.APEX,x,143);
   Canvas liveTyres=new Canvas(800,480);tyreView.draw(liveTyres,800,480,false,warm,1000);
   check(liveTyres.texts.contains("34°C")&&liveTyres.texts.contains("28°C")&&liveTyres.texts.contains("37"),"temperatures with pressures "+liveTyres.texts);
   liveTyres.write(args[0]+"/tyre-heat-"+x+".png");
  }
  PitRenderer controlsView=new PitRenderer();
  controlsView.setPage(DashboardPage.OVERVIEW);
  for(int flags:new int[]{0,2,64,4,66,70,-1,-2,-3}){
   Telemetry controls=fixture();
   byte[] frame=new byte[8];
   if(flags==-2)java.util.Arrays.fill(frame,(byte)255);
   else frame[1]=(byte)(flags==-3?70:flags);
   if(flags!=-1)controls.hscanJsn(0xc7,0x5a,frame,1000);
   if(flags==0)controls.hscanJsn(0xc7,0x5d,new byte[]{3,0,0,0},1000);
   Canvas overviewControls=new Canvas(800,480);
   controlsView.draw(overviewControls,800,480,false,controls,flags==-3?3000:1000);
   int[] masks={2,64,4};
   for(int k=0;k<3;k++){
    String name=Telemetry.LABELS[Telemetry.TCS+k];
    int row=overviewControls.texts.indexOf(name);
    String want=flags==-3?"작동":flags<0?"—":(flags&masks[k])!=0?"작동":"비작동";
    check(row>=0&&want.equals(overviewControls.texts.get(row+1)),name+" flags "+flags+" "+overviewControls.texts);
   }
   if(flags==66)overviewControls.write(args[0]+"/overview-controls.png");
  }
  PitRenderer heatOverview=new PitRenderer();
  heatOverview.setPage(DashboardPage.OVERVIEW);
  Canvas allWheels=new Canvas(800,480);heatOverview.draw(allWheels,800,480,false,warm,1000);
  check(allWheels.texts.contains("psi")&&!allWheels.texts.contains("28°"),"overview pressure first");
  allWheels.write(args[0]+"/tyre-overview-psi.png");
  check(heatOverview.tyreTap(DashboardPage.OVERVIEW,0,Tiles.TIRES),"overview to temperature");
  allWheels=new Canvas(800,480);heatOverview.draw(allWheels,800,480,false,warm,1000);
  check(allWheels.texts.contains("°C")&&allWheels.texts.contains("28")&&allWheels.texts.contains("34"),"overview heat");
  check(heatOverview.tyreTap(DashboardPage.OVERVIEW,0,Tiles.TIRES),"overview back");
  allWheels.write(args[0]+"/tyre-overview.png");
  GaugeLayout wheels=new GaugeLayout();
  for(int k=0;k<4;k++)wheels.set(k,Telemetry.TPMS_FL+k,k%3);
  wheels.set(4,Telemetry.TIRE_TEMP_RL,2);wheels.set(5,Telemetry.TIRE_TEMP_RR,2);
  Canvas cardHeat=new Canvas(800,480);heatOverview.setPage(DashboardPage.GAUGES);heatOverview.setGaugeLayout(wheels);heatOverview.draw(cardHeat,800,480,false,warm,1000);
  check(cardHeat.texts.contains("psi  ·  28°C")&&cardHeat.texts.contains("psi  ·  30°C"),"gauge temperatures");
  cardHeat.write(args[0]+"/tyre-gauges.png");
  wheels.dense(true);
  check(heatOverview.tyreTap(DashboardPage.GAUGES,0,Telemetry.TPMS_FL),"dense gauge tap");
  Canvas denseHeat=new Canvas(800,480);heatOverview.draw(denseHeat,800,480,false,warm,1000);
  check(denseHeat.texts.contains("34")&&denseHeat.texts.contains("psi")&&!denseHeat.texts.contains("psi  ·  32°C"),"dense gauge heat");
  denseHeat.write(args[0]+"/tyre-dense.png");
  GraphLayout lines=new GraphLayout();lines.signal(0,Telemetry.TPMS_FR);lines.signal(1,Telemetry.TIRE_TEMP_RL);
  Canvas graphHeat=new Canvas(800,480);new GraphRenderer().draw(graphHeat,warm,1000,lines);
  check(graphHeat.texts.contains("psi  ·  32°C"),"graph temperatures");
  graphHeat.write(args[0]+"/tyre-graphs.png");
  for(int layout:new int[]{Tiles.F1,Tiles.RACE}){
   int page=layout==Tiles.F1?DashboardPage.F1:DashboardPage.RACE,old=Tiles.picked[layout][0];
   Tiles.picked[layout][0]=Tiles.TIRES;
   PitRenderer compact=new PitRenderer();compact.setPage(page);
   compact.draw(new Canvas(800,480),800,480,layout==Tiles.F1,warm,1000);
   check(compact.tyreTap(page,0,Tiles.TIRES),"tap four tyres "+page);
   if(layout==Tiles.RACE)check(compact.screenTap(page,612,252),"right TPMS to heat");
   Canvas switched=new Canvas(800,480);compact.draw(switched,800,480,layout==Tiles.F1,warm,1000);
   check(switched.texts.contains("28")&&switched.texts.contains("34"),"four temperatures "+page);
   switched.write(args[0]+"/tyre-"+(layout==Tiles.F1?"f1":"race")+".png");
   if(layout==Tiles.RACE){
    check(compact.screenTap(page,604,127),"music on");
    Canvas musicHeat=new Canvas(800,480);compact.draw(musicHeat,800,480,false,warm,1000);
    check(musicHeat.texts.contains("TPMS °C 34 32 28 30"),"compact music tyre line");
    check(!compact.screenTap(page,612,300)&&compact.screenTap(page,612,252),"tap only in music header");
   }
   Tiles.picked[layout][0]=old;
  }
  heatOverview.setGaugeLayout(null);heatOverview.setPage(DashboardPage.OVERVIEW);
  check(heatOverview.tyreTap(DashboardPage.OVERVIEW,0,Tiles.TIRES),"select temperature before the live timeout");
  Canvas expired=new Canvas(800,480);heatOverview.draw(expired,800,480,false,warm,31000);
  check(expired.texts.contains("°C")&&expired.texts.contains("34"),"selected temperature held after 30s");
  check(heatOverview.tyreTap(DashboardPage.OVERVIEW,0,Tiles.TIRES),"can still switch to pressure");
  Canvas staleTyres=new Canvas(800,480);tyreView.draw(staleTyres,800,480,false,warm,31000);
  check(staleTyres.texts.contains("34°C")&&staleTyres.texts.contains("37"),"held temperature and pressure");
  UiText.configure("en","en");
  // circuit and winding share the header and the ranking panel
  final java.util.Map<String,String> prefs=new java.util.HashMap<String,String>();
  prefs.put("token","0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef");
  LapBoard.LIVE.attach(new LapBoard.Store(){public String get(String k){return prefs.get(k);}public void put(String k,String v){if(v==null)prefs.remove(k);else prefs.put(k,v);}});
  final String track=Circuits.id(0);
  LapBoard.LIVE.viewing(track);
  LapBoard.LIVE.sync(new LapBoard.Net(){
   public String[] post(String json){return new String[]{"500","{}"};}
   public String[] get(String q,String token){return new String[]{"200",("{'track':'"+track+"','laps':[{'nick':'벨로스터N','ms':98234,'at':1},{'nick':'trigger','ms':99010,'at':2},{'nick':'레이','ms':101500,'at':3}],"
    +"'sectors':[[{'nick':'trigger','ms':31002}],[{'nick':'레이','ms':36120}],[]],'layout':'est:33333,66667','me':{'nick':'레이','lap':{'ms':101500,'rank':3},'sectors':[null,{'ms':36120,'rank':1},null]}}").replace((char)39,(char)34)};}
  },null,1);
  PitRenderer cir=new PitRenderer();cir.setPage(DashboardPage.CIRCUIT);
  check(cir.screenTap(DashboardPage.CIRCUIT,100,80)&&cir.screenTap(DashboardPage.CIRCUIT,100,182),"pick the first circuit from the list");
  Canvas timer=new Canvas(800,480);cir.draw(timer,800,480,false,fixture(),1000);timer.write(args[0]+"/circuit-timer.png");
  check(timer.texts.contains("LAP —")&&timer.texts.contains(UiText.t("순위")),"circuit header: lap and the ranking button");
  check(cir.screenTap(DashboardPage.CIRCUIT,638,80),"circuit ranking opens");
  Canvas board=new Canvas(800,480);cir.draw(board,800,480,false,fixture(),1000);board.write(args[0]+"/circuit-rank.png");
  check(board.texts.contains("#3")&&board.texts.contains("trigger")&&board.texts.contains(UiText.t("랩"))&&board.texts.contains("S3"),"circuit ranking panel");
  check(cir.screenTap(DashboardPage.CIRCUIT,620,125),"circuit sector tab");
  Canvas sector=new Canvas(800,480);cir.draw(sector,800,480,false,fixture(),1000);sector.write(args[0]+"/circuit-rank-s1.png");
  check(cir.screenTap(DashboardPage.CIRCUIT,407,85),"switch to winding");
  check(cir.screenTap(DashboardPage.CIRCUIT,638,80),"winding ranking opens");
  Canvas roads=new Canvas(800,480);cir.draw(roads,800,480,false,fixture(),1000);roads.write(args[0]+"/winding-rank.png");
  check(roads.texts.contains(UiText.t("완주"))&&roads.texts.contains(UiText.t("코스")),"winding ranking panel");
  cassette(args[0]);AmpPreview.render(args[0]);CarAudioPreview.render(args[0]);
  PitRenderer race=new PitRenderer();race.setRecords(new DriveStats());
  race.setPage(DashboardPage.RACE);
  check(race.screenTap(DashboardPage.RACE,740,142),"speed cell opens music");
  Canvas player=new Canvas(800,480);race.draw(player,800,480,false,fixture(),1000);
  check(player.texts.contains("♪ MEDIA")&&!player.texts.contains("WIPER"),"race music and live-only status");
  check(race.screenTap(DashboardPage.RACE,740,142),"speed cell closes music");
  Canvas drive=new Canvas(800,480);race.draw(drive,800,480,false,fixture(),1000);
  check((drive.pixel(644,246)&255)>140,"race car artwork");
  check(!drive.texts.contains("♪ MEDIA")&&drive.texts.contains("RATE")&&!drive.texts.contains("TORQUE"),"steering rate restored");
  for(int page:new int[]{DashboardPage.GRAPHS,DashboardPage.RECORDS,DashboardPage.RACE,DashboardPage.LAMBDA,
      DashboardPage.TACHO,DashboardPage.NIGHT,DashboardPage.HUD,DashboardPage.GCIRCLE,DashboardPage.WARP,DashboardPage.CASSETTE,
      DashboardPage.DRAG,DashboardPage.SHOW,DashboardPage.CIRCUIT,DashboardPage.TAXI}){
   PitRenderer dial=new PitRenderer();dial.setPage(page);
   if(page==DashboardPage.TAXI)dial.setTaxi(new TaxiMeter(),Float.NaN,12,false,-1);
   if(page==DashboardPage.GRAPHS)dial.setGraphLayout(new GraphLayout());
   for(Telemetry data:new Telemetry[]{new Telemetry(),fixture()}){
    Canvas view=new Canvas(800,480);dial.draw(view,800,480,false,data,1000);
    check(view.save()==1,"balanced layout canvas "+page);view.restore();
    if(page==DashboardPage.CIRCUIT)check(view.texts.contains("LAP —"),"GPS wait panel");
    if(page==DashboardPage.TAXI){
     check(view.texts.contains("Vacant")&&view.texts.contains("4,800")&&view.texts.contains("0"),"vacant base and zero extra");
     checkWon(view,"4,800");
    }
    for(String t:view.texts){
     check(!t.contains("NaN")&&!t.contains("Infinity"),"non-finite display on page "+page);
     check(!t.matches(".*[가-힣].*"),"untranslated on page "+page+" "+t);
    }
   }
  }
  for(String lang:new String[]{"ko","en"}){
   UiText.configure(lang,lang);
   TaxiMeter idle=new TaxiMeter();
   PitRenderer waiting=new PitRenderer();waiting.setPage(DashboardPage.TAXI);
   for(int region:new int[]{TaxiMeter.KOREA,TaxiMeter.JAPAN}){
    idle.setRegion(region);idle.reset();waiting.loadTaxi(new android.content.Context(),region);
    for(int state=0;state<3;state++){
     if(state>0)idle.cycleAvailability();
     for(int hour:new int[]{12,22,23,2,4}){
      waiting.setTaxi(idle,0,hour,false,-1);
      Canvas preview=new Canvas(800,480);waiting.draw(preview,800,480,false,fixture(),1000);
      String price=Fmt.f("%,d",idle.startingFare(hour));
      if(region==TaxiMeter.KOREA){
       checkWon(preview,price);
       check(preview.texts.contains(price+(lang.equals("ko")?"원":"")),"base breakdown previews the night fare");
      }else check(preview.texts.contains(price),"Japanese waiting fare includes the current surcharge");
      check(idle.fare()==0&&idle.startWall()==0&&idle.elapsedMs()==0,"rendering a waiting fare never starts the meter");
     }
    }
   }
  }
  UiText.configure("en","en");
  UiText.configure("ko","ko");
  TaxiMeter launched=new TaxiMeter();
  launched.startOnLaunch(23,1000);
  for(int j=0;j<100;j++)launched.update(0,100,23);
  PitRenderer firstTaxi=new PitRenderer();
  firstTaxi.setPage(DashboardPage.TAXI);
  firstTaxi.setTabScroll(DashboardPage.reveal(DashboardPage.TAXI,0));
  firstTaxi.loadTaxi(new android.content.Context(),TaxiMeter.KOREA);
  firstTaxi.setTaxi(launched,0,23,false,-1);
  Canvas fromLaunch=new Canvas(800,480);
  firstTaxi.draw(fromLaunch,800,480,false,fixture(),11000);
  checkWon(fromLaunch,"6,700");
  check(launched.elapsedMs()==10000&&fromLaunch.texts.contains("주행"),"taxi first display includes initial idle");
  fromLaunch.write(args[0]+"/taxi-launch.png");
  UiText.configure("en","en");
  TaxiMeter ride=new TaxiMeter();ride.setRegion(TaxiMeter.JAPAN);
  // Go through the real frame dispatcher. The lap math alone cannot prove that
  // it receives fixes or that independent off-screen counters get any ticks.
  {
   PitRenderer background=new PitRenderer();Telemetry data=fixture();
   background.activePages(1<<DashboardPage.OVERVIEW);
   for(int second=1;second<=4;second++){
    data.speed(90,second*1000);
    background.draw(new Canvas(800,480),800,480,false,data,second*1000);
   }
   background.activePages(1<<DashboardPage.WARP);
   background.setPage(DashboardPage.WARP);
   Canvas cold=new Canvas(800,480);background.draw(cold,800,480,false,data,4800);
   check(cold.texts.contains("0.0 km"),"unpinned warp accumulated distance "+cold.texts);
   background.trim(-1);background.activePages(0);
   background.activePages((1<<DashboardPage.WARP)|(1<<DashboardPage.CIRCUIT));
   background.setPage(DashboardPage.OVERVIEW);
   for(int second=1;second<=4;second++){
    data.speed(90,second*1000);
    background.draw(new Canvas(800,480),800,480,false,data,second*1000);
   }
   background.setPage(DashboardPage.WARP);
   Canvas distance=new Canvas(800,480);background.draw(distance,800,480,false,data,4800);
   check(distance.texts.contains("0.1 km"),"warp distance while off screen "+distance.texts);
   double[] origin=Circuits.start(0);
   TrackPath route=new TrackPath(Circuits.outline(0,origin[0],origin[1]));
   for(int n=-1;n<=1;n+=2){
    double[] pos=route.at(n*12);
    GpsFix.set(origin[0]+pos[1]/110540,origin[1]+pos[0]/(111320*Math.cos(Math.toRadians(origin[0]))),3);
    GpsFix.at-=n<0?1000:0;
    background.draw(new Canvas(800,480),800,480,false,data,5000+n*500);
   }
   background.setPage(DashboardPage.CIRCUIT);
   Canvas timing=new Canvas(800,480);background.draw(timing,800,480,false,data,6000);
   check(timing.texts.contains("LAP 1"),"native circuit did not receive crossing "+timing.texts);
   GpsFix.at-=6000;
   Canvas lost=new Canvas(800,480);background.draw(lost,800,480,false,data,12000);
   check(lost.texts.contains("LAP —"),"native clock continued across stale fix");
   DashboardPage.setCurrent(DashboardPage.CIRCUIT);
   background.setTabScroll(DashboardPage.reveal(DashboardPage.CIRCUIT,0));
   check(background.screenTap(DashboardPage.CIRCUIT,410,85),"enter open roads");
   for(String language:new String[]{"ko","en"}){
    UiText.configure(language,language);
    for(int i=0;i<6;i++){
     check(background.screenTap(DashboardPage.CIRCUIT,610,132+61*i),"choose road");
     if(i==0)GpsFix.set(37.601397,127.493013,6);
     if(i==1)GpsFix.set(38.089075,128.426802,5);
     Canvas road=new Canvas(800,480);background.draw(road,800,480,false,data,12010);
     check(road.texts.contains("A")&&road.texts.contains("B")&&!road.texts.contains("LAP —"),"open road view");
     check(road.texts.contains(UiText.t(i<=1?"구간 내 위치":"구간 밖")),"road GPS "+road.texts);
     check(road.texts.contains(UiText.t("섹터 끝까지"))&&road.texts.contains(UiText.t("코스 끝까지")),"sector labels");
     if(i==0){
      check(road.texts.contains("S1 / 4")&&road.texts.contains("6.11 km"),"at A "+road.texts);
      check(background.screenTap(DashboardPage.CIRCUIT,300,85),"reverse drive");
      Canvas rev=new Canvas(800,425);background.draw(rev,800,425,false,data,12011);
      check(java.util.Collections.frequency(rev.texts,"0 m")==2,"at reverse destination "+rev.texts);
     }
     if(i==1)check(road.texts.contains("S3 / 5")&&road.texts.contains("4.36 km"),"middle of road "+road.texts);
     if(i>1)check(road.texts.toString().contains("— / "),"clear sector outside road");
     road.write(args[0]+"/drive-"+language+"-"+i+".png");
     check(road.texts.contains(UiText.t("전방 200 m")),"overview control");
     check(background.screenTap(DashboardPage.CIRCUIT,220,204),"zoom open road");
     Canvas zoom=new Canvas(800,480);background.draw(zoom,800,480,false,data,12011);
     check(zoom.texts.contains(UiText.t("전체 보기")),"tap again for overview");
     if(i==0)check(java.util.Collections.frequency(zoom.texts,"0 m")==3,"no wrap at A");
     if(i==1)check(zoom.texts.contains("200 m")&&zoom.texts.contains("4.36 km"),"zoom does not change remaining distance");
     if(i>1)check(zoom.texts.contains(UiText.t("미리보기")+"  200 m"),"off-route preview");
     zoom.write(args[0]+"/ahead-"+language+"-"+i+".png");
     check(background.screenTap(DashboardPage.CIRCUIT,413,310),"return to open road overview");
     if(i==1){
      check(background.screenTap(DashboardPage.CIRCUIT,636,85),"open rankings");
      check("hangye_ab".equals(DriveBoard.LIVE.requested()),"rank direction");
      DriveBoard.LIVE.attach(new DriveBoard.Store(){
       public String read(String key){return key.equals("drive.hangye_ab")?"2,3,3,4,2,2":null;}
       public void write(String key,String value){}
      });
      DriveBoard.Board mock=new DriveBoard.Board(6);
      for(int j=0;j<6;j++){
       mock.names[j]=new String[]{"BlueN","레드라인","Veloster","달구름","Ndriver","아침바다"};
       mock.values[j]=new int[]{20+j,17,17,12,8,5};mock.ranks[j]=new int[]{1,2,2,4,5,6};mock.mine[j]=7;
      }
      DriveBoard.LIVE.received("hangye_ab",mock,null);
      check(background.screenTap(DashboardPage.CIRCUIT,657,120),"select S3");
      Canvas rank=new Canvas(800,480);background.draw(rank,800,480,false,data,12012);
      check(rank.texts.contains("23"+UiText.t("회"))&&rank.texts.contains("BlueN"),"S3 standings "+rank.texts);
      rank.write(args[0]+"/rank-"+language+".png");
      check(background.screenTap(DashboardPage.CIRCUIT,300,85)&&"hangye_ba".equals(DriveBoard.LIVE.requested()),"reverse ranks");
      check(background.screenTap(DashboardPage.CIRCUIT,198,249),"zoom with ranking");
      Canvas backwards=new Canvas(800,480);background.draw(backwards,800,480,false,data,12014);
      check(backwards.texts.contains("200 m")&&backwards.texts.contains("700 m")&&backwards.texts.contains("S3 / 5"),"reverse zoom");
      backwards.write(args[0]+"/ahead-rank-"+language+".png");
      check(background.screenTap(DashboardPage.CIRCUIT,636,85),"return to roads");
     }
    }
    check(background.screenTap(DashboardPage.CIRCUIT,610,132+61*3),"select Malti");
    GpsFix.set(36.49741,127.78305,5);
    check(background.screenTap(DashboardPage.CIRCUIT,190,200),"preview upcoming S2");
    Canvas bend=new Canvas(800,480);background.draw(bend,800,480,false,data,12018);
    check(bend.texts.contains("S2")&&bend.texts.contains("58 m"),"forward gate "+bend.texts);
    bend.write(args[0]+"/ahead-gate-"+language+".png");
   }
   GpsFix.at-=6000;
   Canvas expiredRoad=new Canvas(800,425);background.draw(expiredRoad,800,425,false,data,12020);
   check(expiredRoad.texts.contains(UiText.t("GPS 끊김"))&&expiredRoad.texts.contains(UiText.t("미리보기")+"  200 m"),"no stale road marker");
   check(background.screenTap(DashboardPage.CIRCUIT,410,85),"back to circuit");
   Canvas restored=new Canvas(800,480);background.draw(restored,800,480,false,data,12030);
   check(restored.texts.contains("LAP —"),"restore circuit");
   restored.write(args[0]+"/drive-back.png");
   DashboardPage.setCurrent(DashboardPage.OVERVIEW);
  }
  PitRenderer meter=new PitRenderer();meter.setPage(DashboardPage.TAXI);meter.setTaxi(ride,0,12,false,-1);
  Canvas yen=new Canvas(800,480);meter.draw(yen,800,480,false,new Telemetry(),1000);
  check(yen.texts.contains("Fare")&&yen.texts.contains("500")&&yen.texts.contains("円"),"Japanese fare display");
  ride.setRegion(TaxiMeter.KOREA);ride.start(12);
  for(int i=0;i<459;i++)ride.update(90,1000,12);
  for(int state:new int[]{TaxiMeter.HIRED,TaxiMeter.PAID}){
   if(state==TaxiMeter.PAID)ride.stop();
   ride.setRegion(TaxiMeter.KOREA);
   meter.setTaxi(ride,90,12,false,-1);
   Canvas won=new Canvas(800,480);meter.draw(won,800,480,false,new Telemetry(),1000);
   checkWon(won,"12,300");
   check(won.texts.contains("Base")&&won.texts.contains("4,800")&&won.texts.contains("Extra")&&won.texts.contains("7,500"),
         "running and paid breakdown matches the total");
   if(state==TaxiMeter.PAID){
    meter.setTaxi(ride,90,12,true,-1);
    Canvas paper=new Canvas(800,480);meter.draw(paper,800,480,false,new Telemetry(),1000);
    check(paper.texts.contains("12,300 KRW"),"grouped receipt agrees with the fare");
   }
   ride.setRegion(TaxiMeter.JAPAN);
   yen=new Canvas(800,480);meter.draw(yen,800,480,false,new Telemetry(),1000);
   check(yen.texts.contains("4,500")&&yen.texts.contains("11.48 km"),"Tokyo fare for the same trip");
   if(state==TaxiMeter.PAID)check(yen.texts.contains("¥4,500円"),"switched receipt agrees with meter");
  }
  ride.setRegion(TaxiMeter.KOREA);ride.reset();ride.start(12);
  for(int i=0;i<30000;i++)ride.update(200,1000,12);
  meter.setTaxi(ride,0,12,false,-1);
  Canvas large=new Canvas(800,480);meter.draw(large,800,480,false,new Telemetry(),1000);
  check(ride.fare()>=1000000,"long ride fixture");
  checkWon(large,Fmt.f("%,d",ride.fare()));
  check(large.texts.contains(Fmt.f("%,d",ride.stepsCharged())),"long ride keeps every extra charge digit");
  int rendered=0;
  for(String language:new String[]{"ko","en"})for(int height:new int[]{480,425})for(String state:new String[]{"received","waiting","stale","invalid"}){
   UiText.configure(language,language);Telemetry t=state.equals("waiting")?new Telemetry():fixture();
   if(state.equals("invalid")){t.additional(null,1000);t.rpm(null,1000);t.temperatures(null,1000);t.gforce(null,1000);}
   Canvas c=new Canvas(800,height);PitRenderer renderer=new PitRenderer();renderer.setPerformancePage(true);renderer.draw(c,800,height,false,t,state.equals("stale")?61000:1000);
   if(height==480)check((c.pixel(689,244)&255)>140,"performance car artwork");
   check(c.texts.contains("PERFORMANCE")&&c.texts.contains("TPMS"),"new page rendered");
   for(String text:c.texts){check(!text.contains("NaN")&&!text.contains("Infinity"),"no invalid numeric text");if(language.equals("en"))check(!text.matches(".*[가-힣].*"),"English translation: "+text);}
   check(!c.texts.contains("D")&&!c.texts.contains("SPORT"),"no unsupported transmission/mode");
   if(state.equals("received")||state.equals("stale")){check(c.texts.contains("2,190")&&c.texts.contains("75")&&c.texts.contains("3"),"received headline");check(c.texts.contains("14.20 V")&&c.texts.contains("+13.5 °")&&c.texts.contains("37"),"battery steering tires");}
   if(state.equals("waiting")){check(!c.texts.contains("75")&&!c.texts.contains("2,190")&&!c.texts.contains("37"),"no absent readings");int unknown=0;for(String text:c.texts)if(text.startsWith("—"))unknown++;check(unknown==17,"all 17 values unknown: "+unknown);}
   if(state.equals("invalid"))check(!c.texts.contains("2,190")&&!c.texts.contains("37"),"invalid packet clears readings");
   c.write(args[0]+"/performance-"+language+"-"+height+"-"+state+".png");rendered++;
  }
  UiText.configure("en","en");
  for(int page=0;page<4;page++){
   Canvas c=new Canvas(800,480);PitRenderer r=new PitRenderer();if(page==2)r.setGaugeLayout(new GaugeLayout());if(page==3)r.setGraphLayout(new GraphLayout());r.draw(c,800,480,page==1,fixture(),1000);
   check(!c.texts.contains("PERFORMANCE"),"existing page remains selectable");c.write(args[0]+"/existing-page-"+page+".png");
  }
  for(String lang:new String[]{"ko","en"})for(int style=0;style<=2;style++){
   UiText.configure(lang,lang);
   PitRenderer r=new PitRenderer();OverviewLayout overview=new OverviewLayout();
   for(int i=0;i<overview.count();i++)overview.style(overview.signalAt(i),style);
   r.setOverviewLayout(overview);
   for(int page=0;page<=2;page++){
    r.setPage(page);GaugeLayout gauges=new GaugeLayout();gauges.dense(style==0);
    for(int i=0;i<gauges.count();i++)gauges.set(i,gauges.signal(i),style);
    r.setGaugeLayout(page==2?gauges:null);
    Telemetry data=fixture();
    Canvas live=new Canvas(800,480);r.draw(live,800,480,page==1,data,1000);
    java.util.List<String> rpm=page==0?java.util.Arrays.asList("RPM","2","1","9","0"):java.util.Arrays.asList("2190");
    check(java.util.Collections.indexOfSubList(live.texts,rpm)>=0&&live.texts.contains("75"),"live rpm and speed, page "+page);
    Canvas stale=new Canvas(800,480);r.draw(stale,800,480,page==1,data,61000);
    check(java.util.Collections.indexOfSubList(stale.texts,rpm)>=0&&stale.texts.contains("75"),"held RPM and speed at one minute, page "+page);
    for(String text:live.texts){
     if(lang.equals("en"))check(!text.matches(".*[가-힣].*"),"untranslated: "+text);
     check(!text.contains("NaN")&&!text.contains("Infinity"),"valid formatted values");
    }
   }
  }
  UiText.configure("en","en");
  // 레트로: every style with data and without, a tap on the right half moving to the next style
  PitRenderer retro=new PitRenderer();retro.setPage(DashboardPage.RETRO);
  retro.setRetroAssets(new android.content.Context().getAssets());
  int faceReads=android.graphics.BitmapFactory.reads;
  java.util.Set<Integer> trims=new java.util.HashSet<Integer>();
  for(int style=0;style<9;style++){
   for(int k=0;k<2;k++){
    Canvas c=new Canvas(800,480);retro.draw(c,800,480,true,k==0?fixture():new Telemetry(),1000);
    for(String text:c.texts){check(!text.contains("NaN")&&!text.contains("Infinity"),"retro style "+style+": "+text);check(!text.matches(".*[가-힣].*"),"retro English: "+text);}
    check(c.texts.contains("TURBO   /   VFD")==(style==8),"VFD is the ninth Retro style only");
    if(style==DashboardPage.RETRO_VFD){
     check(c.pixel(381,398)==0xffffb23e,"third gear and missing gear light the same middle segment");
     check(c.pixel(383,375)==(k==0?0xffffb23e:0xff261b09),"only third gear lights the top segment");
     if(k==1)check(!c.texts.contains("—"),"no text dash over the VFD gear slot");
    }
    if(k==0){
     int hash=0;
     for(int x=0;x<800;x+=4)hash=31*hash+c.pixel(x,58);
     check(trims.add(hash),"distinct retro housing "+style);
     c.write(args[0]+"/retro-"+style+".png");
    }
   }
   Telemetry lamps=fixture();
   lamps.hscanJsn(0xc7,0x5a,new byte[]{0,0x46,0,0,0,0,0,0},1000);
   lamps.rpm(new byte[]{0,0x60,(byte)0xe0,0,0,0,0,0},1000); // 6200 rpm, above the selected 6000
   byte[] braked=new byte[40];braked[4]=3;braked[1]=60;braked[22]=1;
   braked[29]=28;braked[31]=37;braked[33]=36;braked[35]=35;lamps.additional(braked,1000);
   retro.setTurns(true,true);
   Canvas control=new Canvas(800,480);retro.draw(control,800,480,false,lamps,1000);
   check(!control.texts.contains("TCS OFF")&&!control.texts.contains("ESC OFF")&&!control.texts.contains("ABS WARN"),"control activity is not OFF or a fault "+style);
   control.write(args[0]+"/activity-"+style+".png");
   if(style==DashboardPage.RETRO_VFD){
    Canvas later=new Canvas(800,480);retro.draw(later,800,480,false,lamps,1000,6500);
    int shiftPixels=0;
    for(int x=244;x<294;x++)for(int y=328;y<344;y++)if(control.pixel(x,y)!=later.pixel(x,y))shiftPixels++;
    check(shiftPixels>6,"VFD follows shift target");
   }
   lamps=fixture();
   lamps.hscanJsn(0xc7,0x5a,new byte[8],1000);
   lamps.hscanJsn(0xc7,0x5d,new byte[]{3,0,0,0},1000);
   lamps.hscanJsn(0xc7,0x12,new byte[]{1,0,0,0,0,0,0,0},1000);
   lamps.hscanJsn(0xc7,0x22,new byte[]{2,0,0,0,0,0,0,0},1000);
   Canvas lit=new Canvas(800,480);retro.draw(lit,800,480,false,lamps,1000);
   for(String key:new String[]{"TCS OFF","ABS WARN","CHECK ENGINE","LOW FUEL"})
    check(lit.texts.contains(key),"live lamp: "+key+" on "+style);
   lit.write(args[0]+"/lamps-"+style+".png");
   Canvas heldLamps=new Canvas(800,480);retro.draw(heldLamps,800,480,false,lamps,3000);
   for(String key:new String[]{"TCS OFF","ABS WARN","CHECK ENGINE","LOW FUEL"})
    check(heldLamps.texts.contains(key),"held lamp: "+key+" on "+style);
   retro.setTurns(false,false);
   check(android.graphics.BitmapFactory.reads==faceReads+style+1,"load only the active retro face, once");
   check(retro.screenTap(DashboardPage.RETRO,400,300),"a tap changes the retro style");
  }
  // the left half goes back: from the first style to the last (its name banner shows 9/9)
  check(retro.screenTap(DashboardPage.RETRO,100,300),"a tap on the left half is used");
  Canvas back=new Canvas(800,480);retro.draw(back,800,480,true,fixture(),1000);
  boolean last=false;for(String text:back.texts)last|=text.contains("9/9")&&text.contains("VFD");
  check(last,"left half: the previous style (wraps to the last)");
  check(android.graphics.BitmapFactory.reads==faceReads+9,"no load for an intermediate style never drawn");
  retro.trim(-1);
  Canvas resumed=new Canvas(800,425);retro.draw(resumed,800,425,false,fixture(),4000);
  check(android.graphics.BitmapFactory.reads==faceReads+10,"reload selected retro face after trim");
  check(resumed.texts.contains("TURBO   /   VFD"),"VFD remains selected after trim");
  check(retro.screenTap(DashboardPage.RETRO,640,210),"return from VFD to the first style");
  Canvas first=new Canvas(800,480);retro.draw(first,800,480,false,fixture(),4100);
  boolean wrapped=false;for(String text:first.texts)wrapped|=text.contains("1/9");
  check(wrapped&&!first.texts.contains("TURBO   /   VFD"),"right from VFD wraps to first");
  EntryChecks.run(fixture());
  EntryChecks.taximeter();
  EntryChecks.dragStrip();
  EntryChecks.dragRanks(args[0]);
  EntryChecks.pedals();
  System.out.println("PASS "+rendered+" performance renders, 4 existing page renders, 9 retro styles, 3 Apex panels and 3 tyre views");
 }
}'''

ENTRY_CHECKS = '''package com.veloster.vehicle;
import static com.veloster.vehicle.DashboardPage.*;
import android.graphics.Canvas;
public class EntryChecks {
 public static android.graphics.Bitmap checkLayer(PitRenderer renderer,String page,String layer,android.graphics.Bitmap.Config expected)throws Exception{
  java.lang.reflect.Field rendererField=PitRenderer.class.getDeclaredField(page);
  rendererField.setAccessible(true);
  Object owner=rendererField.get(renderer);
  java.lang.reflect.Field bitmapField=owner.getClass().getDeclaredField(layer);
  bitmapField.setAccessible(true);
  android.graphics.Bitmap bitmap=(android.graphics.Bitmap)bitmapField.get(owner);
  check(bitmap!=null&&!bitmap.isRecycled()&&bitmap.getConfig()==expected,page+"."+layer+" must use "+expected);
  return bitmap;
 }
 public static void lazyOverview()throws Exception{
  // The overview, an entry animation, an empty tap and cleanup must not initialize another tab.
  PitRenderer idle=new PitRenderer();
  idle.setRetroAssets(new android.content.Context().getAssets());idle.setTurns(false,false);
  idle.setPage(DashboardPage.OVERVIEW);idle.enter(DashboardPage.OVERVIEW);
  idle.draw(new Canvas(800,480),800,480,false,new Telemetry(),1000);
  idle.screenTap(DashboardPage.OVERVIEW,0,0);
  check(!idle.racerPicking()&&!idle.dismissDragNotice()&&!idle.dismissFormula(),"unused page controls");
  String[] fields={"eco","graphRenderer","gaugeRenderer","drag","racer","formula",
      "lambda","tacho","hud","gcircle","night","circuit","retro","warp","apex","showRenderer",
      "raceRenderer","recordsRenderer","cassette","amp","carAudio","taxiRenderer","performanceRenderer"};
  for(int phase=0;phase<2;phase++){
   if(phase==1)idle.trim(-1);
   for(String field:fields){
    java.lang.reflect.Field f=PitRenderer.class.getDeclaredField(field);f.setAccessible(true);
    check(f.get(idle)==null,(phase==0?"overview":"cleanup")+" initialized "+field);
   }
  }
  idle.setPage(F1);
  idle.draw(new Canvas(800,480),800,480,true,new Telemetry(),1200);
  idle.trim(F1);
  check(idle.amp==null,"switching to F1 must not initialize N-Amp");
  idle.setPage(NAMP);
  idle.draw(new Canvas(800,480),800,480,false,new Telemetry(),1400);
  NAmpCluster amp=idle.amp;
  check(amp!=null,"N-Amp initialized on first draw");
  java.lang.reflect.Field face=NAmpCluster.class.getDeclaredField("face");face.setAccessible(true);
  android.graphics.Bitmap background=(android.graphics.Bitmap)face.get(amp);
  check(background.getWidth()==800&&background.getHeight()==428&&
        background.getConfig()==android.graphics.Bitmap.Config.RGB_565,"16-bit N-Amp face below the header");
  amp.spectrum=new AmpSpectrum(15);amp.queue=new AmpQueue(null,new String[]{"Song"},"Song");amp.preview="Next";amp.rate=48000;
  idle.trim(NAMP);
  check(amp.spectrum!=null&&amp.queue!=null&&!background.isRecycled(),"keep the active N-Amp session");
  idle.setPage(OVERVIEW);idle.trim(OVERVIEW);
  check(amp.spectrum==null&&amp.queue==null&&amp.preview.isEmpty()&&amp.rate==0,"release inactive N-Amp data");
  check(face.get(amp)==null&&background.isRecycled(),"recycle the inactive N-Amp face");
  idle.setPage(NAMP);
  idle.draw(new Canvas(800,480),800,480,false,new Telemetry(),1600);
  android.graphics.Bitmap restored=(android.graphics.Bitmap)face.get(idle.amp);
  check(restored!=background&&!restored.isRecycled(),"rebuild the N-Amp face after trim");
  idle.trim(-1);
  check(restored.isRecycled(),"release the restored N-Amp face when hidden");
  idle.setPage(TACHO);
  idle.draw(new Canvas(800,480),800,480,false,new Telemetry(),1800);
  checkLayer(idle,"tacho","face",android.graphics.Bitmap.Config.RGB_565);
  idle.setPage(APEX);idle.trim(APEX);
  idle.draw(new Canvas(800,480),800,480,false,new Telemetry(),2000);
  checkLayer(idle,"apex","plate",android.graphics.Bitmap.Config.RGB_565);
  idle.trim(-1);
 }
 static void check(boolean v,String m){if(!v)throw new AssertionError(m);}
 static Canvas dragFrame(PitRenderer dial,int speed,long now){
  return pedalFrame(dial,speed,speed==0?80:0,speed==0?0:180,0,now);
 }
 static Canvas pedalFrame(PitRenderer dial,int speed,int brake,int gas,int age,long now){
  Canvas c=new Canvas(800,480);
  Telemetry model=new Telemetry();
  model.units(new byte[]{2,60,108},now);model.speed(speed,now);
  byte[] frame=new byte[40];frame[1]=(byte)brake;frame[7]=(byte)gas;
  frame[4]=(byte)(speed<60?1:speed<103?2:3);
  int rpm=(speed<60?1800+speed*80:speed<103?4200+(speed-60)*52:4500+(speed-103)*40)*4;
  model.additional(frame,now-age);model.rpm(new byte[]{0,(byte)(rpm>>8),(byte)rpm,0,0,0,0,0},now);

  dial.draw(c,800,480,false,model,now);
  return c;
 }
 static Canvas tachFrame(PitRenderer dial,int rpm,int gear,int speed,int target,long age){
  return tachFrame(dial,rpm,gear,speed,target,age,false);
 }
 static Canvas tachFrame(PitRenderer dial,int rpm,int gear,int speed,int target,long age,boolean formula){
  Canvas c=new Canvas(800,480);
  Telemetry model=new Telemetry();
  model.units(new byte[]{2,60,108},2000);model.speed(speed,2000);
  byte[] g=new byte[40];g[4]=(byte)gear;model.additional(g,2000);
  model.rpm(new byte[]{0,(byte)(rpm*4>>8),(byte)(rpm*4),0,0,0,0,0},2000-age);
  dial.draw(c,800,480,formula,model,2000,target);
  return c;
 }
 static void shiftLights(){
  PitRenderer dial=new PitRenderer();dial.setPage(DRAG);
  Canvas idle=tachFrame(dial,800,1,0,6000,0);
  Canvas filling=tachFrame(dial,5500,2,70,6000,0);
  Canvas target=tachFrame(dial,6100,2,70,6000,0);
  Canvas higher=tachFrame(dial,6100,2,70,6500,0);
  Canvas stale=tachFrame(dial,6100,2,70,6000,501);
  for(int i=0;i<15;i++){
   int x=360+22*i+4*(i/5);
   check((filling.pixel(x,106)!=idle.pixel(x,106))==(i<11),"progressive shift LED "+i);
   check(stale.pixel(x,106)==idle.pixel(x,106),"old RPM never lights a segment");
  }
  check(target.texts.contains("SHIFT ↑")&&target.texts.contains("6,100"),"F1 shift point and current RPM");
  check(!higher.texts.contains("SHIFT ↑")&&!stale.texts.contains("SHIFT ↑"),"saved target and stale RPM");
  check(!tachFrame(dial,6200,6,80,6000,0).texts.contains("SHIFT ↑"),"no extra gear in sixth");
  check(!tachFrame(dial,6200,1,0,6000,0).texts.contains("SHIFT ↑"),"no shift prompt at rest");
 }
 static Canvas gearFrame(PitRenderer dial,int gear,long time){
  Telemetry m=new Telemetry();m.units(new byte[]{2,60,108},time);m.speed(25,time);
  m.rpm(new byte[]{0,62,(byte)128,0,0,0,0,0},time);
  byte[] packet=new byte[40];packet[4]=(byte)gear;packet[7]=(byte)180;m.additional(packet,time-(time==4600?0:40));
  Canvas c=new Canvas(800,480);dial.draw(c,800,480,false,m,time);
  return c;
 }
 static void arm(PitRenderer dial){
  check(dial.screenTap(DRAG,125,421),"open safety reminder");
  check(dial.screenTap(DRAG,526,348),"confirm and arm");
 }
 static void safetyReminder(){
  PitRenderer dial=new PitRenderer();dial.setPage(DRAG);
  dial.enter(DRAG);
  dragFrame(dial,0,1000);
  dial.screenTap(DRAG,125,421);
  Canvas note=dragFrame(dial,0,1100);
  check(note.texts.contains("Before you start")&&note.texts.contains("Confirm and arm"),"reminder before arming");
  check(!dial.inMotion(1400),"opening reminder ends the entry lights");
  dial.screenTap(DRAG,445,74);
  dial.screenTap(DRAG,375,346,365,346);
  check(dial.dragAudio()&&dragFrame(dial,0,2600).texts.contains("Before you start"),"ignore taps behind notice and slides into confirm");
  for(long t=3100;t<=5100;t+=500){
   Canvas hold=dragFrame(dial,0,t);
   check(hold.texts.contains("Before you start")&&dial.dragCue(t)==0,"no countdown while reading");
  }
  dial.screenTap(DRAG,240,348);
  Canvas cancelled=dragFrame(dial,0,5200);
  check(cancelled.texts.contains("Arm")&&!cancelled.texts.contains("Before you start"),"cancel leaves disarmed");
  dial.screenTap(DRAG,125,421);
  check(dial.dismissDragNotice()&&!dial.dismissDragNotice(),"back dismisses once");
  dial.screenTap(DRAG,526,348);
  check(dragFrame(dial,0,5500).texts.contains("Arm"),"stale confirmation does nothing");
  dial.screenTap(DRAG,125,421);
  dial.trim(OVERVIEW);
  check(!dial.dismissDragNotice(),"notice does not survive leaving");
  com.veloster.i18n.UiText.configure("ko","ko");
  dial.screenTap(DRAG,125,421);
  check(dragFrame(dial,0,5600).texts.contains("안전한 곳에서 측정해 주세요."),"Korean reminder");
  com.veloster.i18n.UiText.configure("en","en");
 }
 static void shiftPlot(){
  PitRenderer dial=new PitRenderer();dial.setPage(DRAG);
  dragFrame(dial,0,1000);arm(dial);dragFrame(dial,0,2550);
  dragFrame(dial,0,4000);gearFrame(dial,1,4600);
  gearFrame(dial,1,5800);gearFrame(dial,0,6000);
  Canvas mark=gearFrame(dial,2,6140);
  check(mark.texts.contains("1→2  1.50 s"),"label from gear packet time since launch");
  check(mark.pixel(376,414)!=mark.pixel(372,414),"vertical marker at the shift timestamp");
  gearFrame(dial,3,7100);gearFrame(dial,4,8100);
  Canvas done=dragFrame(dial,0,8500);
  check(done.texts.contains("2→3"),"compact adjacent labels retained after the run "+done.texts);
  arm(dial);dragFrame(dial,0,10100);dragFrame(dial,0,11400);
  Canvas next=gearFrame(dial,2,12200);
  check(!next.texts.contains("2→3")&&next.texts.contains("First 12 seconds after launch"),"new launch clears old marks");
 }
 static void entryLamps(Canvas frame,Canvas dark,int count){
  int[] y={94,131,171,220,270,320,371};
  for(int i=0;i<y.length;i++)for(int side:new int[]{-1,1}){
   int x=134+side*(i<2?33:36);
   boolean changed=frame.pixel(x,y[i])!=dark.pixel(x,y[i]);
   check(changed==(i<count),"entry row "+i+" count "+count+" side "+side);
  }
 }
 static void lightsOn(Canvas frame,Canvas dark,int row){
  int[] y={171,220,270,320,371};
  for(int x:new int[]{98,170})for(int i=0;i<y.length;i++){
   boolean changed=frame.pixel(x,y[i])!=dark.pixel(x,y[i]);
   check(changed==(row==i),"unexpected drag lamp "+x+"/"+i+" expected "+row);
  }
 }
 public static void pedals(){
  com.veloster.i18n.UiText.configure("en","en");
  PitRenderer dial=new PitRenderer();dial.setPage(DRAG);
  dragFrame(dial,0,1000);arm(dial);dragFrame(dial,0,2600);
  dragFrame(dial,0,4100);dragFrame(dial,0,4600);
  check(!pedalFrame(dial,0,0,0,0,4700).texts.contains("Timing"),"release alone");
  check(!pedalFrame(dial,1,0,0,0,4750).texts.contains("Timing"),"rolling alone");
  Canvas fired=pedalFrame(dial,0,0,40,30,4800);
  check(fired.texts.contains("Timing")&&fired.texts.contains("0.170 s"),"accelerator packet starts at zero speed "+fired.texts);
  check(pedalFrame(dial,0,0,70,0,4920).texts.contains("Timing"),"wait for first motion");
  for(int i=0;i<6;i++)dragFrame(dial,10+7*i,5050+500*i);
  check(dragFrame(dial,60,7770).texts.contains("3.000 s"),"split from pedal");
  dragFrame(dial,0,8000);arm(dial);dragFrame(dial,0,9600);dragFrame(dial,0,11100);
  check(!pedalFrame(dial,0,85,45,0,11700).texts.contains("Timing"),"brake overlap");
  check(!pedalFrame(dial,0,0,45,0,11800).texts.contains("Timing"),"already pressed");
  pedalFrame(dial,0,0,0,0,11900);
  check(!pedalFrame(dial,0,0,45,600,12600).texts.contains("Timing"),"stale pedal");
  check(!pedalFrame(dial,15,0,0,0,12700).texts.contains("Timing"),"rolling cancels");
 }
 public static void dragRanks(String dir)throws Exception{
  PitRenderer dial=new PitRenderer();
  dial.setPage(DRAG);dial.loadDrag(new android.content.Context());
  dragFrame(dial,0,1000);arm(dial);
  dragFrame(dial,0,2600);
  check(!dial.screenTap(DRAG,519,76),"no board while armed");
  dragFrame(dial,0,4000);dragFrame(dial,0,4550);
  for(int j=0;j<=120;j++)dragFrame(dial,Math.min(134,1+j*2),4800+100*j);
  dragFrame(dial,0,16900);
  check(DragBoard.LIVE.best(0)==200&&DragBoard.LIVE.best(2)==5000,"save measured clean splits");
  check(DragBoard.LIVE.best(3)>5000&&DragBoard.LIVE.best(4)==134,"trap at 201m");
  DriveBoard.Board mock=new DriveBoard.Board(5);
  for(int i=0;i<5;i++){
   mock.names[i]=new String[]{"BlueN","한강","아침바다","N Driver","Veloster","노을"};
   mock.values[i]=i==4?new int[]{143,139,136,136,134,129}:new int[]{4520,4801,5000,5000,5085,5320};
   mock.runs[i]=new String[6];mock.runs[i][2]=DragBoard.LIVE.run(2);
   mock.ranks[i]=new int[]{1,2,3,3,5,6};mock.mine[i]=i==4?5:3;
  }
  mock.runs[2][0]="220,2620,4520,7980,143,1600,6800,147,1,2,2890,67,6800,4200,2,3,5000,113,6500,4400,3,4,7700,141,-1,4531";
  mock.runs[2][1]="170,2890,4801,-1,-1,-1,-1,109";
  for(String lang:new String[]{"ko","en"}){
   com.veloster.i18n.UiText.configure(lang,lang);
   dragFrame(dial,0,17100).write(dir+"/drag-entry-"+lang+".png");
   check(dial.screenTap(DRAG,560,211),"inspect recent run");
   Canvas info=dragFrame(dial,0,17142);
   check(info.texts.contains("1→2")&&info.texts.contains("6520")&&info.texts.contains("4252"),"measured RPM before and after "+info.texts);
   check(info.pixel(660,208)!=info.pixel(660,239),"RPM bars differ");
   check(info.texts.contains("12 s")&&info.texts.contains("160"),"full trace and speed scale");
   info.write(dir+"/drag-detail-"+lang+".png");
   check(dial.screenTap(DRAG,722,76),"return from detail");
   check(dial.screenTap(DRAG,519,76)&&DragBoard.LIVE.requested(),"open board");
   DragBoard.LIVE.received(mock,null);
   check(dial.screenTap(DRAG,530,125),"choose 100");
   Canvas rank=dragFrame(dial,0,17200);
   check(rank.texts.contains("BlueN")&&rank.texts.contains("4.520 s"),"best acceleration");
   rank.write(dir+"/drag-rank-"+lang+".png");
   check(dial.screenTap(DRAG,500,302),"open ranked run");
   Canvas saved=dragFrame(dial,0,17220);
   check(saved.texts.contains("아침바다")&&saved.texts.contains("60–100")&&saved.texts.contains("4252"),"saved splits");
   saved.write(dir+"/drag-saved-"+lang+".png");
   check(!saved.texts.contains("12 s")&&saved.pixel(255,199)!=saved.pixel(255,346),"saved times use duration bars");
   check(dial.dismissDragNotice(),"back to ranks");
   check(dial.screenTap(DRAG,500,228)&&dragFrame(dial,0,17221).texts.contains("1/2"),"many shifts");
   dial.screenTap(DRAG,752,134);
   Canvas more=dragFrame(dial,0,17222);
   check(more.texts.contains("2/2")&&more.texts.contains("3→4")&&more.texts.contains("4531")&&more.texts.contains("—"),"missing before RPM");
   more.write(dir+"/drag-page-"+lang+".png");
   check(dial.screenTap(DRAG,662,128)&&dragFrame(dial,0,17223).texts.contains("1/2"),"previous shifts");
   dial.dismissDragNotice();
   check(dial.screenTap(DRAG,500,262)&&dragFrame(dial,0,17224).texts.contains(com.veloster.i18n.UiText.t("확인된 변속 없음")),"no shifts");
   dial.dismissDragNotice();
   check(dial.screenTap(DRAG,416,183)&&dragFrame(dial,0,17230).texts.contains("6520"),"personal best details");
   check(dial.dismissDragNotice(),"back from personal record");
   dial.screenTap(DRAG,725,125);
   Canvas trap=dragFrame(dial,0,17300);
   check(trap.texts.contains("143 km/h"),"trap speed ranking");
   trap.write(dir+"/drag-trap-"+lang+".png");
   check(dial.dismissDragNotice()&&!dial.dismissDragNotice(),"back closes board");
  }
  arm(dial);dragFrame(dial,0,19000);
  dragFrame(dial,10,19200);dragFrame(dial,70,19400);dragFrame(dial,0,19500);
  check(DragBoard.LIVE.best(1)==3000,"false start cannot beat clean run");
 }
 public static void dragStrip(){
  com.veloster.i18n.UiText.configure("en","en");
  PitRenderer dial=new PitRenderer();
  dial.setPage(DRAG);dial.loadDrag(new android.content.Context());dial.enter(DRAG);
  Canvas start=dragFrame(dial,0,1000);
  for(int i=1;i<=7;i++){
   long time=1000+144*i;
   Canvas step=dragFrame(dial,0,time);
   entryLamps(step,start,i);
   check(dial.dragCue(time)==0&&step.texts.contains("Arm"),"lamp test never arms or beeps");
  }
  entryLamps(dragFrame(dial,0,2300),start,7);
  Canvas idle=dragFrame(dial,0,2440);
  check(idle.texts.contains("Arm")&&idle.pixel(26,200)!=idle.pixel(26,330),"track art and arm button");
  entryLamps(idle,start,0);
  check(!dial.inMotion(2440)&&dial.dragCue(2440)==0,"no cue after the entry sweep");
  check(dial.screenTap(DRAG,447,74)&&!dial.dragAudio(),"speaker mutes drag only");
  check(dial.screenTap(DRAG,447,74)&&dial.dragAudio(),"speaker restores drag audio");
  check(!dial.screenTap(DRAG,123,317),"ignore taps away from arm");
  PitRenderer outgoing=new PitRenderer();
  outgoing.setPage(DRAG);outgoing.loadDrag(new android.content.Context());
  Canvas parked=dragFrame(outgoing,0,1000);
  arm(outgoing);dragFrame(outgoing,0,2600);dragFrame(outgoing,0,3200);
  check(outgoing.dragCue(3200)==DragCluster.AMBER,"pending countdown before pause");
  outgoing.pauseDrag();
  Canvas last=dragFrame(outgoing,0,3220);
  check(last.texts.contains("Arm")&&outgoing.dragCue(3220)==0,"pause disarms and clears the pending cue");
  check(last.pixel(26,200)==parked.pixel(26,200)&&last.pixel(26,330)==parked.pixel(26,330)
        &&last.pixel(26,200)!=last.pixel(26,330),"track artwork survives the last visible frame");
  outgoing.trim(-1);
  arm(dial);
  lightsOn(dragFrame(dial,0,2600),idle,-1);
  check(dial.dragCue(2600)==0,"staging is silent");
  for(int i=0;i<4;i++){
   long at=3200+500*i;
   lightsOn(dragFrame(dial,0,at),idle,i);
   int note=i==3?DragCluster.GO:DragCluster.AMBER;
   check(dial.dragCue(at)==note&&dial.dragCue(at+30)==note,"short audio busy retry");
   dial.clearDragCue();dragFrame(dial,0,at+55);
   check(dial.dragCue(at+55)==0,"held lamp does not repeat");
  }
  Canvas launch=dragFrame(dial,8,4900);
  check(dial.dragCue(4900)==0,"launch does not replay green");
  check(launch.texts.contains("0.300 s")&&!dial.screenTap(DRAG,125,421),"reaction from green and locked key");
  dragFrame(dial,60,5700);
  Canvas run=dragFrame(dial,100,6400);
  check(run.texts.contains("0.800 s")&&run.texts.contains("1.500 s"),"splits are timed from launch");
  Canvas done=dragFrame(dial,0,7000);
  check(done.texts.contains("Run complete")&&done.texts.contains("1.500"),"elapsed and best precision agree");
  arm(dial);
  dragFrame(dial,0,8600);
  lightsOn(dragFrame(dial,9,9100),idle,4);
  check(dial.dragCue(9100)==DragCluster.FOUL&&dial.dragCue(9420)==0,"red only once, stale cue expires");
  dial.trim(OVERVIEW);dial.loadDrag(new android.content.Context());
  Canvas resumed=dragFrame(dial,0,9150);
  check(resumed.texts.contains("Arm"),"leaving the page disarms even on a quick return");
  lightsOn(resumed,idle,-1);
  dial.dragAudio(false);arm(dial);
  dragFrame(dial,0,10800);
  lightsOn(dragFrame(dial,0,11400),idle,0);
  check(dial.dragCue(11400)==0,"muting retains the correct light but no sound");
  dial.dragAudio(true);dragFrame(dial,0,11450);
  check(dial.dragCue(11450)==0,"unmuting should not replay");
  dragFrame(dial,0,11850);
  check(dial.dragCue(11850)==DragCluster.AMBER,"next new lamp after unmute");
  dial.screenTap(DRAG,125,421);
  check(dial.dragCue(11851)==0,"cancel drops retry");
  dial.enter(DRAG);
  dragFrame(dial,0,12000);
  entryLamps(dragFrame(dial,0,12500),idle,4);
  arm(dial);
  lightsOn(dragFrame(dial,0,12550),idle,-1);
  dial.screenTap(DRAG,125,421);
  entryLamps(dragFrame(dial,0,12800),idle,0);
  check(!dial.inMotion(12800)&&dial.dragCue(12800)==0,"arm and cancel never resume the lamp test");
  shiftLights();shiftPlot();safetyReminder();
  StartupBadge badge=new StartupBadge();
  for(int step=0;step<4;step++){
   Canvas loading=new Canvas(800,480);
   badge.garage(loading,step*370,(step&1)!=0,(step&2)!=0);
   check(loading.texts.contains("Rendering")&&loading.save()==1,"model and environment can finish in either order");
  }
 }
 static int horseHash(Canvas c){
  int hash=1;
  for(int y=160;y<260;y++)for(int x=63;x<200;x++)hash=hash*31+c.pixel(x,y);
  return hash;
 }
 static Canvas cabFrame(TaxiRenderer face,TaxiMeter meter,float speed,long now){
  Canvas c=new Canvas(800,480);
  face.draw(c,meter,speed,12,now,false);
  check(c.pixel(400,31)==0,"meter never covers strip");
  for(String label:c.texts)
   check(!label.endsWith("km/h"),"no live speed or missing-speed placeholder on either meter");
  return c;
 }
 static void checkPro1(Canvas frame,java.awt.image.BufferedImage original,int i){
  // The vector has a narrower bright core. Check its registration against each GIF crop.
  int lit=0,aligned=0;
  for(int y=0;y<54;y++)for(int x=0;x<72;x++){
   int green=frame.pixel((int)(TaxiHorse.LEFT+(x+.5)*2.5*TaxiHorse.SCALE),(int)(TaxiHorse.TOP+(y+.5)*2.5*TaxiHorse.SCALE))>>8&255;
   if(green<125)continue;
   boolean body=(y<26&&x<57)||(y>=26&&y<31&&x>=22&&x<54);
   int expected=i==0&&body ? 1 : i;
   lit++;
   if((original.getRGB(x,54*expected+y)>>8&255)>=80)aligned++;
  }
  check(lit>225&&aligned*100>=lit*93,"Pro-1 silhouette "+i+" aligned "+aligned+"/"+lit);
  // One point on each foreleg, hind leg and separate hoof, in exposure order.
  int[][] lamps={{28,92,150,115,38,107},{53,101,155,89,66,114},{62,90,99,99,122,121},
                 {83,99,135,97,95,119},{40,88,114,115,9,108}};
  for(int j=0;j<lamps.length;j++)for(int k=0;k<lamps[j].length;k+=2)
   checkLamp(frame,lamps[j][k],lamps[j][k+1],i==j);
  checkLamp(frame,158,44,i==0);
  checkLamp(frame,160,62,i>=2);
  checkLamp(frame,58,62,true);
 }
 static void checkLamp(Canvas frame,int x,int y,boolean on){
  int green=frame.pixel((int)(TaxiHorse.LEFT+(x+.5f)*TaxiHorse.SCALE),(int)(TaxiHorse.TOP+(y+.5f)*TaxiHorse.SCALE))>>8&255;
  check(on?green>185:green>=35&&green<=75,"lamp "+x+","+y+" on="+on+" green="+green);
 }
 public static void taximeter()throws Exception{
  TaxiRenderer face=new TaxiRenderer();
  android.content.Context context=new android.content.Context();
  int reads=android.graphics.BitmapFactory.reads;
  TaxiMeter ride=new TaxiMeter();ride.start(12);
  face.load(context,TaxiMeter.KOREA);face.load(context,TaxiMeter.KOREA);
  Canvas ready=cabFrame(face,ride,0,1000);
  check(ready.pixel(9,90)!=0xff151619&&android.graphics.BitmapFactory.reads==reads+1,"Korean face loaded once, no bitmap for the horse");
  int sign=TaxiRenderer.SIGN_BUTTON;
  check(TaxiRenderer.hit(400,85,TaxiMeter.KOREA)==sign && TaxiRenderer.slot(400,85,TaxiMeter.KOREA)==sign
     && TaxiRenderer.hit(400,51,TaxiMeter.KOREA)==-1 && TaxiRenderer.hit(400,124,TaxiMeter.KOREA)==-1
     && TaxiRenderer.hit(400,85,TaxiMeter.JAPAN)==-1,"sign is separate from tabs, fare and Japanese meter");
  check(!TaxiRenderer.enabled(sign,ride),"hired sign is inactive");
  java.awt.image.BufferedImage original=javax.imageio.ImageIO.read(new java.io.File(System.getProperty("vn.assets"),"../art/pro1.png"));
  check(original.getWidth()==72&&original.getHeight()==54*5,"five full Pro-1 display crops");
  java.util.Set<Integer> frames=new java.util.HashSet<Integer>();
  checkPro1(ready,original,4);
  check(ready.texts.contains("0.00 km"),"Korean trip distance remains visible");
  check(!ready.texts.contains("Performance")&&!ready.texts.contains("VELOSTER  N"),"use the complete printed mark");
  int white=0,red=0;
  for(int y=330;y<354;y++)for(int x=522;x<735;x++){
   int rgb=ready.pixel(x,y);
   if(x>577&&(rgb&255)>210)white++;
   if(x<577&&(rgb>>16&255)>170&&(rgb&255)<80)red++;
  }
  check(white>320&&red>5,"N Performance lettering and red insert");
  int[] step=new int[5];
  for(int i=0;i<step.length;i++){
   int t=1100+i*100;
   Canvas frame=cabFrame(face,ride,90,t);
   checkPro1(frame,original,i);
   step[i]=horseHash(frame);
   check(frames.add(step[i]),"distinct original frame "+i);
   check(horseHash(cabFrame(face,ride,90,t+99))==step[i],"lamps held without intermediate frames");
  }
  check(horseHash(cabFrame(face,ride,90,1600))==step[0],"five-step cycle");
  check(horseHash(cabFrame(face,ride,5,1999))==step[0],"hold through 399 ms at a crawl");
  check(horseHash(cabFrame(face,ride,5,2000))==step[1],"low speed advances at 400 ms");
  check(horseHash(cabFrame(face,ride,20,2299))==step[1],"hold for 300 ms");
  check(horseHash(cabFrame(face,ride,20,2300))==step[2],"accelerate without restarting");
  check(horseHash(cabFrame(face,ride,50,2499))==step[2],"hold for 200 ms");
  check(horseHash(cabFrame(face,ride,50,2500))==step[3],"advance at 50 km/h");
  check(horseHash(cabFrame(face,ride,80,2600))==step[4],"original timing at 80 km/h");
  check(horseHash(cabFrame(face,ride,0,2610))==horseHash(ready),"immediate stop");
  check(horseHash(cabFrame(face,ride,50,2710))==step[0],"restart from the first pattern");
  check(horseHash(cabFrame(face,ride,Float.NaN,2720))==horseHash(ready),"no gallop without speed");
  for(int i=0;i<5;i++){
   int x=92+88*i,slot=i==4?30:i;
   for(int y:new int[]{337,375}){
    check(TaxiRenderer.hit(x,y,TaxiMeter.KOREA)==i,"Korean label and cap "+i);
    check(TaxiRenderer.slot(x,y,TaxiMeter.KOREA)==slot,"Korean press "+i);
   }
   face.setPressed(slot);
   check(cabFrame(face,ride,0,2750).pixel(x,365)!=ready.pixel(x,365),"pressed cap "+i);
   face.setPressed(-1);
   check(TaxiRenderer.hit(x+44,375,TaxiMeter.KOREA)==-1,"gap between caps");
  }
  check(TaxiRenderer.hit(708,110,TaxiMeter.KOREA)==-1&&TaxiRenderer.hit(675,414,TaxiMeter.KOREA)==-1,"no old targets");
  ride.setRegion(TaxiMeter.JAPAN);face.load(context,ride.region());
  Canvas jp=cabFrame(face,ride,90,3900);
  check(jp.texts.contains("0.00 km"),"Japanese trip distance remains visible");
  check(jp.texts.contains("賃走")&&jp.texts.contains("円")&&
        android.graphics.BitmapFactory.reads==reads+2&&jp.pixel(9,90)!=ready.pixel(9,90),"Japanese panel");
  int[] keys={0,1,3,3,5};
  for(int i=0;i<5;i++)check(TaxiRenderer.hit(710,136+69*i,TaxiMeter.JAPAN)==keys[i],"JP action "+i);
  check(TaxiRenderer.hit(130,429,TaxiMeter.JAPAN)==0&&TaxiRenderer.hit(315,429,TaxiMeter.JAPAN)==2
     &&TaxiRenderer.hit(488,423,TaxiMeter.JAPAN)==TaxiRenderer.REGION_BUTTON,"JP bottom key row");
  face.trim();ride.setRegion(TaxiMeter.KOREA);face.load(context,ride.region());ride.stop();
  Canvas paid=cabFrame(face,ride,90,4000);
  check(horseHash(paid)==horseHash(ready),"paid horse rests after reload");
  check(!TaxiRenderer.enabled(sign,ride) && paid.pixel(348,65)==ready.pixel(348,65)
      && (paid.pixel(348,65)>>16&255)<80,"sign dark during a trip and after payment");
  ride.reset();
  Canvas vacant=cabFrame(face,ride,90,4100);
  checkPro1(vacant,original,4);
  check(horseHash(vacant)==horseHash(cabFrame(face,ride,0,4300)),"vacant horse rests");
  check(TaxiRenderer.enabled(sign,ride) && (vacant.pixel(348,65)>>16&255)>200
     && (vacant.pixel(348,65)>>8&255)<125 && (vacant.pixel(444,65)>>16&255)>200,"red vacant dots in both cells");
  ride.cycleAvailability();
  Canvas reserved=cabFrame(face,ride,90,4400);
  check(TaxiRenderer.enabled(sign,ride) && !TaxiRenderer.enabled(TaxiRenderer.PAY_BUTTON,ride)
     && (reserved.pixel(348,65)>>16&255)<80 && (reserved.pixel(376,65)&255)>215
     && (reserved.pixel(416,65)&255)>215 && (reserved.pixel(416,65)>>16&255)<125,"blue reserved dots in both cells");
  check(horseHash(reserved)==horseHash(vacant) && reserved.texts.contains("Reserved")
     && reserved.texts.contains("4,800"),"pickup rests at the advertised base fare");
  ride.setRegion(TaxiMeter.JAPAN);face.load(context,ride.region());
  check(!TaxiRenderer.enabled(sign,ride) && cabFrame(face,ride,0,4500).texts.contains("予約"),"shared pickup status");
  ride.setRegion(TaxiMeter.KOREA);face.load(context,ride.region());
  ride.cycleAvailability();
  Canvas rest=cabFrame(face,ride,90,4600);
  check(TaxiRenderer.enabled(sign,ride) && !TaxiRenderer.enabled(TaxiRenderer.PAY_BUTTON,ride)
     && (rest.pixel(376,65)&255)<80 && (rest.pixel(368,65)>>8&255)>215
     && (rest.pixel(432,105)>>8&255)>215 && (rest.pixel(432,105)&255)<160,"green off-duty dots in both cells");
  check(horseHash(rest)==horseHash(vacant) && rest.texts.contains("Off duty")
     && rest.texts.contains("4,800"),"off duty rests at the advertised base fare");
  ride.setRegion(TaxiMeter.JAPAN);face.load(context,ride.region());
  check(cabFrame(face,ride,0,4700).texts.contains("回送"),"shared off-duty status");
  face.trim();
 }
 static void tubeNoise(){
  RetroTube tube=new RetroTube();
  int cols=RetroTube.COLS,rows=RetroTube.ROWS;
  float[] grid=new float[(cols+1)*(rows+1)*2];
  Canvas target=new Canvas(800,480);
  for(int style:new int[]{4,5,RETRO_VFD}){
   RetroFascia.Screen face=RetroFascia.screen(style);
   tube.update(face,.32f,0,0);
   check(tube.active(),"noise during opening "+style);
   Canvas layer=tube.begin(target);
   check(layer!=target&&tube.begin(target)==layer,"reuse one tube surface");
   tube.finish(target);
   tube.update(face,.53f,0,220);
   check(!tube.active()&&tube.begin(target)==target,"clean direct rendering after ignition");
   for(long now=400;now<50000;now+=500){
    tube.update(face,1,0,now);
    check(!tube.active(),"no stationary noise");
   }
   long start=-1,previous=-1;
   for(long now=50000;now<=160000;now+=20){
    tube.update(face,1,60,now);
    if(!tube.active())continue;
    if(previous<0||now-previous>20){
     long wait=now-(start<0?50000:start+RetroTube.BURST_MS);
     check(wait>=RetroTube.MIN_GAP&&wait<=RetroTube.MAX_GAP+40,"bounded driving interval "+wait);
     start=now;
    }
    check(now-start<RetroTube.BURST_MS,"no sustained noise");
    previous=now;
    tube.mesh(grid);
    float max=0;
    for(int j=0,k=0;j<=rows;j++)for(int i=0;i<=cols;i++,k+=2){
     float x=face.x+face.rx*(2f*i/cols-1),y=face.y+face.ry*(2f*j/rows-1);
     float dx=Math.abs(grid[k]-x),dy=Math.abs(grid[k+1]-y);
     check(dx<4&&dy<1.6f,"small driving distortion");
     if(i==0||i==cols)check(dx<.001f,"fixed sides");
     if(j==0||j==rows)check(dy<.001f,"fixed top and bottom");
     max=Math.max(max,dx);
    }
    if(now-start==100)check(max>.5f,"curved glass");
   }
   check(previous>100000,"repeated driving bursts");
   long tick=161500;
   for(float speed:new float[]{0,Float.NaN,Float.POSITIVE_INFINITY}){
    long deadline=tick+RetroTube.MAX_GAP+100;
    do{tube.update(face,1,60,tick);tick+=40;}while(!tube.active()&&tick<deadline);
    check(tube.active(),"driving noise starts");
    tube.update(face,1,speed,tick);
    check(!tube.active()&&tube.begin(target)==target,"stop and stale speed cancel a burst");
    tick+=40;
   }
   tube.trim();
  }
 }
 static void tubeStartup(PageCeremony entry){
  check(RetroFascia.Screen.width(0)<.02f&&RetroFascia.Screen.height(0)<.02f,"tube starts as a dot");
  check(RetroFascia.Screen.width(.16f)>RetroFascia.Screen.height(.16f),"horizontal deflection first");
  check(RetroFascia.Screen.height(.345f)>1,"brief overscan");
  check(Math.abs(RetroFascia.Screen.height(.51f)-1)<.0001f&&Math.abs(RetroFascia.Screen.width(.51f)-1)<.0001f,"settles on the original glass");
  for(int style=0;style<RetroCluster.COUNT;style++){
   boolean tube=style==4||style==5||style==RETRO_VFD;
   check((RetroFascia.screen(style)!=null)==tube,"tube styles "+style);
   if(!tube)continue;
   int x=style==5?311:400,y=style==4?250:style==5?247:270;
   int bursts=0,peak=0;
   boolean hot=false;
   for(int step=0;step<=25;step++){
    Canvas c=new Canvas(800,480);
    float t=step/25f;
    entry.begin(c,RETRO,t);entry.finish(c,RETRO,t,false,null,style,0,null,1);
    int pixel=c.pixel(x,y);
    int light=((pixel>>>8)&255)*(pixel>>>24)/255;
    if(light>180&&!hot)bursts++;
    hot=light>180;
    peak=Math.max(peak,light);
    check(t<.65f||light==0,"phosphor clears "+style);
    if(t>=.32f&&style!=RETRO_VFD)check(c.pixel(58,250)==0&&c.pixel(742,250)==0,"side panels stay clear");
   }
   check(peak>235&&bursts==1&&!hot,"one ignition flash on style "+style);
  }
 }
 static void retroLights(PageCeremony entry){
  for(int style=0;style<RetroCluster.COUNT;style++){
   for(float phase:new float[]{.08f,.24f,.4f,.65f,.85f}){
    Canvas c=new Canvas(800,480);
    entry.begin(c,RETRO,phase);
    entry.finish(c,RETRO,phase,false,null,style,0,null,1);
    // An isolated overlay may have soft illumination and short dial ticks. A bright edge
    // running across a whole readout indicates a stray scanline over the numbers or trim.
    for(int y=53;y<480;y++){
     int run=0;
     for(int x=0;x<800;x+=2){
      int change=Math.abs((c.pixel(x,y)>>>24)-(c.pixel(x,y-1)>>>24));
      run=change>6?run+2:0;
      if(run>=70)throw new AssertionError("retro stripe: style "+style+" phase "+phase+" row "+y);
     }
    }
   }
  }
 }
 static void lights(PageCeremony entry,int page,int variant){
  Canvas c=new Canvas(800,480);
  if(page==NEON||page==CAR3D)entry.full(c,page,.4f);
  else{
   GaugeLayout gauges=new GaugeLayout();gauges.dense(variant==1);
   entry.begin(c,page,.4f);
   entry.finish(c,page,.4f,variant==1,gauges,variant,variant,FormulaSkin.ALL[variant],1);
  }
  int painted=0;
  for(int y=0;y<480;y+=2)for(int x=0;x<800;x+=2)if(c.pixel(x,y)!=0){
   check(y>=52,"painted over header on "+page);
   painted++;
  }
  check((page==TAXI?painted==0:painted>10)&&c.texts.isEmpty(),"lighting only on "+page+" variant "+variant);
  c.drawColor(0xff123456);
  check(c.pixel(0,0)==0xff123456&&c.pixel(799,479)==0xff123456,"restore canvas on "+page);
 }
 static void checkDecals(Canvas screen,FormulaSkin team){
  // At 18 degrees a 38 x 18 label spans just under 42 x 30 pixels.
  int bezel=team.standard()?95:106;
  check(team.decalX-21>=52&&team.decalX+21<bezel&&team.decalY+15<team.yTop-34,
        "RPM labels clear the grips, LCD and button rims on "+team.name);
  for(int x:new int[]{team.decalX,800-team.decalX}){
   int vinyl=0;
   for(int i=x-21;i<=x+21;i++)for(int j=team.decalY-15;j<=team.decalY+15;j++)
    // Compare the 5/6/5 colour bits saved in the wheel, including the full alpha after blitting.
    if((screen.pixel(i,j)&0xfff8fcf8)==(0xfff3f1e7&0xfff8fcf8))vinyl++;
   check(vinyl>100,"printed label at "+x+" on "+team.name);
  }
 }
 static void formulaWheel(Telemetry data){
  android.content.Context context=new android.content.Context();
  PitRenderer dial=new PitRenderer();dial.setPage(F1);
  FormulaCluster face=dial.formula();
  face.restore("unknown");
  check("wheel".equals(face.skin().id)&&FormulaSkin.ALL.length==12,"default and eleven teams");
  face.load(context);
  MediaState audio=new MediaState();
  audio.update(1,true,"Midnight Run",true,"Neon Drive Band",true,94000,true,236000,false,1000);
  audio.playback(1,1);
  java.util.Set<String> keys=new java.util.HashSet<String>();
  java.util.Set<String> defaults=new java.util.HashSet<String>();
  for(int i=0;i<FormulaSkin.ALL.length;i++){
   FormulaSkin team=FormulaSkin.ALL[i];
   int reads=android.graphics.BitmapFactory.reads;
   face.open(context);face.open(context);
   check(android.graphics.BitmapFactory.reads==reads+23,"twelve previews and eleven logos");
   check(face.hit(740,80,false)==FormulaCluster.CLOSE,"close selector");
   if(i==0){
    Canvas menu=new Canvas(800,480);
    dial.draw(menu,800,480,true,data,1000);
    for(FormulaSkin item:FormulaSkin.ALL)check(menu.texts.contains(item.name),"missing "+item.name);
   }
   int key=face.hit(100+195*(i%4),150+121*(i/4),false);
   check(key==FormulaCluster.PICK+i,"select "+team.name);
   check(face.choose(context,key-FormulaCluster.PICK)==(i!=0),"only new choices trigger entry");
   check(!face.picking()&&team.id.equals(face.skin().id),"selected "+team.name);
   String signature="";
   for(int j=0;j<team.layout.fields.length;j++){
    check(keys.add(team.key(j)),"independent preferences for "+team.name);
    if(team.standard())check(team.key(j).equals(Tiles.key(Tiles.F1,j)),"keep original wheel preferences");
    signature+="/"+team.layout.fields[j].signal;
   }
   check(defaults.add(signature),"distinct defaults for "+team.name);
   for(boolean small:new boolean[]{false,true}){
    FormulaLayout.Box[] fields=team.layout.fields(small);
    for(int j=0;j<fields.length;j++){
     FormulaLayout.Box field=fields[j];
     check(Tiles.available(field.signal,data.profile())&&face.signal(j,data.profile())==field.signal,"available "+team.name);
     FormulaLayout.Box g=team.layout.gear(small);
     check(field.x>=g.x+g.w||g.x>=field.x+field.w||field.y>=g.y+g.h||g.y>=field.y+field.h,"clear gear");
     check(field.x>=101&&field.y>=126&&field.x+field.w<=(small?481:699)&&field.y+field.h<=398,"inside display");
     float x=team.standard()?field.cx():20+.95f*field.cx();
     check(team.tileAt(x,field.cy(),small)==j,"hold-to-edit "+team.name);
     for(int k=0;k<j;k++){
      FormulaLayout.Box other=fields[k];
      check(field.x>=other.x+other.w||other.x>=field.x+field.w||
            field.y>=other.y+other.h||other.y>=field.y+field.h,"overlapping tiles");
     }
    }
   }
   check(face.hit(team.x,team.yTop,false)==FormulaCluster.LOWER&&
         face.hit(800-team.x,team.yTop,true)==FormulaCluster.RAISE,"RPM keys");
   check(face.hit(team.x,team.yBottom,true)==FormulaCluster.PREV&&
         face.hit(800-team.x,team.yBottom,false)==FormulaCluster.NEXT,"track keys");
   check(face.hit(387,444,false)==FormulaCluster.SKINS&&face.hit(512,444,true)==FormulaCluster.SKINS,
         "both logo and chevron open picker");
   reads=android.graphics.BitmapFactory.reads;
   check(face.hit(332,444,false)==FormulaCluster.PLAY&&face.hit(200,444,false)==FormulaCluster.MEDIA
         &&face.hit(590,200,true)==FormulaCluster.MEDIA,"player controls");
   for(boolean media:new boolean[]{false,true}){
    Canvas screen=new Canvas(800,480);
    face.load(context);
    dial.draw(screen,800,480,true,data,1000,6100,media,audio.snapshot(1000));
    checkDecals(screen,team);
    for(FormulaLayout.Box field:team.layout.fields(media)){
     String expected=field.signal==9?"THROTTLE":Tiles.caption(field.signal);
     check(screen.texts.contains(expected),team.name+" field "+expected);
    }
    if(team.layout==FormulaLayout.RED_BULL&&!media)
     check(screen.texts.contains("3910 rpm"),"remaining RPM uses the saved target");
    Canvas missing=new Canvas(800,425);
    dial.draw(missing,800,425,true,new Telemetry(),1000,6100,media,null);
    for(String label:missing.texts)check(!label.contains("NaN")&&!label.contains("Infinity"),"finite LCD");
    check(!missing.texts.contains("SHIFT ↑"),"no false shift warning");

    check(screen.texts.contains("75")&&screen.texts.contains("2190")&&screen.texts.contains("6100"),"live instruments");
    check(screen.texts.contains(team.name)&&!screen.texts.contains("스킨")&&!screen.texts.contains("Skin"),"badge and team name only");
    if(media)check(screen.texts.contains("Midnight Run"),"expanded player");
   }
   if(!team.standard()){
    face.pick(team,0,Telemetry.ELSD);
    check(face.signal(0,data.profile())==team.layout.fields[0].signal,"unsupported field falls back");
    face.pick(team,0,Tiles.TIRES);
    for(boolean compact:new boolean[]{false,true}){
     Canvas custom=new Canvas(800,480);
     dial.draw(custom,800,480,true,data,1000,6100,compact,null);
     check(custom.texts.contains("TPMS   psi")&&custom.texts.contains("35"),"four-wheel pressure field");
    }
    face.pick(team,0,-1);
    check(face.signal(0,data.profile())==team.layout.fields[0].signal,"restore team field");
   }
   check(android.graphics.BitmapFactory.reads==reads,"no per-frame image decoding");
   check(tachFrame(dial,6200,2,80,6000,0,true).texts.contains("SHIFT ↑"),"upshift on "+team.name);

  }
  check(tachFrame(dial,6200,2,80,6000,0,true).texts.contains("SHIFT ↑"),"F1 live shift cue");
  check(!tachFrame(dial,6200,2,80,6500,0,true).texts.contains("SHIFT ↑"),"F1 target adjustment");
  check(!tachFrame(dial,6200,2,80,6000,501,true).texts.contains("SHIFT ↑"),"ignore stale RPM");
  FormulaSkin mercedes=FormulaSkin.ALL[2],mclaren=FormulaSkin.ALL[3];
  face.pick(mercedes,0,1);
  face.restore(mclaren.id);
  check(face.signal(0,data.profile())==Telemetry.BOOST,"independent McLaren data");
  face.restore(mercedes.id);
  check(face.signal(0,data.profile())==1,"Mercedes custom field retained");
  face.pick(mercedes,0,-1);
  check(face.signal(0,data.profile())==Telemetry.POWER,"reset Mercedes to power");
  face.open(context);dial.trim(OVERVIEW);
  check(!face.picking(),"changing pages closes picker");
 }
 static void choose(TilePicker picker,int x,int y){
  picker.down(x,y);check(picker.up(x,y),"picker tap at "+x+","+y);
 }
 static void instrumentEditor(Telemetry data){
  final TilePicker picker=new TilePicker();
  final int[] result={-99};
  final TilePicker.Pick save=new TilePicker.Pick(){public void pick(int signal){result[0]=signal;}};
  picker.menu("Gauge",new TilePicker.Pick(){public void pick(int action){
   if(action==1)picker.styles(0,0,save);
   else if(action==3)picker.confirm(save);
  }});
  check(!picker.up(500,200)&&picker.active(),"long-press release is consumed");
  choose(picker,506,182);
  Canvas styles=new Canvas(800,480);
  picker.draw(styles,0xff53e8cc,data.snapshot(1000),null,1000);
  check(java.util.Collections.frequency(styles.texts,"2190")==3,"three live shape previews");
  check(picker.back()&&picker.active(),"back to gauge menu");
  choose(picker,505,329);choose(picker,277,306);
  check(result[0]==-99&&picker.active(),"cancel reset without applying");
  choose(picker,500,200);choose(picker,380,240);
  check(result[0]==1&&!picker.active(),"bar selected and closed");
  String[] names=new String[12];java.util.Arrays.fill(names,"Oil");
  picker.slots("Swap",names,0,save);
  choose(picker,648,374);
  check(result[0]==11&&!picker.active(),"twelfth slot reachable");
  picker.open("Team",data.profile(),true,true,Telemetry.POWER,save);
  picker.down(338,124);picker.move(430,188);
  check(!picker.up(338,124)&&picker.active()&&result[0]==11,"cancel a dragged choice");
  choose(picker,115,151);choose(picker,361,137);
  check(!picker.active()&&result[0]==1,"temperature group and oil");
  picker.open("Team",data.profile(),true,true,1,save);
  choose(picker,392,409);
  check(result[0]==-1&&!picker.active(),"reset a single tile");
  picker.open("Graph",data.profile(),false,false,1,save);
  java.util.Set<String> available=new java.util.HashSet<String>();
  int count=Tiles.groups(data.profile(),false).length;
  for(int i=0;i<count;i++){
   choose(picker,122,104+i*(352/count));
   Canvas panel=new Canvas(800,480);
   picker.draw(panel,0xffaadbff,data.snapshot(1000),null,1000);
   available.addAll(panel.texts);
  }
  for(String label:Telemetry.CORE_LABELS)check(available.contains(com.veloster.i18n.UiText.t(label)),"missing "+label);
  check(!available.contains(com.veloster.i18n.UiText.t(Telemetry.LABELS[Telemetry.ELSD])),"no unavailable e-LSD");
  choose(picker,7,203);
  check(!picker.active()&&result[0]==-1,"outside tap dismisses without changing a reading");
  picker.open("Float",data.profile(),false,true,FloatPanel.QUAD_P,save);
  picker.draw(new Canvas(800,480),0xffaadbff,data.snapshot(1000),null,1000);
  choose(picker,600,120);
  check(!picker.active()&&result[0]==FloatPanel.QUAD_T,"four temperatures in the float picker");
 }
 static void taxiPower(Telemetry data){
  for(int state:new int[]{TaxiMeter.RESERVED,TaxiMeter.OFF_DUTY,TaxiMeter.HIRED,TaxiMeter.PAID}){
   float before=0;
   for(int ms=0;ms<=1800;ms+=15){
    float light=TaxiRenderer.signAt(state,ms/1800f);
    check(light>=before&&light<=1,"only the vacant sign may flicker");before=light;
   }
  }
  TaxiMeter vacant=new TaxiMeter();TaxiRenderer direct=new TaxiRenderer();
  direct.load(new android.content.Context(),TaxiMeter.KOREA);
  for(int ms:new int[]{390,620}){
   Canvas frame=new Canvas(800,480);direct.draw(frame,vacant,0,23,1000,false,ms/1800f);
   check(TaxiRenderer.signAt(TaxiMeter.VACANT,ms/1800f)==0,"vacant sign starter dropout");
   int litDots=0;
   for(int x=348;x<453;x++)for(int y=65;y<107;y++)if((frame.pixel(x,y)>>>16&255)>120)litDots++;
   check(litDots==0,"only the unpowered dot grid remains in the sign");
   if(ms==620)check((frame.pixel(362,211)&255)>150,"fare stays lit while the vacant sign is dark");
   check(vacant.fare()==0&&vacant.state()==TaxiMeter.VACANT,"entry cannot start or charge a trip");
  }
  for(int delay:new int[]{0,45,75,110,150}){
   check(TaxiRenderer.powerAt(0,delay)==0,"cold meter starts dark");
   check(TaxiRenderer.powerAt(1,delay)==1,"phosphor reaches full brightness");
   for(int ms=0;ms<=1800;ms+=15){
    float light=TaxiRenderer.powerAt(ms/1800f,delay);
    check(light>=0&&light<=1,"bounded lamp brightness");
   }
  }
  check(TaxiRenderer.powerAt(145/1800f,0)>.2f,"weak initial strike");
  check(TaxiRenderer.powerAt(280/1800f,0)==0&&TaxiRenderer.powerAt(510/1800f,0)==0,"two starter dropouts");
  check(TaxiRenderer.powerAt(610/1800f,0)==1&&TaxiRenderer.powerAt(680/1800f,0)<.7f,"phosphor dips before settling");
  for(int region:new int[]{TaxiMeter.KOREA,TaxiMeter.JAPAN}){
   TaxiMeter meter=new TaxiMeter();meter.setRegion(region);meter.start(12);
   for(int i=0;i<75;i++)meter.update(62,1000,12);
   meter.stop();
   int fare=meter.fare(),state=meter.state();long elapsed=meter.elapsedMs();double distance=meter.distanceKm();
   PitRenderer r=new PitRenderer();r.setPage(TAXI);r.loadTaxi(new android.content.Context(),region);
   r.setTaxi(meter,0,12,false,-1);
   Canvas normal=new Canvas(800,480);r.draw(normal,800,480,false,data,1000);
   r.enter(TAXI);
   Canvas dark=new Canvas(800,480),lit=new Canvas(800,480);
   r.draw(dark,800,480,false,data,2000);
   check(r.inMotion(2000),"taxi cold start runs");
   if(region==TaxiMeter.KOREA)for(int y=171;y<250;y++)for(int x=234;x<535;x++){
    int rgb=dark.pixel(x,y);
    check((rgb&255)<100||((rgb>>>8)&255)<100,"unpowered fare has no luminous halo");
   }
   r.draw(lit,800,480,false,data,3800);
   check(!r.inMotion(3800),"taxi cold start ends");
   int changed=0;
   for(int y=52;y<480;y++)for(int x=0;x<800;x++){
    check(normal.pixel(x,y)==lit.pixel(x,y),"fully powered meter restores its normal face");
    if(dark.pixel(x,y)!=lit.pixel(x,y))changed++;
    if(x<30||x>785||y>445)check(dark.pixel(x,y)==lit.pixel(x,y),"fixed case during ignition");
   }
   check(changed>1000,"only the lamp content powers on");
   r.enter(TAXI);r.draw(new Canvas(800,480),800,480,false,data,4000);r.cancelEntry();
   Canvas cancelled=new Canvas(800,480);r.draw(cancelled,800,480,false,data,4010);
   for(int y=52;y<480;y+=2)for(int x=0;x<800;x+=2)
    check(cancelled.pixel(x,y)==normal.pixel(x,y),"cancelling ignition restores full brightness");
   check(meter.fare()==fare&&meter.state()==state&&meter.elapsedMs()==elapsed&&meter.distanceKm()==distance,
         "lamp animation preserves fare, distance and trip time");
  }
 }
 static void dfGauges(Telemetry data){
  PitRenderer r=new PitRenderer();
  r.racer().bind(new android.content.res.AssetManager(),new android.content.SharedPreferences(){
   public String getString(String k,String d){return d;}
   public Editor edit(){throw new AssertionError("preview must not write");}
  });
  r.setPage(RACER);r.enter(RACER);
  Canvas c=new Canvas(800,480);r.draw(c,800,480,false,data,1000);
  check(r.racer().full()&&c.texts.isEmpty()&&c.pixel(90,20)==0xff000000,"DF gauges start without header");
  r.racer().tap(400,210,400,210);
  r.draw(new Canvas(800,480),800,480,false,data,1100);
  check(r.racer().picking(),"DF edit on first touch");
  r.racer().tap(100,442,100,442);
  check(!r.racer().full()&&!r.racer().picking(),"DF exit to header");
  r.enter(RACER);
  check(r.racer().full()&&r.racer().back()&&!r.racer().full(),"DF re-entry and back");
 }
 static void ecoGoals(){
  EcoCluster e=new EcoCluster();
  check(e.goal()==0,"goal initially disabled");
  e.goal(1000);
  check(e.goal()==0,"ignore invalid stored target");
  e.goal(145);
  e.tap(74,185,74,185);
  e.tap(570,211,570,211);
  check(!e.tap(730,270,600,270),"do not save across different controls");
  check(e.back()&&e.goal()==145,"back discards pending target");
  e.tap(74,185,74,185);
  e.tap(640,211,640,211);
  e.tap(730,270,730,270);
  e.leave();
  check(e.goal()==144&&e.price()==EcoCluster.DEFAULT_PRICE,"saved goal survives page change");
  for(int limit:new int[]{10,999}){
   e.goal(limit);
   e.tap(74,185,74,185);
   int x=limit==10?570:760;
   e.tap(x,211,x,211);
   e.tap(730,270,730,270);
   check(e.goal()==limit,"clamp goal");
  }
 }
 public static void run(Telemetry data)throws Exception{
  ecoGoals();
  taxiPower(data);
  instrumentEditor(data);
  formulaWheel(data);
  dfGauges(data);
  PageCeremony entry=new PageCeremony();
  retroLights(entry);
  tubeStartup(entry);
  tubeNoise();
  for(int page=0;page<ID_LIMIT;page++){
   if(page==LEGACY_VFD||page==RACER)continue; // Racer owns its full-screen animation, outside PageCeremony.
   int variants=page==RETRO?RetroCluster.COUNT:page==APEX?3:page==GAUGES||page==F1?2:1;
   for(int i=0;i<variants;i++)lights(entry,page,i);
  }
  PitRenderer r=new PitRenderer();
  r.setPage(F1);r.enter(F1);
  for(long now:new long[]{1000,1420,2080}){
   Canvas c=new Canvas(800,480);
   r.setPage(F1);r.draw(c,800,480,true,data,now);
   check(r.inMotion(now)==(now<2080),"entry stops after first second");
   check(c.texts.contains("75")&&c.texts.contains("2190"),"live F1 readings at "+now);
  }
  for(int action=0;action<3;action++){
   r.enter(F1);
   r.setListOpen(action==0);r.setSettingsOpen(action==1);
   if(action==2)r.trim(-1);
   else r.draw(new Canvas(800,480),800,480,true,data,2100);
   check(!r.inMotion(2100),"interrupted entry "+action);
  }
  // A hub must never appear at its final position before the moving shell reaches it.
  r.setPage(CASSETTE);r.loadDeck(new android.content.Context());r.enter(CASSETTE);
  Canvas empty=new Canvas(800,480),partial=new Canvas(800,480),insert=new Canvas(800,480),seated=new Canvas(800,480);
  r.draw(empty,800,480,false,data,3000);
  r.draw(partial,800,480,false,data,3110);
  r.draw(insert,800,480,false,data,3330);
  r.draw(seated,800,480,false,data,4090);
  // Compare both sockets to the illuminated pocket itself. Its metal rim can be
  // as bright as a tooth, so a brightness threshold cannot identify a stray reel.
  android.graphics.Bitmap panel=checkLayer(r,"cassette","panel",android.graphics.Bitmap.Config.RGB_565);
  for(Canvas first:new Canvas[]{empty,partial}){
   float phase=first==empty?0:110f/DashMotion.ENTRY_MS;
   Canvas fixed=new Canvas(800,480);
   fixed.drawBitmap(panel,0,52,null);
   entry.begin(fixed,CASSETTE,phase);
   entry.finish(fixed,CASSETTE,phase,false,null,0,0,null,1);
   for(int x:new int[]{130,290})for(int i=x-17;i<=x+17;i++)for(int j=163;j<=197;j++)
    check(first.pixel(i,j)==fixed.pixel(i,j),"reel visible in the empty pocket at "+x);
  }
  for(int x:new int[]{130,290}){
   int hub=seated.pixel(x,180);
   boolean moving=false;
   for(int y=99;y<154;y++)if(insert.pixel(x,y)==hub) moving=true;
   check(moving&&insert.pixel(x,180)!=hub&&seated.pixel(x+7,180)!=hub,"reel travels with shell at "+x);
  }
  r.setPage(NEON);r.enter(NEON);
  Canvas c=new Canvas(800,425);
  check(!r.inMotion(4200)&&!r.fullEntry(c,CAR3D,800,425,4200),"no hidden surface redraw");
  check(r.fullEntry(c,NEON,800,425,5100)&&r.fullEntry(c,NEON,800,425,5700),"wait for surface");
  check(!r.fullEntry(c,NEON,800,425,6180),"surface settled");
 }
}'''

def render(folder, graphics=GRAPHICS, harness=HARNESS, main='PerformancePreview', args=(), extra_sources=(), stubs=None):
    java, javac = java_tools()
    folder = Path(folder)
    folder.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='vn-render-') as tmp:
        root = Path(tmp)
        sources = list(extra_sources)
        for rel, body in (stubs or {}).items():
            p = root / rel
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text(body)
            sources.append(p)
        for name, body in graphics.items():
            p = root / 'android/graphics' / (name + '.java')
            p.parent.mkdir(parents=True, exist_ok=True)
            p.write_text('package android.graphics;\n' + body)
            sources.append(p)
        for rel, body in (('android/content/Context.java','''package android.content;
public class Context {
 private final android.content.res.AssetManager assets=new android.content.res.AssetManager();
 public android.content.res.AssetManager getAssets(){return assets;}
}'''),
                          ('android/content/res/AssetManager.java','''package android.content.res;
public class AssetManager {
 public static class Asset extends java.io.FileInputStream {
  public final String path;
  Asset(String name)throws java.io.IOException{
   super(new java.io.File(System.getProperty("vn.assets"),name));
   path=name;
  }
 }
 public java.io.InputStream open(String name)throws java.io.IOException{return new Asset(name);}
}'''),
                          ('android/graphics/BitmapFactory.java','''package android.graphics;
public class BitmapFactory {
 public static class Options {
  public boolean inMutable,inDither;
  public Bitmap.Config inPreferredConfig=Bitmap.Config.ARGB_8888;
 }
 public static int reads;
 public static Bitmap decodeStream(java.io.InputStream in)throws java.io.IOException{
  return decodeStream(in,null,new Options());
 }
 public static Bitmap decodeStream(java.io.InputStream in,Rect pad,Options opts)throws java.io.IOException{
  reads++;
  boolean compact=opts.inPreferredConfig==Bitmap.Config.RGB_565;
  if(in instanceof android.content.res.AssetManager.Asset){
   String path=((android.content.res.AssetManager.Asset)in).path;
   boolean wheel=path.startsWith("formula/")&&path.endsWith(".jpg")&&!path.startsWith("formula/thumb/");
   boolean writable=wheel||path.startsWith("retro/")||path.startsWith("car-audio/");
   boolean opaque=writable||path.startsWith("formula/thumb/")||path.startsWith("taxi/")||
      path.startsWith("drag/")||path.startsWith("racer/")||path.startsWith("deck/")&&!path.equals("deck/tape.png");
   if(opaque!=compact)throw new AssertionError("Unexpected background format for "+path);
   if(writable&&!opts.inMutable)throw new AssertionError("Cannot bake the face on "+path);
  }
  java.awt.image.BufferedImage data=javax.imageio.ImageIO.read(in);
  if(data==null)return null;
  if(compact&&in instanceof android.content.res.AssetManager.Asset){
   String path=((android.content.res.AssetManager.Asset)in).path;
   if(path.startsWith("deck/")||path.startsWith("car-audio/")){
    if(!path.endsWith(".bmp")||opts.inDither||data.getType()!=java.awt.image.BufferedImage.TYPE_USHORT_565_RGB)
     throw new AssertionError("Expected pre-dithered RGB565 artwork for "+path);
   }
  }
  if(compact){
   if(data.getColorModel().hasAlpha())throw new AssertionError("16-bit decode would lose alpha");
   Bitmap b=Bitmap.createBitmap(data.getWidth(),data.getHeight(),opts.inPreferredConfig);
   java.awt.Graphics2D g=b.image.createGraphics();g.drawImage(data,0,0,null);g.dispose();
   return b;
  }
  Bitmap b=new Bitmap(data.getWidth(),data.getHeight());
  b.image=data;
  return b;
 }
}'''),
                          ('android/content/SharedPreferences.java','''package android.content;
public interface SharedPreferences {
 String getString(String key,String fallback);
 Editor edit();
 interface Editor {Editor putString(String key,String value);void apply();}
}'''),
                          ('android/util/LruCache.java','''package android.util;
public class LruCache<K,V> extends java.util.LinkedHashMap<K,V> {
 private final int max;
 public LruCache(int max){super(max,.75f,true);this.max=max;}
 protected boolean removeEldestEntry(java.util.Map.Entry<K,V> e){return size()>max;}
 public void evictAll(){clear();}
}'''),
                          ('android/os/SystemClock.java','package android.os; public class SystemClock {public static long elapsedRealtime(){return 1000L;}}'),
                          ('android/util/Log.java','package android.util; public class Log {public static int e(String a,String b,Throwable t){return 0;}public static int w(String a,String b){return 0;}public static int w(String a,String b,Throwable t){return 0;}public static int i(String a,String b){return 0;}}'),
                          ('com/veloster/vehicle/EntryChecks.java',ENTRY_CHECKS if harness is HARNESS else 'package com.veloster.vehicle; class EntryChecks {}'),
                          ('com/veloster/vehicle/PhoneLink.java','package com.veloster.vehicle; final class PhoneLink {void icon(android.graphics.Canvas c,float x,float y,long now){}}'),
                          ('com/veloster/vehicle/Fonts.java','package com.veloster.vehicle; public final class Fonts {public static volatile android.graphics.Typeface MEDIUM,BOLD;}'),
                          ('com/veloster/vehicle/ShiftBeep.java','package com.veloster.vehicle; final class ShiftBeep {static final int LATCH=1,UP=2,TAP=3,EJECT=4,WITHDRAW=5,INSERT=6,SHUT=7,REVERSE=8;}')):   # cassette sound ids only
            q = root / rel; q.parent.mkdir(parents=True, exist_ok=True); q.write_text(body); sources.append(q)
        p = root / (main.split('.')[-1] + '.java')
        p.write_text(harness)
        sources.append(p)
        if harness is HARNESS: sources += [ROOT / 'tests/AmpPreview.java', ROOT / 'tests/CarAudioPreview.java']
        sources += [ROOT / 'shared/src/com/veloster/vehicle' / (name + '.java') for name in ('Telemetry','SpeedSource','EcoReadings','EcoCluster','EcoGraphs','PitRenderer','MenuArt','RacerCluster','GuideLayout','RacerGauges','RacerDial','ApexCluster','DialArt','TpmsCar','StartupBadge','FloatPanel','FloatSkin','FloatLayouts','FloatN','FloatMusic','DayNight','DayPhase','DashMotion','PageCeremony','KeyPath','Fmt','PerformanceRenderer','DashboardPage','HeaderClock','ShiftGuide','MediaState','GaugeLayout','GaugeRenderer','OverviewLayout','GraphLayout','GraphRenderer','VehicleProfile','Theme','ThemedPaint','ThemeShapes','DriveStats','Records','RecordsRenderer','TaxiMeter','TaxiHorse','TaxiRenderer','TaxiTariff','TaxiZones','TaxiZoneData','DriveModes','RaceRenderer','LambdaCluster','TachoCluster','ClusterKit','RevMatch','ShiftCoach','GearRatios','MilLamp','Tiles','TilePicker','NightCluster','VfdCluster','HudCluster','GCircleCluster','WarpCluster','DragCluster','DragTrace','DragBoard','FormulaCluster','FormulaSkin','FormulaLayout','FormulaDisplay','SpectroFace','DeckDoor','CassetteCluster','NAmpCluster','CarAudioCluster','CarAudioFace','KenwoodDisplay','NightwaveDisplay','PioneerDisplay','ReceiverKnob','VehicleVolume','AmpEq','EqCurve','RetroAudioFace','RetroScenes','AmpQueue','PlaybackSession','AmpSpectrum','TapePalette','TapePrint','DeckMotion','ShowRenderer','CircuitCluster','Circuits','DriveRoad','DriveBoard','RankingRefresh','DriveData','LapBoard','LapLog','CourseRecorder','CircuitData','CircuitLap','CircuitSession','CornerPeaks','LapTimer','TrackPath','GpsFix','RetroCluster','RetroFascia','RetroTube','PixelGlyphs')]
        sources.append(ROOT / 'shared/src/com/veloster/i18n/UiText.java')
        result = subprocess.run([javac,'-encoding','UTF-8','-d',str(root),*map(str,sources)],capture_output=True,text=True)
        if result.returncode: raise AssertionError(result.stderr)
        result = subprocess.run([java,'-Djava.awt.headless=true','-Dvn.assets='+str(ROOT/'apps/dashboard/assets'),'-cp',str(root),main,str(folder.resolve()),*args],capture_output=True,text=True,timeout=40)
        if result.returncode: raise AssertionError(result.stdout + result.stderr)
        return result.stdout.strip()

class PerformanceRendererTests(unittest.TestCase):
    def test_rendered_states(self):
        with tempfile.TemporaryDirectory() as tmp:
            self.assertIn('PASS 16',render(tmp))

if __name__ == '__main__':
    import sys
    if len(sys.argv)==3 and sys.argv[1]=='--out': print(render(sys.argv[2]))
    else: unittest.main()
