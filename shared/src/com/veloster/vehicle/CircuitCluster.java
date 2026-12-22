package com.veloster.vehicle;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import java.util.Locale;

/**
 * Circuit: at a known circuit (Circuits, from OpenStreetMap) the track is a minimap, north up, with the car on it and
 * the start / finish line; laps count by themselves from the first crossing (CircuitLap). On the right: the lap clock,
 * the live gap to the best lap at the same point of the track (with a bar), best / last / predicted lap, speed, gear
 * and an rpm bar, top speed this lap and last, and coolant / DCT clutch temperatures. CircuitSession owns
 * the timer across pages. Reset clears the current session. Completed lap records live in Records.
 * Which circuit: 자동 takes the one the car is at (Circuits.pick), else the nearest, so a driver on the way sees where
 * they are headed; a tap on the name opens the list (자동, then the circuits nearest first) to fix one. The choice is
 * not saved: the app starts on 자동.
 */
final class CircuitCluster extends ClusterKit {
    private static final int TX=0xffe6f1f6,MU=0xff91a5ae,LN=0xff1d2326,TRACK=0xff638398,ACC=0xffa4d9ef,PANEL=0xff101315,EDGE=0xff303638,
        GOOD=0xff2fe06a,BAD=0xffff4059,AMBER=0xffffb84d;
    private static final float ML=14,MT=60,MR=470,MB=470,L=486,R=786;
    private final CircuitSession session=CircuitSession.LIVE;
    final CircuitLap lap=session.lap;
    /** 초기화 asks for a second tap within 3 s. */
    private long resetAsk;
    private boolean listing;
    private static final float ROW=44,LIST_T=MT+58;
    { themed=true; }

    /**
     * Where to draw the car now: moved on from the last fix at the speed between the last two, for up to LEAD_MS, along
     * the track (it keeps to the corners); off a circuit in a straight line. A slower car shows a small step back when
     * the next fix comes.
     */
    private double[] dot(){
        double x=lap.x(),y=lap.y(),qx=lap.prevX(),qy=lap.prevY();long gap=lap.gapMs();
        long e=Math.min(LEAD_MS,System.nanoTime()/1000000-session.fixNano);
        if(Double.isNaN(qx)||gap<=0||gap>3000||e<=0)return new double[]{x,y};
        if(session.trackPath!=null){
            double s1=session.trackPath.along(x,y),v=session.trackPath.delta(session.trackPath.along(qx,qy),s1)/gap;
            if(Math.abs(v)*1000>100)return new double[]{x,y};   // a jump, not driving
            double[] on=session.trackPath.at(s1),a=session.trackPath.at(s1+v*e);   // keep the fix's offset from the track line
            return new double[]{a[0]+x-on[0],a[1]+y-on[1]};
        }
        return new double[]{x+(x-qx)*e/gap,y+(y-qy)*e/gap};
    }
    private static final long LEAD_MS=1200;
    /** The circuits nearest first (list order before a fix). */
    private int[] order(){
        Integer[] o=new Integer[session.dist.length];for(int i=0;i<o.length;i++)o[i]=i;
        if(GpsFix.any())java.util.Arrays.sort(o,new java.util.Comparator<Integer>(){public int compare(Integer a,Integer b){return Double.compare(session.dist[a],session.dist[b]);}});
        int[] r=new int[o.length];for(int i=0;i<r.length;i++)r[i]=o[i];return r;
    }
    private String km(double m){return m<1000?Fmt.f("%.0f m",m):Fmt.f("%.0f km",m/1000);}
    private long current(){return lap.state()==CircuitLap.TIMING?session.fixT+(System.nanoTime()/1000000-session.fixNano)-lap.startAt:-1;}

    @Override protected void draw(Canvas c){
        fill(c,0,52,800,480,0xff040506);
        DialArt.plate(c,ML,MT,MR,MB,18,col(0xff0a1823),col(0xff284557));
        for(int x=37;x<MR;x+=32)line(c,x,MT+56,x,MB-15,1,0xff122e40);
        for(int y=118;y<MB;y+=32)line(c,ML+10,y,MR-10,y,1,0xff122e40);
        fill(c,ML+9,MT+53,MR-9,MT+55,0xff2a5971);
        if(winding){drive(c);return;}
        switchMode(c);
        // the name is the button for the list; the same header as the winding roads
        String name=session.circuit>=0?t(Circuits.name(session.circuit)):t("서킷 선택");
        fitLabel(c,name,28,86,21,290,TX);
        float tx=28+Math.min(290,width(name,21,Typeface.DEFAULT_BOLD))+8;   // a drawn ▾: the head unit's font has no such glyph
        path.reset();path.moveTo(tx,76);path.lineTo(tx+11,76);path.lineTo(tx+5.5f,83);path.close();poly(c,TX);
        String sub=session.chosen<0?t("자동 · 가장 가까운 서킷"):t("직접 선택");
        if(session.circuit>=0)sub+="  ·  "+Fmt.f("%.2f km",Circuits.lengthM(session.circuit)/1000f);
        if(session.circuit>=0&&Circuits.lineEstimated(session.circuit))sub+="  ·  "+t("출발선 위치는 추정");
        fitLabel(c,sub,28,105,14,320,MU);
        if(listing)list(c);
        else if(session.circuit>=0){
            map(c);
            if(GpsFix.any()&&!GpsFix.fresh())hint(c,t("GPS 끊김"),MB-16);
            else if(GpsFix.any()&&session.dist[session.circuit]>CircuitSession.MAP_DOT_METRES)hint(c,String.format(Locale.US,t("서킷까지 %s"),km(session.dist[session.circuit])),MB-16);
            else if(CourseRecorder.LIVE.recording())hint(c,String.format(Locale.US,t("내 코스 기록 중 · %d m · 출발점으로 돌아오면 저장"),CourseRecorder.LIVE.metres()),MB-16);
            else if(lap.state()==CircuitLap.WAIT)hint(c,GpsFix.any()?t("출발선을 지나면 1랩이 시작됩니다"):t("GPS 신호를 기다리는 중"),MB-16);
        }else{
            float x=(ML+MR)/2,y=265;
            DialArt.halo(c,x,y,143);
            DialArt.ticks(c,x,y,119,0,354,59,5,10,0xff416f85);
            for(int k=1;k<=3;k++)ring(c,x,y,34*k,1,0xff467692);
            float a=now%3600/10f;
            DialArt.arc(c,x,y,103,a,40,4,col(ACC));
            double angle=Math.toRadians(a+40);
            line(c,x,y,x+103*(float)Math.cos(angle),y+103*(float)Math.sin(angle),2,ACC);
            dot(c,x,y,21,0xff102336);ring(c,x,y,14,2,ACC);
            dot(c,x,y,5,ACC);
            hint(c,t("GPS 신호를 기다리는 중"),421);
        }
        boolean timing=lap.state()==CircuitLap.TIMING;
        rightHeader(c,circuitRanking?t("순위"):timing?"LAP "+(lap.laps+1):"LAP —",t(circuitRanking?"랩 타이머":"순위"),null);
        // where the winding roads show the speed: the GPS the lap timer depends on
        String gps=!GpsFix.any()?t("GPS 없음"):!GpsFix.fresh()?t("GPS 끊김"):GpsFix.external&&GpsFix.externalActive()?Fmt.f(t("외부 GPS %.0f Hz"),GpsFix.externalHz):
            Float.isNaN(GpsFix.accuracy)?"GPS":Fmt.f("GPS ±%.0f m",GpsFix.accuracy);
        text(c,gps,778,88,13,GpsFix.fresh()?MU:BAD,Paint.Align.RIGHT,Typeface.DEFAULT);
        if(circuitRanking)circuitRank(c);else side(c);
    }
    /** The right column: lap clock, live gap, laps, speed / gear / rpm, top speeds, temperatures, 초기화. */
    private void side(Canvas c){
        boolean timing=lap.state()==CircuitLap.TIMING;
        bold(c,LapTimer.format(current()),L,136,44,timing?TX:MU,Paint.Align.LEFT);
        // live gap to the best lap: the number, and a bar from the middle (a full side = 2 s), green ahead / red behind
        long g=timing?lap.gap:Long.MIN_VALUE;boolean has=g!=Long.MIN_VALUE;int gc=!has?MU:g<=0?GOOD:BAD;
        round(c,L,150,R,196,6,0xff0b0d0e);
        bold(c,has?LapTimer.formatDelta(g):"±—",L+12,184,26,gc,Paint.Align.LEFT);
        float bx0=L+132,bx1=R-12,mid=(bx0+bx1)/2,half=(bx1-bx0)/2;
        fill(c,bx0,171,bx1,175,LN);fill(c,mid-1,162,mid+1,184,MU);
        if(has){float f=clamp(g/2000f,-1,1)*half;fill(c,Math.min(mid,mid+f),165,Math.max(mid,mid+f),181,gc);}
        text(c,t("최고 랩 대비"),bx0,160,10,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        // the optimal lap: the best of each sector this session, added up
        String[] k={"BEST","LAST",t("예상"),t("옵티멀")};
        long pred=has&&lap.best>0?lap.best+g:-1;
        String[] val={LapTimer.format(lap.best),LapTimer.format(lap.last),LapTimer.format(pred),LapTimer.format(session.optimal())};
        for(int i=0;i<4;i++){float y=218+i*23;
            fill(c,L+73,y-8,L+138,y-6,i==0?ACC:LN);
            text(c,k[i],L,y,12,MU,Paint.Align.LEFT,Typeface.DEFAULT_BOLD);
            bold(c,val[i],R,y,18,i==0?ACC:TX,Paint.Align.RIGHT);}
        line(c,L,294,R,294,1,LN);
        // speed and gear, then rpm against the redline
        float v=v(7),rpm=v(0);
        bold(c,fmt("%.0f",v),L,340,40,TX,Paint.Align.LEFT);
        text(c,"km/h",L+86,340,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        // speed against the best lap at this point of the track
        float sg=timing?lap.speedGap:Float.NaN;
        if(!Float.isNaN(sg))bold(c,(sg>=0?"+":"")+fmt("%.0f",sg),L+86,322,14,sg>=0?GOOD:BAD,Paint.Align.LEFT);
        bold(c,gear(),R,340,38,ACC,Paint.Align.RIGHT);
        float top=prof.maxRpm,red=prof.redline,w=R-L;
        fill(c,L,352,R,362,LN);fill(c,L+w*red/top,352,R,362,0xff3a1a1e);
        if(!Float.isNaN(rpm))fill(c,L,352,L+w*clamp(rpm/top,0,1),362,rpm>=red?BAD:ACC);
        // top speed, this lap and the last
        text(c,t("최고 속도"),L,392,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        bold(c,fmt("%.0f",session.vmax)+" / "+fmt("%.0f",session.lastVmax)+" km/h",R,392,15,TX,Paint.Align.RIGHT);
        text(c,t("이번 랩 / 지난 랩"),L,408,10,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        // temperatures: coolant, and the DCT clutches where there are any
        float cool=v(2),odd=v(Telemetry.CLUTCH_ODD),even=v(Telemetry.CLUTCH_EVEN);
        int cl=Tiles.level(2,cool);
        text(c,t("냉각수"),L,436,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
        bold(c,fmt("%.0f",cool)+"°",L+56,436,15,cl==2?BAD:cl==1?AMBER:TX,Paint.Align.LEFT);
        if(!Float.isNaN(odd)||!Float.isNaN(even)){int lv=Math.max(Telemetry.clutchLevel(odd),Telemetry.clutchLevel(even));
            text(c,t("클러치"),L+112,436,12,MU,Paint.Align.LEFT,Typeface.DEFAULT);
            bold(c,fmt("%.0f",odd)+" / "+fmt("%.0f",even)+"°",L+160,436,15,lv==2?BAD:lv==1?AMBER:TX,Paint.Align.LEFT);}
        boolean ask=now-resetAsk<3000&&resetAsk>0;
        round(c,R-104,448,R,472,6,ask?0xff3a1a1e:0xff1a1d20);
        bold(c,ask?t("한 번 더 누르면 초기화"):t("초기화"),R-52,465,ask?10:12,ask?BAD:MU,Paint.Align.CENTER);
    }
    /** 자동, then every circuit nearest first with its distance; the one in use is marked. */
    /** 내 코스: the rows after the circuits (start a course, or end / cancel the one being recorded). */
    private int extraRows(){return CourseRecorder.LIVE.recording()?3:2;}
    private float rowH(int[] o){return Math.min(ROW,(MB-8-LIST_T)/(o.length+1+extraRows()));}
    private int deleteAsk=-1;private long deleteAt;
    private void list(Canvas c){
        int[] o=order();float h=rowH(o),ty=h*0.6f+4;
        for(int r=0;r<=o.length;r++){
            float y=LIST_T+r*h;boolean on=r==0?session.chosen<0:session.chosen==o[r-1];
            round(c,ML+10,y,MR-10,y+h-6,6,on?0xff1d2a30:0xff15181a);
            if(on)fill(c,ML+10,y,ML+14,y+h-6,ACC);
            String a=r==0?t("자동 · 가장 가까운 서킷"):t(Circuits.name(o[r-1]));
            bold(c,a,ML+24,y+ty,15,on?TX:MU,Paint.Align.LEFT);
            boolean mine=r>0&&o[r-1]>=Circuits.builtIn();
            if(r>0&&GpsFix.any())text(c,km(session.dist[o[r-1]]),mine?MR-74:MR-22,y+ty,13,MU,Paint.Align.RIGHT,Typeface.DEFAULT);
            if(mine){boolean ask=deleteAsk==o[r-1]&&now-deleteAt<3000;
                bold(c,ask?t("한 번 더"):t("삭제"),MR-22,y+ty,12,ask?BAD:MU,Paint.Align.RIGHT);}
        }
        boolean rec=CourseRecorder.LIVE.recording();
        float y=LIST_T+(o.length+1)*h;
        round(c,ML+10,y,MR-10,y+h-6,6,0xff15181a);
        bold(c,rec?String.format(Locale.US,t("여기서 끝 · 구간 코스로 저장 (%d m)"),CourseRecorder.LIVE.metres()):t("+ 내 코스 만들기 · 지금 위치가 출발선"),
            ML+24,y+ty,14,ACC,Paint.Align.LEFT);
        if(rec){y+=h;round(c,ML+10,y,MR-10,y+h-6,6,0xff15181a);bold(c,t("기록 취소"),ML+24,y+ty,14,BAD,Paint.Align.LEFT);}
        // 외부 GPS (test): on / off, and what the link does
        y+=h;boolean ext=GpsFix.externalOn;
        round(c,ML+10,y,MR-10,y+h-6,6,0xff15181a);
        bold(c,t("외부 GPS (시험)"),ML+24,y+ty,14,ext?TX:MU,Paint.Align.LEFT);
        text(c,ext?t("켜짐")+(GpsFix.externalStatus.isEmpty()?"":" · "+t(GpsFix.externalStatus)):t("꺼짐"),MR-22,y+ty,13,ext?ACC:MU,Paint.Align.RIGHT,Typeface.DEFAULT);
    }
    private void hint(Canvas c,String s,float y){
        float size=15;while(size>11&&width(s,size,Typeface.DEFAULT_BOLD)>MR-ML-24)size--;
        bold(c,s,(ML+MR)/2,y,size,MU,Paint.Align.CENTER);
    }
    /** The circuit's track and line (a stamped bitmap), the lap so far over it, and the car. */
    private void map(Canvas c){
        if(session.track==null)session.prepareTrack();
        if(trackBmp==null||bmpFor!=session.circuit||bmpTheme!=Theme.current())drawTrack();
        blit(c,trackBmp,0,0,(int)(MR-ML),(int)(MB-MT),ML,MT,MR,MB);
        float[] b=lap.curPath();int bn=lap.curPoints();
        for(int i=1;i<bn;i++)line(c,sx(b[i*2-2]),sy(b[i*2-1]),sx(b[i*2]),sy(b[i*2+1]),3,ACC);
        double[] d=!GpsFix.fresh()||Double.isNaN(lap.x())||session.dist[session.circuit]>CircuitSession.MAP_DOT_METRES?null:dot();   // far off (on the way there): no dot
        if(d==null)return;
        if(bn>0)line(c,sx(b[bn*2-2]),sy(b[bn*2-1]),sx(d[0]),sy(d[1]),3,ACC);   // the lap's line runs on to the dot
        float px=clamp(sx(d[0]),ML+10,MR-10),py=clamp(sy(d[1]),MT+34,MB-30);   // off the map (paddock, the road in): pinned to its edge
        dot(c,px,py,10,0xff040506);dot(c,px,py,7,BAD);ring(c,px,py,10,2,TX);
    }
    /** The track and its start / finish line, drawn once per circuit and theme into trackBmp: the outline alone is a few
     *  hundred strokes (KIC about 550), too many to repeat every frame on the head unit. */
    private Bitmap trackBmp;
    private int bmpFor=-1;
    private Theme bmpTheme;
    /** The circuit's fixed view: its centre in metres, pixels per metre, and where the centre sits on screen. */
    private double vx,vy;
    private float vk,vox,voy;
    private float sx(double x){return vox+(float)(x-vx)*vk;}
    private float sy(double y){return voy-(float)(y-vy)*vk;}
    @Override void trim(){
        super.trim();trackBmp=recycle(trackBmp);sectorLines=null;bmpFor=-1;
        if(ranking){ranking=false;DriveBoard.LIVE.request(null);}
        if(circuitRanking){circuitRanking=false;LapBoard.LIVE.viewing(null);}
    }
    private void drawTrack(){
        float[] a=session.track;int an=a.length/2;
        double x0=Double.MAX_VALUE,x1=-Double.MAX_VALUE,y0=Double.MAX_VALUE,y1=-Double.MAX_VALUE;
        for(int i=0;i<an;i++){x0=Math.min(x0,a[i*2]);x1=Math.max(x1,a[i*2]);y0=Math.min(y0,a[i*2+1]);y1=Math.max(y1,a[i*2+1]);}
        vx=(x0+x1)/2;vy=(y0+y1)/2;float w=MR-ML-48,h=MB-MT-96;
        vk=(float)Math.min(Math.min(w/Math.max(1,x1-x0),h/Math.max(1,y1-y0)),Math.min(w,h)/300);vox=(ML+MR)/2;voy=(MT+36+MB-36)/2;
        trackBmp=bitmap((int)(MR-ML),(int)(MB-MT));Canvas bc=new Canvas(trackBmp);bc.translate(-ML,-MT);   // screen coordinates
        for(int i=0;i<an;i++){   // the track: thick, joints rounded with a dot
            int j=(i+1)%an;line(bc,sx(a[i*2]),sy(a[i*2+1]),sx(a[j*2]),sy(a[j*2+1]),10,TRACK);dot(bc,sx(a[i*2]),sy(a[i*2+1]),5,TRACK);
        }
        // the line across the track, 30 m each side (at least 14 px), chequered; either crossing direction draws the same
        float lx=sx(lap.lineX()),ly=sy(lap.lineY()),half=Math.max(14,(float)CircuitLap.HALF_M*vk),nx=(float)-lap.dirY(),ny=(float)lap.dirX();
        line(bc,lx-nx*half,ly+ny*half,lx+nx*half,ly-ny*half,6,0xfff2f2f4);
        for(int s=-2;s<2;s+=2){float f0=s/2f,f1=(s+1)/2f;line(bc,lx+nx*half*f0,ly-ny*half*f0,lx+nx*half*f1,ly-ny*half*f1,6,0xff111111);}
        bmpFor=session.circuit;bmpTheme=Theme.current();
    }
    private static final int SEA=0xff56e6c3;
    private boolean winding,onRoad;
    private int roadIndex,roadFix=-1;
    private final DriveRoad.Position car=new DriveRoad.Position();
    private Path[] sectorLines;
    private boolean reverseRoad,ranking,roadAhead;
    private final DriveRoad.Ahead ahead=new DriveRoad.Ahead();
    private DriveRoad projected;
    private double projectedAt;
    private boolean projectedReverse;
    private int rankTab;
    private boolean circuitRanking;

    private void fitLabel(Canvas c,String label,float x,float y,float size,float max,int ink){
        float w=width(label,size,Typeface.DEFAULT_BOLD);
        bold(c,label,x,y,w>max?size*max/w:size,ink,Paint.Align.LEFT);
    }
    private void switchMode(Canvas c){
        round(c,355,68,460,106,9,0xff18443f);
        bold(c,t(winding?"서킷":"와인딩"),407,93,16,SEA,Paint.Align.CENTER);
    }
    private void endpoint(Canvas c,float x,float y,String label,int color){
        dot(c,x,y,14,0xff081420);dot(c,x,y,12,color);
        bold(c,label,x,y+5,15,0xff081420,Paint.Align.CENTER);
    }
    private void drive(Canvas c){
        DriveRoad.Info[] roads=DriveRoad.LIST;
        DriveRoad road=roads[roadIndex].path();
        fitLabel(c,t(road.name),28,86,21,219,TX);
        fitLabel(c,t(road.region)+"  ·  "+t(road.road),28,105,14,219,MU);
        switchMode(c);
        round(c,256,68,346,106,9,0xff18334a);
        bold(c,reverseRoad?"B":"A",276,93,16,ACC,Paint.Align.CENTER);
        line(c,291,87,311,87,2,ACC);line(c,305,81,311,87,2,ACC);line(c,305,93,311,87,2,ACC);
        bold(c,reverseRoad?"A":"B",326,93,16,ACC,Paint.Align.CENTER);
        boolean fresh=GpsFix.fresh();
        if(fresh&&roadFix!=GpsFix.seq){
            roadFix=GpsFix.seq;
            onRoad=road.locate(GpsFix.lat,GpsFix.lon,GpsFix.accuracy,car);
        }
        int sector=fresh&&onRoad?road.sector(car.metres,reverseRoad):-1;
        if(roadAhead)forwardRoad(c,road,sector>=0);
        else overviewRoad(c,road,sector);
        String hint=t(roadAhead?"전체 보기":"전방 200 m");
        float left=448-width(hint,14,Typeface.DEFAULT_BOLD)-18;
        round(c,left,302,453,331,8,roadAhead?0xff18443f:0xee15334a);
        bold(c,hint,(left+453)/2,322,14,roadAhead?SEA:ACC,Paint.Align.CENTER);
        roadProgress(c,road,sector);
        round(c,24,402,460,462,10,0xff0b202e);
        bold(c,"A",35,425,16,SEA,Paint.Align.LEFT);
        fitLabel(c,t(road.start),55,425,15,177,TX);
        bold(c,"B",246,425,16,AMBER,Paint.Align.LEFT);
        fitLabel(c,t(road.end),266,425,15,183,TX);
        String status=!fresh?(GpsFix.any()?"GPS 끊김":"GPS 수신 대기"):
            GpsFix.accuracy>50?"GPS 정확도 낮음":onRoad?"구간 내 위치":"구간 밖";
        fitLabel(c,t(status),35,450,14,185,fresh&&onRoad?SEA:MU);
        bold(c,"© OpenStreetMap · ODbL",447,450,12,MU,Paint.Align.RIGHT);
        rightHeader(c,t(ranking?"순위":"와인딩"),t(ranking?"코스":"순위"),fmt("%.0f",v(7))+" km/h");
        if(ranking){driveRank(c,road);return;}
        for(int i=0;i<roads.length;i++){
            float y=104+61*i;
            boolean selected=i==roadIndex;
            round(c,480,y,790,y+56,9,selected?0xff123c38:0xff101c26);
            if(selected)round(c,481,y+9,485,y+47,2,SEA);
            fitLabel(c,t(roads[i].name),498,y+24,18,185,selected?SEA:TX);
            fitLabel(c,t(roads[i].region),498,y+44,13,263,MU);
            bold(c,Fmt.f("%.1f km",roads[i].metres/1000f),775,y+32,16,selected?SEA:ACC,Paint.Align.RIGHT);
        }
    }
    private void overviewRoad(Canvas c,DriveRoad road,int sector){
        if(trackBmp==null||bmpFor!=-2-roadIndex||bmpTheme!=Theme.current())drawRoad(road);
        blit(c,trackBmp,0,0,(int)(MR-ML),(int)(MB-MT),ML,MT,MR,MB);
        if(sector>=0){
            p.setColor(col(SEA));p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(5);
            c.drawPath(sectorLines[sector],p);p.setStyle(Paint.Style.FILL);
        }
        for(int k=1;k<road.boundaries.length-1;k++){
            int index=road.boundaries[k];
            float x=sx(road.x[index]),y=sy(road.y[index]);
            dot(c,x,y,6,0xff081420);dot(c,x,y,4,TX);
        }
        int last=road.x.length-1;
        endpoint(c,sx(0),sy(0),"A",SEA);
        endpoint(c,sx(road.x[last]),sy(road.y[last]),"B",AMBER);
        if(sector>=0){
            float x=sx(car.x),y=sy(car.y);
            dot(c,x,y,10,TX);dot(c,x,y,7,BAD);
        }
        bold(c,"N",35,143,13,ACC,Paint.Align.CENTER);
        line(c,35,149,35,165,2,ACC);line(c,30,155,35,149,2,ACC);line(c,40,155,35,149,2,ACC);
    }
    private final Path[] ribbons={new Path(),new Path(),new Path()};
    private static final float[] RIBBON={1.25f,1,.68f};
    /** Built only when the position moves (once a GPS fix): 4.2 rasterises a Path again after any change to it. */
    private void buildRibbons(){
        for(int k=0;k<ribbons.length;k++){
            Path ribbon=ribbons[k];float half=RIBBON[k];
            ribbon.reset();
            for(int i=0;i<ahead.size;i++){
                float x=ahead.x[i]+half*ahead.nx[i],y=ahead.y[i]+half*ahead.ny[i];
                if(i==0)ribbon.moveTo(x,y);else ribbon.lineTo(x,y);
            }
            for(int i=ahead.size-1;i>=0;i--)
                ribbon.lineTo(ahead.x[i]-half*ahead.nx[i],ahead.y[i]-half*ahead.ny[i]);
            ribbon.close();
        }
    }
    private void ribbon(Canvas c,int k,int ink){p.setStyle(Paint.Style.FILL);p.setColor(col(ink));c.drawPath(ribbons[k],p);}
    private void forwardRoad(Canvas c,DriveRoad road,boolean live){
        double at=live?car.metres:reverseRoad?road.metres:0;
        if(projected!=road||at!=projectedAt||reverseRoad!=projectedReverse){
            ahead.project(road,at,reverseRoad);
            projected=road;projectedAt=at;projectedReverse=reverseRoad;
            buildRibbons();
        }
        c.save();c.clipRect(ML+7,114,MR-7,334);
        fill(c,ML+7,114,MR-7,334,0xff081b29);
        for(int x=22;x<464;x+=44)line(c,x,114,x,334,1,0xff123044);
        for(int y=114;y<335;y+=44)line(c,22,y,463,y,1,0xff123044);
        ribbon(c,0,0xff224b64);ribbon(c,1,0xffc8f2ff);ribbon(c,2,0xff12617b);
        int o=ahead.origin,last=ahead.size-1;
        double left=road.courseLeft(at,reverseRoad);
        for(int j=1;j<road.boundaries.length-1;j++){
            double d=(road.along[road.boundaries[j]]-at)*(reverseRoad?-1:1);
            if(d<14||d>DriveRoad.Ahead.RANGE)continue;
            int k=Math.min(last,o+(int)Math.round(d/DriveRoad.Ahead.STEP));
            float x=ahead.x[k],y=ahead.y[k],nx=ahead.nx[k]*1.5f,ny=ahead.ny[k]*1.5f;
            line(c,x-nx,y-ny,x+nx,y+ny,4,AMBER);
            endpoint(c,x+(x>242?-28:28),y,"S"+(reverseRoad?j:j+1),AMBER);
        }
        if(left<=DriveRoad.Ahead.RANGE)
            endpoint(c,ahead.x[last]+(left<25?33:0),ahead.y[last],reverseRoad?"A":"B",reverseRoad?SEA:AMBER);
        if(live){
            float x=ahead.x[o],y=ahead.y[o];
            dot(c,x,y,18,0xff0a2536);dot(c,x,y,15,0xff19c4d3);
            path.reset();path.moveTo(0,-10);path.lineTo(9,8);
            path.lineTo(0,4);path.lineTo(-9,8);path.close();
            c.save();c.translate(x,y);poly(c,0xffffffff);c.restore();
        }
        String label=(live?"":t("미리보기")+"  ")+Math.round(Math.min(DriveRoad.Ahead.RANGE,left))+" m";
        round(c,26,121,45+width(label,14,Typeface.DEFAULT_BOLD),147,7,0xee112e43);
        bold(c,label,35,139,14,ACC,Paint.Align.LEFT);
        c.restore();
    }
    private void driveRank(Canvas c,DriveRoad road){
        String id=DriveBoard.key(road,reverseRoad);
        DriveBoard.Board board=DriveBoard.LIVE.board(id);
        String[] tabs=new String[road.boundaries.length];
        for(int i=0;i<tabs.length;i++)tabs[i]=i==0?t("완주"):"S"+i;
        int n=board==null?0:board.names[rankTab].length;
        String[] values=new String[n];
        for(int j=0;j<n;j++)values[j]=board.values[rankTab][j]+t("회");
        rankPanel(c,tabs,board==null?0:board.mine[rankTab],DriveBoard.LIVE.count(id,rankTab)+t("회"),
            board==null?null:board.names[rankTab],board==null?null:board.ranks[rankTab],values);
    }
    /** 서킷 순위 (reikop.io, through the phone): the lap and each sector of the layout this car timed last. */
    private void circuitRank(Canvas c){
        String id=session.circuit>=0?Circuits.id(session.circuit):null;
        LapBoard.LIVE.viewing(id);
        if(id==null||session.circuit>=Circuits.builtIn()){
            fitLabel(c,t(id==null?"서킷을 선택하세요":"직접 기록한 코스는 순위가 없습니다"),494,242,16,280,MU);
            return;
        }
        LapBoard.Table board=id==null?null:LapBoard.LIVE.standings(id);
        int count=board==null?1:board.tabs();
        if(rankTab>=count)rankTab=0;
        String[] tabs=new String[count];
        for(int i=0;i<count;i++)tabs[i]=i==0?t("랩"):"S"+i;
        String[] values=null;
        if(board!=null){values=new String[board.names[rankTab].length];for(int j=0;j<values.length;j++)values[j]=LapTimer.format(board.ms[rankTab][j]);}
        rankPanel(c,tabs,board==null?0:board.myRank[rankTab],board==null||board.myMs[rankTab]<0?"—":LapTimer.format(board.myMs[rankTab]),
            board==null?null:board.names[rankTab],board==null?null:board.ranks[rankTab],values);
    }
    /** The right column's header on both screens: what it shows and the button that swaps it. */
    private void rightHeader(Canvas c,String title,String button,String status){
        fitLabel(c,title,490,89,20,103,TX);
        round(c,598,65,678,99,8,0xff18443f);
        fitCenter(c,button,638,88,16,74,SEA);
        if(status!=null)bold(c,status,778,89,17,ACC,Paint.Align.RIGHT);
    }
    private void fitCenter(Canvas c,String label,float x,float y,float size,float max,int ink){
        float w=width(label,size,Typeface.DEFAULT_BOLD);
        bold(c,label,x,y,w>max?size*max/w:size,ink,Paint.Align.CENTER);
    }
    /** One ranking list for the winding roads and the circuits: tabs, this car's row, then the first six. names is null
     *  until a board arrived through the phone. */
    private void rankPanel(Canvas c,String[] tabs,int myRank,String myValue,String[] names,int[] ranks,String[] values){
        float step=310f/tabs.length;
        for(int i=0;i<tabs.length;i++){
            float x=480+i*step;
            round(c,x,106,x+step-3,146,7,i==rankTab?0xff18443f:0xff10212f);
            fitCenter(c,tabs[i],x+(step-3)/2,132,15,step-9,i==rankTab?SEA:TX);
        }
        round(c,480,152,790,194,7,0xff102a38);
        bold(c,t("내 차량")+(myRank>0?"  #"+myRank:""),494,179,17,SEA,Paint.Align.LEFT);
        bold(c,myValue,775,179,18,SEA,Paint.Align.RIGHT);
        if(names==null||names.length==0){
            fitLabel(c,t(names==null?(winding?"인터넷 연결 시 갱신":LapBoard.LIVE.message()):"아직 등록된 기록이 없습니다"),494,242,16,280,MU);
        }else for(int j=0;j<Math.min(6,names.length);j++){
            float y=225+j*37;
            bold(c,"#"+ranks[j],494,y,16,ACC,Paint.Align.LEFT);
            fitLabel(c,names[j],537,y,16,153,TX);
            bold(c,values[j],775,y,16,TX,Paint.Align.RIGHT);
            line(c,494,y+10,775,y+10,1,EDGE);
        }
        fitLabel(c,t("내 기록 공유는 N Drive에서 선택"),494,458,14,280,MU);
    }
    private String remaining(double metres){
        return metres<1000?Math.round(metres)+" m":Fmt.f("%.2f km",metres/1000);
    }
    private void roadProgress(Canvas c,DriveRoad road,int sector){
        int count=road.boundaries.length-1;
        round(c,24,337,460,398,10,0xff102a38);
        bold(c,t("현재 섹터"),77,356,13,MU,Paint.Align.CENTER);
        bold(c,(sector<0?"—":"S"+(sector+1))+" / "+count,77,383,21,sector<0?MU:SEA,Paint.Align.CENTER);
        line(c,132,349,132,386,1,EDGE);line(c,296,349,296,386,1,EDGE);
        bold(c,t("섹터 끝까지"),214,356,13,MU,Paint.Align.CENTER);
        bold(c,sector<0?"—":remaining(road.sectorLeft(car.metres,sector,reverseRoad)),214,383,22,SEA,Paint.Align.CENTER);
        bold(c,t("코스 끝까지"),378,356,13,MU,Paint.Align.CENTER);
        bold(c,sector<0?"—":remaining(road.courseLeft(car.metres,reverseRoad)),378,383,22,TX,Paint.Align.CENTER);
        float step=422f/count;
        for(int k=0;k<count;k++)line(c,32+k*step,393,28+(k+1)*step,393,3,k==sector?SEA:0xff34576c);
    }
    private void drawRoad(DriveRoad road){
        float left=0,right=0,top=0,bottom=0;
        for(int i=0;i<road.x.length;i++){
            left=Math.min(left,road.x[i]);right=Math.max(right,road.x[i]);
            top=Math.max(top,road.y[i]);bottom=Math.min(bottom,road.y[i]);
        }
        vx=(left+right)/2;vy=(top+bottom)/2;vox=249;voy=225;
        vk=Math.min(365/(right-left),182/(top-bottom));
        trackBmp=recycle(trackBmp);
        trackBmp=bitmap((int)(MR-ML),(int)(MB-MT));
        Canvas bc=new Canvas(trackBmp);bc.translate(-ML,-MT);
        for(int pass=0;pass<2;pass++){
            int ink=pass==0?0xff24516a:0xffabedff;
            float width=pass==0?9:4;
            for(int i=1;i<road.x.length;i++){
                float x=sx(road.x[i]),y=sy(road.y[i]);
                line(bc,sx(road.x[i-1]),sy(road.y[i-1]),x,y,width,ink);
                dot(bc,x,y,width/2,ink);
            }
        }
        sectorLines=new Path[road.boundaries.length-1];
        for(int k=0;k<sectorLines.length;k++){
            Path trace=sectorLines[k]=new Path();
            int first=road.boundaries[k];
            trace.moveTo(sx(road.x[first]),sy(road.y[first]));
            for(int j=first+1;j<=road.boundaries[k+1];j++)trace.lineTo(sx(road.x[j]),sy(road.y[j]));
        }
        bmpFor=-2-roadIndex;bmpTheme=Theme.current();
    }
    @Override boolean tap(float x,float y){
        if(x>=350&&x<=MR&&y>=MT&&y<MT+52){
            if(ranking){ranking=false;DriveBoard.LIVE.request(null);}
            if(circuitRanking){circuitRanking=false;LapBoard.LIVE.viewing(null);}
            rankTab=0;
            winding=!winding;roadAhead=false;listing=false;resetAsk=0;roadFix=-1;
            trim();return true;
        }
        if(winding){
            DriveRoad road=DriveRoad.LIST[roadIndex].path();
            if(x>=250&&x<350&&y>=MT&&y<MT+52){
                reverseRoad=!reverseRoad;
                if(ranking)DriveBoard.LIVE.request(DriveBoard.key(road,reverseRoad));
                return true;
            }
            if(x>=ML&&x<=MR&&y>=114&&y<335){
                roadAhead=!roadAhead;return true;
            }
            if(x>=595&&x<=681&&y>=MT&&y<104){
                ranking=!ranking;rankTab=0;
                DriveBoard.LIVE.request(ranking?DriveBoard.key(road,reverseRoad):null);
                return true;
            }
            if(ranking){
                if(x>=480&&x<790&&y>=104&&y<150)rankTab=(int)((x-480)*road.boundaries.length/310);
                return true;
            }
            if(x<480||x>790||y<104||y>=104+61*DriveRoad.LIST.length)return false;
            int next=(int)((y-104)/61);
            if(next!=roadIndex){reverseRoad=false;roadAhead=false;}
            roadIndex=next;roadFix=-1;
            return true;
        }
        if(x>=595&&x<=681&&y>=MT&&y<104){   // 순위 / 랩 타이머
            circuitRanking=!circuitRanking;rankTab=0;
            if(circuitRanking&&session.circuit>=0)LapBoard.LIVE.refresh(Circuits.id(session.circuit));
            else LapBoard.LIVE.viewing(null);
            return true;
        }
        if(circuitRanking&&x>=480&&x<790&&y>=104&&y<150){
            String id=session.circuit>=0?Circuits.id(session.circuit):null;
            LapBoard.Table board=id==null?null:LapBoard.LIVE.standings(id);
            int count=board==null?1:board.tabs();
            rankTab=Math.min(count-1,(int)((x-480)*count/310));
            return true;
        }
        if(x>=ML&&x<=MR&&y>=MT&&y<MT+52){listing=!listing;return true;}   // the name: open / close the list
        if(listing){
            int[] o=order();float h=rowH(o);
            int r=(int)((y-LIST_T)/h);
            if(x<ML||x>MR||y<LIST_T||r>o.length+extraRows()){listing=false;return true;}   // outside the rows: just close
            if(r==o.length+1){   // start a course, or keep the one being recorded as point-to-point
                if(CourseRecorder.LIVE.recording()){if(session.finishCourse())listing=false;}
                else if(session.startCourse())listing=false;
                return true;
            }
            if(r==o.length+extraRows()){Runnable tg=GpsFix.externalToggle;if(tg!=null)tg.run();return true;}   // the last row
            if(r==o.length+2){session.cancelCourse();listing=false;return true;}
            if(r>0&&o[r-1]>=Circuits.builtIn()&&x>MR-60){   // 삭제, tapped twice within 3 s
                if(deleteAsk==o[r-1]&&now-deleteAt<3000){deleteAsk=-1;session.deleteCourse(o[r-1]);}
                else{deleteAsk=o[r-1];deleteAt=now;}
                return true;
            }
            listing=false;
            session.choose(r==0?-1:o[r-1]);
            return true;
        }
        if(circuitRanking||x<R-104||y<448)return false;
        if(now-resetAsk<3000&&resetAsk>0){resetAsk=0;session.reset();}   // the next tick takes the last fix again
        else resetAsk=now;
        return true;
    }
}
