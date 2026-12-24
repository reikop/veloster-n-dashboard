"""Counts what each dashboard screen makes Android 4.2 redo every frame, on a synthetic drive.

4.2 rasterises a drawPath, arc, round rectangle, circle or stroked rectangle on the UI thread and keeps the result only
for the same, unchanged shape. These doubles keep the same keys, so a shape that misses here is rasterised again in the
car. Counts and allocated bytes do not depend on this computer; they are not head unit milliseconds.

    python3 tests/test_frame_cost.py          # one line per screen
"""
from pathlib import Path
import sys
import tempfile
import unittest

import test_performance_renderer as renderer

PATH = '''public class Path {
 static long made;long id=++made;int gen;float l=1e9f,t=1e9f,r=-1e9f,b=-1e9f;
 public Path(){}public Path(Path s){addPath(s);}
 private void at(float x,float y){gen++;l=Math.min(l,x);t=Math.min(t,y);r=Math.max(r,x);b=Math.max(b,y);}
 public void addPath(Path s){gen++;l=Math.min(l,s.l);t=Math.min(t,s.t);r=Math.max(r,s.r);b=Math.max(b,s.b);}
 public void reset(){gen++;l=t=1e9f;r=b=-1e9f;}
 public void moveTo(float x,float y){at(x,y);}public void lineTo(float x,float y){at(x,y);}public void close(){gen++;}
 public void quadTo(float a,float b,float c,float d){at(a,b);at(c,d);}
 public void cubicTo(float a,float b,float c,float d,float e,float f){at(a,b);at(c,d);at(e,f);}
 public void arcTo(RectF o,float start,float sweep){for(int i=0;i<=24;i++){double a=Math.toRadians(start+sweep*i/24);at(o.centerX()+o.width()/2*(float)Math.cos(a),o.centerY()+o.height()/2*(float)Math.sin(a));}}
}'''
PAINT = '''public class Paint {
 public static int ANTI_ALIAS_FLAG=1,FILTER_BITMAP_FLAG=2,DITHER_FLAG=4;int color=0xff000000;float size=12,width=1;Typeface type=Typeface.DEFAULT;
 public enum Align{LEFT,CENTER,RIGHT}public enum Style{FILL,STROKE}public enum Cap{BUTT,ROUND,SQUARE}public enum Join{MITER,ROUND,BEVEL}
 Style style=Style.FILL;Cap cap=Cap.BUTT;Join join=Join.MITER;
 public Paint(){}public Paint(int f){}
 public void setTextAlign(Align a){}public void setStrokeCap(Cap c){cap=c;}public void setStrokeJoin(Join j){join=j;}
 public void setAntiAlias(boolean b){}public void setFilterBitmap(boolean b){}public void setAlpha(int a){color=(color&0xffffff)|(a<<24);}
 public int getColor(){return color;}public void setColor(int c){color=c;}public void setTextSize(float s){size=s;}public void setTypeface(Typeface t){type=t;}
 public void setColorFilter(ColorMatrixColorFilter f){}public void setShader(Shader s){}public void setStyle(Style s){style=s;}public void setStrokeWidth(float w){width=w;}
 public float ascent(){return -.8f*size;}public float descent(){return .2f*size;}
 public float measureText(String s){Canvas.measures++;float n=0;for(int i=0;i<s.length();i++)n+=s.charAt(i)>0x2e80?1:s.charAt(i)==' '?.3f:.56f;return n*size;}
}'''
CANVAS = '''public class Canvas {
 public static long area,shapes,glyphs,calls,measures,software;public static java.util.Map<String,Long> by;
 private static final java.util.Set<String> SEEN=new java.util.HashSet<String>();
 // AOSP 4.2 hwui defaults: 1 MB of alpha per shape kind and 10 MB for paths, least recently used out first.
 private static final java.util.Map<String,java.util.LinkedHashMap<String,Long>> KEPT=new java.util.HashMap<String,java.util.LinkedHashMap<String,Long>>();
 private static final java.util.Map<String,Long> HELD=new java.util.HashMap<String,Long>();
 private static boolean hit(String kind,String key,long size){
  java.util.LinkedHashMap<String,Long> m=KEPT.get(kind);if(m==null){KEPT.put(kind,m=new java.util.LinkedHashMap<String,Long>(16,.75f,true));HELD.put(kind,0L);}
  if(m.get(key)!=null)return true;
  long held=HELD.get(kind)+size,max=kind.equals("path")?10<<20:1<<20;m.put(key,size);
  for(java.util.Iterator<Long> i=m.values().iterator();held>max&&i.hasNext();){held-=i.next();i.remove();}
  HELD.put(kind,held);return false;
 }
 public static void forget(){KEPT.clear();HELD.clear();SEEN.clear();}
 public java.util.List<String> texts=new java.util.ArrayList<String>();private int depth;
 private final boolean bitmap;
 public Canvas(Bitmap b){bitmap=true;}public Canvas(int w,int h){bitmap=false;}
 // The doubles' own keys are not the dashboard's garbage: this subtracts them from the allocation count.
 public static long own;static final com.sun.management.ThreadMXBean MX=(com.sun.management.ThreadMXBean)java.lang.management.ManagementFactory.getThreadMXBean();
 public static long bytes(){return MX.getThreadAllocatedBytes(Thread.currentThread().getId());}
 private void shape(String kind,Paint p,String key,float w,float h){
  calls++;
  // A software canvas paints into an existing bitmap. Count each shape, without touching HWUI's mask caches.
  if(bitmap){software++;return;}
  float s=p.style==Paint.Style.FILL?0:p.width;
  long a=(long)((w+s+2)*(h+s+2));
  if(hit(kind,key+p.style+s+p.cap+p.join,a))return;
  shapes++;area+=a;
  if(by!=null){String at=kind;for(StackTraceElement e:new Throwable().getStackTrace())if(e.getClassName().startsWith("com.veloster")&&!e.getMethodName().matches("round|outline|dot|ring|box|poly|soft|panel|stroke|fill|line")){at+=" "+e.getFileName()+":"+e.getLineNumber();break;}
   Long n=by.get(at);by.put(at,(n==null?0:n)+a);}
 }
 public void drawPath(Path q,Paint p){long m=bytes();if(q.r>=q.l)shape("path",p,q.id+"/"+q.gen,q.r-q.l,q.b-q.t);own+=bytes()-m;}
 public void drawArc(RectF r,float start,float sweep,boolean center,Paint p){long m=bytes();shape("arc",p,r.width()+","+r.height()+","+start+","+sweep+center,r.width(),r.height());own+=bytes()-m;}
 public void drawRoundRect(RectF r,float x,float y,Paint p){long m=bytes();shape("round",p,r.width()+","+r.height()+","+x+","+y,r.width(),r.height());own+=bytes()-m;}
 public void drawCircle(float x,float y,float r,Paint p){long m=bytes();shape("circle",p,""+r,2*r,2*r);own+=bytes()-m;}
 public void drawRect(float a,float b,float c,float d,Paint p){calls++;if(p.style!=Paint.Style.FILL){long m=bytes();shape("rect",p,(c-a)+","+(d-b),c-a,d-b);own+=bytes()-m;}}
 public void drawText(String s,float x,float y,Paint p){calls++;long m=bytes();
  for(int i=0;i<s.length();i++)if(SEEN.add("t"+System.identityHashCode(p.type)+"/"+p.size+s.charAt(i))){glyphs++;if(by!=null)by.put("glyph "+p.size,1L+(by.containsKey("glyph "+p.size)?by.get("glyph "+p.size):0));}
  own+=bytes()-m;}
 public void drawLine(float a,float b,float c,float d,Paint p){calls++;}public void drawLines(float[] q,int o,int n,Paint p){calls++;}public void drawLines(float[] q,Paint p){calls++;}
 public void drawPoints(float[] q,int o,int n,Paint p){calls++;}public void drawColor(int c){calls++;}
 public void drawBitmap(Bitmap b,float x,float y,Paint p){calls++;}public void drawBitmap(Bitmap b,Rect s,RectF d,Paint p){calls++;}public void drawBitmap(Bitmap b,Rect s,Rect d,Paint p){calls++;}
 public void drawBitmap(Bitmap b,Object s,RectF d,Paint p){calls++;}
 public void drawBitmapMesh(Bitmap b,int cols,int rows,float[] xy,int offset,int[] colors,int colorOffset,Paint p){calls++;}
 public int save(){return ++depth;}public void restore(){depth--;}public void restoreToCount(int n){depth=n-1;}
 public boolean clipRect(float a,float b,float c,float d){return true;}public void translate(float x,float y){}public void rotate(float d,float x,float y){}public void rotate(float d){}public void scale(float x,float y){}
}'''
HARNESS = '''
package com.veloster.vehicle;
import android.graphics.Canvas;
public final class FrameCost {
 static final float[] K={0,118,70,50,38,31,26};
 static void be(byte[] b,int at,int v){b[at]=(byte)(v>>8);b[at+1]=(byte)v;}
 // Cruise, brake, pull away and cruise again: every reading moves, as it does on the road.
 static float kmh(double s){return (float)(72+34*Math.sin(s/3.1)+3*Math.sin(s*1.7));}
 static void feed(Telemetry t,double s,long now){
  float v=kmh(s),thr=(float)(40+38*Math.cos(s/3.1));int g=v<38?2:v<60?3:v<85?4:5;float rpm=v*K[g];
  t.units(new byte[]{2,60,108},now);t.speed(Math.round(v),now);t.driveMode(6,now);
  int boost=(int)Math.round((1.333*(31*10.731613+458.98)+thr*9)/1.322);
  byte[] p=new byte[8];p[0]=(byte)Math.round((10+thr*.6)/.390625);be(p,1,Math.round(rpm*4));p[3]=(byte)Math.round(thr*.8/.390625);
  p[4]=(byte)((31<<2)|3);p[5]=(byte)(boost>>4);p[6]=(byte)(((boost&15)<<4)|(36>>2));p[7]=(byte)((36&3)<<6);t.rpm(p,now);
  t.temperatures(new byte[]{(byte)183,(byte)185},now);
  double steer=40*Math.sin(s/2.5),lat=.4*Math.sin(s/2.5),lon=.25*Math.cos(s/3.1);
  byte[] a=new byte[40];be(a,0,thr<8?90:0);a[4]=(byte)g;be(a,6,Math.round(thr/.3906f));be(a,20,(short)Math.round(steer*10));a[22]=1;be(a,28,36);be(a,30,37);be(a,32,35);be(a,34,36);t.additional(a,now);
  byte[] f=new byte[8];be(f,0,(int)Math.round((lat+4.17677312)/.000127465));be(f,4,(int)Math.round((-lon+4.17677312)/.000127465));f[3]=26;t.gforce(f,now);
  t.hscanJsn(0xc7,7,new byte[]{0,0,78,58,32,0,0,0},now);t.hscanJsn(0xc7,0x23,new byte[]{0,0,105,0,0,0,0,0},now);
  t.hscanJsn(0xc7,0x5a,new byte[8],now);t.hscanJsn(0xc7,0x53,new byte[]{0,0,(byte)Math.abs(4*Math.cos(s/2.5)),0,0},now);
  byte[] w=new byte[8];int wr=Math.round(v/.03125f);for(int k=0;k<4;k++){w[2*k]=(byte)wr;w[2*k+1]=(byte)((wr>>8)&63);}t.hscanJsn(0xc7,0x6e,w,now);
  int fuel=(int)((1.2+thr*.22)/.04608);
  for(int i=0;i<10;i++)t.hscanJsn(0xc7,0x76,new byte[]{(byte)fuel,(byte)(fuel>>8),0,0,0,0},now);
  t.hscanJsn(0xc7,0x10,new byte[]{0,(byte)Math.round(v*2),0,0},now);
  t.hscanJsn(0xc7,0x20,new byte[]{0,0,(byte)Math.round(rpm*4),(byte)(Math.round(rpm*4)>>8),0,0,0,0},now);
  t.hscanJsn(0xc7,0x73,new byte[]{0,0,0,0,0,0,(byte)(thr*2.56f),0},now);t.hscanJsn(0xc7,0x12,new byte[]{64,30,0,23,5,0,0,0},now);
  t.hscanJsn(0xc7,0x2d,new byte[]{(byte)(128+3*Math.sin(s*2)),(byte)(132+3*Math.sin(s)),0,0,(byte)(40+thr),(byte)(50+(int)thr*8),(byte)((50+(int)thr*8)>>8),0},now);
  t.hscanJsn(0xc7,0x24,new byte[]{0,0,0,0,0,0,(byte)(110+12*Math.sin(s)),0},now);t.hscanJsn(0xc7,0x2b,new byte[]{0,0,0,0,0,70,0,0},now);
  t.hscanJsn(0xc7,0x2c,new byte[]{(byte)(thr*2.5f),0,(byte)Math.round(rpm*4),(byte)(Math.round(rpm*4)>>8),0,0,0,0},now);
  t.calculateObserved(now);
 }
 static float f(Telemetry t,int i,long now){Telemetry.Sample s=t.sample(i,now);return s.valid?s.value:Float.NaN;}
 static PitRenderer open(String name,int page)throws Exception{
  android.content.Context context=new android.content.Context();
  PitRenderer r=new PitRenderer();DashboardPage.setCurrent(page);r.setPage(page);
  r.setTabScroll(DashboardPage.reveal(page,0));
  r.setPerformancePage(page==DashboardPage.PERFORMANCE);
  r.setGraphLayout(page==DashboardPage.GRAPHS?new GraphLayout():null);r.setGaugeLayout(page==DashboardPage.GAUGES?new GaugeLayout():null);
  if(page==DashboardPage.F1)r.formula().load(context);
  if(page==DashboardPage.DRAG)r.loadDrag(context);
  if(page==DashboardPage.CASSETTE)r.loadDeck(context);
  if(page==DashboardPage.CAR_AUDIO)r.carAudio().load(context.getAssets());
  if(page==DashboardPage.TAXI)r.loadTaxi(context,TaxiMeter.KOREA);
  if(page==DashboardPage.RACER)r.racer().bind(context.getAssets(),new android.content.SharedPreferences(){
   public String getString(String k,String d){return d;}public Editor edit(){throw new AssertionError();}});
  return r;
 }
 public static void main(String[] args)throws Exception{
  com.veloster.i18n.UiText.configure("ko","ko");boolean why=args.length>1;
  String[] names={"overview","f1","gauges","graphs","performance","taxi","records","race","lambda","tacho","neon","night","","hud","gcircle","warp","drag","cassette","show","circuit","car3d","retro","apex","racer","eco","namp","car_audio"};
  java.util.List<String> runs=new java.util.ArrayList<String>();
  for(int i=0;i<names.length;i++)if(i!=DashboardPage.NEON&&i!=DashboardPage.CAR3D&&names[i].length()>0)runs.add(names[i]);
  for(int i=2;i<=9;i++)runs.add("retro-"+i);
  runs.add("eco-engine");runs.add("eco-flow");runs.add("winding");runs.add("winding-ahead");runs.add("winding-rank");
  if(why)runs.retainAll(java.util.Arrays.asList(args[1].split(",")));
  for(String name:runs){
   String base=name.startsWith("winding")?"circuit":name.split("-")[0];int page=java.util.Arrays.asList(names).indexOf(base);
   KeyPath.clear();Canvas.forget();Telemetry t=new Telemetry();DriveStats stats=new DriveStats();TaxiMeter meter=new TaxiMeter();meter.start(12);
   RetroCluster.style=0;
   PitRenderer r=open(name,page);r.setRecords(stats);
   if(name.equals("eco-engine"))r.screenTap(page,674,440);
   if(name.equals("eco-flow"))r.screenTap(page,186,347);
   if(name.startsWith("retro-"))RetroCluster.style=Integer.parseInt(name.substring(6))-1;
   if(base.equals("circuit")){
    GpsFix.set(38.089075,128.426802,5);
    if(name.startsWith("winding")){r.screenTap(page,410,85);r.screenTap(page,610,193);}
    if(name.equals("winding-ahead"))r.screenTap(page,220,204);
    if(name.equals("winding-rank"))r.screenTap(page,636,85);
   }
   MediaState audio=new MediaState();audio.update(1,true,"Midnight Run",true,"Neon Drive Band",true,94000,true,236000,false,1000);audio.playback(1,1);
   int step=PitRenderer.animated(page)||page==DashboardPage.RACE||page==DashboardPage.LAMBDA||page==DashboardPage.TACHO?50:page==DashboardPage.GRAPHS?250:100;
   int warm=Math.max(40,130000/step),frames=60;long now=100000,bytes=0,cpu=0;
   if(page!=DashboardPage.ECO&&page!=DashboardPage.GRAPHS)warm=200;
   Canvas canvas=new Canvas(800,480);
   PageCeremony entryEffect=new PageCeremony();
   Canvas face=new Canvas(800,480){
    public void scale(float x,float y){throw new AssertionError("entry rescales every glyph");}
   };
   for(int i=0;i<10;i++){entryEffect.begin(face,page,i*.1f);face.restore();}
   for(int n=0;n<warm+frames;n++){
    now+=step;double s=now/1000.0;
    if(now%100==0||step>=100)feed(t,s,now);
    stats.update(now,f(t,5,now),now,f(t,0,now),f(t,Telemetry.BOOST,now),f(t,11,now),f(t,12,now),now,f(t,2,now),f(t,9,now));
    if(base.equals("circuit")&&n%Math.max(1,1000/step)==0){GpsFix.set(38.089075+4e-6*n,128.426802+3e-6*n,5);GpsFix.speedKmh=kmh(s);}
    meter.update(kmh(s),step,12);if(page==DashboardPage.TAXI)r.setTaxi(meter,kmh(s),12,false,-1);
    // A static track never exercises the changing tape radii. Advance the widget position once a second.
    long elapsed=now-100000;
    if(page==DashboardPage.CASSETTE&&elapsed%1000<step)
     audio.update(1,false,null,false,null,true,94000+elapsed,false,0,false,1000+elapsed);
    MediaState.Snapshot track=audio.snapshot(1000+elapsed);
    if(n==warm){Canvas.shapes=Canvas.area=Canvas.glyphs=Canvas.calls=Canvas.measures=Canvas.own=Canvas.software=0;bytes=cpu=0;Canvas.by=why?new java.util.HashMap<String,Long>():null;}
    canvas.texts.clear();long m=Canvas.bytes(),c=System.nanoTime();
    r.draw(canvas,800,480,page==DashboardPage.F1,t,now,6500,false,track);
    cpu+=System.nanoTime()-c;bytes+=Canvas.bytes()-m;
   }
   double shapes1=Canvas.shapes/(double)frames,area1=Canvas.area/1000.0/frames,glyphs1=Canvas.glyphs/(double)frames,kb=(bytes-Canvas.own)/1024.0/frames;
   long calls1=Canvas.calls/frames,measures1=Canvas.measures/frames;
   double software1=Canvas.software/(double)frames;
   java.util.Map<String,Long> steady=Canvas.by;
   // The tab's entry sweep over an already drawn screen.
   Canvas.shapes=Canvas.area=0;if(why)Canvas.by=new java.util.HashMap<String,Long>();r.enter(page);int sweep=0;
   for(;sweep<40;sweep++){now+=30;canvas.texts.clear();r.draw(canvas,800,480,page==DashboardPage.F1,t,now,6500,false,audio.snapshot(1000+(now-100000)));}
   double entry=Canvas.area/1000.0/sweep;
   System.out.println(String.format(java.util.Locale.US,"%-14s shapes %6.1f  kpx %7.1f  entry kpx %7.1f  glyphs %5.1f  calls %4d  measures %4d  KB %6.1f  software %5.1f",
    name,shapes1,area1,entry,glyphs1,calls1,measures1,kb,software1));
   if(why)for(java.util.Map<String,Long> by:java.util.Arrays.asList(steady,Canvas.by)){System.out.println(by==steady?"   steady":"   entry");java.util.List<java.util.Map.Entry<String,Long>> top=new java.util.ArrayList<java.util.Map.Entry<String,Long>>(by.entrySet());
    java.util.Collections.sort(top,new java.util.Comparator<java.util.Map.Entry<String,Long>>(){public int compare(java.util.Map.Entry<String,Long> a,java.util.Map.Entry<String,Long> b){return b.getValue().compareTo(a.getValue());}});
    for(int i=0;i<Math.min(8,top.size());i++)System.out.println("    "+top.get(i).getKey()+"  "+top.get(i).getValue()/frames);}
   r.trim(-1);
  }
 }
}
'''


def measure(why=''):
    graphics = dict(renderer.GRAPHICS, Path=PATH, Paint=PAINT, Canvas=CANVAS)
    graphics['ColorMatrixColorFilter'] = 'public class ColorMatrixColorFilter {public ColorMatrixColorFilter(float[] m){}}'
    with tempfile.TemporaryDirectory(prefix='vn-frame-cost-') as tmp:
        return renderer.render(tmp, graphics=graphics, harness=HARNESS, main='com.veloster.vehicle.FrameCost',
                               args=[why] if why else [])



class FrameCostTests(unittest.TestCase):
    def test_screens_reuse_their_shapes(self):
        """A full 800 x 480 screen is 384 kpx. Before this check three screens redrew 1,000 to 2,900 kpx every frame."""
        rows = [line.split() for line in measure().splitlines()]
        self.assertEqual(37, len(rows))
        for row in rows:
            name, steady, entry = row[0], float(row[4]), float(row[7])
            self.assertLess(steady, 10, name + ': new shapes every frame')
            self.assertLess(entry, 30, name + ': new shapes in every entry frame')
            measures = int(row[row.index('measures') + 1])
            if name == 'overview':
                self.assertLess(measures, 75, 'avoid measuring the same card values twice')
            if name == 'graphs':
                self.assertLess(measures, 16, 'reuse header and tab widths across frames')
                # The default three one-minute histories alone used to allocate over 10 KiB per draw.
                self.assertLess(float(row[row.index('KB') + 1]), 8, 'reuse the plot buffer across graphs and frames')
            if name == 'cassette':
                self.assertLess(float(row[-1]), 4, 'tape should not repaint every ring into a bitmap each frame')


if __name__ == '__main__':
    if len(sys.argv) > 1 and not sys.argv[1].startswith('-'):
        print(measure(sys.argv[1]))
    else:
        print(measure())
