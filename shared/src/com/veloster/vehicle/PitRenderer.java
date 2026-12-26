package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.graphics.Path;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Bitmap;
import android.graphics.RectF;

/** Original N/PIT drawing geometry, with only received vehicle samples as values. */
public final class PitRenderer {
    // Keep the page models, not the drawing objects, on the startup path.
    private EcoCluster eco;
    EcoCluster eco(){if(eco==null)eco=new EcoCluster();return eco;}
    private ApexCluster apex;
    private ApexCluster apex(){if(apex==null)apex=new ApexCluster();return apex;}
    int tyreView(){return apex().tyreView();}
    void tyreView(int selected){apex().tyreView(selected);}
    int apexPanel(){return apex().selected();}
    void apexPanel(int selected){apex().restore(selected);}
    interface PhoneIcon { void icon(Canvas c,float x,float y,long now); }
    PhoneIcon phone;
    private final DashMotion motion=new DashMotion();
    private PageCeremony entry;
    private PageCeremony entry(){if(entry==null)entry=new PageCeremony();return entry;}
    void enter(int target){
        if(target==DashboardPage.RACER){cancelEntry();racer().enter();}
        else motion.enter(target);
    }
    void cancelEntry(){motion.cancelEntry();}
    boolean inMotion(long now){
        return (page==DashboardPage.RACER&&racer().animating()) || motion.active(now) || (motion.entering(page)&&page!=DashboardPage.CAR3D&&page!=DashboardPage.NEON);
    }
    boolean fullEntry(Canvas c,int target,int w,int h,long now){
        if(!motion.advance(target,now))return false;
        c.save();c.scale(w/800f,h/480f);
        entry().full(c,target,motion.phase());
        c.restore();
        return true;
    }
    private final ThemedPaint paint=new ThemedPaint(3);
    private final KeyPath shape=new KeyPath();   // draw shape.kept(): see KeyPath
    private static int T(int c){return Theme.current().map(c);}
    /** Background and strip fades, rebuilt when the theme changes (shaders are not remapped by ThemedPaint). */
    private Theme shaderTheme;
    private Shader background,fadeLeft,fadeRight,fascia;
    private void shaders(){
        if(shaderTheme==Theme.current())return;shaderTheme=Theme.current();
        background=new LinearGradient(0,0,0,480,T(0xff070b0e),T(0xff030405),Shader.TileMode.CLAMP);
        fascia=new LinearGradient(12,60,720,220,T(0xff142129),T(0xff0b0f12),Shader.TileMode.CLAMP);
        int h=T(0xff090b0c)&0xffffff;
        fadeLeft=new LinearGradient(0,0,26,0,0xff000000|h,h,Shader.TileMode.CLAMP);    // drawn translated to the strip's edge (its left one moves with the clock)
        fadeRight=new LinearGradient(-26,0,0,0,h,0xff000000|h,Shader.TileMode.CLAMP);
    }
    /** Page whose tab is selected (DashboardPage id); records page data. */
    private int page=DashboardPage.OVERVIEW;
    public void setPage(int value){
        int was=page;page=value==DashboardPage.PICKER?value:DashboardPage.normalize(value);
        if(was==DashboardPage.ECO&&page!=was&&eco!=null)eco.leave();
        if(was==DashboardPage.RETRO&&page!=was&&retro!=null)retro.trim();
        if(page!=DashboardPage.RACE)raceMusic=false;
    }
    private DriveStats stats;
    private int activePages;
    private boolean active(int p){return (activePages&(1<<p))!=0;}
    /** trim() releases drawings on every switch. Also drop the objects behind a removed or temporary tab. */
    public void activePages(int next){
        int removed=activePages&~next;
        if(((activePages^next)&((1<<DashboardPage.RETRO)|(1<<DashboardPage.WARP)))!=0)distanceAt=0;
        activePages=next;
        if(removed==0)return;
        if(!active(DashboardPage.OVERVIEW))overviewLayout=null;
        if(!active(DashboardPage.F1))formula=null;
        if(!active(DashboardPage.GAUGES)){gaugeLayout=null;gaugeRenderer=null;}
        if(!active(DashboardPage.GRAPHS)){graphLayout=null;graphRenderer=null;}
        if(!active(DashboardPage.PERFORMANCE))performanceRenderer=null;
        if(!active(DashboardPage.TAXI)){taxi=null;taxiRenderer=null;}
        if(!active(DashboardPage.RECORDS))recordsRenderer=null;
        if(!active(DashboardPage.RACE))raceRenderer=null;
        if(!active(DashboardPage.LAMBDA))lambda=null;
        if(!active(DashboardPage.TACHO))tacho=null;
        if(!active(DashboardPage.NIGHT))night=null;
        if(!active(DashboardPage.HUD))hud=null;
        if(!active(DashboardPage.GCIRCLE))gcircle=null;
        if(!active(DashboardPage.WARP)){warp=null;warpKm=0;}
        if(!active(DashboardPage.DRAG))drag=null;
        if(!active(DashboardPage.CASSETTE))cassette=null;
        if(!active(DashboardPage.SHOW))showRenderer=null;
        if(!active(DashboardPage.CIRCUIT))circuit=null;
        if(!active(DashboardPage.RETRO)){retro=null;retroAssets=null;vfdKm=0;}
        if(!active(DashboardPage.APEX))apex=null;
        if(!active(DashboardPage.RACER))racer=null;
        if(!active(DashboardPage.ECO))eco=null;
        if(!active(DashboardPage.NAMP))amp=null;
        if(!active(DashboardPage.CAR_AUDIO))carAudio=null;
    }
    /** Screens from the i30 PD build (sung9155/i30-pd-dashboard, MIT): 레이스, 람다 (Λ), 타코. */
    private RaceRenderer raceRenderer;
    private LambdaCluster lambda;
    private TachoCluster tacho;
    private RacerCluster racer;
    RacerCluster racer(){if(racer==null)racer=new RacerCluster();return racer;}
    boolean racerPicking(){return racer!=null&&racer.picking();}
    void dismissRacer(){if(racer!=null)racer.dismiss();}
    private FormulaCluster formula;
    FormulaCluster formula(){if(formula==null)formula=new FormulaCluster();return formula;}
    boolean dismissFormula(){return formula!=null&&formula.dismiss();}
    private DragCluster drag;
    private DragCluster drag(){if(drag==null)drag=new DragCluster();return drag;}
    boolean dragAudio(){return drag==null||drag.soundEnabled;}
    void dragAudio(boolean enabled){drag().soundEnabled=enabled;}
    void pauseDrag(){if(drag!=null)drag.pause();}
    int dragCue(long now){return drag==null?0:drag.cue(now);}
    void clearDragCue(){if(drag!=null)drag.clearCue();}
    public void loadDrag(android.content.Context context){drag().load(context);}
    NAmpCluster amp;
    NAmpCluster amp(){if(amp==null)amp=new NAmpCluster();return amp;}
    private CarAudioCluster carAudio;
    CarAudioCluster carAudio(){if(carAudio==null)carAudio=new CarAudioCluster();return carAudio;}
    private CassetteCluster cassette;
    void clearDeckSpectrum(){
        if(cassette!=null)cassette.spectrum=null;
        if(carAudio!=null)carAudio.spectrum=null;
    }
    CassetteCluster deck(){if(cassette==null)cassette=new CassetteCluster();return cassette;}
    public void loadDeck(android.content.Context context){deck().load(context);}
    boolean tapeNeedsFrame(){return page==DashboardPage.CASSETTE&&cassette!=null&&cassette.needsFrame();}
    private NightCluster night;
    private HudCluster hud;
    private GCircleCluster gcircle;
    private WarpCluster warp;
    private CircuitCluster circuit;
    private ShowRenderer showRenderer;
    private RetroCluster retro;
    private android.content.res.AssetManager retroAssets;
    private boolean turnL,turnR;
    public void setRetroAssets(android.content.res.AssetManager assets){retroAssets=assets;}
    public void setTurns(boolean left,boolean right){turnL=left;turnR=right;}

    /** Only drawing or tapping the target page may create a kit. Trimming must never visit this factory. */
    private ClusterKit kit(int p){
        switch(p){
            case DashboardPage.NIGHT:if(night==null)night=new NightCluster();return night;
            case DashboardPage.HUD:if(hud==null)hud=new HudCluster();return hud;
            case DashboardPage.GCIRCLE:if(gcircle==null)gcircle=new GCircleCluster();return gcircle;
            case DashboardPage.WARP:if(warp==null)warp=new WarpCluster();return warp;
            case DashboardPage.DRAG:return drag();
            case DashboardPage.NAMP:return amp();
            case DashboardPage.CAR_AUDIO:return carAudio();
            case DashboardPage.CASSETTE:return deck();
            case DashboardPage.CIRCUIT:if(circuit==null)circuit=new CircuitCluster();return circuit;
            case DashboardPage.RETRO:if(retro==null)retro=new RetroCluster();return retro;
            default:return null;
        }
    }
    /** Screens other than `keep` let go of their cached bitmaps and shapes (타코 face, circuit map, memos);
     *  each makes them again when shown. Use -1 only after the window is hidden. On the UI thread,
     *  invalidate on the new page or on resume before displaying the dashboard again. */
    public void trim(int keep){
        if(keep!=DashboardPage.NIGHT&&night!=null)night.trim();
        if(keep!=DashboardPage.HUD&&hud!=null)hud.trim();
        if(keep!=DashboardPage.GCIRCLE&&gcircle!=null)gcircle.trim();
        if(keep!=DashboardPage.WARP&&warp!=null)warp.trim();
        if(keep!=DashboardPage.DRAG&&drag!=null)drag.trim();
        if(keep!=DashboardPage.NAMP&&amp!=null)amp.trim();
        if(keep!=DashboardPage.CAR_AUDIO&&carAudio!=null)carAudio.trim();
        if(keep!=DashboardPage.CASSETTE&&cassette!=null)cassette.trim();
        if(keep!=DashboardPage.CIRCUIT&&circuit!=null)circuit.trim();
        if(keep!=DashboardPage.RETRO&&retro!=null)retro.trim();
        if(keep!=DashboardPage.F1&&formula!=null)formula.trim();
        if(keep!=DashboardPage.TACHO&&tacho!=null)tacho.trim();
        if(keep!=DashboardPage.LAMBDA&&lambda!=null)lambda.trim();
        if(keep!=DashboardPage.TAXI&&taxiRenderer!=null)taxiRenderer.trim();
        if(keep!=DashboardPage.APEX&&apex!=null)apex.trim();
        if(keep!=DashboardPage.RACER&&racer!=null)racer.trim();
        if(keep!=DashboardPage.GRAPHS)graphRenderer=null;
        if(keep!=DashboardPage.RACE&&raceRenderer!=null)raceRenderer.trim();
        if(keep!=DashboardPage.ECO&&eco!=null)eco.trim();
        music=null;
        if(keep<0){cancelEntry();setArtwork(null);KeyPath.clear();}
    }
    /** A tap on the body of a ported screen (드래그 준비 key, cassette, circuit list); true when it used the tap. */
    boolean raceMusicShown(){return page==DashboardPage.RACE&&raceMusic;}
    int raceCommand(float x,float y){return raceMusic?RaceRenderer.mediaHit(x,y):RaceRenderer.NO_COMMAND;}
    boolean dismissDragNotice(){return drag!=null&&drag.dismissNotice();}
    public boolean screenTap(int p,float x,float y){return screenTap(p,x,y,x,y);}
    boolean screenTap(int p,float x,float y,float downX,float downY){
        if(p==DashboardPage.DRAG&&drag().noticeTap(x,y,downX,downY))return true;
        if(p==DashboardPage.CASSETTE)return deck().tap(x,y,downX,downY);
        if(p==DashboardPage.ECO)return eco().tap(x,y,downX,downY);
        if(p==DashboardPage.APEX)return apex().tap(x,y);
        if(p==DashboardPage.RACE&&RaceRenderer.tyreHit(x,y,raceMusic)&&RaceRenderer.tyreHit(downX,downY,raceMusic))
            return raceRenderer!=null&&raceRenderer.rightTyres.toggle(0,Tiles.TIRES,samples);
        if(p==DashboardPage.RACE&&RaceRenderer.musicToggle(x,y)){raceMusic=!raceMusic;return true;}
        ClusterKit k=kit(p);
        if(k==null||!k.tap(x,y))return false;
        if(k==drag&&drag.showingNotice())cancelEntry();
        return true;
    }
    /** Ported screens that animate (needles, stars, the G tail): redraw about 20 times a second. */
    public static boolean animated(int p){return p==DashboardPage.F1||p==DashboardPage.APEX||p==DashboardPage.HUD||p==DashboardPage.GCIRCLE||p==DashboardPage.WARP||p==DashboardPage.DRAG||p==DashboardPage.NAMP||p==DashboardPage.CAR_AUDIO||p==DashboardPage.CASSETTE||p==DashboardPage.SHOW||p==DashboardPage.CIRCUIT||p==DashboardPage.RETRO;}
    private RecordsRenderer recordsRenderer;
    public void setRecords(DriveStats value){stats=value;}
    /** Settings open: the gear button is lit. */
    private boolean settingsOpen;
    public void setSettingsOpen(boolean value){settingsOpen=value;}
    private static final int BG=0xff040506,PANEL=0xff101315,LINE=0xff303638,BLUE=0xffa4d9ef,WHITE=0xffe1edf2,MUTED=0xff91a5ae,RED=0xffff4059;
    private final Telemetry.Sample[] samples=new Telemetry.Sample[Telemetry.LABELS.length];
    Telemetry.Sample[] currentSamples(){return samples;}
    private int shiftTarget;
    private long frameTime;
    private ShiftGuide.Cue cue;
    private boolean mediaPage,raceMusic;
    private MediaState.Snapshot music;
    private Bitmap artwork;
    private GaugeRenderer gaugeRenderer;
    private GraphRenderer graphRenderer;
    private GraphLayout graphLayout;
    private GaugeLayout gaugeLayout;
    private OverviewLayout overviewLayout;
    private boolean performancePage;
    private PerformanceRenderer performanceRenderer;
    /** Header clock (HeaderClock): 24-hour "16:52" or 12-hour "4:52 PM"; VehicleDash keeps the choice. */
    private boolean clock12;
    public void setClock12(boolean value){clock12=value;}
    private long clockMinute=Long.MIN_VALUE;
    private boolean clockForm;
    private String clockDigits="",clockMark="";
    private final float[] clockX=new float[5];
    private float clockSize,clockBase,markX,markSize;
    private void clock(){
        long now=System.currentTimeMillis(),minute=now/60000;
        if(minute!=clockMinute||clockForm!=clock12){clockMinute=minute;clockForm=clock12;
            java.util.Calendar cal=java.util.Calendar.getInstance();cal.setTimeInMillis(now);
            int h=cal.get(java.util.Calendar.HOUR_OF_DAY),m=cal.get(java.util.Calendar.MINUTE);
            clockDigits=HeaderClock.digits(h,m,clock12);clockMark=HeaderClock.mark(h,clock12);
            layoutClock();}
    }
    private static final String[] DIGIT={"0","1","2","3","4","5","6","7","8","9"};
    /** The clock in its cell at the bar's left end, the mark small on the digits' baseline; shrunk when a wide font would
     *  not fit. The 24-hour text is centred, the 12-hour text stands against the cell's right end (HeaderClock.textLeft).
     *  Every digit is drawn in the middle of a slot as wide as the face's widest digit (the unit's Mobis Bold has a
     *  narrow "1"; the colon keeps its own width), and a one-digit hour leaves its first slot empty (HeaderClock.lead):
     *  the colon and the minutes stand where they stood whatever the digits. The mark's slot is as wide as the wider of
     *  AM and PM. From the i30 PD build's PRs #8 and #9 by Eddie Hyun (MIT) — thank you. */
    private void layoutClock(){
        float cell=HeaderClock.cell(clock12);
        paint.setTypeface(Typeface.DEFAULT_BOLD);
        paint.setTextSize(HeaderClock.SIZE);
        float slot=0;for(String d:DIGIT)slot=Math.max(slot,paint.measureText(d));
        float colon=paint.measureText(":"),dw=HeaderClock.digitsWidth(slot,colon);
        paint.setTextSize(HeaderClock.MARK_SIZE);float mw=clockMark.length()==0?0:Math.max(paint.measureText("AM"),paint.measureText("PM"));
        float k=HeaderClock.fit(dw,mw,cell);
        clockSize=HeaderClock.SIZE*k;
        clockBase=HeaderClock.baseline(clockSize);
        paint.setTextSize(clockSize);
        float x=HeaderClock.textLeft((dw+(mw>0?HeaderClock.GAP+mw:0))*k,clock12);
        float at=x+HeaderClock.lead(clockDigits)*slot*k;
        for(int i=0;i<clockDigits.length();i++){
            char ch=clockDigits.charAt(i);
            if(ch==':'){clockX[i]=at;at+=colon*k;continue;}
            clockX[i]=at+(slot*k-paint.measureText(DIGIT[ch-'0']))/2;
            at+=slot*k;
        }
        markX=x+(dw+HeaderClock.GAP)*k;
        markSize=HeaderClock.MARK_SIZE*k;
    }
    private void drawClock(Canvas c){
        clock();
        for(int i=0;i<clockDigits.length();i++){
            char ch=clockDigits.charAt(i);
            text(c,ch==':'?":":DIGIT[ch-'0'],clockX[i],clockBase,clockSize,WHITE,true);
        }
        if(!clockMark.isEmpty())text(c,clockMark,markX,clockBase,markSize,MUTED,true);
    }
    public void setPerformancePage(boolean value){performancePage=value;}
    private TaxiMeter taxi;
    private float taxiSpeed=Float.NaN;
    private int taxiHour;
    private TaxiRenderer taxiRenderer;
    private TaxiRenderer taxiFace(){
        if(taxiRenderer==null)taxiRenderer=new TaxiRenderer();
        return taxiRenderer;
    }
    /** Taxi page: meter to show (null hides the page), received speed km/h (NaN unknown), wall-clock hour. */
    private boolean taxiReceipt;
    public void setTaxi(TaxiMeter meter,float speed,int hour,boolean receipt,int pressed){taxi=meter;taxiSpeed=speed;taxiHour=hour;taxiReceipt=receipt;if(meter!=null)taxiFace().setPressed(pressed);}
    public void loadTaxi(android.content.Context context,int region){taxiFace().load(context,region);}
    public void setArtwork(Bitmap value){setArtwork(value,false);}
    public void setArtwork(Bitmap value,boolean loading){
        artwork=value;ClusterKit.artwork=value;
        if(page==DashboardPage.CASSETTE)deck().coverLoading=loading;
    }
    public void setGaugeLayout(GaugeLayout value){gaugeLayout=value;}
    public void setGraphLayout(GraphLayout value){graphLayout=value;}
    public void setOverviewLayout(OverviewLayout value){if(value!=null)overviewLayout=value;}
    private static final String[] PREFIX={"엔진 RPM","오일 온도","냉각수 온도","앞 왼쪽 휠","앞 오른쪽 휠","뒤 왼쪽 휠","뒤 오른쪽 휠","속도 km/h","현재 기어","스로틀 %","브레이크 압력 bar","횡가속","종가속","조향각","외기 온도","출력","토크","부스트","앞 왼쪽 공기압","앞 오른쪽 공기압","뒤 왼쪽 공기압","뒤 오른쪽 공기압","TCS","ESC","ABS","배터리 SOC","배터리 전압","조향 속도","e-LSD 수치","흡기 온도"};
    private int index(String prefix){for(int i=0;i<PREFIX.length;i++)if(PREFIX[i].equals(prefix))return i;return -1;}
    private String value(String prefix){int i=index(prefix);if(i<0||i>=samples.length||!samples[i].valid||Float.isNaN(samples[i].value)||Float.isInfinite(samples[i].value))return "—";
        if(i==8)return Telemetry.gearLabel((int)samples[i].value);
        return Fmt.f(i==0||i==7||(i>=Telemetry.TPMS_FL&&i<=Telemetry.BAT_SOC)||i==Telemetry.STEERING_SPEED?"%.0f":i==11||i==12?"%+.2f":i==13?"%+.1f":i==17||i==Telemetry.BAT_VOLTAGE?"%.2f":"%.1f",Telemetry.displayValue(i,samples[i].value));}
    private boolean changed(String prefix){int i=index(prefix);return i>=0&&i<samples.length&&samples[i].changed;}
    // VFD and Warp use slightly different two-second gap rules. Preserve both across page switches.
    private long distanceAt;
    private float vfdKm,warpKm;
    /** These totals continue while the opaque startup badge covers the gauges. */
    void advanceReadings(Telemetry model,long now){
        model.displaySnapshot(now,samples);
        Telemetry.Sample speed=samples[7];
        float v=speed.valid&&!speed.stale&&!Float.isInfinite(speed.value)?speed.value:Float.NaN;
        boolean vfd=active(DashboardPage.RETRO)||page==DashboardPage.RETRO;
        boolean space=active(DashboardPage.WARP)||page==DashboardPage.WARP;
        if(vfd||space){
            long dt=now-distanceAt;
            if(distanceAt!=0&&dt>0&&!Float.isNaN(v)){
                if(vfd&&dt<2000)vfdKm+=v*dt/3600000f;
                if(space&&dt<=2000)warpKm+=v*(dt/1000f)/3600;
            }
            distanceAt=now;
        }
        if(!active(DashboardPage.CIRCUIT)&&page!=DashboardPage.CIRCUIT)return;
        CircuitSession session=CircuitSession.LIVE;
        session.sync();
        if(!GpsFix.fresh())session.expire();
        else if(speed.ageMs<2000)session.speed(v);
    }
    public void draw(Canvas c,int width,int height,boolean cluster,Telemetry model,long now){
        draw(c,width,height,cluster,model,now,ShiftGuide.DEFAULT);
    }
    public void draw(Canvas c,int width,int height,boolean cluster,Telemetry model,long now,int target){
        draw(c,width,height,cluster,model,now,target,false,null);
    }
    public void draw(Canvas c,int width,int height,boolean cluster,Telemetry model,long now,int target,boolean media,MediaState.Snapshot track){
        mediaPage=cluster && media;music=track;
        shiftTarget=ShiftGuide.clamp(target);frameTime=now;
        if(page!=DashboardPage.PICKER){
            advanceReadings(model,now);
            cue=ShiftGuide.evaluate(samples,shiftTarget);
        }
        if(page==DashboardPage.RACER&&racer().full()&&!listOpen&&!settingsOpen){
            c.save();c.scale(width/800f,height/480f);
            racer().draw(c,samples,now);c.restore();return;
        }
        shaders();
        c.save();c.scale(width/800f,height/480f);   // no drawColor: the opaque gradient below covers all of it
        paint.setShader(background);c.drawRect(0,0,800,480,paint);paint.setShader(null);
        box(c,0,0,800,52,0xff0b141d);
        box(c,12,51,788,52,0xff1b2228);
        boolean taxiPage=taxi!=null;
        DashboardPage.clockCell(HeaderClock.cell(clock12));
        drawClock(c);
        int saved=c.save();
        c.clipRect(DashboardPage.STRIP_LEFT,0,DashboardPage.STRIP_RIGHT,52);
        motion.select(page,DashboardPage.left(page,tabScroll),DashboardPage.width(page),now);
        if(!settingsOpen&&!listOpen){
            float x=motion.left(),w=motion.width();
            soft(c,x+2,6,x+w-2,46,7,0xff1b3c50);
            box(c,x+3,48,x+w-18,51,BLUE);
            box(c,x+w-15,48,x+w-4,51,RED);
        }
        for(int tab:DashboardPage.tabs()){
            float l=DashboardPage.left(tab,tabScroll),w=DashboardPage.width(tab);
            if(l>DashboardPage.STRIP_RIGHT||l+w<DashboardPage.STRIP_LEFT)continue;
            float start=Math.max(l,DashboardPage.STRIP_LEFT),end=Math.min(l+w,DashboardPage.STRIP_RIGHT);
            if(end-start<36)continue;
            if(tabScroll>0.5f&&start==DashboardPage.STRIP_LEFT)start+=15;
            if(tabScroll<DashboardPage.maxScroll()-.5f&&end==DashboardPage.STRIP_RIGHT)end-=15;
            drawTabLabel(c,tab,(start+end)/2,Math.max(36,end-start-10),tab==page&&!settingsOpen&&!listOpen?WHITE:MUTED);
        }
        c.restoreToCount(saved);
        if(tabScroll>0.5f)edgeHint(c,DashboardPage.STRIP_LEFT,true);
        if(tabScroll<DashboardPage.maxScroll()-0.5f)edgeHint(c,DashboardPage.STRIP_RIGHT,false);
        box(c,DashboardPage.STRIP_RIGHT+4,13,DashboardPage.STRIP_RIGHT+5,40,LINE);
        for(int j=0;j<5;j++)soft(c,DashboardPage.REAR_LEFT+2+j*48,7,DashboardPage.REAR_LEFT+42+j*48,46,8,0xff14222c);
        if(settingsOpen||listOpen){
            float l=settingsOpen?DashboardPage.GEAR_LEFT:DashboardPage.LIST_LEFT;
            soft(c,l+1,6,l+43,47,10,0xff1c303b);
        }
        rearIcon(c,DashboardPage.REAR_LEFT+22,27,rearOpen?BLUE:MUTED);
        listIcon(c,DashboardPage.LIST_LEFT+22,27,listOpen?BLUE:MUTED);
        if(phone!=null)phone.icon(c,DashboardPage.PHONE_LEFT+22,27,now);
        gearIcon(c,DashboardPage.GEAR_LEFT+22,27,settingsOpen?BLUE:MUTED);
        homeIcon(c,DashboardPage.HOME_LEFT+22,27,MUTED);
        if(page==DashboardPage.PICKER){
            if(listOpen)drawList(c);
            c.restore();return;
        }
        ClusterKit active=kit(page);
        boolean own=page==DashboardPage.ECO||page==DashboardPage.RACER||page==DashboardPage.APEX||page==DashboardPage.RACE||page==DashboardPage.LAMBDA||page==DashboardPage.TACHO||page==DashboardPage.NEON||page==DashboardPage.CAR3D||active!=null||page==DashboardPage.SHOW;   // ported screens with their own media handling
        if(settingsOpen||listOpen){cancelEntry();dismissDragNotice();dismissFormula();}
        boolean entering=page!=DashboardPage.NEON&&page!=DashboardPage.CAR3D&&motion.advance(page,now);
        if(entering)entry().begin(c,page,motion.phase());
        float aspect=height*800f/(width*480f);
        if(page==DashboardPage.NEON)centered(c,UiText.t("네온 드라이브"),400,270,22,MUTED,true);   // the Neon Drive view covers this while it runs
        else if(page==DashboardPage.CAR3D)centered(c,UiText.t("내 차"),400,270,22,MUTED,true);   // the 3D car view covers this while it runs
        else if(page==DashboardPage.RACER)racer().draw(c,samples,now);
        else if(page==DashboardPage.ECO)eco().draw(c,model,samples,now,aspect);
        else if(page==DashboardPage.APEX)apex().draw(c,samples,model,now,shiftTarget,cue,motion);
        else if(page==DashboardPage.RECORDS){
            if(recordsRenderer==null)recordsRenderer=new RecordsRenderer();
            recordsRenderer.draw(c,stats,now);
        }
        else if(page==DashboardPage.RACE){
            if(raceRenderer==null)raceRenderer=new RaceRenderer();
            if(stats==null)stats=new DriveStats();
            raceRenderer.draw(c,samples,cue,now,stats,model.profile(),raceMusic,music,artwork);
        }
        else if(page==DashboardPage.LAMBDA){
            if(lambda==null)lambda=new LambdaCluster();
            lambda.frame(c,samples,model,stats,model.profile(),now,null);
        }
        else if(page==DashboardPage.TACHO){
            if(tacho==null)tacho=new TachoCluster();
            tacho.shiftTarget=shiftTarget;tacho.frame(c,samples,model,stats,model.profile(),now,null);
        }
        else if(page==DashboardPage.SHOW){
            if(showRenderer==null)showRenderer=new ShowRenderer();
            showRenderer.draw(c,samples,now,model.profile());
        }
        else if(active!=null){
            if(page==DashboardPage.DRAG){
                drag.entryPhase=entering?motion.phase():1;
                drag.shift=cue;
            }
            if(page==DashboardPage.WARP)warp.dist=warpKm;
            if(page==DashboardPage.RETRO){
                retro.entryPhase=entering?motion.phase():1;
                retro.shiftNow=cue.shift;
                retro.assets=retroAssets;retro.turnL=turnL;retro.turnR=turnR;
                retro.vfd.tripKm=vfdKm;
            }
            if(page==DashboardPage.CASSETTE)cassette.entryPhase=entering?motion.phase():1;
            active.frame(c,samples,model,stats,model.profile(),now,active.showsMusic()?music:null);
        }
        else if(taxiPage)taxiRenderer.draw(c,taxi,taxiSpeed,taxiHour,now,taxiReceipt,entering?motion.phase():1);
        else if(performancePage){
            if(performanceRenderer==null)performanceRenderer=new PerformanceRenderer();
            performanceRenderer.draw(c,samples);
        }
        else if(graphLayout!=null){
            if(graphRenderer==null)graphRenderer=new GraphRenderer();
            graphRenderer.draw(c,model,now,graphLayout,samples);
        }
        else if(gaugeLayout!=null){
            if(gaugeRenderer==null)gaugeRenderer=new GaugeRenderer();
            gaugeRenderer.draw(c,samples,now,gaugeLayout,motion);
        }
        else if(cluster){
            FormulaCluster formula=formula();
            formula.cue=cue;formula.motion=motion;formula.target=shiftTarget;formula.media=mediaPage;
            formula.frame(c,samples,model,stats,model.profile(),now,music);
        }else{
            if(overviewLayout==null)overviewLayout=new OverviewLayout();
            drawDashboard(c);
        }
        if(entering)entry.finish(c,page,motion.phase(),mediaPage,gaugeLayout,
                page==DashboardPage.RETRO?RetroCluster.style:0,page==DashboardPage.APEX?apexPanel():0,
                page==DashboardPage.F1?formula().skin():null,aspect);
        boolean records=page==DashboardPage.RECORDS||own;
        if(!records&&!taxiPage&&!performancePage&&graphLayout==null&&!cluster && music!=null && music.notice)drawMedia(c,true);
        if(listOpen)drawList(c);
        c.restore();
    }
    private boolean listOpen;
    /** The list of every shown screen (the header's list button, or a long press on the strip) over the body. */
    public void setListOpen(boolean value){listOpen=value;}
    private static final int STAR=0xffffc83d,OWN_TILE=0xff17141f;   // a favourite's star; the tiles that are not dashboards
    /** Tiles over a dimmed body, grouped under their names (DashboardPage.layout): the current one outlined, a star on
     *  the favourites, 내 차·네온 tinted. A tap elsewhere closes it. */
    private static final int[] GROUP_COLORS={0xff91deff,0xffff8573,0xff79e5c5,0xffffc456,0xffc1abff,0xff70e1ff};
    private void drawList(Canvas c){
        box(c,0,52,800,480,0xff060c13);
        DashboardPage.Layout o=DashboardPage.layout();
        for(int i=0;i<o.label.length;i++)text(c,UiText.t(DashboardPage.GROUP_NAMES[o.label[i]]),o.labelX[i],o.labelY[i],12,GROUP_COLORS[o.label[i]],true);
        for(int i=0;i<o.page.length;i++){
            int s=o.page[i];boolean own=DashboardPage.own(s);
            float l=o.left[i],t=o.top[i],w=o.width(i),h=DashboardPage.TILE_H;
            int accent=GROUP_COLORS[DashboardPage.group(s)];
            DialArt.plate(c,l,t,l+w,t+h,10,T(s==page?0xff1b3848:own?OWN_TILE:0xff101c27),T(s==page?accent:0xff293944));
            if(DashboardPage.starred(s))star(c,l+w-9,t+8,5.5f,STAR);
            if(s==page)box(c,l+12,t+h-2,l+w-12,t+h+1,accent);
            int number=DashboardPage.number(s);
            DialArt.label(c,(number<10?"0":"")+number,l+18,t+26,16,T(accent),23);
            fittedCentered(c,UiText.t(DashboardPage.NAMES[s]),l+w/2+10,t+28,18,w-49,s==page?accent:WHITE,true);
            fittedCentered(c,UiText.t(DashboardPage.DESC[s]),l+w/2,t+46,11,w-10,MUTED,false);
        }
        star(c,240,461,6,STAR);text(c,UiText.t("즐겨찾기 = 상단 바 · 설정 → 화면의 즐겨찾기 줄로 고르기"),252,466,12,MUTED,false);
    }
    private void fittedCentered(Canvas c,String s,float cx,float y,float size,float width,int color,boolean bold){
        paint.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);paint.setTextSize(size);float m=paint.measureText(s);
        if(m>width)centered(c,s,cx,y,size*width/m,color,bold);
        else text(c,s,cx-m/2,y,size,color,bold);
    }
    /** Drawn, not the ★ glyph: the head unit's fonts may lack it. */
    private void star(Canvas c,float cx,float cy,float r,int color){
        paint.setStyle(Paint.Style.FILL);paint.setColor(color);shape.reset();
        for(int i=0;i<10;i++){double a=-Math.PI/2+i*Math.PI/5;float q=i%2==0?r:r*0.42f,x=cx+(float)Math.cos(a)*q,y=cy+(float)Math.sin(a)*q;if(i==0)shape.moveTo(x,y);else shape.lineTo(x,y);}
        shape.close();c.drawPath(shape.kept(),paint);
    }
    boolean rearOpen;
    /** Interior mirror with a short mounting stem and reflected lane markings. */
    private void rearIcon(Canvas c,float x,float y,int color){
        soft(c,x-4,y-12,x+4,y-9,1.5f,color);
        box(c,x-1.5f,y-10,x+1.5f,y-6,color);
        shape.reset();
        shape.moveTo(x-11,y-6);
        shape.lineTo(x+11,y-6);
        shape.quadTo(x+15,y-6,x+14,y-2);
        shape.lineTo(x+12.5f,y+6);
        shape.quadTo(x+12,y+9,x+9,y+9);
        shape.lineTo(x-9,y+9);
        shape.quadTo(x-12,y+9,x-12.5f,y+6);
        shape.lineTo(x-14,y-2);
        shape.quadTo(x-15,y-6,x-11,y-6);
        shape.close();
        paint.setColor(color);paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(2.4f);
        c.drawPath(shape.kept(),paint);paint.setStyle(Paint.Style.FILL);
        stroke(c,x-8,y+8,x-3,y-1,color,2);
        stroke(c,x+8,y+8,x+3,y-1,color,2);
        box(c,x-1,y+4,x+1,y+7,color);
        box(c,x-.75f,y,x+.75f,y+2,color);
        if(rearOpen)box(c,x-12,43,x+12,45,color);
    }
    /** The list of every screen: nine squares. */
    private void listIcon(Canvas c,float cx,float cy,int color){
        for(int i=0;i<9;i++){float l=cx-10+(i%3)*8,t=cy-11+(i/3)*8;box(c,l,t,l+5,t+5,color);}
    }
    /** Home: the dashboard goes behind, as the 돌아가기 text button did. A house, not an arrow: it leaves for the stock
     *  screen, it does not step back inside the app. */
    private void homeIcon(Canvas c,float cx,float cy,int color){
        paint.setStyle(Paint.Style.FILL);paint.setColor(color);shape.reset();shape.moveTo(cx,cy-12);shape.lineTo(cx+13,cy);shape.lineTo(cx-13,cy);shape.close();c.drawPath(shape.kept(),paint);
        box(c,cx-8,cy,cx+8,cy+10,color);box(c,cx-2.5f,cy+3,cx+2.5f,cy+10,0xff111415);
    }
    private float tabScroll;
    /** Horizontal offset of the header tab strip (see {@link DashboardPage}). */
    public void setTabScroll(float value){tabScroll=DashboardPage.clampScroll(value);}
    // One width per tab. Scrolling can clip a label to many different widths.
    private final String[] tabNames=new String[DashboardPage.ID_LIMIT];
    private final float[] tabWidths=new float[DashboardPage.ID_LIMIT];
    private final String[] edgeNames=new String[DashboardPage.ID_LIMIT];
    private final int[] edgeRooms=new int[DashboardPage.ID_LIMIT];
    private void drawTabLabel(Canvas c,int tab,float cx,float room,int color){
        String name=tabLabel(tab);
        if(!name.equals(tabNames[tab])){
            paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextSize(16);
            tabWidths[tab]=paint.measureText(name);
            tabNames[tab]=name;edgeNames[tab]=null;
        }
        float w=tabWidths[tab];
        // The camera button takes one slot from the strip. Keep a partially visible tab legible.
        if(w*.75f>room&&room<DashboardPage.width(tab)-10){
            if(edgeNames[tab]==null||edgeRooms[tab]!=(int)room){
                paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextSize(12);
                int n=name.length();
                String label;
                do{label=name.substring(0,--n)+"…";}while(n>0&&paint.measureText(label)>room);
                edgeNames[tab]=label;edgeRooms[tab]=(int)room;
            }
            centered(c,edgeNames[tab],cx,32,12,color,true);
        }else if(w>room)centered(c,name,cx,32,16*room/w,color,true);
        else text(c,name,cx-w/2,32,16,color,true);
    }
    private static String tabLabel(int page){
        switch(page){
            case DashboardPage.F1:return "F1";
            case DashboardPage.GAUGES:return UiText.t("게이지");
            case DashboardPage.GRAPHS:return UiText.t("그래프");
            case DashboardPage.PERFORMANCE:return UiText.t("퍼포먼스");
            case DashboardPage.TAXI:return UiText.t("택시");
            case DashboardPage.RECORDS:return UiText.t("기록");
            case DashboardPage.RACE:return UiText.t("레이스");
            case DashboardPage.LAMBDA:return UiText.t("람다");
            case DashboardPage.TACHO:return UiText.t("타코");
            case DashboardPage.NEON:return UiText.t("네온 드라이브");
            case DashboardPage.NIGHT:case DashboardPage.HUD:case DashboardPage.GCIRCLE:case DashboardPage.WARP:
            case DashboardPage.DRAG:case DashboardPage.CASSETTE:case DashboardPage.NAMP:case DashboardPage.CAR_AUDIO:case DashboardPage.SHOW:case DashboardPage.CIRCUIT:case DashboardPage.CAR3D:case DashboardPage.RETRO:case DashboardPage.APEX:case DashboardPage.ECO:case DashboardPage.RACER:return UiText.t(DashboardPage.NAMES[page]);
            default:return UiText.t("전체 조망");
        }
    }
    /** Gear (settings) icon: eight teeth around a ring. */
    private void gearIcon(Canvas c,float cx,float cy,int color){
        paint.setColor(color);
        for(int i=0;i<8;i++){double a=Math.PI*i/4;float dx=(float)Math.cos(a),dy=(float)Math.sin(a);
            paint.setStrokeWidth(4);c.drawLine(cx+dx*7,cy+dy*7,cx+dx*11,cy+dy*11,paint);}
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(3.5f);c.drawCircle(cx,cy,7,paint);paint.setStyle(Paint.Style.FILL);
        c.drawCircle(cx,cy,2.2f,paint);
    }
    /** Fade and a small chevron at a strip edge that has hidden tabs beyond it. */
    private void edgeHint(Canvas c,float x,boolean left){
        paint.setShader(left?fadeLeft:fadeRight);c.save();c.translate(x,0);c.drawRect(left?0:-26,6,left?26:0,48,paint);c.restore();paint.setShader(null);
        float cx=left?x+8:x-8;
        stroke(c,cx+(left?4:-4),20,cx+(left?-2:2),27,BLUE,2.5f);stroke(c,cx+(left?-2:2),27,cx+(left?4:-4),34,BLUE,2.5f);
    }
    private void box(Canvas c,float l,float t,float r,float b,int color){paint.setColor(color);c.drawRect(l,t,r,b,paint);}
    private final RectF cellRect=new RectF();
    private void panel(Canvas c,float x,float y,float w,float h,int fill,int edge){
        if(ThemeShapes.cell(c,paint,shape,cellRect,x,y,x+w,y+h,fill,edge))return;   // LB / M / rose / copper / champagne / navy shapes; N keeps the cut corner
        shape.reset();shape.moveTo(x,y);shape.lineTo(x+w-12,y);shape.lineTo(x+w,y+12);
        shape.lineTo(x+w,y+h);shape.lineTo(x+12,y+h);shape.lineTo(x,y+h-12);shape.close();
        paint.setColor(fill);c.drawPath(shape.kept(),paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1);paint.setColor(edge);c.drawPath(shape.kept(),paint);paint.setStyle(Paint.Style.FILL);
    }
    private void stroke(Canvas c,float x,float y,float x2,float y2,int color,float width){
        paint.setColor(color);paint.setStrokeWidth(width);c.drawLine(x,y,x2,y2,paint);
    }
    private void text(Canvas c,String s,float x,float y,float size,int color,boolean bold){
        paint.setColor(color);paint.setTextSize(size);paint.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);c.drawText(s,x,y,paint);
    }
    private void fitted(Canvas c,String s,float x,float y,float size,float width,int color){
        paint.setTypeface(Typeface.DEFAULT);paint.setTextSize(size);
        float measured=paint.measureText(s);
        text(c,s,x,y,measured>width?size*width/measured:size,color,false);
    }
    private void ellipsis(Canvas c,String s,float x,float y,float size,float width,int color){
        paint.setTypeface(Typeface.DEFAULT);paint.setTextSize(size);
        if(paint.measureText(s)>width){
            int end=s.length();while(end>0 && paint.measureText(s.substring(0,end)+"…")>width)end--;
            if(end>0 && Character.isHighSurrogate(s.charAt(end-1)))end--;
            s=s.substring(0,end)+"…";
        }
        text(c,s,x,y,size,color,false);
    }
    private void drawMedia(Canvas c,boolean notice){
        long age=music==null?0:music.noticeAgeMs;
        float phase=Math.min(1f,Math.min(age/250f,(5000-age)/250f));
        phase=Math.max(0,phase);phase=1-(1-phase)*(1-phase);
        float top=347+133*(1-phase);
        panel(c,18,top,764,101,0xff12212a,BLUE);
        cover(c,30,top+12,76);
        String source=music==null||music.source.length()==0?"MEDIA":music.source;
        text(c,source,120,top+18,11,BLUE,true);
        String title=music==null||music.title.length()==0?"—":music.title;
        ellipsis(c,title,120,top+43,21,644,WHITE);
        String artist=music==null||music.artist.length()==0?"—":music.artist;
        ellipsis(c,artist,120,top+64,13,480,MUTED);
        if(music!=null && music.hasProgress()){
            String times=MediaState.time(music.positionMs)+" / "+MediaState.time(music.durationMs);
            text(c,times,622,top+64,12,WHITE,false);
            box(c,120,top+79,764,top+83,LINE);
            box(c,120,top+79,120+644*music.progress(),top+83,BLUE);
        }
    }
    private void cover(Canvas c,float x,float y,float size){
        box(c,x,y,x+size,y+size,0xff1c303b);
        if(artwork!=null){
            float scale=Math.min(size/artwork.getWidth(),size/artwork.getHeight());
            float w=artwork.getWidth()*scale,h=artwork.getHeight()*scale;
            c.drawBitmap(artwork,null,new RectF(x+(size-w)/2,y+(size-h)/2,x+(size+w)/2,y+(size+h)/2),paint);
        }else{
            if(size>100){
                float cx=x+size/2,cy=y+size/2;
                DialArt.lens(c,cx,cy,size*.46f);
                for(int i=0;i<7;i++)ring(c,cx,cy,size*(.22f+.03f*i),0,360,1,0xff355366);
                float angle=music!=null&&music.playState==1?frameTime%4000*.09f:45;
                ring(c,cx,cy,size*.44f,angle,49,3,BLUE);
                ring(c,cx,cy,size*.44f,angle+180,49,3,RED);
                paint.setColor(BLUE);c.drawCircle(cx,cy,size*.17f,paint);
                centered(c,"♪",cx,cy+size*.06f,size*.18f,BG,true);
            }else centered(c,"♪",x+size/2,y+size*.61f,size*.35f,BLUE,true);
        }
    }
    private void centered(Canvas c,String s,float x,float y,float size,int color,boolean bold){
        paint.setTextSize(size);paint.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);
        text(c,s,x-paint.measureText(s)/2,y,size,color,bold);
    }
    // Created only on normal starts. Floating shortcuts go straight to the live page.
    private StartupBadge startup;
    public void drawIntro(Canvas c,int width,int height,float t){
        if(startup==null)startup=new StartupBadge();
        startup.draw(c,width,height,t);
    }
    private void soft(Canvas c,float l,float t,float r,float b,float radius,int color){
        paint.setStyle(Paint.Style.FILL);paint.setColor(color);cellRect.set(l,t,r,b);
        c.drawRoundRect(cellRect,radius,radius,paint);
    }
    private void ring(Canvas c,float x,float y,float r,float start,float sweep,float width,int color){
        cellRect.set(x-r,y-r,x+r,y+r);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(width);paint.setColor(color);
        c.drawArc(cellRect,KeyPath.arc(start),KeyPath.arc(sweep),false,paint);
        paint.setStyle(Paint.Style.FILL);
    }
    private float progress(int i){
        Telemetry.Sample s=samples[i];
        if(!s.valid||Float.isNaN(s.value)||Float.isInfinite(s.value)||i==8&&(s.value<1||s.value>6))
            return motion.gauge(i,Float.NaN,frameTime);
        String u=Telemetry.UNITS[i];
        float lo=GaugeRenderer.min(i,u),hi=GaugeRenderer.max(i,u);
        float k=(Telemetry.displayValue(i,s.value)-lo)/(hi-lo);
        return motion.gauge(i,Math.max(0,Math.min(1,k)),frameTime);
    }
    private void bar(Canvas c,int i,float x,float y,float w,float h,int color){
        float f=progress(i);
        soft(c,x,y,x+w,y+h,2,0xff293943);
        if(f>0)soft(c,x,y,x+w*f,y+h,2,color);
        float lo=GaugeRenderer.min(i,Telemetry.UNITS[i]);
        if(lo<0){
            float zero=x-w*lo/(GaugeRenderer.max(i,Telemetry.UNITS[i])-lo);
            box(c,zero-1,y-2,zero+1,y+h+2,MUTED);
        }
    }
    private void dial(Canvas c,int i,float x,float y,float r,int color){
        float f=progress(i),w=Math.max(4,r*.13f);
        ring(c,x,y,r,140,260,w,0xff293943);
        if(Float.isNaN(f))return;
        if(f>0)ring(c,x,y,r,140,260*f,w,color);
        double a=Math.toRadians(140+260*f);
        if(i==7||i==8){ // the value occupies the centre of these dials
            float dx=(float)Math.cos(a),dy=(float)Math.sin(a);
            stroke(c,x+dx*(r-5),y+dy*(r-5),x+dx*(r+5),y+dy*(r+5),WHITE,3);
            return;
        }
        stroke(c,x,y,x+(float)Math.cos(a)*r*.82f,y+(float)Math.sin(a)*r*.82f,WHITE,2);
        paint.setColor(color);c.drawCircle(x,y,3,paint);
    }
    private void drawDashboard(Canvas c){
        paint.setShader(fascia);
        soft(c,12,60,788,218,12,WHITE);
        paint.setShader(null);
        DialArt.plate(c,12,60,308,218,24,T(0xff182f3b),T(0xff385a6a));
        box(c,596,76,597,202,0xff355467);
        box(c,614,138,767,139,0xff355467);
        for(int row=0;row<3;row++){
            float y=226+row*84;
            box(c,12,y,788,y+78,row==1?0xff101f29:0xff0b171f);
            box(c,12,y,15,y+78,row==0?BLUE:row==1?0xffffb158:0xff54dcb7);
        }
        for(int slot=0;slot<overviewLayout.count();slot++){
            int i=overviewLayout.signalAt(slot);
            boolean anim=motion.entering(DashboardPage.OVERVIEW);
            if(anim){
                float delay=slot<5?slot*.015f:.08f+(slot-5)*.016f;
                float remaining=DashMotion.remaining(motion.phase(),delay,.44f);
                c.save();c.translate(slot<5?0:16*remaining,slot<5?-19*remaining:13*remaining);
            }
            if(overviewLayout.headline(i))instrument(c,i);
            else overviewCard(c,i);
            if(anim)c.restore();
        }
    }
    // Let the text engine reuse ten digit layouts instead of caching thousands of RPM strings.
    // Preserve the individual advances of proportional digits on the head unit.
    private final float[] rpmWidths=new float[10];
    private float rpmSize;
    private void drawRpm(Canvas c,String value,float cx,float baseline,float size,int color){
        paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextSize(size);
        if(rpmSize!=size){
            for(int i=0;i<10;i++)rpmWidths[i]=paint.measureText(DIGIT[i]);
            rpmSize=size;
        }
        float width=0,room=173;
        int n=0;
        for(;n<value.length();n++){
            int digit=value.charAt(n)-'0';
            if(digit<0||digit>9)break;
            width+=rpmWidths[digit];
        }
        if(n!=value.length()||width>room){
            fittedCentered(c,value,cx,baseline,size,room,color,true);
            return;
        }
        float x=cx-width/2;
        paint.setColor(color);
        for(int i=0;i<value.length();i++){
            int digit=value.charAt(i)-'0';
            c.drawText(DIGIT[digit],x,baseline,paint);
            x+=rpmWidths[digit];
        }
    }
    private void instrument(Canvas c,int i){
        int style=overviewLayout.style(i);
        float l=overviewLayout.left(i),t=overviewLayout.top(i),w=overviewLayout.width(i),x=l+w/2;
        String number=value(PREFIX[i]);
        int ink=samples[i].valid?WHITE:MUTED;
        if(i==9||i==10){
            int col=i==10?RED:BLUE;
            text(c,i==9?"THROTTLE":"BRAKE",l+14,t+22,12,MUTED,true);
            if(style==0)dial(c,i,l+37,t+50,19,col);
            fittedCentered(c,number,l+105,t+54,32,87,ink,true);
            text(c,Telemetry.UNITS[i],l+150,t+52,13,MUTED,true);
            if(style==1)bar(c,i,l+14,t+62,w-28,5,col);
            return;
        }
        if(i==0){
            text(c,"RPM",l+15,t+30,14,BLUE,true);
            drawRpm(c,number,x+28,t+(style==1?57:98),style==1?50:60,ink);
            if(style==1)rpmScale(c,l+16,t+76,w-32);
            else if(style==0)dial(c,i,l+41,t+85,30,BLUE);
            return;
        }
        boolean gear=i==8;
        if(gear)DialArt.plate(c,l,t+9,l+w-8,t+149,18,T(0xff081118),T(0xff416577));
        else{
            stroke(c,l+15,t+32,l+22,t+17,RED,5);
            stroke(c,l+23,t+32,l+30,t+17,BLUE,5);
        }
        centered(c,gear?"GEAR":"SPEED",x,t+30,14,gear?BLUE:MUTED,true);
        if(style==0)dial(c,i,x,t+87,gear?38:50,BLUE);
        int size=style==0?(gear?36:46):gear?78:86;
        fittedCentered(c,number,x,t+86+size*.35f,size,style==0?(gear?52:78):w-16,gear&&samples[i].valid?BLUE:ink,true);
        if(!gear)centered(c,"km/h",x,t+142,14,MUTED,true);
        if(style==1)bar(c,i,l+13,t+(gear?134:149),w-26,4,BLUE);
    }
    /** One mark every 200 rpm, with the high end coloured from the configured shift cue. */
    private void rpmScale(Canvas c,float l,float t,float w){
        float f=progress(0),target=shiftTarget/8000f;
        for(int j=0;j<40;j++){
            float a=j/40f,x=l+(w-6)*a;
            int col=a>=target?RED:BLUE;
            float y=t+21-23*Math.min(1,a*1.8f);
            stroke(c,x,y+12,x+4,y-4,f>a?col:a>=target?0x65ff4059:0xff293943,4);
            if(a>.15f)stroke(c,x,y+15,x,t+34,f>a?0x3953cdff:0xff1a2933,3);
        }
        for(int j=0;j<=8;j++){
            float x=l+w*j/8f;
            box(c,x,t+39,x+1,t+44,MUTED);
            centered(c,DIGIT[j],x,t+60,12,j/8f>=target?RED:MUTED,true);
        }
        if(!Float.isNaN(f)){
            float marker=l+w*f;
            box(c,marker-1,t+34,marker+1,t+45,WHITE);
        }
    }
    private void overviewCard(Canvas c,int i){
        float l=overviewLayout.left(i),t=overviewLayout.top(i),w=overviewLayout.width(i),h=overviewLayout.height(i);
        if(!ThemeShapes.cell(c,paint,shape,cellRect,l,t,l+w,t+h,0xff101920,0xff1b2228))
            if(l>12)box(c,l-3,t+9,l-2,t+h-9,0xff233845);
        if(overviewLayout.grouped(i)){groupCard(c,i,l,t,w);return;}
        int style=overviewLayout.style(i);
        fitted(c,UiText.t(Telemetry.LABELS[i]),l+11,t+21,14,w-22,0xffaebfc8);
        String unit=Telemetry.UNITS[i];
        paint.setTextSize(13);paint.setTypeface(Typeface.DEFAULT_BOLD);
        float ux=l+w-11-paint.measureText(unit);
        text(c,unit,ux,t+58,13,t<300?BLUE:t<390?0xffffb158:0xff54dcb7,true);
        float start=l+(style==0?55:11);
        if(style==0)dial(c,i,l+29,t+51,17,BLUE);
        if(style==1)bar(c,i,l+11,t+67,w-22,4,BLUE);
        String val=value(PREFIX[i]);
        // DialArt fits the value with the actual dial typeface. Only the compact
        // style also leaves space beside the small dial using the original cap.
        float size=36;
        if(style==0){
            paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setTextSize(32);
            size=4+32*Math.min(1,(ux-start-5)/Math.max(1,paint.measureText(val)));
        }
        DialArt.label(c,val,(start+ux)/2,t+60,size,T(samples[i].valid?WHITE:MUTED),ux-start-6);
    }
    private static final String[] CORNERS={"FL","FR","RL","RR"};
    private final Tiles.TyreView overviewTyres=new Tiles.TyreView(1);
    public boolean tyreTap(int page,int slot,int signal){
        if(page==DashboardPage.OVERVIEW)return overviewTyres.toggle(0,Tiles.TIRES,samples);
        if(page==DashboardPage.GAUGES)return gaugeRenderer!=null&&gaugeRenderer.tyres.toggle(slot,signal,samples);
        if(page==DashboardPage.F1)return formula!=null&&formula.tyresView.toggle(slot,signal,samples);
        if(page==DashboardPage.RACE)return raceRenderer!=null&&raceRenderer.tyresView.toggle(slot,signal,samples);
        return false;
    }
    private void groupCard(Canvas c,int i,float l,float t,float w){
        if(i==Telemetry.TPMS_FL){
            boolean heat=overviewTyres.heat(0,Tiles.TIRES,samples);
            if(Tiles.TyreView.ready(Tiles.TIRES,samples)){
                fitted(c,UiText.t("타이어"),l+10,t+20,14,w-84,0xffaebfc8);
                text(c,"psi",l+w-67,t+19,14,heat?MUTED:BLUE,true);
                text(c,"°C",l+w-31,t+19,14,heat?BLUE:MUTED,true);
                float start=l+w-(heat?33:69);
                box(c,start,t+23,start+26,t+25,BLUE);
            }else{
                fitted(c,UiText.t("타이어 공기압"),l+10,t+20,14,w-49,0xffaebfc8);
                text(c,"psi",l+w-31,t+20,14,BLUE,true);
            }
            for(int n=0;n<4;n++){
                float x=l+11+(n%2)*70,y=t+45+(n/2)*23;
                text(c,CORNERS[n],x-3,y-2,12,MUTED,true);
                Telemetry.Sample temp=samples[Telemetry.TIRE_TEMP_FL+n];
                String reading=heat?(temp.valid?Tiles.tyreTemp(temp.value):"—"):value(PREFIX[i+n]);
                fittedCentered(c,reading,x+40,y,21,42,heat?BLUE:WHITE,true);
            }
        }else{
            for(int n=0;n<3;n++){
                float y=t+20+n*23;
                Telemetry.Sample s=samples[i+n];
                text(c,UiText.t(Telemetry.LABELS[i+n]),l+11,y,13,MUTED,true);
                boolean active=s.valid&&s.value==1;
                String state=s.valid?UiText.t(active?"작동":"비작동"):"—";
                int ink=active?Theme.current().calm(BLUE):T(MUTED);
                paint.setRawColor(ink);c.drawCircle(l+65,y-5,3,paint);
                paint.setTextSize(15);paint.setTypeface(Typeface.DEFAULT_BOLD);
                float tw=paint.measureText(state);
                if(tw>64)paint.setTextSize(15*64/tw);
                c.drawText(state,l+76,y,paint);
            }
        }
    }
}
