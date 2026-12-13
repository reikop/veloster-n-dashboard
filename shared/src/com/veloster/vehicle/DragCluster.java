package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.LinearGradient;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import java.io.InputStream;
import java.io.IOException;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.Locale;
import com.veloster.i18n.UiText;

/**
 * Drag start tree. Each run requires confirmation of the safety notice.
 * Once armed, staying stopped for 1.5 s stages the tree, three ambers count down, green waits up to 10 s for the launch.
 * Times run from the launch (speed > 0.5 km/h): reaction from green (a launch before green lights red), 0-60,
 * 0-100 km/h, 201 m (1/8 mile, integrated speed) and the speed there. Best of the session alongside. One run per arm:
 * the run's end, the green timeout, the 취소 key or leaving the tab disarms.
 */
final class DragCluster extends ClusterKit {
    private static final int TX=0xfff4f9ff,MU=0xffabc0d3,AM=0xffffc35b,GR=0xff52f7b2,RD=0xffff586d,ACC=0xffa4d9ef;
    private static final Paint.Align L=Paint.Align.LEFT,C=Paint.Align.CENTER,R=Paint.Align.RIGHT;
    private static final int[] ROW_Y={94,131,171,220,270,320,371};
    private static final String[] LABEL={"반응 시간","0 → 60 km/h","0 → 100 km/h","201 m (1/8마일)","통과 속도"};
    private static final int[] SCALE={60,100};
    private static final String[] SECONDS={"0","3","6","9","12 s"};
    private static final Shader.TileMode CLAMP=Shader.TileMode.CLAMP;
    private final Shader face=new LinearGradient(268,52,740,245,0xff17324e,0xff0a1524,CLAMP);
    private final Shader foot=new LinearGradient(0,363,0,480,0x0004070d,0xff04070d,CLAMP);
    private final Shader stripe=new LinearGradient(282,0,792,0,0xff235579,0xff112840,CLAMP);
    private static final int SPEED=0xff71d8ff;
    private static final float GRAPH_X=324,GRAPH_W=416,BASE=458,HEIGHT=85;
    private final float[] segments=new float[4*(DragTrace.POINTS-1)];
    private final DragTrace trace=new DragTrace();
    ShiftGuide.Cue shift;
    private Bitmap tree;
    float entryPhase=1;
    boolean soundEnabled=true;
    static final int AMBER=1,GO=2,FOUL=3;
    private int light=-1,pending;
    private long lightSince;

    /** One cue per visible lens row. A brief retry covers a previous beep still closing its track.
     * Missed lights are never replayed later, including after cancel, muting or a hidden screen. */
    private void signal(int row){
        if(light==row)return;
        light=row;lightSince=now;
        pending=!soundEnabled||row<2?0:row==5?GO:row==6?FOUL:AMBER;
    }
    int cue(long time){
        if(!soundEnabled||time-lightSince>300||time<lightSince)pending=0;
        return pending;
    }
    void clearCue(){pending=0;}
    boolean showingNotice(){return notice;}
    boolean dismissNotice(){
        if(!notice)return false;
        notice=false;
        return true;
    }

    void load(android.content.Context context){
        if(tree!=null)return;
        try{
            InputStream input=context.getAssets().open("drag/strip.jpg");
            try{tree=BitmapFactory.decodeStream(input);}finally{input.close();}
        }catch(IOException e){android.util.Log.w("Drag","Track artwork unavailable",e);}
    }

    @Override void trim(){
        super.trim();
        tree=recycle(tree);
        notice=armed=false;stoppedAt=treeAt=launchAt=-1;lastAt=0;light=-1;pending=0;
    }
    private long stoppedAt=-1,treeAt=-1,launchAt=-1,lastAt;
    private boolean foul,armed,notice;
    /** Why the last arm ended, shown until the next one: 0 none, 1 run complete, 2 green timed out. */
    private int outcome;
    private static final long GREEN_WAIT=10000;
    private static final int KL=14,KT=400,KR=254,KB=466;   // the key, under the tree
    private float dist;
    private final float[] cur=new float[5],best={Float.NaN,Float.NaN,Float.NaN,Float.NaN,Float.NaN};   // reaction, 0-60, 0-100, 201 m, trap
    { themed=true; java.util.Arrays.fill(cur,Float.NaN); }

    @Override protected void draw(Canvas c){
        float v=v(7);long gap=lastAt==0?0:now-lastAt;lastAt=now;
        if(gap>2000){launchAt=-1;treeAt=-1;stoppedAt=-1;armed=false;}   // a hidden tab is no run
        boolean stopped=!Float.isNaN(v)&&v<0.5f;
        if(stopped){if(stoppedAt<0)stoppedAt=now;if(launchAt>=0)finish();if(armed&&treeAt<0&&now-stoppedAt>1500){treeAt=now;foul=false;}}
        else stoppedAt=-1;
        long green=treeAt<0?-1:treeAt+2000;
        if(launchAt<0&&green>=0&&now-green>GREEN_WAIT){treeAt=-1;armed=false;outcome=2;}
        if(!stopped&&!Float.isNaN(v)&&treeAt>=0&&launchAt<0){
            launchAt=now;foul=now<green;dist=0;trace.reset();java.util.Arrays.fill(cur,Float.NaN);cur[0]=(now-green)/1000f;
        }
        float e=launchAt<0?Float.NaN:(now-launchAt)/1000f;
        if(launchAt>=0&&!Float.isNaN(v)){
            dist+=v/3.6f*gap/1000f;
            if(Float.isNaN(cur[1])&&v>=60)cur[1]=e;
            if(Float.isNaN(cur[2])&&v>=100)cur[2]=e;
            if(Float.isNaN(cur[3])&&dist>=201){cur[3]=e;cur[4]=v;}
            trace.record(now-launchAt,v,revs(),s[8]);
            if(e>20)finish();
        }
        boolean staged=treeAt>=0&&launchAt<0;
        float since=treeAt<0?-1:(now-treeAt)/1000f;
        boolean greenOn=(staged&&since>=2)||(launchAt>=0&&!foul&&now-launchAt<1200);
        String state=launchAt>=0?(foul?t("부정 출발"):"GO"):staged?(since<2?t("곧 출발"):Fmt.f(t("출발하세요 · %d초"),(int)Math.ceil((green+GREEN_WAIT-now)/1000f))):armed?(stopped?t("정지 유지 · 곧 트리 시작"):t("정차하면 트리가 켜집니다"))
            :outcome==1?t("측정 완료"):outcome==2?t("시간 초과 · 취소됨"):t("측정 준비를 누르세요");
        int ink=launchAt>=0?(foul?RD:GR):greenOn?GR:armed?AM:outcome==1?GR:ACC;
        fill(c,0,52,800,480,0xff070e18);
        if(tree!=null)c.drawBitmap(tree,0,52,p);
        int row=launchAt>=0&&foul?6:greenOn?5:-1;
        if(staged&&!greenOn){
            for(int k=1;k<=3;k++)if(since>=k*.5f&&since<k*.5f+.4f)row=k+1;
        }
        signal(row);
        lamps(c,armed&&stopped||staged,staged);
        shaded(c,0,363,268,480,foot);
        fill(c,267,52,269,480,0xff2a4762);
        action(c);
        header(c,state,ink,v,e);
        times(c);
        graph(c);
        if(notice)safetyNotice(c);
    }

    private static final int LEFT=116,CANCEL_END=356,CONFIRM=372,RIGHT=684,TOP=316,BOTTOM=382;

    private void safetyNotice(Canvas c){
        fill(c,0,52,800,480,0xcf020812);
        round(c,88,116,712,410,18,0xff101f31);
        outline(c,88,116,712,410,18,1.5f,0xff46627d);
        ring(c,135,161,16,2.5f,ACC);
        dot(c,135,154,2.2f,ACC);
        line(c,135,159,135,170,3,ACC);
        bold(c,t("측정 전 확인"),169,171,25,TX,L);
        StartupBadge.mark(c,630,147,54);
        fill(c,LEFT,196,RIGHT,197,0xff344d66);
        bold(c,t("안전한 곳에서 측정해 주세요."),LEFT,238,24,ACC,L);
        bold(c,t("주변에 사람이나 다른 차량이 없는지 먼저 살펴보세요."),LEFT,276,20,TX,L);
        round(c,LEFT,TOP,CANCEL_END,BOTTOM,10,0xff21364b);
        outline(c,LEFT,TOP,CANCEL_END,BOTTOM,10,1,0xff4b6781);
        round(c,CONFIRM,TOP,RIGHT,BOTTOM,10,0xff98daff);
        bold(c,t("취소"),(LEFT+CANCEL_END)/2,357,22,TX,C);
        bold(c,t("확인 후 준비"),(CONFIRM+RIGHT)/2,357,22,0xff061827,C);
    }

    /** Consume body touches while the notice is visible. Only a complete tap on confirm can arm. */
    boolean noticeTap(float x,float y,float downX,float downY){
        if(!notice)return false;
        if(y>=TOP&&y<=BOTTOM&&downY>=TOP&&downY<=BOTTOM){
            if(x>=CONFIRM&&x<=RIGHT&&downX>=CONFIRM&&downX<=RIGHT){
                notice=false;armed=true;outcome=0;
            }else if(x>=LEFT&&x<=CANCEL_END&&downX>=LEFT&&downX<=CANCEL_END)notice=false;
        }
        return true;
    }

    private void shaded(Canvas c,float x,float y,float right,float bottom,Shader shader){
        shaded(c,x,y,right,bottom,shader,255);
    }

    private void shaded(Canvas c,float x,float y,float right,float bottom,Shader shader,int alpha){
        p.setStyle(Paint.Style.FILL);p.setColor((alpha<<24)|0xffffff);p.setShader(shader);
        c.drawRect(x,y,right,bottom,p);p.setShader(null);
    }

    private void action(Canvas c){
        boolean running=launchAt>=0;
        int bg=running?0xf1102231:armed?0xfa251f18:0xff98daff;
        int ink=running?(foul?RD:GR):armed?AM:0xff061827;
        round(c,KL,KT,KR,KB,12,bg);
        outline(c,KL,KT,KR,KB,12,1.5f,running||armed?ink:0xffe1f6ff);
        String name=running?("ko".equals(UiText.language())?"측정 중":"Timing"):armed?t("취소"):t("측정 준비");
        float x=(KL+KR-width(name,24,Typeface.DEFAULT_BOLD))*.5f-20;
        if(running)dot(c,x+8,433,8,ink);
        else if(armed)round(c,x,425,x+16,441,3,ink);
        else{
            // Start flag.
            line(c,x-3,422,x-3,445,2,ink);
            for(int i=0;i<4;i++)for(int j=0;j<3;j++)if((i+j)%2==0)
                fill(c,x+5*i,422+5*j,x+5*i+5,427+5*j,ink);
        }
        bold(c,name,x+36,442,24,ink,L);
    }

    private void header(Canvas c,String state,int ink,float speed,float elapsed){
        shaded(c,269,52,800,195,face);
        StartupBadge.mark(c,288,66,48);
        bold(c,"DRAG",345,85,21,TX,L);
        speaker(c);
        bold(c,state,780,85,17,ink,R);
        shiftLights(c);
        String kmh=fmt("%.0f",speed);
        bold(c,kmh,286,164,59,TX,L);
        float labelX=294+width(kmh,59,Typeface.DEFAULT_BOLD);
        bold(c,"km/h",labelX,162,17,ACC,L);
        boolean up=shift.shift;
        round(c,478,121,534,166,8,up?0xffa6e6ff:0xff0a1828);
        outline(c,478,121,534,166,8,1.3f,up?TX:0xff437192);
        bold(c,"GEAR",506,134,11,up?0xff0a1828:MU,C);
        bold(c,gear(),506,160,26,up?0xff0a1828:ACC,C);
        boolean live=launchAt>=0;
        float time=live?elapsed:best[2];
        String readout=Float.isNaN(time)?"—":Fmt.f("%.3f",time);
        bold(c,readout,754,162,51,live?ink:TX,R);
        bold(c,"s",777,161,23,MU,R);
        boolean ko="ko".equals(UiText.language());
        String label=live?(ko?"경과 시간":"Elapsed time"):(ko?"최고  0 → 100 km/h":"Best  0 → 100 km/h");
        bold(c,label,779,185,14,MU,R);
        float odd=v(Telemetry.CLUTCH_ODD),even=v(Telemetry.CLUTCH_EVEN);
        if(live)bold(c,Fmt.f(dist<201?"%.0f m  /  201 m":"%.0f m",dist),290,185,15,TX,L);
        else if(!Float.isNaN(odd)||!Float.isNaN(even)){
            int heat=Math.max(Telemetry.clutchLevel(odd),Telemetry.clutchLevel(even));
            bold(c,String.format(Locale.US,t("클러치 홀 %s° · 짝 %s°"),fmt("%.0f",odd),fmt("%.0f",even)),290,185,14,heat==2?RD:heat==1?AM:MU,L);
        }else bold(c,"201 m   /   1/8 MILE",290,185,14,MU,L);
        fill(c,288,192,780,195,0xff2c4862);
        if(live)fill(c,288,192,288+492*clamp(dist/201,0,1),195,ink);
    }

    private float revs(){return s[0].ageMs<=500?v(0):Float.NaN;}

    /** Use the live F1 cue even during the lamp test. No simulated RPM or gear advice. */
    private void shiftLights(Canvas c){
        boolean up=shift.shift,flash=up&&blink(now,420);
        bold(c,up?"SHIFT ↑":"SHIFT",288,112,14,up?TX:MU,L);
        for(int i=0;i<15;i++){
            int x=351+22*i+4*(i/5);
            int ink=up?(flash?0xffe2f9ff:0xff46bcff):i<5?GR:i<10?AM:RD;
            boolean lit=up||i<shift.leds;
            round(c,x,99,x+19,113,3,0xff06101b);
            round(c,x+1,100,x+18,112,2,lit?ink:0xff294256);
            if(lit)fill(c,x+3,101,x+16,103,0x9affffff);
        }
        bold(c,fmt("%,.0f",revs()),746,113,18,TX,R);
        bold(c,"rpm",780,112,13,MU,R);
    }

    private void speaker(Canvas c){
        int ink=soundEnabled?ACC:MU;
        round(c,423,59,470,94,8,0x99070f1a);
        outline(c,423,59,470,94,8,1,soundEnabled?0xff3b6584:0xff304356);
        fill(c,434,73,440,81,ink);
        path.reset();path.moveTo(439,73);path.lineTo(445,68);path.lineTo(445,86);path.lineTo(439,81);path.close();
        poly(c,ink);
        if(soundEnabled){
            DialArt.arc(c,444,77,8,-47,94,2,col(ink));
            DialArt.arc(c,444,77,13,-48,96,2,col(ink));
        }else{
            line(c,450,73,458,81,2,RD);
            line(c,450,81,458,73,2,RD);
        }
    }

    private void times(Canvas c){
        bold(c,t("기록"),295,214,14,MU,L);
        bold(c,t("이번"),615,214,14,TX,R);
        bold(c,t("최고"),779,214,14,AM,R);
        for(int i=0;i<5;i++){
            int y=237+24*i;
            c.save();
            if(entryPhase<1)c.translate(18*DashMotion.remaining(entryPhase,.06f+i*.065f,.43f),0);
            if(i==2){
                shaded(c,282,y-18,787,y+6,stripe);
                fill(c,282,y-18,286,y+6,ACC);
            }else if(i==0||i==3)fill(c,289,y+6,780,y+7,0xff1c2c40);
            bold(c,t(LABEL[i]),295,y,16,i==2?TX:MU,L);
            bold(c,val(cur[i],i),615,y,18,i==0&&cur[0]<0?RD:TX,R);
            bold(c,val(best[i],i),779,y,18,AM,R);
            c.restore();
        }
    }

    private static float graphX(float ms){return GRAPH_X+GRAPH_W*ms/DragTrace.WINDOW_MS;}

    private void graph(Canvas c){
        fill(c,269,343,800,480,0xff0d1b2a);
        bold(c,"km/h",315,362,14,SPEED,R);
        bold(c,"RPM",750,362,14,AM,L);
        if(trace.changes==0)
            bold(c,t(armed||notice||trace.size>0?"출발 후 12초 기록":"안전한 곳에서 측정해 주세요."),532,362,13,MU,C);
        for(int speed:SCALE){
            float y=BASE-speed/trace.top*HEIGHT;
            fill(c,GRAPH_X,y,741,y+1,0xff25394d);
            bold(c,speed==60?"60":"100",315,y+4,13,SPEED,R);
        }
        for(int rpm=2000;rpm<=6000;rpm+=2000){
            float y=BASE-rpm/8000f*HEIGHT;
            fill(c,735,y,741,y+1,AM);
            bold(c,rpm==2000?"2k":rpm==4000?"4k":"6k",750,y+4,13,AM,L);
        }
        for(int i=0;i<SECONDS.length;i++){
            float x=GRAPH_X+i*GRAPH_W/4;
            fill(c,x,373,x+1,BASE,0xff243749);
            bold(c,SECONDS[i],x,474,12,MU,C);
        }
        fill(c,GRAPH_X,BASE,741,BASE+1,0xff486179);
        changeMarkers(c);
        plot(c,trace.rpm,8000,AM);
        plot(c,trace.speed,trace.top,SPEED);
        for(int i=1;i<=2;i++){
            float t=cur[i];
            if(!Float.isNaN(t)&&t<=12){
                float x=graphX(t*1000),y=BASE-SCALE[i-1]/trace.top*HEIGHT;
                dot(c,x,y,5,0xff0d1b2a);dot(c,x,y,3.5f,TX);
            }
        }
    }

    private void plot(Canvas c,float[] data,float max,int ink){
        int n=0;
        float lastX=0,lastY=Float.NaN;
        for(int i=0;i<trace.size;i++){
            float x=graphX(trace.time[i]),y=BASE-clamp(data[i]/max,0,1)*HEIGHT;
            if(i>0&&!Float.isNaN(lastY)&&!Float.isNaN(y)&&trace.time[i]-trace.time[i-1]<=500){
                segments[n++]=lastX;segments[n++]=lastY;segments[n++]=x;segments[n++]=y;
            }
            lastX=x;lastY=y;
        }
        if(n>0){
            p.setColor(col(ink));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2.5f);
            p.setStrokeCap(Paint.Cap.ROUND);
            c.drawLines(segments,0,n,p);
            p.setStrokeCap(Paint.Cap.BUTT);
        }
        if(!Float.isNaN(lastY))dot(c,lastX,lastY,3.6f,ink);
    }

    private void changeMarkers(Canvas c){
        // The tick always stays on the true timestamp. Compact labels for close shifts.
        float left=GRAPH_X;
        for(int i=0;i<trace.changes;i++){
            float x=graphX(trace.changeTime[i]);
            float right=i+1<trace.changes?(x+graphX(trace.changeTime[i+1]))*.5f-2:GRAPH_X+GRAPH_W;
            line(c,x,369,x,BASE,1.4f,0xa0d8e7f5);
            dot(c,x,369,2.5f,TX);
            float size=13,space=right-left;
            String text=trace.detail[i];
            float w=width(text,size,Typeface.DEFAULT_BOLD);
            if(w>space){
                text=trace.change[i];
                size=12;
                w=width(text,size,Typeface.DEFAULT_BOLD);
            }
            if(w<=space)bold(c,text,clamp(x,left+w/2,right-w/2),362,size,TX,C);
            left=right+4;
        }
    }

    private void finish(){
        if(launchAt<0)return;
        if(!foul&&!Float.isNaN(cur[0])&&(Float.isNaN(best[0])||cur[0]<best[0]))best[0]=cur[0];
        for(int i=1;i<4;i++)if(!Float.isNaN(cur[i])&&(Float.isNaN(best[i])||cur[i]<best[i]))best[i]=cur[i];
        if(!Float.isNaN(cur[4])&&(Float.isNaN(best[4])||cur[4]>best[4]))best[4]=cur[4];
        launchAt=-1;treeAt=-1;armed=false;outcome=1;
    }
    @Override boolean tap(float x,float y){
        if(x>=419&&x<475&&y>=58&&y<99){
            soundEnabled=!soundEnabled;pending=0;return true;
        }
        if(x<KL||x>KR||y<KT||y>KB||launchAt>=0)return false;   // no key while a run is timed
        if(armed){armed=false;treeAt=-1;outcome=0;pending=0;}else notice=true;
        return true;
    }
    private static String val(float x,int i){return Float.isNaN(x)?"—":i==4?Fmt.f("%.0f km/h",x):Fmt.f("%.3f s",x);}
    private static Shader lens(int color,int edge){
        return new RadialGradient(0,0,2,
            new int[]{0xfffafff7,color,edge,0xaf000000|(edge&0xffffff),0x50000000|(edge&0xffffff),edge&0xffffff},
            new float[]{0,.21f,.43f,.5f,.61f,1},CLAMP);
    }
    private final Shader white=lens(0xfffffde1,0xffffce64),yellow=lens(0xffffe86a,0xffff9400),
        emerald=lens(0xffaffeac,0xff00f77c),red=lens(0xffff9183,0xffff1229);

    // The entry is a silent lamp test. Each pair stays lit as the next joins it, then all
    // fade together so neither green nor red is mistaken for a start or a foul.
    private static int entryAlpha(float phase,int row){
        float rise=clamp((phase-.03f-.10f*row)/.05f,0,1);
        float fade=clamp((1-phase)/.18f,0,1);
        return Math.round(255*rise*fade*fade*(3-2*fade));
    }

    /** Lamp centres in the native 268 x 428 artwork, translated below the dashboard strip. */
    private void lamps(Canvas c,boolean pre,boolean staged){
        boolean testing=entryPhase<1&&!armed&&launchAt<0;
        for(int i=0;i<ROW_Y.length;i++){
            boolean on=i==0?pre:i==1?staged:i==light;
            int alpha=testing?entryAlpha(entryPhase,i):on?255:0;
            if(alpha==0&&tree!=null)continue;
            int y=ROW_Y[i],x=i<2?101:98;
            float radius=i<2?10:18.5f;
            Shader glow=i<2?white:i==5?emerald:i==6?red:yellow;
            for(int side=0;side<2;side++){
                int cx=side==0?x:268-x;
                if(tree==null){dot(c,cx,y,radius+4,0xff213141);dot(c,cx,y,radius,0xff080d12);}
                if(alpha==0)continue;
                c.save();c.translate(cx,y);c.scale(radius,radius);
                shaded(c,-2,-2,2,2,glow,alpha);c.restore();
                ring(c,cx,y,radius*.8f,1.3f,((148*alpha/255)<<24)|0xffffff);
                for(int j=-2;j<=2;j++){
                    float span=radius*(j==2||j==-2?.62f:.82f);
                    line(c,cx-span,y+j*radius*.28f,cx+span,y+j*radius*.28f,1,((73*alpha/255)<<24)|0xffffff);
                }
            }
        }
    }
}
