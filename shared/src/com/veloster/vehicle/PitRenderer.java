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
    interface PhoneIcon { void icon(Canvas c,float x,float y,long now); void badge(Canvas c,float x,float y,long now); }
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
    private Shader background,fascia;
    private void shaders(){
        if(shaderTheme==Theme.current())return;shaderTheme=Theme.current();
        background=new LinearGradient(0,0,0,480,T(0xff070b0e),T(0xff030405),Shader.TileMode.CLAMP);
        fascia=new LinearGradient(12,60,720,220,T(0xff142129),T(0xff0b0f12),Shader.TileMode.CLAMP);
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
        boolean taxiPage=taxi!=null;
        drawHeader(c,now);
        if(settingsOpen||listOpen){cancelEntry();dismissDragNotice();dismissFormula();}
        if(listOpen||page==DashboardPage.PICKER){
            if(listOpen)drawList(c);
            c.restore();return;
        }
        ClusterKit active=kit(page);
        boolean own=page==DashboardPage.ECO||page==DashboardPage.RACER||page==DashboardPage.APEX||page==DashboardPage.RACE||page==DashboardPage.LAMBDA||page==DashboardPage.TACHO||page==DashboardPage.NEON||page==DashboardPage.CAR3D||active!=null||page==DashboardPage.SHOW;   // ported screens with their own media handling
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
        c.restore();
    }
    private boolean listOpen;
    /** The list of every shown screen (the header's list button, or a long press on the strip) over the body. */
    public void setListOpen(boolean value){listOpen=value;}
    private final MenuArt menu=new MenuArt();
    private void drawHeader(Canvas c,long now){
        DashboardPage.clockCell(HeaderClock.cell(clock12));
        menu.fill(c,0,0,800,52,MenuArt.BG);
        menu.fill(c,0,51,800,1,MenuArt.LINE);
        drawClock(c);
        if(listOpen){
            menu.line(c,11,18,27,34,menu.light(),2.8f);
            menu.line(c,11,34,27,18,menu.light(),2.8f);
            float title=DashboardPage.STRIP_LEFT+18;
            menu.text(c,UiText.t("전체 목록")+"   "+DashboardPage.layout().page.length,title,33,20,230,MenuArt.TEXT,false,true);
        }else{
            listIcon(c,19,27,menu.light());
            if(phone!=null&&DashboardPage.slot(DashboardPage.PHONE)<0)phone.badge(c,22,27,now);
            drawTabs(c,now);
        }
        for(int key=0;key<DashboardPage.ACTION_NAMES.length;key++){
            float l=DashboardPage.actionLeft(key,listOpen);
            if(l<0)continue;
            boolean pin=DashboardPage.slot(key)>=0;
            float cx=l+(pin?28:23);
            menu.line(c,l,13,l,39,MenuArt.LINE,1);
            if(!pin)menu.text(c,UiText.t(DashboardPage.ACTION_NAMES[key]),l+42,32,15,65,MenuArt.TEXT,false,true);
            if(key==DashboardPage.PHONE&&phone!=null)phone.icon(c,cx,27,now);
            else{
                boolean on=(key==DashboardPage.REAR&&rearOpen)||(key==DashboardPage.SETTINGS&&settingsOpen);
                menu.icon(c,MenuArt.REAR+key,cx,26,27,on?menu.light():MenuArt.TEXT);
                if(on)menu.fill(c,cx-12,46,24,3,menu.accent());
            }
        }
    }
    private void drawTabs(Canvas c,long now){
        float left=DashboardPage.STRIP_LEFT,right=DashboardPage.STRIP_RIGHT;
        int saved=c.save();
        c.clipRect(left,0,right,52);
        if(page!=DashboardPage.PICKER){
            motion.select(page,DashboardPage.left(page,tabScroll),DashboardPage.width(page),now);
            float x=motion.left(),w=motion.width();
            menu.slash(c,x,5,w-8,42,10,menu.accent());
            menu.slash(c,x+w-15,5,14,42,10,menu.accent());
        }
        boolean more=tabScroll<DashboardPage.maxScroll()-.5f;
        if(tabScroll>.5f)left+=DashboardPage.ARROW;
        if(more)right-=DashboardPage.ARROW;
        for(int tab:DashboardPage.tabs()){
            float l=DashboardPage.left(tab,tabScroll),w=DashboardPage.width(tab);
            float start=Math.max(l,left),end=Math.min(l+w,right);
            if(end-start<28)continue;
            if(tab==page)menu.text(c,tabLabel(tab),(start+end)/2-4,32,16,end-start-20,menu.ink(),true,true);
            else drawTabLabel(c,tab,(start+end)/2,Math.max(24,end-start-10),MenuArt.SUB);
        }
        c.restoreToCount(saved);
        if(tabScroll>.5f)edgeHint(c,DashboardPage.STRIP_LEFT,true);
        if(more)edgeHint(c,DashboardPage.STRIP_RIGHT,false);
    }
    private void heading(Canvas c,String label,int count,float baseline){
        menu.text(c,label+"   "+count,16,baseline,15,165,menu.light(),false,true);
        menu.line(c,186,baseline-5,785,baseline-5,MenuArt.LINE,1);
    }
    private void drawList(Canvas c){
        DashboardPage.Layout o=DashboardPage.layout();
        menu.fill(c,0,52,800,428,MenuArt.BG);
        if(o.stars>0)heading(c,UiText.t("즐겨찾기"),o.stars,78);
        if(o.stars<o.page.length)heading(c,UiText.t("그 외 화면"),o.page.length-o.stars,o.otherTitle);
        for(int i=0;i<o.page.length;i++){
            int id=o.page[i];
            boolean on=id==page,large=i<o.stars&&o.height[i]>=68;
            float l=o.left[i],t=o.top[i],w=o.width[i],h=o.height[i],cx=l+w/2,cy=t+h/2;
            menu.surface(c,l,t,w,h,8,on?menu.accent():i<o.stars?MenuArt.KEY:MenuArt.PANEL,on?0:MenuArt.LINE);
            int ink=on?menu.ink():MenuArt.TEXT,mark=on?ink:menu.light();
            int n=DashboardPage.number(id);
            if(large){
                menu.text(c,(n<10?"0":"")+n,l+16,t+18,12,22,on?ink:MenuArt.SUB,true,true);
                menu.icon(c,id,cx,cy-12,Math.min(36,h*.42f),mark);
                if(on)menu.check(c,l+w-15,t+14,ink);
                menu.text(c,UiText.t(DashboardPage.NAMES[id]),cx,cy+22,17,w-12,ink,true,true);
            }else{
                if(on)menu.check(c,l+18,cy,ink);
                else menu.text(c,(n<10?"0":"")+n,l+18,cy+5,14,25,MenuArt.SUB,true,true);
                menu.text(c,UiText.t(DashboardPage.NAMES[id]),cx+12,cy+6,17,w-40,ink,true,true);
            }
        }
    }
    private void fittedCentered(Canvas c,String s,float cx,float y,float size,float width,int color,boolean bold){
        paint.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);paint.setTextSize(size);float m=paint.measureText(s);
        if(m>width)centered(c,s,cx,y,size*width/m,color,bold);
        else text(c,s,cx-m/2,y,size,color,bold);
    }
    boolean rearOpen;
    /** The list of every screen: nine squares. */
    private void listIcon(Canvas c,float cx,float cy,int color){
        for(int i=0;i<9;i++){float l=cx-10+(i%3)*8,t=cy-11+(i/3)*8;box(c,l,t,l+5,t+5,color);}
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
        // Keep a partially visible tab legible beside the paging arrows.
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
    private void edgeHint(Canvas c,float edge,boolean left){
        float l=left?edge:edge-DashboardPage.ARROW,cx=l+DashboardPage.ARROW/2,d=left?4:-4;
        menu.fill(c,l,1,DashboardPage.ARROW,50,MenuArt.BG);
        menu.line(c,cx+d,19,cx-d,26,menu.light(),2.5f);
        menu.line(c,cx-d,26,cx+d,33,menu.light(),2.5f);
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
