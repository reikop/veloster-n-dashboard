package com.veloster.vehicle;

import android.graphics.Canvas;
import android.graphics.Bitmap;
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
 * Once armed, holding the brake at rest stages the tree, three ambers count down, green waits up to 10 s for the launch.
 * Times run from the accelerator packet after brake release: reaction from green (a launch before green lights red), 0-60,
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
        if(selectedRun!=null){selectedRun=null;return true;}
        if(ranking){ranking=false;DragBoard.LIVE.request(false);return true;}
        if(!notice)return false;
        notice=false;
        return true;
    }

    void load(android.content.Context context){
        if(tree!=null)return;
        try{
            InputStream input=context.getAssets().open("drag/strip.jpg");
            try{tree=decodeOpaque(input,false);}finally{input.close();}
        }catch(IOException e){android.util.Log.w("Drag","Track artwork unavailable",e);}
    }

    @Override void trim(){
        super.trim();
        tree=recycle(tree);
        pause();
    }
    // A brief pause must disarm the run even while the tree is still on screen.
    void pause(){
        selectedRun=null;dismissNotice();
        notice=armed=false;stoppedAt=treeAt=launchAt=-1;lastAt=0;light=-1;pending=0;
    }
    private long stoppedAt=-1,treeAt=-1,launchAt=-1,lastAt;
    private boolean foul,armed,notice,ranking,continuous,moved,pedalReady;
    private long speedAt;
    private float lastSpeed;
    private static final int FRESH=500;
    private int speedSource=-1;
    private int rankTab=2;
    private int[] selectedRun;
    private int shiftPage;
    private String runOwner;
    private static final String[] TABS={"반응","0–60","0–100","201 m","통과 속도"};
    /** Why the last arm ended, shown until the next one: 0 none, 1 run complete, 2 green timed out. */
    private int outcome;
    private static final long GREEN_WAIT=10000;
    private static final int KL=14,KT=400,KR=254,KB=466;   // the key, under the tree
    private float dist;
    private final float[] cur=new float[5],best={Float.NaN,Float.NaN,Float.NaN,Float.NaN,Float.NaN};   // reaction, 0-60, 0-100, 201 m, trap
    { themed=true; java.util.Arrays.fill(cur,Float.NaN); }

    @Override protected void draw(Canvas c){
        float v=v(7);long gap=lastAt==0?0:now-lastAt;lastAt=now;
        int source=model==null?SpeedSource.EXISTING:model.speedSource();
        if(speedSource!=source&&speedSource!=-1)gap=2001;
        speedSource=source;
        if(gap>2000){launchAt=-1;treeAt=-1;stoppedAt=-1;armed=false;}   // a hidden tab is no run
        boolean speedFresh=!Float.isNaN(v)&&s[7].ageMs<=FRESH;
        boolean stopped=speedFresh&&v<0.5f;
        float gas=v(9),bar=v(10);
        float sw=s[Telemetry.BRAKE_SWITCH].ageMs<=FRESH?v(Telemetry.BRAKE_SWITCH):Float.NaN;
        boolean pedals=s[9].ageMs<=FRESH&&!Float.isNaN(gas)
            &&(!Float.isNaN(sw)||(s[10].ageMs<=FRESH&&!Float.isNaN(bar)));
        boolean brake=pedals&&Telemetry.braking(sw,bar);
        boolean released=pedals&&(!Float.isNaN(sw)?sw==0:bar<=1);
        // Require a stopped brake hold with the accelerator at rest. Speed never starts the timer.
        if(stopped&&brake&&gas<=1){
            if(stoppedAt<0)stoppedAt=now;
            if(armed&&treeAt<0&&now-stoppedAt>1500){
                treeAt=now;foul=false;pedalReady=true;
            }
        }else stoppedAt=-1;
        long green=treeAt<0?-1:treeAt+2000;
        if(launchAt<0&&treeAt>=0){
            long pressedAt=now-s[9].ageMs;
            if(!pedals||!speedFresh)pedalReady=false;
            else if(gas<=1)pedalReady=true;
            if(pedalReady&&released&&gas>=3&&pressedAt>=treeAt&&pressedAt<=green+GREEN_WAIT){
                launchAt=pressedAt;foul=launchAt<green;continuous=gap<=FRESH;
                moved=false;dist=0;speedAt=launchAt;lastSpeed=0;
                trace.reset();java.util.Arrays.fill(cur,Float.NaN);cur[0]=(launchAt-green)/1000f;
            }else if(now-green>GREEN_WAIT||(speedFresh&&v>3)){
                treeAt=-1;armed=false;outcome=2;
            }else if(pedals&&gas>=3)pedalReady=false; // Never launch by releasing the brake onto held throttle.
        }
        if(launchAt>=0&&(gap>FRESH||!speedFresh))continuous=false;
        if(launchAt>=0&&stopped&&moved)finish();
        if(launchAt>=0&&!moved&&now-launchAt>5000){launchAt=treeAt=-1;armed=false;outcome=2;}
        float e=launchAt<0?Float.NaN:(now-launchAt)/1000f;
        if(launchAt>=0&&speedFresh){
            long at=now-s[7].ageMs;
            if(at>=speedAt){
                moved|=v>=0.5f;
                float split=(at-launchAt)/1000f;
                dist+=(lastSpeed+v)*(at-speedAt)/7200f;
                lastSpeed=v;speedAt=at;
                if(Float.isNaN(cur[1])&&v>=60)cur[1]=split;
                if(Float.isNaN(cur[2])&&v>=100)cur[2]=split;
                if(Float.isNaN(cur[3])&&dist>=201){cur[3]=split;cur[4]=v;}
            }
            trace.record(now-launchAt,v,revs(),s[8],s[0].ageMs);
        }
        if(launchAt>=0&&e>20)finish();
        boolean staged=treeAt>=0&&launchAt<0;
        float since=treeAt<0?-1:(now-treeAt)/1000f;
        boolean greenOn=(staged&&since>=2)||(launchAt>=0&&!foul&&now-launchAt<1200);
        String state=launchAt>=0?(foul?t("부정 출발"):"GO"):staged?(since<2?t("곧 출발"):Fmt.f(t("출발하세요 · %d초"),(int)Math.ceil((green+GREEN_WAIT-now)/1000f))):armed?(!pedals?t("페달 신호 대기"):stopped&&brake&&gas<=1?t("정지 유지 · 곧 트리 시작"):t("브레이크 밟고 정차"))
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
        if(selectedRun!=null){runDetails(c);return;}
        if(ranking){standings(c);return;}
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
        if(!armed){
            round(c,480,59,558,94,8,0xff214663);
            bold(c,t("순위"),519,83,16,ACC,C);
        }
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
        if(outcome==1&&!armed){
            round(c,478,199,622,218,6,0xff214663);
            bold(c,t("이번 기록 상세") + "  ›",550,214,14,ACC,C);
        }else bold(c,t("이번"),615,214,14,TX,R);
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

    private String rankValue(int value){
        return value<0?"—":rankTab==4?value+" km/h":Fmt.f("%.3f s",value/1000.0);
    }
    private void standings(Canvas c){
        round(c,KL,KT,KR,KB,12,0xff193651);
        outline(c,KL,KT,KR,KB,12,1.5f,ACC);
        bold(c,t("측정 화면"),134,442,22,TX,C);
        shaded(c,269,52,800,207,face);
        StartupBadge.mark(c,288,66,48);
        bold(c,"DRAG  /  "+t("순위"),346,86,21,TX,L);
        bold(c,t(LABEL[rankTab]),775,85,17,ACC,R);
        for(int i=0;i<DragBoard.SIZE;i++){
            float x=284+100*i;
            round(c,x,107,x+96,150,8,i==rankTab?0xff97dbff:0xff20354a);
            bold(c,t(TABS[i]),x+48,135,16,i==rankTab?0xff061827:TX,C);
        }
        DriveBoard.Board board=DragBoard.LIVE.board();
        int mine=board==null?0:board.mine[rankTab];
        round(c,284,160,780,205,8,0xff123837);
        bold(c,mine==0?"—":"#"+mine,300,189,18,GR,L);
        bold(c,t("내 차량"),380,189,18,GR,L);
        bold(c,rankValue(DragBoard.LIVE.best(rankTab)),747,189,20,GR,R);
        if(DragBoard.LIVE.run(rankTab)!=null)bold(c,"›",767,190,22,GR,C);
        if(board==null||board.names[rankTab].length==0){
            bold(c,t(board==null?DragBoard.LIVE.message():"아직 등록된 기록이 없습니다"),532,309,19,MU,C);
        }else for(int j=0;j<Math.min(6,board.names[rankTab].length);j++){
            int y=236+j*36;
            String name=board.names[rankTab][j];
            float w=width(name,18,Typeface.DEFAULT_BOLD);
            bold(c,"#"+board.ranks[rankTab][j],300,y,17,j==0?AM:ACC,L);
            bold(c,name,380,y,w>240?18*240/w:18,TX,L);
            bold(c,rankValue(board.values[rankTab][j]),747,y,18,j==0?AM:TX,R);
            if(board.runs[rankTab]!=null&&board.runs[rankTab][j]!=null)bold(c,"›",767,y,22,ACC,C);
            fill(c,290,y+10,775,y+11,0xff21374c);
        }
        bold(c,t("내 기록 공유는 N Drive에서 선택"),532,457,15,MU,C);
    }

    private void selectRun(String owner,String data){
        if(data==null)return;
        String[] raw=data.split(",");
        if(raw.length<8||raw.length>56||(raw.length-8)%6!=0)return;
        int[] parsed=new int[raw.length];
        try{for(int i=0;i<raw.length;i++)parsed[i]=Integer.parseInt(raw[i]);}
        catch(NumberFormatException bad){return;}
        selectedRun=parsed;runOwner=owner;shiftPage=0;
    }
    private String number(int n){return n<0?"—":Integer.toString(n);}
    private void runDetails(Canvas c){
        int[] r=selectedRun;
        fill(c,0,52,800,480,0xff091522);
        bold(c,t("주행 상세"),24,86,21,TX,L);
        bold(c,runOwner,170,85,Math.min(17,17*250/Math.max(1,width(runOwner,17,Typeface.DEFAULT_BOLD))),ACC,L);
        round(c,675,61,782,99,9,0xff214663);
        bold(c,t("닫기"),728,86,17,TX,C);
        if(r[2]>=r[1]&&r[1]>=0)
            bold(c,"60–100 km/h    "+Fmt.f("%.3f s",(r[2]-r[1])/1000.0),644,86,17,GR,R);

        round(c,16,108,464,385,12,0xff102234);
        round(c,476,108,784,385,12,0xff102234);
        bold(c,t("최고 속도"),92,131,14,MU,C);
        bold(c,number(r[7])+" km/h",92,158,22,SPEED,C);
        bold(c,t("출발 RPM"),240,131,14,MU,C);
        bold(c,number(r[5]),240,158,22,AM,C);
        bold(c,t("최고 RPM"),388,131,14,MU,C);
        bold(c,number(r[6]),388,158,22,AM,C);
        fill(c,165,122,166,159,0xff2b4258);fill(c,314,122,315,159,0xff2b4258);
        // The live trace only belongs to the latest launch. Saved runs contain measured splits.
        if(!ranking)detailTrace(c,r);else splitBars(c,r);
        shiftBars(c,r);
        for(int i=0;i<5;i++){
            int x=16+i*155;
            boolean chosen=ranking&&i==rankTab;
            round(c,x,396,x+148,468,9,chosen?0xff1f425a:0xff142a40);
            if(chosen)round(c,x+12,396,x+136,399,1,SPEED);
            bold(c,t(TABS[i]),x+74,420,16,chosen?SPEED:MU,C);
            String value=r[i]<0?"—":i==4?r[i]+" km/h":Fmt.f("%.3f s",r[i]/1000.0);
            bold(c,value,x+74,453,22,chosen?SPEED:TX,C);
        }
    }
    private static final String[] SPLITS={"0–60","0–100","60–100","201 m"};
    private void splitBars(Canvas c,int[] r){
        int scale=Math.max(1,Math.max(r[1],Math.max(r[2],r[3])));
        for(int i=0;i<4;i++){
            int ms=i==0?r[1]:i==1?r[2]:i==2?(r[1]>=0&&r[2]>=r[1]?r[2]-r[1]:-1):r[3];
            int y=199+i*49;
            bold(c,SPLITS[i],32,y+6,17,TX,L);
            round(c,110,y-7,344,y+7,5,0xff263d52);
            if(ms>0)round(c,110,y-7,110+234f*ms/scale,y+7,5,i==2?GR:SPEED);
            bold(c,ms<0?"—":Fmt.f("%.3f s",ms/1000.0),449,y+6,17,ms<0?MU:TX,R);
        }
    }
    private void detailTrace(Canvas c,int[] r){
        int kmhMax=Math.max(80,40*((r[7]+39)/40)),rpmMax=Math.max(8000,4000*((r[6]+3999)/4000));
        final int x0=61,x1=420,y0=202,y1=346;
        for(int i=0;i<=4;i++){
            float y=y1-(y1-y0)*i/4f,x=x0+(x1-x0)*i/4f;
            line(c,x0,y,x1,y,1,0xff30465a);line(c,x,y0,x,y1,1,0xff243c51);
            bold(c,Integer.toString(kmhMax*i/4),53,y+5,13,SPEED,R);
            bold(c,i==0?"0":(rpmMax*i/4000)+"k",428,y+5,13,AM,L);
            bold(c,SECONDS[i],x,371,14,MU,C);
        }
        bold(c,"km/h",30,188,14,SPEED,L);
        bold(c,"RPM",449,188,14,AM,R);
        float last=-100;
        for(int j=8+shiftPage*12;j<Math.min(r.length,20+shiftPage*12);j+=6){
            if(r[j+2]>DragTrace.WINDOW_MS)continue;
            float x=x0+(x1-x0)*r[j+2]/(float)DragTrace.WINDOW_MS;
            line(c,x,y0,x,y1,1.6f,0xff87a4bc);
            float tx=clamp(x,x0+32,x1-32);
            if(tx-last>=48){
                bold(c,r[j]+"→"+r[j+1],tx,191,15,TX,C);last=tx;
            }
        }
        plot(c,trace.speed,kmhMax,SPEED,x0,x1-x0,y1,y1-y0,3.5f);
        plot(c,trace.rpm,rpmMax,AM,x0,x1-x0,y1,y1-y0,3.5f);
    }
    private void shiftBars(Canvas c,int[] r){
        int pages=(r.length-8+11)/12;
        bold(c,t("변속 RPM"),492,138,18,TX,L);
        if(pages>1){
            round(c,644,114,685,151,7,0xff244360);
            round(c,734,114,775,151,7,0xff244360);
            bold(c,"‹",664,140,25,TX,C);bold(c,"›",754,140,25,TX,C);
            bold(c,(shiftPage+1)+"/"+pages,709,138,15,TX,C);
        }
        if(pages==0)bold(c,t("확인된 변속 없음"),630,265,17,MU,C);
        int scale=Math.max(8000,4000*((r[6]+3999)/4000));
        for(int k=0;k<2;k++){
            int j=8+12*shiftPage+6*k;
            if(j>=r.length)break;
            int y=181+114*k;
            fill(c,491,y-26,769,y-25,0xff30465a);
            bold(c,r[j]+"→"+r[j+1],492,y,21,TX,L);
            bold(c,Fmt.f("%.3f s",r[j+2]/1000.0),618,y,16,MU,C);
            bold(c,number(r[j+3])+" km/h",769,y,16,SPEED,R);
            for(int i=0;i<2;i++){
                int rpm=r[j+4+i],ink=i==0?AM:GR,base=y+27+31*i;
                bold(c,t(i==0?"변속 전":"변속 후"),492,base+6,14,ink,L);
                round(c,551,base-7,698,base+7,4,0xff283f53);
                if(rpm>0)round(c,551,base-7,551+147f*rpm/scale,base+7,4,ink);
                bold(c,number(rpm),769,base+7,21,rpm<0?MU:ink,R);
            }
        }
    }

    private static float graphX(float ms){return GRAPH_X+GRAPH_W*ms/DragTrace.WINDOW_MS;}

    private void graph(Canvas c){
        fill(c,269,343,800,480,0xff0d1b2a);
        bold(c,"km/h",315,362,14,SPEED,R);
        bold(c,"RPM",750,362,14,AM,L);
        if((armed&&launchAt<0)||trace.changes==0)
            bold(c,t(armed&&launchAt<0?"녹색 신호 후 브레이크를 놓고 가속":notice||trace.size>0?"출발 후 12초 기록":"안전한 곳에서 측정해 주세요."),532,362,13,MU,C);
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
        plot(c,data,max,ink,GRAPH_X,GRAPH_W,BASE,HEIGHT,2.5f);
    }
    private void plot(Canvas c,float[] data,float max,int ink,float left,float w,float base,float height,float stroke){
        int n=0;
        float lastX=0,lastY=Float.NaN;
        for(int i=0;i<trace.size;i++){
            float x=left+w*trace.time[i]/DragTrace.WINDOW_MS,y=base-clamp(data[i]/max,0,1)*height;
            if(i>0&&!Float.isNaN(lastY)&&!Float.isNaN(y)&&trace.time[i]-trace.time[i-1]<=500){
                segments[n++]=lastX;segments[n++]=lastY;segments[n++]=x;segments[n++]=y;
            }
            lastX=x;lastY=y;
        }
        if(n>0){
            p.setColor(col(ink));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(stroke);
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
        DragBoard.LIVE.finish(cur,foul,continuous,trace);
        if(!foul&&!Float.isNaN(cur[0])&&(Float.isNaN(best[0])||cur[0]<best[0]))best[0]=cur[0];
        for(int i=1;i<4;i++)if(!Float.isNaN(cur[i])&&(Float.isNaN(best[i])||cur[i]<best[i]))best[i]=cur[i];
        if(!Float.isNaN(cur[4])&&(Float.isNaN(best[4])||cur[4]>best[4]))best[4]=cur[4];
        launchAt=-1;treeAt=-1;armed=false;outcome=1;
    }
    @Override boolean tap(float x,float y){
        if(selectedRun!=null){
            int pages=(selectedRun.length-8+11)/12;
            if(x>=667&&y<106)dismissNotice();
            else if(pages>1&&y>=108&&y<=154){
                if(x>=635&&x<690)shiftPage=(shiftPage+pages-1)%pages;
                if(x>=729&&x<=784)shiftPage=(shiftPage+1)%pages;
            }
            return true;
        }
        if(ranking){
            if(x>=KL&&x<=KR&&y>=KT&&y<=KB)dismissNotice();
            else if(x>=284&&x<784&&y>=106&&y<153)rankTab=(int)((x-284)/100);
            else if(x>=284&&x<784&&y>=159&&y<205)
                selectRun(t("내 차량"),DragBoard.LIVE.run(rankTab));
            else if(x>=284&&x<784&&y>=210&&y<426){
                int j=(int)((y-210)/36);
                DriveBoard.Board board=DragBoard.LIVE.board();
                if(board!=null&&board.runs[rankTab]!=null&&j<board.names[rankTab].length)
                    selectRun(board.names[rankTab][j],board.runs[rankTab][j]);
            }
            return true;
        }
        if(!armed&&outcome==1&&x>=280&&y>=196&&y<=480){
            selectRun(t(foul?"부정 출발":"이번 주행"),trace.summary(DragBoard.scores(cur)));
            return true;
        }
        if(!armed&&!notice&&x>=477&&x<563&&y>=56&&y<98){
            ranking=true;pending=0;DragBoard.LIVE.request(true);return true;
        }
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
