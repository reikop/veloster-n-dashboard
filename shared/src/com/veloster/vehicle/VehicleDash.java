package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import com.veloster.i18n.LanguageSettings;
import com.veloster.neondrive.DriveFeed;
import android.app.Activity;
import android.graphics.Canvas;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;
import java.lang.ref.WeakReference;

/** Opt-in in-activity panel; keeps the original content and all OEM controls alive. */
public final class VehicleDash extends View implements Runnable {
    private static final Telemetry DATA=new Telemetry(false);
    private static WeakReference<VehicleDash> current=new WeakReference<VehicleDash>(null);
    private final Activity activity;
    private final PitRenderer renderer=new PitRenderer();
    private AmpCapture ampCapture;
    private final Runnable audioFrame=new Runnable(){
        public void run(){postInvalidateOnAnimation();}
    };
    private AmpLibrary ampQueue;
    private final BluetoothAlbum bluetoothAlbum=new BluetoothAlbum();
    private AmpEq ampEq;
    private boolean adjustingAmp,ampActive,carAudioGesture,cassetteGesture,volumeGesture;
    private VehicleVolume avVolume;
    private VehicleVolume.Reading volumeRoute;
    private boolean volumeMoved;
    private void restoreAmp(){
        NAmpCluster amp=renderer.amp();
        try{
            android.content.SharedPreferences prefs=ui();
            amp.restore(prefs.getInt("namp_layout",0),prefs.getFloat("namp_gain",0),prefs.getFloat("namp_decay",1));
        }catch(ClassCastException invalid){amp.restore(0,0,1);}
    }
    private void saveAmp(){
        NAmpCluster amp=renderer.amp();
        ui().edit().putInt("namp_layout",amp.layout()).putFloat("namp_gain",amp.sensitivity())
                .putFloat("namp_decay",amp.decay()).apply();
    }
    private void stopAmp(){
        if(!ampActive)return;
        bluetoothAlbum.clear();
        ampActive=adjustingAmp=carAudioGesture=cassetteGesture=volumeGesture=false;
        volumeRoute=null;
        if(avVolume!=null)avVolume.show(false);
        if(ampEq!=null)ampEq.show(false);
        mediaReceiver.ampVisible(false);
        ampCapture.select(0);
        if(renderer.amp!=null){
            renderer.amp.cancelSwipe();
            renderer.amp.spectrum=null;
            renderer.amp.setQueue(null);
            renderer.amp.preview="";
        }
        renderer.clearDeckSpectrum();
        if(ampQueue!=null)ampQueue.clear();
    }
    private PhoneLink phone;
    /** One track for the process: the floating window reads it while the dashboard is away (floatMusic). */
    private static final MediaState mediaState=new MediaState(false);
    private static final MediaReceiver mediaReceiver=new MediaReceiver(mediaState);
    private final ArtworkLoader artwork;
    private GaugeLayout gaugeLayout;
    private GaugeEditor gaugeEditor;
    private GraphLayout graphLayout;
    private GraphEditor graphEditor;
    private OverviewLayout overviewLayout;
    private final boolean[] configured=new boolean[DashboardPage.ID_LIMIT];
    private int overviewDown=-1;
    private boolean cluster, media, gauges, graphs, performance, taxiPage, records, touching;
    /** Page on screen (DashboardPage id). */
    private int page=DashboardPage.OVERVIEW;
    /** 설정 (gear): open, and the pane shown. */
    private boolean settings;
    private SettingsPanel settingsPanel;
    private final SettingsPanel.State settingsState=new SettingsPanel.State();
    private final TilePicker cellPicker=new TilePicker();
    /** This drive's acceleration runs and peaks (기록 page); process-wide so a drive survives the view being recreated. */
    private static DriveStats stats;
    private static boolean learnGears,trackBoost;
    private static long statsSpeedAt=Long.MIN_VALUE;
    /** Start-up welcome sweep (PitRenderer.drawIntro). */
    private long introStart;private static final long INTRO_MS=1500;
    /** Which hold-to-edit tile set (Tiles) the page has, or -1: the current wheel's data fields and the race page's four. */
    private int tileLayout(){
        if(page==DashboardPage.F1&&!renderer.formula().picking())return Tiles.F1;
        return page==DashboardPage.RACE?Tiles.RACE:-1;
    }
    private int tileAt(int layout,float x,float y){
        if(layout<0)return -1;
        return layout==Tiles.F1?renderer.formula().skin().tileAt(x,y,media):Tiles.hit(layout,x,y);
    }
    private boolean tapTyre(float x,float y){
        if(page==DashboardPage.OVERVIEW){
            return overviewDown==Telemetry.TPMS_FL&&overviewLayout.hit(x,y)==overviewDown&&!overviewCovered(y)
                &&renderer.tyreTap(page,0,Tiles.TIRES);
        }
        if(gauges&&gaugeLayout.dense()){
            int slot=gaugeEditor.hit(x,y);
            return slot>=0&&slot==gaugeEditor.hit(downX,downY)&&renderer.tyreTap(page,slot,gaugeLayout.signal(slot));
        }
        int layout=tileLayout(),slot=tileAt(layout,x,y);
        if(slot<0||slot!=tileAt(layout,downX,downY))return false;
        int sig=layout==Tiles.F1?renderer.formula().signal(slot,DATA.profile()):Tiles.signal(layout,slot,DATA.profile());
        return renderer.tyreTap(page,slot,sig);
    }
    /** Hold a tile: pick what it shows from the grouped list, or put its default back; kept per layout and tile. */
    private final Runnable tileHold=new Runnable(){public void run(){
        final int l=tileLayout(),i=tileAt(l,downX,downY);
        if(i<0||!touching||blocked||settings||getVisibility()!=VISIBLE)return;
        touching=false;
        final FormulaSkin wheel=l==Tiles.F1?renderer.formula().skin():null;
        int cur=wheel==null?Tiles.signal(l,i,DATA.profile()):renderer.formula().signal(i,DATA.profile());
        invalidate();
        cellPicker.open(UiText.t("표시 항목")+" · "+UiText.t(Tiles.label(cur)),DATA.profile(),true,true,cur,new TilePicker.Pick(){public void pick(int sig){
            if(wheel==null)Tiles.picked[l][i]=sig;
            else renderer.formula().pick(wheel,i,sig);
            ui().edit().putInt(wheel==null?Tiles.key(l,i):wheel.key(i),sig).apply();
            invalidate();
        }});
    }};
    private void loadFormulaFields(){
        android.content.SharedPreferences prefs=ui();
        for(FormulaSkin skin:FormulaSkin.ALL){
            if(skin.standard())continue;  // N Carbon retains the original tile_f1_0 and tile_f1_1.
            for(int i=0;i<skin.layout.fields.length;i++){
                try{renderer.formula().pick(skin,i,prefs.getInt(skin.key(i),-1));}
                catch(ClassCastException ignored){renderer.formula().pick(skin,i,-1);}
            }
        }
    }
    /** 주행 모드 options: accent follows the mode; a mode change opens that mode's screen (DriveModes.onMode). */
    private boolean modeColor,modeScreen;
    private final int[] modeTargets=DriveModes.DEFAULT.clone();
    private int lastMode=-1,modeBack=-1,colorMode=-2;
    private void modeTick(long now){
        Telemetry.Sample m=DATA.sample(Telemetry.DRIVE_MODE,now);int mode=m.valid?(int)m.value:-1;
        int want=modeColor?mode:-1;if(want!=colorMode){colorMode=want;Theme.mode(want);invalidate();}
        if(mode!=lastMode){
            if(modeScreen&&!settings){int[] r=DriveModes.onMode(lastMode,mode,page,modeBack,modeTargets);modeBack=r[1];if(r[0]!=page)setPage(r[0],true);}
            if(mode>=0)lastMode=mode;
        }
    }
    private static String modeKey(int k){return "mode_screen_"+DriveModes.NAMES[k].toLowerCase(java.util.Locale.US).replace(' ','_');}
    // ---- i30 PD sounds with the JSN private engine mix and standalone alert path ----
    private static EngineSound sound;private static ShiftBeep beep;
    private static SoundSettings tuning=new SoundSettings();
    private static boolean soundOn,beepOn,floatSound,floatBeep;
    private static int beepSound,beepRpm=ShiftGuide.Beep.FOLLOW,beepVol=70,fxVol=70;
    private static final ShiftGuide.Beep beepEdge=new ShiftGuide.Beep();private static final SpeedChime chime=new SpeedChime();
    private static final RevMatch.Downshift downEdge=new RevMatch.Downshift();
    private static final int[] DOWN_DEFAULT={0,5,6},downSounds=DOWN_DEFAULT.clone(); // i30 PD defaults: two, three and four beeps
    private static int downScope=-1,shiftTarget=ShiftGuide.DEFAULT;
    private static long pausedAt=-SoundYield.FLOAT_HANDOVER_MS;
    /** The floating window is up (FloatService); with 플로팅 중 the sounds keep going while the dashboard is away. */
    public static volatile boolean floatUp;
    private static void loadSound(android.content.Context c,android.content.SharedPreferences p){
        if(sound==null){sound=new EngineSound(c.getApplicationContext(),DATA);beep=new ShiftBeep(c);}
        try{soundOn=p.getBoolean("engine_sound",false);beepOn=p.getBoolean("shift_beep",false);floatSound=p.getBoolean("float_sound",false);floatBeep=p.getBoolean("float_beep",false);
            java.util.Map<String,?> prefs=p.getAll();
            tuning=SoundSettings.read(prefs);
            Object rpm=prefs.get("shift_beep_rpm");
            beepRpm=rpm instanceof Integer?ShiftGuide.Beep.clean((Integer)rpm):ShiftGuide.Beep.FOLLOW;
            beepSound=clampI(p.getInt("shift_beep_sound",0),0,SettingsPanel.BEEP_SOUNDS.length-1);
            beepVol=clampI(p.getInt("shift_beep_vol",70),0,ShiftGuide.Beep.MAX_VOL);fxVol=clampI(p.getInt("fx_vol",70),0,200);
            SpeedChime.kmh=SpeedChime.clean(p.getInt("speed_chime_kmh",0));SpeedChime.sound=clampI(p.getInt("speed_chime_sound",0),0,SpeedChime.NAMES.length-1);
            shiftTarget=ShiftGuide.clamp(p.getInt("shift_target",ShiftGuide.DEFAULT));
            downScope=clampI(p.getInt("downshift_scope",-1),-1,2);
            for(int k=0;k<3;k++)downSounds[k]=clampI(p.getInt("downshift_sound_"+(k+1),DOWN_DEFAULT[k]),-1,SettingsPanel.BEEP_SOUNDS.length-1);
            EngineSound.yieldMode=clampI(p.getInt("engine_sound_yield",0),0,SettingsPanel.SOUND_YIELDS.length-1);
            EngineSound.boostLevel=clampI(p.getInt("engine_sound_boost",0),0,SettingsPanel.SOUND_BOOSTS.length-1);}
        catch(ClassCastException e){soundOn=beepOn=false;downScope=-1;}
        sound.configure(tuning);
    }
    private static int clampI(int v,int lo,int hi){return Math.max(lo,Math.min(hi,v));}
    private static void saveSound(android.content.SharedPreferences p){
        android.content.SharedPreferences.Editor e=p.edit().putInt("downshift_scope",downScope);
        for(int k=0;k<3;k++)e.putInt("downshift_sound_"+(k+1),downSounds[k]);
        for(int k=0;k<SoundSettings.KEYS.length;k++)e.putInt(SoundSettings.KEYS[k],tuning.values[k]);
        e.putInt("engine_sound_engine",tuning.engine).putInt("engine_sound_exhaust",tuning.exhaust)
         .putInt("engine_sound_speakers",tuning.speakers).remove("engine_sound_rear_only")
         .putInt("engine_sound_hpf",SoundSettings.BASS_HZ[tuning.bass]).putBoolean("engine_sound_loud",tuning.loud)
         .putBoolean("engine_sound",soundOn).putBoolean("shift_beep",beepOn).putBoolean("float_sound",floatSound).putBoolean("float_beep",floatBeep)
         .putInt("shift_beep_rpm",beepRpm)
         .putInt("shift_beep_sound",beepSound).putInt("shift_beep_vol",beepVol).putInt("fx_vol",fxVol).putInt("speed_chime_kmh",SpeedChime.kmh).putInt("speed_chime_sound",SpeedChime.sound)
         .putInt("engine_sound_yield",EngineSound.yieldMode).putInt("engine_sound_boost",EngineSound.boostLevel).apply();
    }
    /** Without a working engine stream, use the alert's own track. */
    private static EngineSound mix(){return sound!=null&&sound.canMix()?sound:null;}
    private static void soundTick(){
        if(sound==null)return;
        long now=SystemClock.elapsedRealtime();
        VehicleDash d=current.get();
        boolean active=d!=null&&d.resumed,shown=active&&d.getVisibility()==VISIBLE;
        boolean floating=!active&&floatUp;
        if(RevPreview.held&&(!shown||!d.settings||d.settingsState.cat!=SettingsPanel.SOUND))RevPreview.held=false;
        sound.play(RevPreview.held||SoundYield.wanted(soundOn,shown,active,floating,floatSound,
            FloatPanel.shape!=FloatPanel.OFF,now-pausedAt)?0:-1);
        boolean enabled=shown||floating&&floatBeep;
        boolean down=enabled&&SettingsPanel.downScreen(downScope,shown?d.page:FloatPanel.screen);
        if(!down)downEdge.reset();
        if(!enabled||!beepOn&&!down&&SpeedChime.kmh<=0)return;
        Telemetry.Sample sp=DATA.sample(7,now);
        if(beepOn||down){
            Telemetry.Sample rpm=DATA.sample(0,now),gear=DATA.sample(8,now);
            int steps=down?downEdge.update(gear,now):0;
            boolean up=beepOn&&beepEdge.fire(rpm,sp,gear,beepRpm,shiftTarget,now);
            int tone=steps>0?downSounds[steps-1]:up?beepSound:-1;
            if(tone>=0&&beep.play(mix(),tone,beepVol/100f))return;
        }
        if(SpeedChime.kmh>0&&fxVol>0&&chime.due(sp.valid?sp.value:Float.NaN,now)&&beep.playChime(mix(),SpeedChime.sound,fxVol/100f))chime.rang(now);
    }
    /** Long press on the tab strip opens the list of every screen (as the list button does). */
    private final Runnable stripHold=new Runnable(){public void run(){
        if(touching&&!blocked&&getVisibility()==VISIBLE&&DashboardPage.inStrip(downX,downY)){touching=false;tabDrag=false;openList();}   // a finger that moved 16 px already cleared touching
    }};
    /** The header clock: 24-hour (false, as before) or 12-hour; a 0.6 s hold on it changes between them (clock_12h). */
    private boolean clock12;
    private final Runnable clockHold=new Runnable(){public void run(){
        if(touching&&!blocked&&getVisibility()==VISIBLE&&HeaderClock.hit(downX,downY)){
            touching=false;setClock(!clock12);playSoundEffect(android.view.SoundEffectConstants.CLICK);invalidate();
        }
    }};
    private void setClock(boolean twelve){
        clock12=twelve;
        DashboardPage.clockCell(HeaderClock.cell(clock12));
        ui().edit().putBoolean("clock_12h",clock12).apply();
        tabScroll=DashboardPage.reveal(page,tabScroll);
    }
    /** The list of every shown screen over the body (the header's list button, or a long press on the strip). */
    private boolean listOpen;
    private void openList(){renderer.dismissRacer();renderer.cancelEntry();if(settings)closeSettings();cellPicker.dismiss();listOpen=true;invalidate();}
    private void closeList(){listOpen=page==DashboardPage.PICKER;invalidate();}
    /** Header tab strip scroll (px) and its drag state. */
    private float tabScroll, tabDownScroll;
    private boolean tabDrag;
    /** Taxi meter: process-wide so a ride survives the view being recreated; advanced from received speed. */
    private static volatile TaxiSession taxi;
    private boolean attached;
    private int activePages;
    /** Taxi button held down (TaxiRenderer.slot), for the pressed look. */
    private int taxiPressed=-1;
    private float downX,downY;
    private long lastDiagnostic;
    private long lastPolicyCheck;
    private boolean resumed,standaloneStopped;
    private long entryRequestUntil;
    private final java.util.concurrent.atomic.AtomicBoolean mediaPending=new java.util.concurrent.atomic.AtomicBoolean();
    private Button entry;
    private boolean blocked;
    private boolean standalone;
    private final Runnable editHold=new Runnable(){public void run(){
        if((gauges||graphs)&&touching&&!blocked&&getVisibility()==VISIBLE){
            int slot=graphs?graphLayout.hit(downX,downY):gaugeEditor.hit(downX,downY);
            if(slot>=0){touching=false;if(graphs)graphEditor.edit(slot,DATA.profile());else gaugeEditor.edit(slot,DATA.profile());invalidate();}
        }
    }};
    public static void webCircuit(android.content.Context context,boolean active){
        if(active)initRecords(context);
        Gps.web(context,active);
    }
    private static boolean recordsReady;
    private static void initRecords(android.content.Context a){
        if(recordsReady)return;
        final android.content.SharedPreferences rp=a.getApplicationContext().getSharedPreferences("pit_vehicle_records",0);   // 기록실
        Records.store(new Records.Store(){public String get(String k){return rp.getString(k,"");}
             public void put(String k,String l){rp.edit().putString(k,l).apply();}public void clear(){rp.edit().clear().apply();}});
        recordsReady=true;
    }
    /** The screen order, hidden screens and favourites line, as the dashboard starts with them. */
    private static void loadScreens(android.content.SharedPreferences p){
        int[] o=DashboardPage.parse(p.getString("dashboard_order",null));int h=p.getInt("dashboard_hidden",0);
        // The favourites line (i30 PD build v1.22): none saved = under the 7th shown screen of the order as it is now
        // A screen added by an update joins the end of the favourites once, so it has a tab.
        int known=p.getInt("dashboard_known",DashboardPage.KNOWN_BEFORE_ECO);
        boolean added=DashboardPage.configureSaved(o,h,p.getInt("dashboard_fav",-1),known);
        if(known!=DashboardPage.KNOWN){
            android.content.SharedPreferences.Editor e=p.edit().putInt("dashboard_known",DashboardPage.KNOWN);
            if(added)e.putString("dashboard_order",DashboardPage.csv(DashboardPage.order())).putInt("dashboard_fav",DashboardPage.fav());
            e.apply();
        }
    }
    /** FloatService is running (it may have no window up: rear camera). */
    private static boolean floatService;
    private static boolean dashboardAttached(){VehicleDash d=current.get();return d!=null&&d.attached;}
    /**
     * The floating window started, at boot or when the dashboard left. Without a dashboard view (a floating-only drive) the
     * favourites' counting starts here: taxi meter, ECO, drive stats, as the dashboard would on its first start.
     * A dashboard view that is still attached already runs them for its pages.
     */
    public static void floatStart(android.content.Context c){
        floatService=true;
        if(dashboardAttached())return;
        android.content.SharedPreferences p=c.getSharedPreferences("pit_vehicle_ui",0);
        loadSpeedSource(p);loadSound(c,p);
        try{loadScreens(p);}catch(ClassCastException invalid){DashboardPage.configure(null,0,DashboardPage.FAV_DEFAULT);}
        int pages=DashboardPage.pinnedMask();
        syncBackground(c,pages,true);
        Gps.dashboard(c.getApplicationContext(),has(pages,DashboardPage.TAXI),false);
    }
    /** Every floating tick, window up or not: the meter keeps running while the dashboard is away. The stats follow the window's
     *  tick (floatTick) while it is up; without it and without a dashboard view they are fed here. */
    public static void floatBackground(){
        long now=SystemClock.elapsedRealtime();
        if(!dashboardAttached()){tickTaxi(now);if(!floatUp){feedStats(now);soundTick();}}
    }
    /** FloatService stopped: the GPS stays only for a dashboard view that still uses it. The counted values are kept. */
    public static void floatStop(android.content.Context c){
        floatService=false;
        if(!dashboardAttached()){
            if(taxi!=null)taxi.suspend(false);
            Gps.dashboard(c.getApplicationContext(),false,false);
        }
    }
    private VehicleDash(Activity a) { super(a); activity=a; artwork=new ArtworkLoader(a,this);
        android.content.SharedPreferences prefs=ui();
        loadTyreTemperature(prefs);loadSpeedSource(prefs);
        try{android.content.SharedPreferences p=prefs;
            Theme.select(p.getString("theme","n"));
            loadScreens(p);
            clock12=p.getBoolean("clock_12h",false);
            DashboardPage.clockCell(HeaderClock.cell(clock12));
            DashboardPage.shortcuts(p.getInt("bar_count",2),p.getInt("bar_single",DashboardPage.REAR),
                p.getInt("bar_first",DashboardPage.REAR),p.getInt("bar_second",DashboardPage.HOME));
            loadFloat(p);loadSound(a,p);
            modeColor=p.getBoolean("mode_color",false);modeScreen=p.getBoolean("mode_screen",false);
            naviOsd=p.getBoolean("navi_osd",true);naviTurn=p.getBoolean("navi_turn",true);naviMini=p.getBoolean("navi_mini",true);naviSafety=p.getBoolean("navi_safety",true);naviAlpha=Math.max(0,Math.min(SettingsPanel.NAVI_ALPHAS.length-1,p.getInt("navi_alpha",0)));
            for(int k=0;k<modeTargets.length;k++)modeTargets[k]=DriveModes.validTarget(p.getInt(modeKey(k),DriveModes.DEFAULT[k]));
        }
        catch(ClassCastException e){Theme.select("n");DashboardPage.configure(null,0,DashboardPage.FAV_DEFAULT);}
        Fonts.loadBold(a);
        try{
            int saved=prefs.getInt("dashboard_page",DashboardPage.OVERVIEW);
            setPage(DashboardPage.startup(saved),false);
            if(saved==DashboardPage.LEGACY_VFD){
                RetroCluster.style=DashboardPage.RETRO_VFD;
                prefs.edit().putInt("dashboard_page",page).putInt("retro_style",RetroCluster.style).apply();
            }
        }catch(ClassCastException ignored){setPage(DashboardPage.startup(DashboardPage.OVERVIEW),false);}
        setVisibility(GONE); }
    // ---- 네온 드라이브 (apps/neondrive) as a page: its own view over the dashboard, back button returns ----
    private com.veloster.neondrive.NeonDrivePage neon;
    private int neonBack=DashboardPage.OVERVIEW;
    private void showNeon(){
        if(!standalone)return;
        try{
            if(neon==null)neon=new com.veloster.neondrive.NeonDrivePage(activity,new Runnable(){public void run(){exitNeon();}},mediaState);   // the track already playing shows at once
            android.view.View v=neon.view();
            if(v.getParent()==null){FrameLayout parent=(FrameLayout)activity.findViewById(android.R.id.content);parent.addView(v,new FrameLayout.LayoutParams(-1,-1));}
            v.bringToFront();neon.start();
        }catch(RuntimeException e){com.veloster.diagnostics.ErrorLog.record("neon_page",e);android.util.Log.e("VehicleDash","Neon Drive page unavailable",e);}
    }
    private void hideNeon(){
        if(neon==null)return;
        neon.stop();android.view.View v=neon.view();
        if(v.getParent()!=null)((ViewGroup)v.getParent()).removeView(v);
        neon=null;   // its baked scenery and sprites (several MB) go with it; the next visit builds the page again
    }
    private void exitNeon(){hideNeon();leaveFullScreen(neonBack);}
    private void leaveFullScreen(int back){
        setPage(back!=page&&DashboardPage.pinned(back)?back:DashboardPage.PICKER,true);
        invalidate();
    }
    // ---- 내 차 (com.veloster.car3d): the 3D car with lamps and steering, its own GL view over the dashboard ----
    private com.veloster.car3d.CarPage car;
    private int carBack=DashboardPage.OVERVIEW;
    private void showCar(){
        if(!standalone)return;
        try{
            if(car==null)car=new com.veloster.car3d.CarPage(activity,new Runnable(){public void run(){exitCar();}});
            android.view.View v=car.view();
            if(v.getParent()==null){FrameLayout parent=(FrameLayout)activity.findViewById(android.R.id.content);parent.addView(v,new FrameLayout.LayoutParams(-1,-1));}
            v.bringToFront();car.start();
        }catch(RuntimeException e){com.veloster.diagnostics.ErrorLog.record("car3d_page",e);android.util.Log.e("VehicleDash","3D car page unavailable",e);}
    }
    private void hideCar(){
        if(car==null)return;
        car.stop();android.view.View v=car.view();
        if(v.getParent()!=null)((ViewGroup)v.getParent()).removeView(v);   // detached: its GL thread ends and the context with the mesh and textures goes
        car=null;   // and the mesh, lamp atlas and backdrop bitmaps (~10 MB) with the page; the next visit loads them again
    }
    private void exitCar(){hideCar();leaveFullScreen(carBack);}
    // ---- 레트로: turn signals from the same HSCAN stream as the rest of the dashboard ----
    private DriveFeed retroFeed;
    private com.veloster.neondrive.DriveSignals.Snapshot retroSnap;
    private void retroTurns(long now){
        if(!resumed||page!=DashboardPage.RETRO){
            if(retroFeed!=null)stopRetroFeed();
            renderer.setTurns(false,false);return;
        }
        if(retroFeed==null){
            retroFeed=new DriveFeed();
            retroSnap=new com.veloster.neondrive.DriveSignals.Snapshot();
        }
        retroFeed.start();
        com.veloster.neondrive.DriveSignals.Snapshot s=DriveFeed.signals().snapshot(now,retroSnap);
        boolean timer=now%750<400;
        renderer.setTurns(s.live&&(s.lampPhaseLive?s.leftLit:s.leftActive&&timer),
                          s.live&&(s.lampPhaseLive?s.rightLit:s.rightActive&&timer));
    }
    private void stopRetroFeed(){
        if(retroFeed!=null){retroFeed.stop();retroFeed=null;retroSnap=null;}
    }
    /** Leave Neon Drive or close settings, otherwise let the activity handle Back. */
    public static boolean back(Activity a){
        VehicleDash d=current.get();if(d==null||d.activity!=a)return false;
        if(d.phone!=null&&d.phone.closeSheet())return true;
        if(d.cellPicker.back()){d.touching=false;d.invalidate();return true;}
        if(d.settings){d.settingsBack();return true;}
        if(d.listOpen&&d.page!=DashboardPage.PICKER){d.closeList();return true;}
        if(d.page==DashboardPage.NEON&&d.neon!=null&&d.neon.view().getParent()!=null){d.exitNeon();return true;}
        if(d.page==DashboardPage.CAR3D&&d.car!=null&&d.car.view().getParent()!=null){d.exitCar();return true;}
        if(d.page==DashboardPage.RACER&&d.renderer.racer().back()){d.touching=false;d.invalidate();return true;}
        if(d.page==DashboardPage.ECO&&!d.listOpen&&d.renderer.eco().back()){d.touching=false;d.invalidate();return true;}
        if(d.renderer.dismissDragNotice()||d.renderer.dismissFormula()){d.touching=false;d.invalidate();return true;}
        return false;
    }
    private boolean uses(int id){return (activePages&(1<<id))!=0;}
    private static final int BOOST_PAGES=(1<<DashboardPage.RECORDS)|(1<<DashboardPage.RACE)|(1<<DashboardPage.F1)
            |(1<<DashboardPage.RETRO)|(1<<DashboardPage.WARP);
    private static final int SPECTRUM_PAGES=(1<<DashboardPage.CASSETTE)|(1<<DashboardPage.NAMP)|(1<<DashboardPage.CAR_AUDIO);
    private static boolean spectrumPage(int p){return p>=0&&(SPECTRUM_PAGES&(1<<p))!=0;}
    private static final int MEDIA_PAGES=(1<<DashboardPage.OVERVIEW)|(1<<DashboardPage.GAUGES)|(1<<DashboardPage.F1)
            |(1<<DashboardPage.RACE)|(1<<DashboardPage.NEON)|SPECTRUM_PAGES;

    /** Run on page and settings changes only. A one-off visit from the list lasts until exit. */
    private void syncPages(boolean showing){
        int next=DashboardPage.pinnedMask()|(showing&&page>=0?1<<page:0);
        int removed=activePages&~next;
        activePages=next;
        if(removed!=0){
            for(int i=0;i<configured.length;i++)if(!uses(i))configured[i]=false;
            if(!uses(DashboardPage.OVERVIEW))overviewLayout=null;
            if(!uses(DashboardPage.GAUGES)){gaugeLayout=null;gaugeEditor=null;}
            if(!uses(DashboardPage.GRAPHS)){graphLayout=null;graphEditor=null;}
            if(!uses(DashboardPage.NAMP))ampQueue=null;
            if((next&SPECTRUM_PAGES)==0){stopAmp();ampCapture=null;}
        }
        renderer.activePages(next);
        mediaState.recentEnabled(uses(DashboardPage.NAMP));
        syncBackground(activity,next,!showing&&page==DashboardPage.TAXI);
        renderer.setRecords(stats);
        if(!uses(DashboardPage.TAXI))taxiPressed=-1;
        if(attached)Gps.dashboard(activity.getApplicationContext(),uses(DashboardPage.TAXI),uses(DashboardPage.CIRCUIT));
        if(showing&&resumed)syncMedia();
        else if((next&MEDIA_PAGES)==0&&floatArt==null)stopMedia();
    }
    private static void stopMedia(){
        mediaReceiver.stop();
        mediaState.releaseTracks();
    }
    private void syncMedia(){
        if((activePages&MEDIA_PAGES)!=0||settings&&settingsState.cat==SettingsPanel.FLOAT){
            mediaReceiver.start(activity.getApplicationContext());
            mediaReceiver.cassetteVisible(spectrumPage(page));
        }else if(floatArt==null)stopMedia();
    }
    /** The pages' work that does not need the dashboard on screen: ECO and graph recording, drive stats and 기록실, the taxi meter.
     *  The dashboard passes its pages; the floating window started without it (boot) passes the favourites, so the
     *  favourites count from the app's start either way. */
    private static void syncBackground(android.content.Context c,int pages,boolean keepTaxi){
        DATA.recording(has(pages,DashboardPage.GRAPHS),has(pages,DashboardPage.APEX),has(pages,DashboardPage.GCIRCLE),has(pages,DashboardPage.ECO));
        learnGears=has(pages,DashboardPage.LAMBDA)||has(pages,DashboardPage.TACHO);
        trackBoost=(pages&BOOST_PAGES)!=0;
        if(!learnGears&&!trackBoost){
            stats=null;statsSpeedAt=Long.MIN_VALUE;
        }else{
            if(stats==null)stats=new DriveStats();
            stats.collect(has(pages,DashboardPage.RECORDS),has(pages,DashboardPage.RACE),has(pages,DashboardPage.F1));
        }
        if(has(pages,DashboardPage.RECORDS)||has(pages,DashboardPage.CIRCUIT))initRecords(c);
        if(has(pages,DashboardPage.TAXI)){
            if(taxi==null)taxi=new TaxiSession(c,hour());
        }else if(taxi!=null){
            // A manual exit from a one-off page ends it. Powering down with
            // that page open can resume it next time the driver selects Taxi.
            taxi.close(keepTaxi);
            taxi=null;
        }
    }
    private static boolean has(int pages,int id){return (pages&(1<<id))!=0;}
    private static void tickTaxi(long tick){
        if(taxi==null)return;
        Telemetry.Sample s=DATA.travelSpeed(tick);
        taxi.tick(tick,s.valid?s.value:Float.NaN,s.ageMs,hour());
    }
    private void loadTiles(int layout){
        android.content.SharedPreferences prefs=ui();
        int[] picks=Tiles.picked[layout];
        for(int i=0;i<picks.length;i++)try{picks[i]=prefs.getInt(Tiles.key(layout,i),-1);}
        catch(ClassCastException ignored){picks[i]=-1;}
    }
    private void configurePage(){
        if(configured[page])return;
        android.content.SharedPreferences prefs=ui();
        switch(page){
            case DashboardPage.OVERVIEW:
                overviewLayout=new OverviewLayout();
                for(int i=0;i<Telemetry.LABELS.length;i++)try{
                    overviewLayout.style(i,prefs.getInt("overview_style_"+i,overviewLayout.style(i)));
                }catch(IllegalArgumentException e){/* Retain default for an invalid saved style. */}
                catch(ClassCastException e){/* Retain default for incompatible preferences. */}
                break;
            case DashboardPage.GAUGES:
                gaugeLayout=new GaugeLayout();
                gaugeEditor=new GaugeEditor(activity,gaugeLayout,new Runnable(){public void run(){invalidate();}},cellPicker);
                break;
            case DashboardPage.GRAPHS:
                graphLayout=new GraphLayout();
                graphEditor=new GraphEditor(activity,graphLayout,new Runnable(){public void run(){invalidate();}},cellPicker);
                break;
            case DashboardPage.RETRO:
                renderer.setRetroAssets(activity.getAssets());
                try{RetroCluster.style=RetroCluster.validStyle(prefs.getInt("retro_style",0));}
                catch(ClassCastException ignored){RetroCluster.style=0;}
                break;
            case DashboardPage.RACE:
                loadTiles(Tiles.RACE);break;
            case DashboardPage.F1:
                loadTiles(Tiles.F1);
                try{renderer.formula().restore(prefs.getString("formula_skin","wheel"));}
                catch(ClassCastException ignored){renderer.formula().restore("wheel");}
                loadFormulaFields();
                break;
            case DashboardPage.CASSETTE:
                try{renderer.deck().restore(prefs.getInt("cassette_skin",0));}
                catch(ClassCastException ignored){renderer.deck().restore(0);}
                break;
            case DashboardPage.CAR_AUDIO:
                try{renderer.carAudio().restore(prefs.contains("car_audio_layout_v2")
                        ?prefs.getLong("car_audio_layout_v2",0)
                        :CarAudioCluster.legacyLayout(prefs.getInt("car_audio_layout",0)));}
                catch(ClassCastException ignored){renderer.carAudio().restore(0);}
                break;
            case DashboardPage.RACER:
                renderer.racer().bind(activity.getAssets(),prefs);
                break;
            case DashboardPage.DRAG:
                try{renderer.dragAudio(prefs.getBoolean("drag_audio",true));}
                catch(ClassCastException ignored){renderer.dragAudio(true);}
                break;
            case DashboardPage.APEX:
                try{renderer.tyreView(prefs.getInt("apex_tyre_view",0));}catch(ClassCastException ignored){}
                try{renderer.apexPanel(prefs.getInt("apex_panel",0));}catch(ClassCastException ignored){}
                break;
            case DashboardPage.ECO:
                try{renderer.eco().goal(prefs.getInt("eco_goal_tenths",0));}catch(ClassCastException ignored){}
                try{renderer.eco().price(prefs.getInt("eco_won_litre",EcoCluster.DEFAULT_PRICE));}catch(ClassCastException ignored){}
                break;
        }
        configured[page]=true;
    }
    private void syncTyreArt(){
        TpmsCar.dashboard(activity,page==DashboardPage.PERFORMANCE||page==DashboardPage.APEX||page==DashboardPage.RACE
                ||settings&&settingsState.cat==SettingsPanel.FLOAT);
    }
    private void preparePage(){
        if(page>=0)configurePage();
        if(page==DashboardPage.LAMBDA)Fonts.load(activity);
        syncTyreArt();
        TpmsCar.showSide(activity,page==DashboardPage.APEX);
        if(page==DashboardPage.F1)renderer.formula().load(activity);
        if(page==DashboardPage.DRAG)renderer.loadDrag(activity);
        if(page==DashboardPage.CASSETTE){renderer.loadDeck(activity);ShiftBeep.loadTransport(activity);}
        if(page==DashboardPage.CAR_AUDIO)renderer.carAudio().load(activity.getAssets());
        if(page==DashboardPage.TAXI)renderer.loadTaxi(activity,taxi.meter.region());
    }
    private void setPage(int value,boolean save){
        int before=page;
        page=value==DashboardPage.PICKER?value:DashboardPage.resolve(value);
        if(page==DashboardPage.PICKER)listOpen=!settings;
        else if(before==DashboardPage.PICKER)listOpen=false;
        FloatPanel.screen=page;
        if(page==before&&page==DashboardPage.RACER&&save&&!settings&&!renderer.racer().full())renderer.racer().enter();
        if(page!=before){
            if(spectrumPage(before))stopAmp();
            if(before==DashboardPage.RETRO)stopRetroFeed();
            cancelTapeFrame();
            if(page==DashboardPage.NEON||page==DashboardPage.CAR3D){
                // These pages cover this view, so no onDraw may follow the switch.
                artwork.request(null);
                renderer.setArtwork(null);
            }
            cellPicker.dismiss();removeCallbacks(tileHold);removeCallbacks(editHold);touching=false;
            renderer.trim(page);
        }
        syncPages(true);
        preparePage();
        if(page!=before){
            if(page>=0&&resumed&&getVisibility()==VISIBLE&&!settings){
                introStart=0;
                if(page==DashboardPage.CAR3D)renderer.cancelEntry();
                else renderer.enter(page);
            }else renderer.cancelEntry();
            invalidate();
        }   // the screen left behind lets go of its bitmaps and shapes
        if(page==DashboardPage.NEON){if(before!=DashboardPage.NEON)neonBack=before;if(resumed||standalone&&getVisibility()==VISIBLE)showNeon();}
        else hideNeon();
        if(page==DashboardPage.CAR3D){if(before!=DashboardPage.CAR3D)carBack=before;if(resumed||standalone&&getVisibility()==VISIBLE)showCar();}
        else hideCar();
        cluster=page==DashboardPage.F1;gauges=page==DashboardPage.GAUGES;graphs=page==DashboardPage.GRAPHS;performance=page==DashboardPage.PERFORMANCE;taxiPage=page==DashboardPage.TAXI;records=page==DashboardPage.RECORDS;
        DashboardPage.setCurrent(page);   // a screen that is no favourite rides at the end of the strip
        tabScroll=DashboardPage.reveal(page,tabScroll);   // keep the selected tab in view
        if(save&&DashboardPage.pinned(page))ui().edit().putInt("dashboard_page",page).apply();
    }
    public static void attach(Activity a) {
        try {
            FrameLayout parent=(FrameLayout)a.findViewById(android.R.id.content);
            VehicleDash old=current.get();
            if(old!=null && old.activity==a) return;
            final VehicleDash dash=new VehicleDash(a);
            parent.addView(dash,new FrameLayout.LayoutParams(-1,-1));
            Button button=new Button(a); dash.entry=button; button.setText(UiText.t("N 계기판"));
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,48,Gravity.BOTTOM|Gravity.CENTER_HORIZONTAL);
            parent.addView(button,lp);
            button.setOnClickListener(new OnClickListener() { public void onClick(View v) {
                if(!dash.blocked) dash.showDashboard();
            }});
            current=new WeakReference<VehicleDash>(dash);
            android.util.Log.i("VehicleDash","attached N/PIT vehicle panel");
        } catch(RuntimeException e) { android.util.Log.e("VehicleDash","attach failed",e); }
    }
    private static boolean coursesLoaded;
    /** 내 코스: keep a parsed copy only while a circuit viewer is using it. */
    public static synchronized void loadCourses(android.content.Context c){
        if(coursesLoaded)return;
        coursesLoaded=true;
        final android.content.SharedPreferences p=c.getApplicationContext().getSharedPreferences("pit_vehicle_ui",0);
        try{Circuits.setCustom(p.getString("custom_courses",""));}catch(ClassCastException ignored){}
        CircuitSession.saver=new CircuitSession.Courses(){public void save(String text){p.edit().putString("custom_courses",text).apply();}};
        CircuitSession.LIVE.coursesChanged();
    }
    static synchronized void releaseCourses(){
        if(!coursesLoaded)return;
        CircuitSession.saver=null;
        Circuits.setCustom(null);
        CircuitSession.LIVE.coursesChanged();
        coursesLoaded=false;
    }
    /** Independent APK entry: no OEM view or disappearing entry button is involved. */
    public static void attachStandalone(Activity a){
        FrameLayout parent=(FrameLayout)a.findViewById(android.R.id.content);
        DATA.rearPreview(false);
        VehicleDash dash=new VehicleDash(a);dash.standalone=true;dash.blocked=false;
        a.getWindow().setBackgroundDrawable(null);   // the dashboard and its pages cover the window: no full-screen fill under them each frame
        current=new WeakReference<VehicleDash>(dash);
        parent.addView(dash,new FrameLayout.LayoutParams(-1,-1));dash.setVisibility(VISIBLE);
        dash.phone=new PhoneLink(a,dash);dash.renderer.phone=dash.phone;
        dash.introStart=dash.page==DashboardPage.RACER?0:SystemClock.elapsedRealtime();   // the welcome sweep on each start of the dashboard
    }
    /** After the activity is ready, finish the backup question before offering the phone/OTA guide. */
    public static void offerStartup(Activity a){
        VehicleDash d=current.get();if(d!=null&&d.activity==a)d.backupOffer();
    }
    /** An explicit tap on a floating shortcut returns directly to the live page, including after Activity recreation. */
    public static void returnFromShortcut(Activity a){
        VehicleDash d=current.get();if(d==null||d.activity!=a)return;
        d.introStart=0;d.renderer.cancelEntry();closeSettings(a);d.invalidate();
    }
    /** The car view is recreated after a pause. Ignore any queued swap from the previous view. */
    public static void carFrameReady(View view){
        VehicleDash d=current.get();
        if(d!=null&&d.resumed&&d.page==DashboardPage.CAR3D&&d.car!=null&&d.car.view()==view)
            d.renderer.enter(DashboardPage.CAR3D);
    }
    /** The full-screen pages own a separate surface. Only their foreground draws the entry lights. */
    public static boolean drawFullEntry(Canvas c,int target,int width,int height,long now){
        VehicleDash d=current.get();
        return d!=null&&d.resumed&&d.page==target&&d.renderer.fullEntry(c,target,width,height,now);
    }
    public static void rearIndicator(Activity a,boolean on){
        VehicleDash d=current.get();
        if(d!=null&&d.activity==a){DATA.rearPreview(on);d.renderer.rearOpen=on;d.invalidate();}
    }
    public static boolean rearCovered(){
        VehicleDash d=current.get();
        return d==null||!d.resumed||d.blocked||settingsOpen()||d.page==DashboardPage.NEON
            ||d.page==DashboardPage.CAR3D||dfFull()||d.getVisibility()!=VISIBLE;
    }
    /** 설정 is open (the turn card steps aside). */
    public static boolean settingsOpen(){VehicleDash d=current.get();return d!=null&&(d.settings||d.listOpen||d.renderer.racerPicking()||d.cellPicker.active()||d.phone!=null&&d.phone.showing());}
    /** The page on screen (-1 none), for overlays that take its look (navigation OSD, OsdSkin). */
    /** In the overview bar layout the RPM digits sit above the scale. */
    public static boolean overviewRpmBar(){
        VehicleDash d=current.get();
        return d!=null&&d.getVisibility()==VISIBLE&&d.page==DashboardPage.OVERVIEW
                &&!d.settings&&!d.listOpen&&d.overviewLayout!=null&&d.overviewLayout.style(0)==1;
    }
    public static boolean dfFull(){
        VehicleDash d=current.get();
        return d!=null&&!d.standaloneStopped&&d.page==DashboardPage.RACER&&d.renderer.racer().full();
    }
    public static void dfGuideInsets(int above,int below){
        VehicleDash d=current.get();
        if(d!=null&&!d.standaloneStopped&&d.page==DashboardPage.RACER&&(d.renderer.racer().guideAbove!=above||d.renderer.racer().guideBelow!=below)){
            d.renderer.racer().guideAbove=above;
            d.renderer.racer().guideBelow=below;
            d.invalidate();
        }
    }
    public static int shownPage(){VehicleDash d=current.get();return d==null||d.getVisibility()!=VISIBLE?-1:d.page;}
    public static void resumeStandalone(Activity a){
        VehicleDash d=current.get();if(d==null||d.activity!=a)return;
        if(d.standaloneStopped&&!DashboardPage.pinned(d.page)){
            d.setPage(DashboardPage.startup(d.page),false);
        }else d.preparePage();
        d.standaloneStopped=false;
        if(taxi!=null)taxi.wake(SystemClock.elapsedRealtime(),hour());
        if(d.settings&&d.settingsState.cat==SettingsPanel.FONT)d.fontFirstScan();
        if(d.page==DashboardPage.RACER)d.renderer.racer().enter();
        if(d.phone!=null)d.phone.resume();
        d.resumed=true;d.artwork.open();d.syncMedia();
        d.policy(false,"standalone-resume");d.setVisibility(VISIBLE);
        if(d.page==DashboardPage.NEON)d.showNeon();
        if(d.page==DashboardPage.CAR3D)d.showCar();
    }
    public static void pauseStandalone(Activity a){
        VehicleDash d=current.get();if(d==null||d.activity!=a)return;
        if(taxi!=null)taxi.suspend(false);
        d.stopAmp();mediaReceiver.cassetteVisible(false);   // the floating music window may keep the subscription
        if(d.phone!=null)d.phone.pause();
        pausedAt=SystemClock.elapsedRealtime();
        if(soundOn&&floatSound&&FloatPanel.shape!=FloatPanel.OFF){
            // A failed overlay start must not leave the stream running after the view detaches.
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable(){
                public void run(){if(!floatUp)soundTick();}
            },SoundYield.FLOAT_HANDOVER_MS);
        }
        d.resumed=false;soundTick();d.cancelTapeFrame();d.touching=false;d.removeCallbacks(d.editHold);d.removeCallbacks(d.stripHold);backupSave(a);d.stopRetroFeed();
        // The outgoing window can still draw, and singleTop can resume without a stop.
        // Pause work now and keep all visible layers together through the transition.
        d.renderer.pauseDrag();
        if(d.neon!=null)d.neon.stop();
        if(d.car!=null)d.car.stop();
        d.cellPicker.dismiss();
        if(!FloatPanel.musicShown()||FloatPanel.shape==FloatPanel.OFF)mediaReceiver.stop();
    }
    public static void stopStandalone(Activity a){
        VehicleDash d=current.get();
        if(d!=null&&d.activity==a&&!d.resumed){
            d.standaloneStopped=true;
            d.hideNeon();
            d.hideCar();
            d.releaseFontPreview();
            TpmsCar.showSide(a,false);TpmsCar.dashboard(a,false);
            d.renderer.trim(-1);
            d.syncPages(false);
            d.artwork.close();
        }
    }
    private void showDashboard(){
        if(getVisibility()!=VISIBLE)setPage(DashboardPage.startup(page),false);
        setVisibility(VISIBLE);if(entry!=null)entry.setVisibility(GONE);bringToFront();
    }
    private void close() { stopAmp();cancelTapeFrame();renderer.cancelEntry();renderer.dismissDragNotice();renderer.dismissFormula();listOpen=false;stopRetroFeed();entryRequestUntil=0;removeCallbacks(editHold);touching=false;cellPicker.dismiss();setVisibility(GONE);
        renderer.trim(-1);syncPages(false);
        TpmsCar.dashboard(activity,false);TpmsCar.showSide(activity,false);
        if(entry!=null)entry.setVisibility(blocked?GONE:VISIBLE);
    }
    public static void consumeEntryIntent(Activity a){entryIntent(a,a.getIntent());}
    /** Explicit opt-in only; consume once and require a live unrestricted OEM response. */
    public static void entryIntent(Activity a,android.content.Intent intent){
        if(intent==null)return;
        final String key="com.veloster.vehicle.OPEN_DASHBOARD";
        try{
            if(!intent.getBooleanExtra(key,false))return;
            intent.removeExtra(key);
            VehicleDash d=current.get();
            if(d==null||d.activity!=a)return;
            d.entryRequestUntil=SystemClock.elapsedRealtime()+3000;
            d.tryRequestedEntry();
        }catch(RuntimeException e){android.util.Log.e("VehicleDash","invalid dashboard entry request",e);}
    }
    private void tryRequestedEntry(){
        if(entryRequestUntil==0||!resumed)return;
        int state=RegulationState.read(activity);
        if(state==1){entryRequestUntil=0;policy(true,"entry-service");Toast.makeText(activity,UiText.t("현재 차량 표시 제한으로 N 계기판을 열 수 없습니다."),Toast.LENGTH_SHORT).show();return;}
        if(SystemClock.elapsedRealtime()>=entryRequestUntil){entryRequestUntil=0;Toast.makeText(activity,UiText.t("차량 표시 상태를 확인하지 못했습니다. N 계기판 버튼으로 다시 열어주세요."),Toast.LENGTH_SHORT).show();return;}
        if(state==0){entryRequestUntil=0;policy(false,"entry-service");showDashboard();}
    }
    public static void hide(Activity a) {
        VehicleDash d=current.get(); if(d!=null && d.activity==a) d.close();
    }
    public static void resume(Activity a,boolean cachedRestriction){
        attach(a);VehicleDash d=current.get();
        if(d!=null&&d.activity==a){d.resumed=true;d.lastPolicyCheck=SystemClock.elapsedRealtime();regulation(a,cachedRestriction);d.tryRequestedEntry();android.util.Log.i("VehicleDash","entry resume cachedRestriction="+cachedRestriction);}
    }
    public static void pause(Activity a){VehicleDash d=current.get();if(d!=null&&d.activity==a){d.resumed=false;d.close();}}
    private void policy(boolean restricted,String source){
        // The independent instrument display is not gated by the OEM parking-brake UI policy.
        if(standalone){blocked=false;setVisibility(VISIBLE);invalidate();return;}
        if(blocked!=restricted)android.util.Log.i("VehicleDash","OEM regulation="+restricted+" source="+source);
        blocked=restricted;
        if(blocked)close();
        else if(entry!=null){entry.setVisibility(getVisibility()==VISIBLE?GONE:VISIBLE);if(getVisibility()!=VISIBLE)entry.bringToFront();}
    }
    public static void regulation(final Activity a,final boolean blocked) {
        a.runOnUiThread(new Runnable(){public void run(){VehicleDash d=current.get();if(d==null||d.activity!=a||d.standalone)return;
            int status=RegulationState.read(a);d.policy(status<0?blocked:status==1,status<0?"cached":"service");
        }});
    }
    public static void regulation(boolean blocked){
        VehicleDash d=current.get();if(d!=null)regulation(d.activity,blocked);
    }
    public static void resetSamples(){DATA.restartSamples();DriveFeed.signals().clear();}
    /** Only actual BCM transitions drive the animation. A subscription reset is not ignition off. */
    public static void ignition(final boolean on){
        resetSamples();
        // The BCM listener may be off the UI thread, including floating-only drives.
        final TaxiSession session=taxi;
        if(session!=null)new android.os.Handler(android.os.Looper.getMainLooper()).post(new Runnable(){
            public void run(){
                if(taxi!=session)return;
                if(on)session.wake(SystemClock.elapsedRealtime(),hour());
                else session.suspend(false);
            }
        });
        final VehicleDash d=current.get();
        if(d!=null)d.post(new Runnable(){public void run(){
            if(d==current.get()&&d.resumed&&d.page==DashboardPage.RACER){
                d.renderer.racer().ignition(on);d.invalidate();
            }
        }});
    }
    public static void rpm(byte[] data) { DATA.rpm(data,SystemClock.elapsedRealtime()); }
    public static void beginComputed(float rpm,float tqi,float acor,float standard,float boost,float ambient) { DATA.beginComputed(rpm,tqi,acor,standard,boost,ambient); }
    public static void computed(float power,float torque,float boostKpa) { DATA.computed(power,torque,boostKpa); }
    public static void calculateObserved(){DATA.calculateObserved(SystemClock.elapsedRealtime());}
    public static void temperatures(byte[] data) { DATA.temperatures(data,SystemClock.elapsedRealtime()); }
    public static void gforce(byte[] data) {
        long now=SystemClock.elapsedRealtime();
        float lateral=DATA.gforce(data,now);
        if(!Gps.circuitActive())return;
        long t=System.nanoTime()/1000000L; // same clock as GpsFix
        CircuitSession.LIVE.lateral(lateral,t);
        // the lap trace (CircuitSession: at most 10 a second, only while timing)
        if(CircuitSession.LIVE.wantsChannels(t))CircuitSession.LIVE.channels(t,fresh(7,now),fresh(9,now),fresh(10,now),lateral);
    }
    private static float fresh(int signal,long now){Telemetry.Sample s=DATA.sample(signal,now);return s.valid&&s.ageMs<1000?s.value:Float.NaN;}
    /** My Car: longitudinal and lateral g, km/h and steering angle. Missing values are NaN. */
    public static void carReadings(float[] out,long now){ DATA.carReadings(out,now); }
    public static void wheels(byte[] data) { DATA.wheels(data,SystemClock.elapsedRealtime()); }
    public static void rearView(int data) { DATA.rearView(data);DriveFeed.signals().rearView(data); }
    public static void units(byte[] data) { DATA.units(data,SystemClock.elapsedRealtime()); }
    public static void speed(int data) { DATA.speed(data,SystemClock.elapsedRealtime()); }
    public static void additional(byte[] data) {
        long now=SystemClock.elapsedRealtime();
        DATA.additional(data,now);
        DriveFeed.signals().gearInfo(data,now);
    }
    /** The N-mode service's drive mode (DriveMode.mCurrentDrviceMode; 15 = invalid). The stock app does not gate on mIsValid,
     *  so neither does this; it is logged with each change for the in-car check. */
    public static void driveMode(byte isValid,byte mode){
        int v=mode&255;if(v!=lastOemMode){lastOemMode=v;android.util.Log.i("VehicleDash","drive mode oem="+v+" valid="+isValid);}
        DATA.driveMode(v,SystemClock.elapsedRealtime());
    }
    private static volatile int lastOemMode=-1;
    public static void hscanJsn(int cid,int funcLow,byte[] data){hscanJsn(cid,funcLow,data,SystemClock.elapsedRealtime());}
    public static void hscanJsn(int cid,int funcLow,byte[] data,long receivedAt){
        DATA.hscanJsn(cid,funcLow,data,receivedAt);
        if(cid==0xc7)DriveFeed.record(funcLow,data,receivedAt);
    }
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        attached=true;
        Gps.dashboard(activity.getApplicationContext(),uses(DashboardPage.TAXI),uses(DashboardPage.CIRCUIT));
        artwork.open();
        if(resumed)syncMedia();
        if(settings)prepareSettings();
        post(this);
    }
    protected void onDetachedFromWindow() {
        releaseFontPreview();
        watchPatch(false);
        stopAmp();cancelTapeFrame();stopRetroFeed();attached=false;
        if(current.get()==this){
            renderer.trim(-1);
            syncPages(false);
            TpmsCar.dashboard(activity,false);
            TpmsCar.showSide(activity,false);
            // The activity finished (Home) with the floating window up: the meter keeps counting there and keeps its GPS area.
            Gps.dashboard(activity.getApplicationContext(),floatService&&uses(DashboardPage.TAXI),false);
        }
        removeCallbacks(this);removeCallbacks(editHold);removeCallbacks(stripHold);removeCallbacks(tileHold);removeCallbacks(clockHold);
        touching=false;cellPicker.dismiss();
        if(floatArt==null)mediaReceiver.stop();
        artwork.close();super.onDetachedFromWindow();
    }
    public void run() {
        long delay=100;
        long tick=SystemClock.elapsedRealtime();
        if(ampActive&&(!resumed||!isShown()||getWindowVisibility()!=VISIBLE||settings||listOpen||blocked))stopAmp();
        if(resumed&&!standalone&&tick-lastPolicyCheck>=1000){lastPolicyCheck=tick;int status=RegulationState.read(activity);if(status>=0)policy(status==1,"service");}
        tryRequestedEntry();
        if(taxi!=null&&(resumed||DashboardPage.pinned(DashboardPage.TAXI)))tickTaxi(tick);
        // An Activity can stay attached and VISIBLE after onPause. The floating service
        // already owns the stats and sound tick while its panel is on screen.
        if(resumed||!floatUp){
            feedStats(tick);
            soundTick();
        }
        if(resumed)modeTick(tick);
        boolean covered=page==DashboardPage.NEON&&neon!=null||page==DashboardPage.CAR3D&&car!=null;   // their own full-screen views draw
        if(resumed&&getVisibility()==VISIBLE&&!covered) {
            if(!tapePending)invalidate();
            long now=SystemClock.elapsedRealtime();
            if(graphs)delay=250;
            else if((page==DashboardPage.OVERVIEW||page==DashboardPage.GAUGES)&&!settings&&mediaState.notice(now))delay=16;
            else if(page==DashboardPage.RACE||page==DashboardPage.LAMBDA||page==DashboardPage.TACHO||PitRenderer.animated(page))delay=50;   // shift lights blink, needles glide
            if(introStart>0&&now-introStart<INTRO_MS)delay=16;
            if(now-lastDiagnostic>=5000) { lastDiagnostic=now;android.util.Log.i("VehicleDash",DATA.diagnostics(now)); }
        }
        postDelayed(this,delay);
    }
    // Animate the reels independently of the 50 ms vehicle/sound tick. On a 60 Hz panel
    // request every other vsync. Never queue a backlog when the UI thread falls behind.
    private boolean tapePending;
    private final Runnable tapeFrame=new Runnable(){public void run(){
        tapePending=false;
        if(resumed&&page==DashboardPage.CASSETTE)invalidate();
    }};
    private void cancelTapeFrame(){
        if(tapePending){removeCallbacks(tapeFrame);tapePending=false;}
    }
    protected void onDraw(Canvas c) {
        if(standaloneStopped)return;   // queued invalidations must not rebuild hidden caches
        long now=SystemClock.elapsedRealtime();
        renderer.setPage(page);
        boolean previewMusic=settings&&settingsState.cat==SettingsPanel.FLOAT;
        boolean announcement=(page==DashboardPage.OVERVIEW||gauges)&&mediaState.notice(now);
        boolean needsCover=cluster||page==DashboardPage.CASSETTE||renderer.raceMusicShown()||previewMusic||announcement;
        // Retro Audio and Car Audio use track metadata and the spectrum without loading cover art.
        boolean spectrum=spectrumPage(page);
        MediaState.Snapshot track=needsCover||spectrum?mediaState.snapshot(now):null;
        if(!standalone||resumed)artwork.request(needsCover?track:null);
        renderer.setRecords(stats);renderer.setSettingsOpen(settings);
        renderer.setPerformancePage(performance);
        renderer.setTabScroll(tabScroll);renderer.setClock12(clock12);renderer.setListOpen(listOpen);
        if(taxiPage&&taxi!=null)renderer.setTaxi(taxi.meter,taxiSpeed(now),hour(),taxi.receipt,taxiPressed);
        else renderer.setTaxi(null,Float.NaN,0,false,-1);
        boolean coverLoading=page==DashboardPage.CASSETTE&&artwork.loading();
        renderer.setArtwork(artwork.bitmap(),coverLoading);
        renderer.setGaugeLayout(gauges?gaugeLayout:null);
        renderer.setGraphLayout(graphs?graphLayout:null);
        renderer.setOverviewLayout(overviewLayout);
        retroTurns(now);
        float intro=introStart>0?(now-introStart)/(float)INTRO_MS:1;
        if(intro<StartupBadge.REVEAL&&!settings&&!listOpen&&!cellPicker.active()&&page!=DashboardPage.DRAG){
            renderer.advanceReadings(DATA,now);
            renderer.drawIntro(c,getWidth(),getHeight(),intro);
            return;
        }
        if(spectrum&&resumed&&isShown()
                &&getWindowVisibility()==VISIBLE&&!settings&&!listOpen&&!blocked){
            if(ampCapture==null)ampCapture=new AmpCapture(audioFrame);
            ampActive=true;
            if(page==DashboardPage.CASSETTE)bluetoothAlbum.update(activity.getApplicationContext(),mediaState,track);
            else bluetoothAlbum.clear();
            if(page==DashboardPage.NAMP){
                if(ampQueue==null){ampQueue=new AmpLibrary();restoreAmp();}
                NAmpCluster amp=renderer.amp();
                boolean editing=amp.toneVisible()||amp.skin==RetroAudioFace.JET;
                if(editing&&ampEq==null)ampEq=new AmpEq(new HubEqPort(activity));
                if(ampEq!=null)ampEq.show(editing);
                amp.tone=ampEq;
                mediaReceiver.ampVisible(true);
                renderer.amp().preview=mediaReceiver.preview(track.source,now);
                renderer.amp().setQueue(ampQueue.update(activity.getApplicationContext(),track,now));
            }else if(ampEq!=null)ampEq.show(false);
            if(page==DashboardPage.CAR_AUDIO||page==DashboardPage.NAMP){
                if(avVolume==null)avVolume=new VehicleVolume(new MicomVolume(),audioFrame);
                avVolume.show(true);
                VehicleVolume.Reading level=avVolume.reading();
                if(page==DashboardPage.NAMP)renderer.amp().volume(level);
                else renderer.carAudio().volume(level==null?-1:level.value,level!=null&&level.muted);
            }
        }else stopAmp();
        renderer.draw(c,getWidth(),getHeight(),cluster,DATA,now,shiftTarget,media,track);
        if(page==DashboardPage.CASSETTE){
            int cue=renderer.deck().takeTransportCue();
            if(cue!=0&&resumed&&isShown()&&getWindowVisibility()==VISIBLE&&!settings&&!listOpen&&!blocked
                    &&intro>=1&&fxVol>0&&beep!=null&&CassetteCluster.clickSound)
                beep.playCassette(mix(),cue,fxVol/100f);
        }
        if(ampActive){
            if(page==DashboardPage.CASSETTE)renderer.deck().spectrum=ampCapture.select(renderer.deck().session(),AmpSpectrum.Mode.CASSETTE);
            else if(page==DashboardPage.CAR_AUDIO){
                CarAudioCluster audio=renderer.carAudio();
                audio.spectrum=ampCapture.select(audio.session(),AmpSpectrum.Mode.CAR_AUDIO);
            }else renderer.amp().spectrum=ampCapture.select(renderer.amp().session());
        }
        if(page==DashboardPage.DRAG){
            int cue=renderer.dragCue(now);
            if(cue!=0){
                boolean audible=resumed&&getVisibility()==VISIBLE&&!settings&&!listOpen&&!blocked&&
                        (introStart==0||now-introStart>=INTRO_MS)&&fxVol>0&&beep!=null;
                if(!audible||beep.playDrag(mix(),cue,fxVol/100f))renderer.clearDragCue();
            }
        }
        // Motion uses display frames without increasing the data/sound polling rate.
        if(resumed&&!listOpen&&!settings){
            if(intro>=1&&renderer.tapeNeedsFrame()){
                if(!tapePending){
                    tapePending=true;
                    postOnAnimationDelayed(tapeFrame,Math.max(0,24-(SystemClock.elapsedRealtime()-now)));
                }
            }else if(renderer.inMotion(now))postInvalidateDelayed(30);
        }
        if(intro<1)renderer.drawIntro(c,getWidth(),getHeight(),intro);
        if(settings){
            settingsState.clock12=clock12;settingsState.page=page;if(settingsState.cat==SettingsPanel.DRIVE)syncModeState();
            if(settingsState.cat==SettingsPanel.SPEED)syncSpeedState();
            if(settingsState.cat==SettingsPanel.LANGUAGE)settingsState.language=LanguageSettings.selection(activity);
            int saved=c.save();c.scale(getWidth()/800f,getHeight()/480f);
            // The overlay service is stopped while settings are visible. Preview the current
            // track here rather than the previous session's (possibly released) album art.
            if(previewMusic)FloatPanel.music(track,artwork.bitmap());
            try{settingsPanel.draw(c,settingsState,now);}
            finally{if(previewMusic)FloatPanel.music(null,null);}
            c.restoreToCount(saved);
        }
        if(cellPicker.active()){
            int saved=c.save();
            c.scale(getWidth()/800f,getHeight()/480f);
            int color=cluster&&!settings?renderer.formula().skin().accent():Theme.current().accent;
            cellPicker.draw(c,color,renderer.currentSamples(),stats,now);
            c.restoreToCount(saved);
        }
    }
    private static long hourSecond=-1;private static int hourNow;
    /** The wall-clock hour for the taxi tariff, read once a second: a Calendar is costly to build every tick and frame. */
    static int hour(){
        long second=System.currentTimeMillis()/1000;
        if(second!=hourSecond){hourSecond=second;hourNow=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);}
        return hourNow;
    }
    /**
     * Speed for the taxi meter, km/h: the mean of the two rear wheel speeds (WHL_SPD11, about every 40 ms and
     * 0.03 km/h steps) in the existing mode. Explicit speed-source choices apply here too.
     * Missing rear input falls back to the OEM speed. NaN pauses the meter.
     */
    private static float taxiSpeed(long now){
        Telemetry.Sample s=DATA.travelSpeed(now);return s.valid?s.value:Float.NaN;
    }
    private void requestMedia(final int command){
        if(blocked||!mediaPending.compareAndSet(false,true))return;
        final MediaState.Snapshot displayed=mediaState.snapshot(SystemClock.elapsedRealtime());
        final int displayedMode=MediaState.modeForSource(displayed.source);
        new Thread(new Runnable(){public void run(){
            String error=null;
            try{if(!(command==0?MediaControl.toggle(activity,displayedMode,displayed.playState):MediaControl.step(activity,command>0,displayedMode)))error=UiText.t("현재 재생 소스에서 음악을 제어할 수 없습니다");}
            catch(Exception e){android.util.Log.e("VehicleDash","Media control unavailable",e);error=UiText.t("음악 제어 요청을 보낼 수 없습니다");}
            final String message=error;
            activity.runOnUiThread(new Runnable(){public void run(){
                mediaPending.set(false);
                if(message!=null&&!activity.isFinishing())Toast.makeText(activity,message,Toast.LENGTH_SHORT).show();
            }});
        }},"NMode-track-control").start();
    }
    private boolean deckRelease(float x,float y,boolean tap,boolean held){
        boolean cassette=page==DashboardPage.CASSETTE;
        boolean armed=(cassette?cassetteGesture:carAudioGesture)&&ampActive&&!blocked;
        cassetteGesture=carAudioGesture=false;
        if(y<52){
            // Only a tap on the already active tab cycles decks. Other header actions stay with the strip.
            if(!armed||!tap||DashboardPage.tap(downX,downY,x,y,tabScroll)!=page)return false;
        }else if(!armed||downY<52)return true;
        if(cassette)cassetteRelease(x,y,tap);
        else carAudioRelease(x,y,tap,held);
        return true;
    }
    private void cassetteRelease(float x,float y,boolean tap){
        CassetteCluster deck=renderer.deck();
        int previous=deck.skin();
        if(y<52)deck.nextSkin();
        else if(tap){
            if(!renderer.screenTap(page,x,y,downX,downY))return;
        }else if(!deck.swipe(x-downX,y-downY))return;
        if(deck.skin()!=previous){
            ui().edit().putInt("cassette_skin",deck.skin()).apply();
        }else{
            int cue=CassetteCluster.cue;CassetteCluster.cue=0;
            if(cue!=0&&resumed&&beep!=null&&CassetteCluster.clickSound)beep.playCassette(mix(),cue,fxVol/100f);
            int kc=CassetteCluster.consumeKeyCmd();
            if(kc==-1||kc==1)requestMedia(kc);else if(kc!=0)requestMedia(0);
        }
        invalidate();
    }
    private void carAudioRelease(float x,float y,boolean tap,boolean held){
        CarAudioCluster audio=renderer.carAudio();
        long previous=audio.layout();
        if(y<52)audio.nextSkin();
        else if(tap){
            if(!(held&&audio.illuminationHold(downX,downY))&&!renderer.screenTap(page,x,y,downX,downY))return;
            int command=audio.consume();
            if(command!=NAmpCluster.NONE)requestMedia(command);
        }else if(!audio.swipe(x-downX,y-downY))return;
        if(previous!=audio.layout())ui().edit().putLong("car_audio_layout_v2",audio.layout()).apply();
        invalidate();
    }
    private boolean overviewCovered(float y){return y>=347&&mediaState.snapshot(SystemClock.elapsedRealtime()).notice;}
    public boolean onTouchEvent(MotionEvent event) {
        float x=event.getX()*800/getWidth(), y=event.getY()*480/getHeight();
        if(settings&&settingsState.floatFull){previewTouch(event.getActionMasked(),x,y);return true;}
        if(ampActive&&page==DashboardPage.NAMP&&!settings&&!listOpen&&!blocked){
            NAmpCluster amp=renderer.amp();
            int action=event.getActionMasked();
            boolean up=action==MotionEvent.ACTION_UP;
            if(action==MotionEvent.ACTION_DOWN){
                adjustingAmp=amp.beginGesture(x,y);
                if(adjustingAmp){downX=x;downY=y;touching=false;}
                if(amp.adjustingVolume()){
                    volumeRoute=avVolume.reading();volumeMoved=false;
                }
            }else if(action==MotionEvent.ACTION_CANCEL||action==MotionEvent.ACTION_POINTER_DOWN){
                amp.cancelSwipe();
                if(adjustingAmp&&amp.adjustingVolume()){avVolume.endSlide();volumeRoute=null;}
                adjustingAmp=touching=false;
                return true;
            }else if(up||action==MotionEvent.ACTION_MOVE){
                if(amp.swipe(x-downX,y-downY,up)){
                    touching=false;
                    if(up){adjustingAmp=false;saveAmp();}
                    invalidate();
                    return true;
                }
            }
            if(adjustingAmp){
                if(amp.adjustingVolume()){
                    if(up){
                        avVolume.endSlide();
                        if(!volumeMoved&&Math.abs(x-downX)<16&&Math.abs(y-downY)<16)
                            avVolume.step(volumeRoute,amp.volumeTap(x,y));
                        volumeRoute=null;
                    }else if(action==MotionEvent.ACTION_MOVE&&
                            (volumeMoved||Math.abs(amp.skin==RetroAudioFace.JET?y-downY:x-downX)>=4)){
                        volumeMoved=true;
                        avVolume.slide(volumeRoute,amp.volumeTarget(x,y));
                    }
                }else amp.adjust(x,y,up);
                if(up&&amp.adjustingDisplay())saveAmp();
                if(up)adjustingAmp=false;
                invalidate();return true;
            }
        }
        boolean racer=page==DashboardPage.RACER&&!settings&&!listOpen;
        boolean full=racer&&renderer.racer().full();
        if(cellPicker.active()){
            // Consume the entire gesture, including the release that opened the editor.
            if(blocked)cellPicker.dismiss();
            else switch(event.getAction()){
                case MotionEvent.ACTION_DOWN:cellPicker.down(x,y);break;
                case MotionEvent.ACTION_MOVE:cellPicker.move(x,y);break;
                case MotionEvent.ACTION_UP:
                    if(cellPicker.up(x,y))playSoundEffect(android.view.SoundEffectConstants.CLICK);
                    break;
                default:cellPicker.cancel();break;
            }
            invalidate();return true;
        }
        if(event.getAction()==MotionEvent.ACTION_DOWN) {
            removeCallbacks(editHold);removeCallbacks(stripHold);removeCallbacks(clockHold);removeCallbacks(tileHold);touching=true;downX=x;downY=y;
            cassetteGesture=page==DashboardPage.CASSETTE&&ampActive&&!settings&&!listOpen&&!blocked;
            carAudioGesture=page==DashboardPage.CAR_AUDIO&&ampActive&&!settings&&!listOpen&&!blocked;
            volumeGesture=carAudioGesture&&y>=52&&renderer.carAudio().knob.begin(renderer.carAudio().skin,x,y);
            if(volumeGesture){
                volumeRoute=avVolume.reading();
                carAudioGesture=touching=tabDrag=false;
                return true;
            }
            if(full){tabDrag=false;return true;}
            if(!blocked&&HeaderClock.hit(x,y))postDelayed(clockHold,600);
            tabDrag=!listOpen&&DashboardPage.inStrip(x,y)&&DashboardPage.maxScroll()>0;tabDownScroll=tabScroll;
            if(!blocked&&!listOpen&&DashboardPage.inStrip(x,y))postDelayed(stripHold,700);
            if((settings||listOpen)&&y>52){taxiPressed=-1;overviewDown=-1;return true;}
            taxiPressed=taxiPage&&!blocked&&!taxi.receipt?TaxiRenderer.slot(x,y,taxi.meter.region()):-1;if(taxiPressed>=0)invalidate();
            overviewDown=page==DashboardPage.OVERVIEW&&!blocked&&!overviewCovered(y)?overviewLayout.hit(x,y):-1;
            if(!blocked&&((gauges&&gaugeEditor.hit(x,y)>=0)||(graphs&&graphLayout.hit(x,y)>=0)))postDelayed(editHold,600);
            if(!blocked&&!settings&&tileAt(tileLayout(),x,y)>=0)postDelayed(tileHold,600);
            return true;
        }
        // A turn owns the complete touch sequence. It cannot change decks or send a track key.
        if(volumeGesture){
            int action=event.getActionMasked();
            if(action==MotionEvent.ACTION_POINTER_DOWN||action==MotionEvent.ACTION_CANCEL
                    ||!ampActive||page!=DashboardPage.CAR_AUDIO||settings||listOpen||blocked){
                renderer.carAudio().knob.cancel();
                volumeGesture=false;
                volumeRoute=null;
            }else if(action==MotionEvent.ACTION_MOVE||action==MotionEvent.ACTION_UP){
                boolean up=action==MotionEvent.ACTION_UP;
                int step=renderer.carAudio().knob.drag(x,y,up);
                if(step!=0)avVolume.step(volumeRoute,step);
                if(up){volumeGesture=false;volumeRoute=null;}
            }
            return true;
        }
        // A cancelled, vertical or multi-finger gesture must never become a skin change or a media key.
        if((carAudioGesture||cassetteGesture)&&(event.getActionMasked()==MotionEvent.ACTION_POINTER_DOWN||
                event.getAction()==MotionEvent.ACTION_MOVE&&Math.abs(y-downY)>=16&&Math.abs(y-downY)>Math.abs(x-downX))){
            cassetteGesture=carAudioGesture=touching=false;
        }
        if(event.getAction()==MotionEvent.ACTION_MOVE&&tabDrag){
            float next=DashboardPage.clampScroll(tabDownScroll-(x-downX));
            if(next!=tabScroll){tabScroll=next;invalidate();}
        }
        if(event.getAction()==MotionEvent.ACTION_MOVE){if(Math.abs(x-downX)>=16||Math.abs(y-downY)>=16){touching=false;removeCallbacks(editHold);removeCallbacks(stripHold);removeCallbacks(clockHold);removeCallbacks(tileHold);if(taxiPressed>=0){taxiPressed=-1;invalidate();}}return true;}
        if(event.getAction()==MotionEvent.ACTION_CANCEL) { touching=cassetteGesture=carAudioGesture=false;tabDrag=false;removeCallbacks(editHold);removeCallbacks(stripHold);removeCallbacks(clockHold);if(taxiPressed>=0){taxiPressed=-1;invalidate();}return true; }
        if(event.getAction()!=MotionEvent.ACTION_UP)return true;
        removeCallbacks(editHold);removeCallbacks(stripHold);removeCallbacks(clockHold);removeCallbacks(tileHold);tabDrag=false;
        boolean tap=touching && Math.abs(x-downX)<16 && Math.abs(y-downY)<16;
        touching=false;
        if((page==DashboardPage.CASSETTE||page==DashboardPage.CAR_AUDIO)&&!settings&&!listOpen
                &&deckRelease(x,y,tap,event.getEventTime()-event.getDownTime()>=600))return true;
        if(racer&&(full||y>=52)){
            if(tap&&!blocked&&(full||downY>=52)&&renderer.racer().tap(x,y,downX,downY)){
                playSoundEffect(android.view.SoundEffectConstants.CLICK);invalidate();
            }
            return true;
        }
        if(listOpen&&y>52){   // a tile picks that screen, any other tap closes the list
            if(!tap||blocked)return true;
            int pick=DashboardPage.tileAt(x,y);
            if(pick>=0&&pick==DashboardPage.tileAt(downX,downY)){playSoundEffect(android.view.SoundEffectConstants.CLICK);setPage(pick,true);}
            closeList();return true;
        }
        if(tap&&!blocked&&y<52&&downY<52){
            int edge=DashboardPage.arrow(x,y,tabScroll);
            if(!listOpen&&edge!=0&&edge==DashboardPage.arrow(downX,downY,tabScroll)){
                tabScroll=DashboardPage.shift(tabScroll,edge);
                playSoundEffect(android.view.SoundEffectConstants.CLICK);invalidate();return true;
            }
            int key=DashboardPage.actionAt(x,y,listOpen);
            if(key>=0&&key==DashboardPage.actionAt(downX,downY,listOpen)){
                headerAction(key);return true;
            }
        }
        if(listOpen)return true;
        if(settings&&tap&&!blocked&&y>52&&downY>52){
            int a=SettingsPanel.hit(settingsState,x,y);
            if(a!=SettingsPanel.NONE&&a==SettingsPanel.hit(settingsState,downX,downY)){playSoundEffect(android.view.SoundEffectConstants.CLICK);settingsAction(a);invalidate();}
            return true;
        }
        if(settings&&y>52)return true;
        if(tap&&!blocked&&page==DashboardPage.RACE){
            int cmd=renderer.raceCommand(x,y);
            if(cmd!=RaceRenderer.NO_COMMAND&&cmd==renderer.raceCommand(downX,downY)){requestMedia(cmd);return true;}
            if(RaceRenderer.musicToggle(x,y)!=RaceRenderer.musicToggle(downX,downY))return true;
        }
        if(tap&&!blocked&&tapTyre(x,y)){
            playSoundEffect(android.view.SoundEffectConstants.CLICK);invalidate();return true;
        }
        int ampLayout=page==DashboardPage.NAMP?renderer.amp().layout():0;
        boolean wasAudible=renderer.dragAudio();
        int oldPanel=page==DashboardPage.APEX?renderer.apexPanel():-1;
        int oldGoal=page==DashboardPage.ECO?renderer.eco().goal():-1;
        if(tap&&!blocked&&y>=DashboardPage.BOTTOM+6&&renderer.screenTap(page,x,y,downX,downY)){
            if(page==DashboardPage.DRAG&&wasAudible!=renderer.dragAudio())
                ui().edit().putBoolean("drag_audio",renderer.dragAudio()).apply();
            if(page==DashboardPage.RETRO||page==DashboardPage.APEX&&renderer.apexPanel()!=oldPanel)
                renderer.enter(page);
            if(page==DashboardPage.NAMP){
                if(ampLayout!=renderer.amp().layout())saveAmp();
                int command=renderer.amp().consume();
                if(command!=NAmpCluster.NONE)requestMedia(command);
            }
            if(page==DashboardPage.ECO){
                playSoundEffect(android.view.SoundEffectConstants.CLICK);
                if(renderer.eco().goal()!=oldGoal)ui().edit().putInt("eco_goal_tenths",renderer.eco().goal()).apply();
                if(renderer.eco().priceChanged())ui().edit().putInt("eco_won_litre",renderer.eco().price()).apply();
            }
            if(page==DashboardPage.APEX){playSoundEffect(android.view.SoundEffectConstants.CLICK);ui().edit().putInt("apex_panel",renderer.apexPanel())
                    .putInt("apex_tyre_view",renderer.tyreView()).apply();}
            if(page==DashboardPage.RETRO){playSoundEffect(android.view.SoundEffectConstants.CLICK);ui().edit().putInt("retro_style",RetroCluster.style).apply();}   // 레트로: a tap moved to the next style
            invalidate();return true;}
        if(tap&&!blocked&&records&&y>=RecordsRenderer.RUN_TOP&&y<=RecordsRenderer.RUN_BOTTOM&&downY>=RecordsRenderer.RUN_TOP&&downY<=RecordsRenderer.RUN_BOTTOM){RecordsDialog.show(activity);return true;}
        if(tap&&!blocked&&page==DashboardPage.OVERVIEW&&overviewDown>=0&&overviewLayout.hit(x,y)==overviewDown&&!overviewCovered(y)){
            overviewLayout.cycle(overviewDown);
            activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt("overview_style_"+overviewDown,overviewLayout.style(overviewDown)).apply();
            invalidate();return true;
        }
        if(taxiPressed>=0){taxiPressed=-1;invalidate();}
        if(tap&&!blocked&&taxiPage&&taxi.receipt&&y>52&&downY>52){taxi.receipt=false;taxi.checkpoint();playSoundEffect(android.view.SoundEffectConstants.CLICK);invalidate();return true;}   // any tap closes the receipt
        if(tap&&!blocked&&taxiPage){
            TaxiMeter meter=taxi.meter;
            int region=meter.region(),button=TaxiRenderer.hit(x,y,region);
            if(button>=0&&button==TaxiRenderer.hit(downX,downY,region)&&TaxiRenderer.enabled(button,meter)){
                renderer.cancelEntry();
                playSoundEffect(android.view.SoundEffectConstants.CLICK);
                int hour=java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY);
                if(button==TaxiRenderer.VACANT_BUTTON){meter.reset();taxi.receipt=false;}
                else if(button==TaxiRenderer.SIGN_BUTTON)meter.cycleAvailability();
                else if(button==TaxiRenderer.HIRE_BUTTON){if(meter.state()!=TaxiMeter.HIRED){meter.start(hour);taxi.receipt=false;}}
                else if(button==TaxiRenderer.SURCHARGE_BUTTON)meter.toggleOutOfCity();
                else if(button==TaxiRenderer.PAY_BUTTON){if(meter.state()==TaxiMeter.HIRED)meter.stop();if(meter.state()==TaxiMeter.PAID&&TaxiRenderer.payShowsReceipt(region))taxi.receipt=true;}   // pressing again re-opens the receipt
                else if(button==TaxiRenderer.RECEIPT_BUTTON){if(meter.state()==TaxiMeter.PAID)taxi.receipt=true;}
                else if(button==TaxiRenderer.REGION_BUTTON&&meter.setRegion(meter.region()==TaxiMeter.JAPAN?TaxiMeter.KOREA:TaxiMeter.JAPAN)){
                    renderer.loadTaxi(activity,meter.region());
                    renderer.enter(DashboardPage.TAXI);
                    taxi.receipt=false;activity.getSharedPreferences("pit_vehicle_ui",0).edit().putInt("taxi_region",meter.region()).apply();
                }
                taxi.checkpoint();
                invalidate();return true;
            }
        }
        if(tap&&!blocked&&gauges&&x>=650&&x<=788&&downX>=650&&downX<=788&&y>=54&&y<=78&&downY>=54&&downY<=78){gaugeEditor.toggleGrid();return true;}
        if(tap&&!blocked&&graphs&&y>=54&&y<=79&&downY>=54&&downY<=79){
            if(x>=628&&x<=702&&downX>=628&&downX<=702)graphEditor.window(60000);
            else if(x>=708&&x<=782&&downX>=708&&downX<=782)graphEditor.window(300000);
            return true;
        }
        if(tap&&!blocked&&cluster&&!gauges){
            FormulaCluster face=renderer.formula();
            int key=face.hit(x,y,media);
            if(key!=FormulaCluster.NONE&&key==face.hit(downX,downY,media)){
                if(key==FormulaCluster.SKINS){
                    renderer.cancelEntry();face.open(activity);invalidate();return true;
                }
                if(key==FormulaCluster.CLOSE){face.dismiss();invalidate();return true;}
                if(key>=FormulaCluster.PICK){
                    if(face.choose(activity,key-FormulaCluster.PICK)){
                        ui().edit().putString("formula_skin",face.skin().id).apply();
                        renderer.enter(page);
                    }
                    invalidate();return true;
                }
                face.pressed(key,SystemClock.elapsedRealtime());
                switch(key){
                    case FormulaCluster.MEDIA:media=!media;mediaState.dismissNotice();break;
                    case FormulaCluster.PREV:requestMedia(-1);break;
                    case FormulaCluster.NEXT:requestMedia(1);break;
                    case FormulaCluster.PLAY:requestMedia(0);break;
                    case FormulaCluster.LOWER:case FormulaCluster.RAISE:
                        shiftTarget=ShiftGuide.clamp(shiftTarget+(key==FormulaCluster.RAISE?100:-100));
                        ui().edit().putInt("shift_target",shiftTarget).apply();
                        break;
                }
                invalidate();return true;
            }
        }
        if(!tap || blocked || y>=52 || downY>=52)return true;
        cellPicker.dismiss();
        int selected=DashboardPage.tap(downX,downY,x,y,tabScroll);
        if(selected>=0){if(settings)closeSettings();listOpen=false;setPage(selected,true);invalidate();}
        return true;
    }

    // ---- 설정 (gear) ----------------------------------------------------------------------------------------------
    /** 설정 → 내비: the navigation's OSDs and the turn card on the dashboard (read by NaviOsd / NaviTurnCard). */
    public static volatile boolean naviOsd=true,naviTurn=true,naviMini=true,naviSafety=true;
    /** 설정 → 내비 → 네온 드라이브: the same switch as Neon Drive's own 내비 정보 (its preferences file). */
    private android.content.SharedPreferences neonPrefs(){return activity.getSharedPreferences("neon_drive",0);}
    /** 설정 → 내비 → 투명도: an index into SettingsPanel.NAVI_ALPHAS. */
    public static volatile int naviAlpha;
    /** The alerts' and the turn card's paint alpha (0..255). */
    public static int naviAlphaValue(){return SettingsPanel.NAVI_ALPHAS[Math.max(0,Math.min(SettingsPanel.NAVI_ALPHAS.length-1,naviAlpha))];}
    /** 내비 패치: the navigation's patch state and the install in progress, for 설정 → 내비. */
    private void syncPatchState(){
        if(activity==null)return;
        SettingsPanel.State st=settingsState;
        com.veloster.navipatch.NaviPatchStatus p=com.veloster.navipatch.NaviPatchStatus.read(activity);
        st.naviPatch=p.state;st.naviMapPace=p.mapPace;st.naviPatchVersion=p.version;st.naviPatchPath=p.path==null?"":p.path;st.naviFactory=com.veloster.navipatch.NaviPatchStatus.FACTORY_APK;SettingsPanel.naviPatchLatest=com.veloster.navipatch.NaviPatcher.VERSION;
        st.naviBusy=com.veloster.navipatch.NaviPatchService.busy(activity);st.naviError=com.veloster.navipatch.NaviPatchService.failed(activity);
        st.naviStep=com.veloster.navipatch.NaviPatchService.step(activity);st.naviDetail=com.veloster.navipatch.NaviPatchService.detail(activity);
        st.naviPercent=com.veloster.navipatch.NaviPatchService.percent(activity);
    }
    private android.content.BroadcastReceiver patchReceiver;
    private void watchPatch(boolean on){
        if(activity==null)return;
        if(on&&patchReceiver==null){
            patchReceiver=new android.content.BroadcastReceiver(){public void onReceive(android.content.Context c,android.content.Intent i){
                if(!settings)return;
                if(settingsState.cat!=SettingsPanel.NAVI)return;
                syncPatchState();
                invalidate();}};
            android.content.IntentFilter f=new android.content.IntentFilter(com.veloster.navipatch.NaviPatchService.ACTION_STATUS);
            activity.registerReceiver(patchReceiver,f);
        }else if(!on&&patchReceiver!=null){
            try{activity.unregisterReceiver(patchReceiver);}catch(RuntimeException ignored){}
            patchReceiver=null;
        }
    }
    private int naviSampleKey;
    private void syncNaviState(){settingsState.naviOsd=naviOsd;settingsState.naviTurn=naviTurn;settingsState.naviMini=naviMini;settingsState.naviSafety=naviSafety;settingsState.naviAlpha=naviAlpha;
        OsdSkin sampleSkin=OsdSkin.of(DashboardPage.OVERVIEW,0,Theme.current());
        if(settingsState.naviSample==null||sampleSkin.key()!=naviSampleKey)try{naviSampleKey=sampleSkin.key();settingsState.naviSample=OsdArt.turn(sampleSkin,NaviTurn.fromInts(new int[]{0x43,0,0,300,0,0,15,15}),null,190);}catch(RuntimeException e){settingsState.naviSample=null;}}
    private void syncModeState(){settingsState.tyreTemperature=DATA.tyreEnabled();settingsState.modeColor=modeColor;settingsState.modeScreen=modeScreen;System.arraycopy(modeTargets,0,settingsState.modeTargets,0,modeTargets.length);
        long now=SystemClock.elapsedRealtime();
        if(settingsState.tyreTemperature)settingsState.tyreStatus=DATA.tyreRetryPending(now)?UiText.t("자동 재시도 대기 중"):
            DATA.hasTyreTemperature(now)?UiText.t("온도 수신 중"):UiText.t("온도 응답 대기");
        Telemetry.Sample m=DATA.sample(Telemetry.DRIVE_MODE,now);settingsState.modeNow=m.valid?(int)m.value:-1;}
    private void syncSpeedState(){settingsState.speedSource=DATA.speedSource();}
    private void syncSoundState(){
        SettingsPanel.State st=settingsState;
        st.rearUnavailable=sound!=null&&sound.rearUnavailable();
        st.splitFallback=sound!=null&&sound.splitFallback;
        st.engineOn=soundOn;st.beepOn=beepOn;st.downScope=downScope;st.downSounds=downSounds;
        st.floatEngine=floatSound;st.floatBeep=floatBeep;st.tuning=tuning;
        st.yield=EngineSound.yieldMode;st.boost=EngineSound.boostLevel;st.beep=beepSound;
        st.beepRpm=beepRpm;st.shiftTarget=shiftTarget;
        st.beepVol=beepVol;st.chimeKmh=SpeedChime.kmh;st.chime=SpeedChime.sound;st.fxVol=fxVol;
    }
    /** Only fetch state for the visible pane. In particular the navigation check can read the whole ODEX. */
    private void prepareSettings(){
        if(settingsPanel==null)settingsPanel=new SettingsPanel();
        int cat=settingsState.cat;
        syncTyreArt();
        if(resumed)syncMedia();
        if(cat!=SettingsPanel.FONT)releaseFontPreview();
        watchPatch(cat==SettingsPanel.NAVI);
        if(cat!=SettingsPanel.NAVI)settingsState.naviSample=null;
        switch(cat){
            case SettingsPanel.FLOAT:
                Fonts.load(activity);
                break;
            case SettingsPanel.RECORDS: initRecords(activity);break;
            case SettingsPanel.DRIVE: syncModeState();break;
            case SettingsPanel.SPEED: syncSpeedState();break;
            case SettingsPanel.SOUND: syncSoundState();break;
            case SettingsPanel.NAVI: syncNaviState();syncPatchState();break;
            case SettingsPanel.BACKUP:
                settingsState.backupPath=backupFile().getPath();
                refreshBackupTime();
                break;
            case SettingsPanel.FONT: fontFirstScan();break;
            case SettingsPanel.MENU:
            case SettingsPanel.INFO:
                if(cat==SettingsPanel.MENU){syncSpeedState();settingsState.language=LanguageSettings.selection(activity);}
                if(settingsState.version.isEmpty())try{
                    String version=activity.getPackageManager().getPackageInfo(activity.getPackageName(),0).versionName;
                    if(version!=null)settingsState.version=version;
                }catch(Exception ignored){}
                if(cat==SettingsPanel.INFO)refreshUsb();
                break;
        }
    }
    private void headerAction(int key){
        switch(key){
            case DashboardPage.LIST:if(listOpen)closeList();else openList();break;
            case DashboardPage.SETTINGS:
                if(settings)closeSettings();
                else{listOpen=false;renderer.dismissRacer();renderer.cancelEntry();settings=true;category(SettingsPanel.MENU);}
                break;
            case DashboardPage.PHONE:
                if(phone!=null){playSoundEffect(android.view.SoundEffectConstants.CLICK);phone.show();}
                break;
            case DashboardPage.REAR:
                if(activity instanceof com.veloster.dashboard.DashboardActivity){
                    if(settings)closeSettings();
                    if(listOpen)closeList();
                    ((com.veloster.dashboard.DashboardActivity)activity).toggleRear();
                }
                break;
            case DashboardPage.HOME:
                if(settings)closeSettings();
                listOpen=false;
                if(standalone)activity.finish();else close();
                break;
        }
        invalidate();
    }
    private int previewStartX,previewStartY,previewButton;
    private boolean previewDrag;
    private void previewTouch(int action,float x,float y){
        SettingsPanel.State st=settingsState;
        if(blocked){touching=previewDrag=false;return;}
        switch(action){
            case MotionEvent.ACTION_DOWN:
                downX=x;downY=y;touching=true;
                previewButton=SettingsPanel.hit(st,x,y);
                FloatBounds bounds=SettingsMenu.bounds();
                previewStartX=bounds.x(st.floatX);previewStartY=bounds.y(st.floatY);
                previewDrag=previewButton==SettingsPanel.NONE&&SettingsPanel.in(x,y,previewStartX,previewStartY,previewStartX+bounds.w,previewStartY+bounds.h);
                break;
            case MotionEvent.ACTION_MOVE:
                if(previewDrag){
                    FloatBounds b=SettingsMenu.bounds();
                    st.floatX=b.x(previewStartX+Math.round(x-downX));
                    st.floatY=b.y(previewStartY+Math.round(y-downY));
                    invalidate();
                }else if(Math.abs(x-downX)>=16||Math.abs(y-downY)>=16)touching=false;
                break;
            case MotionEvent.ACTION_UP:
                if(touching&&previewButton!=SettingsPanel.NONE&&SettingsPanel.hit(st,x,y)==previewButton){
                    settingsAction(previewButton);invalidate();
                }
                touching=previewDrag=false;break;
            case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_POINTER_DOWN:touching=previewDrag=false;break;
        }
    }
    private void category(int cat){
        stopPreview();settingsState.cat=cat;settingsState.section=0;settingsState.pending=-1;
        settingsState.floatFull=false;cellPicker.dismiss();prepareSettings();invalidate();
    }
    private void settingsBack(){
        touching=previewDrag=false;
        if(settingsState.floatFull)settingsState.floatFull=false;
        else if(settingsState.pending>=0)settingsState.pending=-1;
        else if(settingsState.cat!=SettingsPanel.MENU)category(SettingsPanel.MENU);
        else closeSettings();
        invalidate();
    }
    private void closeSettings(){
        settingsState.floatFull=false;settingsState.pending=-1;
        stopPreview();
        releaseFontPreview();
        watchPatch(false);settings=false;settingsState.naviSample=null;cellPicker.dismiss();
        if(page==DashboardPage.PICKER)listOpen=true;
        syncTyreArt();
        if(resumed)syncMedia();
        invalidate();
    }
    /** The back key: true when it closed the open settings. */
    public static boolean closeSettings(Activity a){VehicleDash d=current.get();if(d==null||d.activity!=a)return false;
        if(d.phone!=null&&d.phone.closeSheet())return true;
        if(d.cellPicker.back()){d.invalidate();return true;}
        if(d.listOpen){d.closeList();return true;}
        if(!d.settings)return false;d.closeSettings();return true;}
    private android.content.SharedPreferences ui(){return activity.getSharedPreferences("pit_vehicle_ui",0);}
    private void saveScreens(){ui().edit().putString("dashboard_order",DashboardPage.csv(DashboardPage.order())).putInt("dashboard_hidden",DashboardPage.hidden()).putInt("dashboard_fav",DashboardPage.fav()).apply();}
    /** Reorder within each section. Only a star changes the favourite count. */
    private void moveScreenRow(int row,int d){
        boolean pinned=DashboardPage.pinned(page);
        if(d==0)DashboardPage.starPage(row);
        else{
            int to=row+d;
            if(to<0||to>=DashboardPage.COUNT||(to<DashboardPage.fav())!=(row<DashboardPage.fav()))return;
            DashboardPage.configure(DashboardPage.move(DashboardPage.order(),row,d),DashboardPage.hidden());
            settingsState.screenTop=to/SettingsPanel.SCREEN_ROWS*SettingsPanel.SCREEN_ROWS;
        }
        saveScreens();
        if(page==DashboardPage.PICKER||pinned&&!DashboardPage.pinned(page))setPage(DashboardPage.startup(page),true);
        else{
            syncPages(true);
            DashboardPage.setCurrent(page);tabScroll=DashboardPage.reveal(page,tabScroll);
        }
    }
    private void settingsAction(int a){
        SettingsPanel.State st=settingsState;
        if(a==SettingsPanel.CLOSE){closeSettings();return;}
        if(a==SettingsPanel.BACK){category(SettingsPanel.MENU);return;}
        if(a>=SettingsPanel.CAT&&a<SettingsPanel.CAT+SettingsPanel.CATS){category(a-SettingsPanel.CAT);return;}
        if(a>=SettingsPanel.SECTION&&a<SettingsPanel.SECTION+3){st.section=a-SettingsPanel.SECTION;st.pending=-1;return;}
        if(a==SettingsPanel.FULL){st.floatFull=!st.floatFull;return;}
        if(a==SettingsPanel.CLOCK||a==SettingsPanel.CLOCK+1){setClock(a!=SettingsPanel.CLOCK);return;}
        if(a==SettingsPanel.COUNT||a==SettingsPanel.COUNT+1||a>=SettingsPanel.PIN&&a<SettingsPanel.PIN+4){
            if(a<SettingsPanel.PIN){DashboardPage.setCount(1+a-SettingsPanel.COUNT);st.pending=-1;}
            else st.pending=DashboardPage.pickShortcut(st.pending,a-SettingsPanel.PIN);
            if(st.pending<0){
                ui().edit().putInt("bar_count",DashboardPage.count()).putInt("bar_single",DashboardPage.single())
                    .putInt("bar_first",DashboardPage.first()).putInt("bar_second",DashboardPage.second()).apply();
                tabScroll=DashboardPage.reveal(page,tabScroll);
            }
            return;
        }
        if(a==SettingsPanel.SCREEN_NEXT){st.screenTop+=SettingsPanel.SCREEN_ROWS;return;}
        if(a==SettingsPanel.SCREEN_PREV){st.screenTop-=SettingsPanel.SCREEN_ROWS;return;}
        if(a>=SettingsPanel.STAR&&a<SettingsPanel.STAR+DashboardPage.COUNT){moveScreenRow(a-SettingsPanel.STAR,0);return;}
        if(a>=SettingsPanel.FILTER&&a<SettingsPanel.FILTER+5){
            st.fontFilter=a-SettingsPanel.FILTER;st.fontTop=0;st.fontRows.update(st);
            for(int i=0;i<SettingsPanel.FONT_ROWS;i++)if(st.fontRows.index(i)==st.fontPick&&st.fontPick>=0)return;
            selectFont(st.fontRows.index(0));return;
        }
        if(a>=SettingsPanel.FONT_PAGE&&a<SettingsPanel.FONT_PAGE+5){fontPage(a-SettingsPanel.FONT_PAGE);return;}
        if(a==SettingsPanel.FONT_JUMP){chooseFontPage();return;}
        if(a>=SettingsPanel.SPEED_PICK&&a<SettingsPanel.SPEED_PICK+SpeedSource.NAMES.length){
            int mode=a-SettingsPanel.SPEED_PICK;
            ui().edit().putInt(SpeedSource.PREF,mode).apply();
            selectSpeedSource(mode);
            syncSpeedState();return;
        }
        if(a>=SettingsPanel.LANGUAGE_PICK&&a<SettingsPanel.LANGUAGE_PICK+SettingsPanel.LANGUAGE_CODES.length){
            if(LanguageSettings.save(activity,SettingsPanel.LANGUAGE_CODES[a-SettingsPanel.LANGUAGE_PICK]))settingsState.language=LanguageSettings.selection(activity);
            else Toast.makeText(activity,UiText.t("언어 설정을 저장하지 못했습니다."),Toast.LENGTH_SHORT).show();
            return;
        }
        if(a>=SettingsPanel.SCREEN_TOGGLE&&a<SettingsPanel.SCREEN_TOGGLE+DashboardPage.COUNT){
            int pg=DashboardPage.order()[a-SettingsPanel.SCREEN_TOGGLE];
            int h=DashboardPage.toggle(DashboardPage.hidden(),pg);
            if(h==DashboardPage.hidden()){Toast.makeText(activity,UiText.t("화면을 하나 이상 남겨야 합니다"),Toast.LENGTH_SHORT).show();return;}
            DashboardPage.configure(DashboardPage.order(),h);saveScreens();
            setPage(page>=0&&DashboardPage.isShown(page)?page:DashboardPage.startup(page),true);return;}
        if(a>=SettingsPanel.SCREEN_UP&&a<=SettingsPanel.SCREEN_UP+DashboardPage.COUNT){moveScreenRow(a-SettingsPanel.SCREEN_UP,-1);return;}
        if(a>=SettingsPanel.SCREEN_DOWN&&a<=SettingsPanel.SCREEN_DOWN+DashboardPage.COUNT){moveScreenRow(a-SettingsPanel.SCREEN_DOWN,1);return;}
        if(a>=SettingsPanel.THEME_PICK&&a<SettingsPanel.THEME_PICK+Theme.IDS.length){Theme.select(Theme.IDS[a-SettingsPanel.THEME_PICK]);ui().edit().putString("theme",Theme.current().id).apply();return;}
        if(a>=700&&a<800){
            floatAction(a);android.content.SharedPreferences.Editor e=ui().edit();
            if(a>=SettingsPanel.F_PRESET&&a<SettingsPanel.F_SIZE)forgetFloatOverride(e);
            saveFloat(e);e.apply();return;}
        if(a>=1100&&a<1200){soundAction(a);return;}
        if(a==SettingsPanel.N_OSD_ON||a==SettingsPanel.N_OSD_OFF){naviOsd=a==SettingsPanel.N_OSD_ON;ui().edit().putBoolean("navi_osd",naviOsd).apply();syncNaviState();return;}
        if(a>=SettingsPanel.N_ALPHA&&a<SettingsPanel.N_ALPHA+SettingsPanel.NAVI_ALPHAS.length){naviAlpha=a-SettingsPanel.N_ALPHA;ui().edit().putInt("navi_alpha",naviAlpha).apply();syncNaviState();return;}
        if(a==SettingsPanel.N_PATCH_INSTALL||a==SettingsPanel.N_PATCH_REMOVE){
            final boolean install=a==SettingsPanel.N_PATCH_INSTALL;
            if(com.veloster.navipatch.NaviPatchService.busy(activity)){Toast.makeText(activity,UiText.t("내비 패치 작업이 진행 중입니다"),Toast.LENGTH_SHORT).show();return;}
            if(!install&&settingsState.naviPatch==com.veloster.navipatch.NaviPatchStatus.NOT_PATCHED){Toast.makeText(activity,UiText.t("이미 순정 내비입니다"),Toast.LENGTH_SHORT).show();return;}
            new android.app.AlertDialog.Builder(activity).setMessage(UiText.t(install
                    ?"내비 데이터를 백업하고 패치를 설치합니다. 내비가 잠시 다시 시작됩니다. 지원 내비에서는 3D 화질을 유지하며 전체 지도 갱신 간격을 줄입니다. CPU 사용량이 늘 수 있습니다. 원래대로를 누르면 내비 패치 전체가 해제됩니다."
                    :"순정 내비로 되돌릴까요? 패치만 지우고 내비 데이터는 그대로 둡니다."))
                .setPositiveButton(UiText.t(install?"설치":"되돌리기"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){
                    com.veloster.navipatch.NaviPatchService.start(activity,install);syncPatchState();invalidate();}})
                .setNegativeButton(UiText.t("취소"),null).show();
            return;}
        if(a==SettingsPanel.N_TURN_ON||a==SettingsPanel.N_TURN_OFF){naviTurn=a==SettingsPanel.N_TURN_ON;ui().edit().putBoolean("navi_turn",naviTurn).apply();syncNaviState();return;}
        if(a==SettingsPanel.N_MINI_ON||a==SettingsPanel.N_MINI_OFF){naviMini=a==SettingsPanel.N_MINI_ON;ui().edit().putBoolean("navi_mini",naviMini).apply();syncNaviState();return;}
        if(a==SettingsPanel.N_SAFE_ON||a==SettingsPanel.N_SAFE_OFF){naviSafety=a==SettingsPanel.N_SAFE_ON;ui().edit().putBoolean("navi_safety",naviSafety).apply();syncNaviState();return;}
        if(a==SettingsPanel.D_TYRE_ON||a==SettingsPanel.D_TYRE_OFF){
            boolean enabled=a==SettingsPanel.D_TYRE_ON;
            DATA.enableTyreTemperature(enabled);
            ui().edit().putBoolean(TYRE_PREF,enabled).apply();
            syncModeState();invalidate();return;
        }
        if(a==SettingsPanel.D_COLOR_ON||a==SettingsPanel.D_COLOR_OFF){modeColor=a==SettingsPanel.D_COLOR_ON;ui().edit().putBoolean("mode_color",modeColor).apply();syncModeState();return;}
        if(a==SettingsPanel.D_SCREEN_ON||a==SettingsPanel.D_SCREEN_OFF){modeScreen=a==SettingsPanel.D_SCREEN_ON;modeBack=-1;ui().edit().putBoolean("mode_screen",modeScreen).apply();syncModeState();return;}
        if(a>=SettingsPanel.D_TARGET&&a<SettingsPanel.D_TARGET+DriveModes.NAMES.length){
            final int k=a-SettingsPanel.D_TARGET;final int[] pages=DashboardPage.bar(DashboardPage.order(),DashboardPage.hidden(),DashboardPage.fav());String[] names=new String[pages.length+1];int at=0;
            names[0]=UiText.t("원래 화면");for(int i=0;i<pages.length;i++){names[i+1]=UiText.t(DashboardPage.NAMES[pages[i]]);if(pages[i]==modeTargets[k])at=i+1;}
            new android.app.AlertDialog.Builder(activity).setTitle(DriveModes.NAMES[k]).setSingleChoiceItems(names,at,new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){
                d.dismiss();modeTargets[k]=w==0?-1:pages[w-1];ui().edit().putInt(modeKey(k),modeTargets[k]).apply();syncModeState();invalidate();}})
                .setNegativeButton(UiText.t("취소"),null).show();return;}
        if(a==SettingsPanel.R_LIST){RecordsDialog.show(activity);return;}
        if(a==SettingsPanel.R_CLEAR){
            new android.app.AlertDialog.Builder(activity).setMessage(UiText.t("저장된 기록을 모두 지울까요?"))
                .setPositiveButton(UiText.t("지우기"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){Records.clear();invalidate();}})
                .setNegativeButton(UiText.t("취소"),null).show();return;}
        if(a==SettingsPanel.B_SAVE){activity.getSharedPreferences(SettingsBackup.PREFS,0).edit().putBoolean(SettingsBackup.ASKED,true).commit();backupWritten=null;
            backupSave(activity,new Runnable(){public void run(){activity.runOnUiThread(new Runnable(){public void run(){refreshBackupTime();invalidate();
                Toast.makeText(activity,UiText.t(backupFile().isFile()?"설정을 저장했습니다":"설정을 저장하지 못했습니다"),Toast.LENGTH_SHORT).show();}});}});return;}
        if(a==SettingsPanel.U_ON||a==SettingsPanel.U_OFF){usbRequest(a==SettingsPanel.U_ON);return;}
        if(a==SettingsPanel.SETUP_GUIDE){com.veloster.dashboard.SetupGuide.open(activity);return;}
        if(a==SettingsPanel.OPEN_MY_APPS){com.veloster.dashboard.MyApps.open(activity);return;}
        if(a>=SettingsPanel.FONT_UP&&a<SettingsPanel.FONT_PICK+SettingsPanel.FONT_ROWS){fontAction(a);return;}
        if(a==SettingsPanel.B_RESTORE){
            if(!backupFile().isFile()){Toast.makeText(activity,UiText.t("저장해 둔 설정이 없습니다"),Toast.LENGTH_SHORT).show();return;}
            new android.app.AlertDialog.Builder(activity).setMessage(UiText.t("저장해 둔 설정으로 되돌리고 계기판을 다시 시작할까요?"))
                .setPositiveButton(UiText.t("설정 되돌리기"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){restoreAndRestart();}})
                .setNegativeButton(UiText.t("취소"),null).show();}
    }
    /** 글꼴 (FontManager): the list is read once when the pane first opens and again on 새로고침; applying asks first,
     *  runs as root off the UI thread and offers the reboot the change needs. */
    private FontManager fontManager;
    private FontManager fonts(){if(fontManager==null)fontManager=new FontManager(activity);return fontManager;}
    private boolean fontPane,fontLoading;
    private FontManager.Entry previewRow;
    private int previewGeneration;
    private void fontFirstScan(){
        fontPane=true;
        if(settingsState.fonts==null)fontScan();else fontLoadPicked();
    }
    private void releaseFontPreview(){
        fontPane=false;
        if(previewRow!=null){previewRow.release();previewRow=null;previewGeneration++;}
    }
    private void fontScan(){
        final SettingsPanel.State st=settingsState;if(st.fontBusy)return;
        st.fontBusy=true;invalidate();
        FontManager.Entry was=st.fonts!=null&&st.fontPick>=0&&st.fontPick<st.fonts.entries.size()?st.fonts.entries.get(st.fontPick):null;
        final String wasKey=was==null?null:was.key();
        new Thread(new Runnable(){public void run(){FontManager.Snapshot r=null;
            try{r=fonts().scan();}catch(RuntimeException e){android.util.Log.w("VehicleDash","font scan",e);}
            final FontManager.Snapshot result=r;
            activity.runOnUiThread(new Runnable(){public void run(){st.fontBusy=false;
                if(result!=null){
                    int pick=result.current>=0?result.current:0;
                    for(int i=0;i<result.entries.size();i++)if(result.entries.get(i).key().equals(wasKey))pick=i;
                    st.fonts=result;st.fontPick=result.entries.isEmpty()?-1:pick;fontReveal();fontLoadPicked();
                }else Toast.makeText(activity,UiText.t("글꼴 목록을 읽지 못했습니다"),Toast.LENGTH_SHORT).show();
                invalidate();}});
        }},"vn-font-scan").start();
    }
    /** A single worker follows the latest selection. Publish only on the UI thread.
     * A failed preview stays failed until another selection or a fresh visit. */
    private void fontLoadPicked(){
        final SettingsPanel.State st=settingsState;
        if(!fontPane||st.fonts==null||st.fontPick<0||st.fontPick>=st.fonts.entries.size())return;
        final FontManager.Entry e=st.fonts.entries.get(st.fontPick);
        if(previewRow!=e){
            if(previewRow!=null)previewRow.release();
            previewRow=e;previewGeneration++;
        }
        if(fontLoading||!e.needsLoad())return;
        final int generation=previewGeneration;
        final FontManager.Entry result=e.copy();
        fontLoading=true;
        new Thread(new Runnable(){public void run(){
            try{fonts().loadPreview(result);}catch(RuntimeException x){android.util.Log.w("VehicleDash","font load",x);}
            activity.runOnUiThread(new Runnable(){public void run(){
                fontLoading=false;
                if(generation!=previewGeneration){fontLoadPicked();return;}
                e.preview(result.regular,result.bold,result.image);
                invalidate();
            }});
        }},"vn-font-load").start();
    }
    private void fontReveal(){
        SettingsPanel.State st=settingsState;
        st.fontFilter=0;
        st.fontTop=Math.max(0,st.fontPick)/SettingsPanel.FONT_ROWS*SettingsPanel.FONT_ROWS;
    }
    private void selectFont(int index){
        settingsState.fontPick=index;
        if(index<0){releaseFontPreview();fontPane=true;}
        else fontLoadPicked();
    }
    private void fontAction(int a){
        final SettingsPanel.State st=settingsState;int n=st.fonts==null?0:st.fonts.entries.size();
        if(a==SettingsPanel.FONT_SCAN){fontScan();return;}
        st.fontRows.update(st);
        if(a==SettingsPanel.FONT_UP||a==SettingsPanel.FONT_DOWN){
            fontPage(st.fontTop/SettingsPanel.FONT_ROWS+(a==SettingsPanel.FONT_UP?-1:1));
            return;
        }
        if(a>=SettingsPanel.FONT_PICK){selectFont(st.fontRows.index(st.fontTop+a-SettingsPanel.FONT_PICK));return;}
        if(st.fontBusy){Toast.makeText(activity,UiText.t("작업 중…"),Toast.LENGTH_SHORT).show();return;}
        if(a==SettingsPanel.FONT_REBOOT){fontRebootAsk(UiText.t("내비를 재부팅할까요? 화면·음악·PC 연결이 잠시 끊깁니다."));return;}
        if(a!=SettingsPanel.FONT_APPLY)return;
        if(st.fontPick<0||st.fontPick>=n){Toast.makeText(activity,UiText.t("왼쪽에서 글꼴을 고르세요"),Toast.LENGTH_SHORT).show();return;}
        // Keep the installed-font validation result stable while the confirmation dialog is open.
        final FontManager.Entry picked=st.fonts.entries.get(st.fontPick);
        if(picked.bundled==null&&!picked.stock()&&picked.needsLoad()){
            Toast.makeText(activity,UiText.t("작업 중…"),Toast.LENGTH_SHORT).show();return;
        }
        final FontManager.Entry e=picked.copy();
        if(!e.usable){Toast.makeText(activity,UiText.t("이 글꼴은 적용할 수 없습니다"),Toast.LENGTH_SHORT).show();return;}
        if(st.fontPick==st.fonts.current){Toast.makeText(activity,UiText.t("이미 설정된 글꼴입니다"),Toast.LENGTH_SHORT).show();return;}
        StringBuilder m=new StringBuilder(e.name).append(UiText.t(" 글꼴을 내비 기본 글꼴로 바꿉니다."))
            .append("\n\n").append(UiText.t("루트 권한으로 시스템 글꼴 설정(/system/etc/system_fonts.xml)을 바꾸며, 재부팅해야 반영됩니다. 처음 바꾸기 전 설정은 /data/local/tmp/vn-fonts에 보관됩니다."));
        if(!e.stock()&&!e.hangul())m.append("\n\n").append(UiText.t("이 글꼴은 한글이 모자라 빠진 글자는 기존 대체 글꼴로 보입니다."));
        if(e.variable())m.append("\n\n").append(UiText.t("가변 글꼴은 기본 굵기 하나만 쓰입니다."));
        new android.app.AlertDialog.Builder(activity).setTitle(UiText.t("글꼴 적용")).setMessage(m.toString())
            .setPositiveButton(UiText.t("적용"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){fontApply(e);}})
            .setNegativeButton(UiText.t("취소"),null).show();
    }
    private void fontApply(final FontManager.Entry e){
        settingsState.fontBusy=true;invalidate();
        new Thread(new Runnable(){public void run(){String r;boolean ok=false;
            try{r=fonts().apply(e);ok=true;}
            catch(Exception x){android.util.Log.w("VehicleDash","font apply",x);r=UiText.t("글꼴을 바꾸지 못했습니다: ")+(x.getMessage()!=null?x.getMessage():x.getClass().getSimpleName());}
            final String answer=r;final boolean done=ok;
            activity.runOnUiThread(new Runnable(){public void run(){settingsState.fontBusy=false;fontScan();
                if(activity.isFinishing())return;
                if(done)fontRebootAsk(answer);
                else new android.app.AlertDialog.Builder(activity).setMessage(answer).setPositiveButton(UiText.t("확인"),null).show();}});
        }},"vn-font-apply").start();
    }
    private void fontPage(int page){
        SettingsPanel.State st=settingsState;
        st.fontRows.update(st);
        int next=page*SettingsPanel.FONT_ROWS;
        if(st.fontTop!=next&&st.fontRows.index(next)>=0){
            st.fontTop=next;selectFont(st.fontRows.index(next));invalidate();
        }
    }
    private void chooseFontPage(){
        SettingsPanel.State st=settingsState;
        int n=st.fontRows.size,step=SettingsPanel.FONT_ROWS;
        String[] ranges=new String[(n+step-1)/step];
        for(int i=0;i<ranges.length;i++){
            int first=i*step;
            String name=st.fonts.entries.get(st.fontRows.index(first)).name;
            ranges[i]=(first+1)+" – "+Math.min(first+step,n)+"     "+name;
        }
        new android.app.AlertDialog.Builder(activity).setTitle(UiText.t("글꼴"))
            .setSingleChoiceItems(ranges,st.fontTop/step,new android.content.DialogInterface.OnClickListener(){
                public void onClick(android.content.DialogInterface dialog,int which){dialog.dismiss();fontPage(which);}
            }).setNegativeButton(UiText.t("취소"),null).show();
    }
    private void fontRebootAsk(String message){
        new android.app.AlertDialog.Builder(activity).setMessage(message)
            .setPositiveButton(UiText.t("지금 재부팅"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){
                new Thread(new Runnable(){public void run(){
                    try{fonts().reboot();}
                    catch(final RuntimeException x){android.util.Log.w("VehicleDash","reboot",x);
                        activity.runOnUiThread(new Runnable(){public void run(){if(!activity.isFinishing())new android.app.AlertDialog.Builder(activity)
                            .setMessage(UiText.t("재부팅하지 못했습니다: ")+x.getClass().getSimpleName()+"\n"+UiText.t("'내 앱' → 강제 재시작으로 재부팅하세요."))
                            .setPositiveButton(UiText.t("확인"),null).show();}});}
                }},"vn-reboot").start();}})
            .setNegativeButton(UiText.t("나중에"),null).show();
    }
    /** 정보 → USB 디버깅: My Apps' OEM request (UsbDebugControl: MiscManager.setSystem 5 / 6), OFF asked first. */
    private boolean usbBusy;
    private void refreshUsb(){settingsState.usbStatus=UsbDebugControl.status();}
    private void usbRequest(final boolean on){
        if(usbBusy)return;
        if(!on){
            new android.app.AlertDialog.Builder(activity).setTitle(UiText.t("USB 디버깅"))
                .setMessage(UiText.t("OFF: 일반 USB 모드로 복귀하며 PC 연결이 끊길 수 있습니다."))
                .setPositiveButton("OFF",new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){usbSend(false);}})
                .setNegativeButton(UiText.t("취소"),null).show();
            return;}
        usbSend(true);
    }
    private void usbSend(final boolean on){
        usbBusy=true;
        new Thread(new Runnable(){public void run(){String r;
            try{r=UsbDebugControl.request(activity,on)?UiText.t("USB 디버깅 ")+(on?"ON":"OFF")+UiText.t(" 전환 요청 완료. 실제 PC 연결은 별도로 확인하세요."):UiText.t("USB 모드 전환 요청이 거부되었습니다.");}
            catch(Exception e){r=UiText.t("USB 모드 전환 실패: ")+e.getClass().getSimpleName();}
            catch(LinkageError e){r=UiText.t("USB 모드 전환 실패: ")+e.getClass().getSimpleName();}
            final String answer=r;
            activity.runOnUiThread(new Runnable(){public void run(){usbBusy=false;refreshUsb();invalidate();
                if(!activity.isFinishing())new android.app.AlertDialog.Builder(activity).setMessage(answer).setPositiveButton(UiText.t("확인"),null).show();}});
        }},"vn-usb-mode").start();
    }
    private static void stopPreview(){
        if(RevPreview.held){RevPreview.held=false;soundTick();}
    }
    private void applySound(){
        sound.configure(tuning);
        saveSound(ui());syncSoundState();invalidate();
    }
    private void soundAction(int a){
        if(a>=SoundPane.TAB&&a<SoundPane.TAB+3){
            settingsState.soundTab=a-SoundPane.TAB;
            if(settingsState.soundTab==SoundPane.ALERTS)stopPreview();
            return;
        }
        if(a==SoundPane.REV){
            RevPreview.held=!RevPreview.held;
            soundTick();
            return;
        }
        if(a==SoundPane.TEST_BEEP){beep.play(mix(),beepSound,beepVol/100f);return;}
        if(a==SoundPane.TEST_CHIME){beep.playChime(mix(),SpeedChime.sound,fxVol/100f);return;}
        if(a==SoundPane.ENGINE||a==SoundPane.ENGINE+1)soundOn=a==SoundPane.ENGINE;
        else if(a==SoundPane.BEEP||a==SoundPane.BEEP+1)beepOn=a==SoundPane.BEEP;
        else if(a==SoundPane.FOLLOW)beepRpm=ShiftGuide.Beep.FOLLOW;
        else if(a==SoundPane.MANUAL)beepRpm=ShiftGuide.Beep.target(beepRpm,shiftTarget);
        else if(a==SoundPane.BEEP_RPM||a==SoundPane.BEEP_RPM+2)
            beepRpm=ShiftGuide.Beep.step(beepRpm,shiftTarget,a==SoundPane.BEEP_RPM?-1:1);
        else if(a==SoundPane.FLOAT_ENGINE)floatSound=!floatSound;
        else if(a==SoundPane.FLOAT_BEEP)floatBeep=!floatBeep;
        else if(a>=SoundPane.VOICE&&a<SoundPane.EXHAUST)tuning.engine=SoundSettings.engineAt(a-SoundPane.VOICE);
        else if(a>=SoundPane.EXHAUST&&a<SoundPane.ADJUST)tuning.exhaust=a-SoundPane.EXHAUST;
        else if(a>=SoundPane.ADJUST&&a<SoundPane.BASS)tuning.step((a-SoundPane.ADJUST)/3,(a-SoundPane.ADJUST)%3);
        else if(a>=SoundPane.BASS&&a<SoundPane.BASS+3)tuning.bass=a==SoundPane.BASS+1?SoundSettings.BASS_DEFAULT:
            clampI(tuning.bass+(a==SoundPane.BASS?-1:1),0,SoundSettings.BASS_HZ.length-1);
        else if(a==SoundPane.LOUD)tuning.loud=!tuning.loud;
        else if(a>=SoundPane.SPEAKERS&&a<=SoundPane.SPEAKERS+SoundSettings.SPLIT)tuning.speakers=a-SoundPane.SPEAKERS;
        else if(a==SoundPane.RESET)tuning.reset();
        else if(a>=SoundPane.BEEP_VOL&&a<SoundPane.BEEP_VOL+3)beepVol=step(beepVol,a-SoundPane.BEEP_VOL,ShiftGuide.Beep.MAX_VOL);
        else if(a>=SoundPane.FX_VOL&&a<SoundPane.FX_VOL+3)fxVol=step(fxVol,a-SoundPane.FX_VOL,200);
        else if(a>=SoundPane.CHIME&&a<SoundPane.CHIME+3)
            SpeedChime.kmh=SpeedChime.step(SpeedChime.kmh,a==SoundPane.CHIME+1?0:a==SoundPane.CHIME?1:2);
        else{
            if(a==SoundPane.BEEP_SOUND)pickSound(a,"알림 소리",SettingsPanel.BEEP_SOUNDS,beepSound);
            else if(a==SoundPane.BEEP_RPM+1){
                int min=ShiftGuide.Beep.MIN_RPM,step=ShiftGuide.Beep.STEP;
                String[] names=new String[(ShiftGuide.MAX-min)/step+1];
                for(int i=0;i<names.length;i++)names[i]=(min+i*step)+" RPM";
                pickSound(a,"변속음 RPM",names,(ShiftGuide.Beep.target(beepRpm,shiftTarget)-min)/step);
            }
            else if(a==SoundPane.DOWN_SCOPE)pickSound(a,"다운시프트음",SettingsPanel.DOWN_SCOPES,downScope+1);
            else if(a>=SoundPane.DOWN_SOUND&&a<SoundPane.DOWN_SOUND+3){
                int k=a-SoundPane.DOWN_SOUND;
                String[] names=new String[SettingsPanel.BEEP_SOUNDS.length+1];
                names[0]="끔";System.arraycopy(SettingsPanel.BEEP_SOUNDS,0,names,1,names.length-1);
                pickSound(a,SettingsPanel.DOWN_NAMES[k],names,downSounds[k]+1);
            }else if(a==SoundPane.CHIME_SOUND)pickSound(a,"차임 소리",SpeedChime.NAMES,SpeedChime.sound);
            else if(a==SoundPane.YIELD)pickSound(a,"안내·통화 양보",SettingsPanel.SOUND_YIELDS,EngineSound.yieldMode);
            else if(a==SoundPane.BOOST)pickSound(a,"속도 따라 키우기",SettingsPanel.SOUND_BOOSTS,EngineSound.boostLevel);
            return;
        }
        applySound();
    }
    private static int step(int v,int zone,int hi){return zone==0?Math.max(0,v-10):zone==2?Math.min(hi,v+10):70;}
    private void pickSound(final int action,String title,String[] names,int at){
        if(activity.isFinishing())return;
        new android.app.AlertDialog.Builder(activity).setTitle(UiText.t(title)).setSingleChoiceItems(UiText.list(names),at,new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){
            d.dismiss();
            if(action==SoundPane.BEEP_SOUND){beepSound=w;beep.play(mix(),w,beepVol/100f);}
            else if(action==SoundPane.BEEP_RPM+1)beepRpm=ShiftGuide.Beep.MIN_RPM+w*ShiftGuide.Beep.STEP;
            else if(action==SoundPane.DOWN_SCOPE)downScope=w-1;
            else if(action>=SoundPane.DOWN_SOUND&&action<SoundPane.DOWN_SOUND+3){
                downSounds[action-SoundPane.DOWN_SOUND]=w-1;if(w>0)beep.play(mix(),w-1,beepVol/100f);
            }else if(action==SoundPane.YIELD){if(w!=EngineSound.yieldMode){EngineSound.yieldMode=w;sound.play(-1);}}
            else if(action==SoundPane.BOOST)EngineSound.boostLevel=w;
            else if(action==SoundPane.CHIME_SOUND){SpeedChime.sound=w;beep.playChime(mix(),w,fxVol/100f);}
            applySound();}})
            .setNegativeButton(UiText.t("취소"),null).show();
    }
    private void floatAction(int a){
        boolean off=FloatPanel.shape==FloatPanel.OFF;int shape=off?FloatPanel.lastShape:FloatPanel.shape;
        boolean wasPlayer=FloatPanel.musicOnly(shape,FloatPanel.count);
        if(a==SettingsPanel.F_ON){if(off)FloatPanel.shape=FloatPanel.lastShape;}
        else if(a==SettingsPanel.F_OFF){if(!off){FloatPanel.lastShape=FloatPanel.shape;FloatPanel.shape=FloatPanel.OFF;}}
        else if(a>=SettingsPanel.F_PRESET&&a<SettingsPanel.F_PRESET+SettingsPanel.PRESET_NAMES.length)FloatPanel.applyPreset(a-SettingsPanel.F_PRESET);
        else if(a==SettingsPanel.F_SHAPE)pickShape();
        else if(a>=SettingsPanel.F_COUNT&&a<SettingsPanel.F_COUNT+10){int[] cs=FloatPanel.counts(shape);int i=a-SettingsPanel.F_COUNT;if(i<cs.length)FloatPanel.count=cs[i];}
        else if(a>=SettingsPanel.F_SIZE&&a<SettingsPanel.F_SIZE+FloatPanel.SIZE_NAMES.length)FloatPanel.size=a-SettingsPanel.F_SIZE;
        else if(a>=SettingsPanel.F_ALPHA&&a<SettingsPanel.F_ALPHA+FloatPanel.ALPHA_NAMES.length)FloatPanel.alpha=a-SettingsPanel.F_ALPHA;
        else if(a==SettingsPanel.F_FOLLOW){if(!FloatPanel.round(shape))FloatPanel.skin=FloatPanel.AUTO;}
        else if(a==SettingsPanel.F_N_STYLE){if(!FloatPanel.round(shape))FloatPanel.skin=FloatPanel.N_STYLE;}
        else if(a>=SettingsPanel.F_CONTENT&&a<SettingsPanel.F_CONTENT+FloatPanel.CONTENT_NAMES.length)FloatPanel.selectContent(a-SettingsPanel.F_CONTENT);
        else if(a==SettingsPanel.F_OWN){if(!FloatPanel.round(shape)){
            if(FloatPanel.skin==FloatPanel.N_STYLE)FloatPanel.skin=0;
            else if(FloatPanel.skin==FloatPanel.AUTO)FloatPanel.setActiveSkin(FloatPanel.skinNow());}}
        else if(a>=SettingsPanel.F_DN&&a<SettingsPanel.F_DN+3){if(!FloatPanel.round(shape)){FloatPanel.skin=0;FloatPanel.dn=a-SettingsPanel.F_DN;}}
        else if(a==SettingsPanel.F_SKIN_DAY||a==SettingsPanel.F_SKIN_NIGHT)pickSkin(a==SettingsPanel.F_SKIN_DAY);
        else if(a==SettingsPanel.F_CELLS&&!wasPlayer)pickCells();
        else if(a==SettingsPanel.F_MUSIC){if(shape!=FloatPanel.MUSIC)FloatPanel.musicStrip=!FloatPanel.musicStrip;}
        else if(a==SettingsPanel.F_HIDE)FloatPanel.hideButton=!FloatPanel.hideButton;
        int s2=FloatPanel.shape==FloatPanel.OFF?FloatPanel.lastShape:FloatPanel.shape;FloatPanel.count=FloatPanel.fitCount(s2,FloatPanel.count);
        if(!wasPlayer&&FloatPanel.musicOnly(s2,FloatPanel.count))FloatPanel.size=playerSize(ui());
    }
    private void choose(String title,String[] names,int selected,final IntPick pick){
        if(activity.isFinishing())return;
        new android.app.AlertDialog.Builder(activity).setTitle(title).setSingleChoiceItems(names,selected,new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){
            d.dismiss();pick.pick(w);android.content.SharedPreferences.Editor e=ui().edit();saveFloat(e);e.apply();invalidate();}})
            .setNegativeButton(UiText.t("취소"),null).show();
    }
    private interface IntPick{void pick(int i);}
    private void pickShape(){
        final int[] forms=FloatPanel.FORMS;String[] names=new String[forms.length];int at=-1;int cur=FloatPanel.shape==FloatPanel.OFF?FloatPanel.lastShape:FloatPanel.shape;
        for(int i=0;i<forms.length;i++){names[i]=UiText.t(FloatPanel.SHAPE_NAMES[forms[i]]);if(forms[i]==cur)at=i;}
        choose(UiText.t("모양"),names,at,new IntPick(){public void pick(int i){int f=forms[i];if(FloatPanel.shape==FloatPanel.OFF)FloatPanel.lastShape=f;else FloatPanel.shape=f;forgetFloatOverride(ui().edit()).apply();FloatPanel.count=FloatPanel.fitCount(f,FloatPanel.count);}});
    }
    private void pickSkin(final boolean day){
        choose(UiText.t(day?"낮 색감":"밤 색감"),UiText.list(FloatPanel.SKIN_NAMES),day?FloatPanel.skinDay:FloatPanel.skinNight,new IntPick(){public void pick(int i){if(day)FloatPanel.skinDay=i;else FloatPanel.skinNight=i;if(FloatPanel.skin<0)FloatPanel.skin=0;}});
    }
    private void pickCells(){
        int shape=FloatPanel.shape==FloatPanel.OFF?FloatPanel.lastShape:FloatPanel.shape;final int u=FloatPanel.used(shape,FloatPanel.count);
        String[] names=new String[u];VehicleProfile prof=DATA.profile();
        for(int k=0;k<u;k++){
            int id=FloatPanel.cells[k];
            names[k]=id<0?UiText.t("자동")+" ("+UiText.t(FloatPanel.name(FloatPanel.resolve(id,k,prof)))+")":UiText.t(FloatPanel.name(id));
        }
        cellPicker.slots(UiText.t("내 구성 편집"),names,-1,new TilePicker.Pick(){public void pick(final int k){
            cellPicker.open(UiText.t("칸")+" "+(k+1),DATA.profile(),false,true,FloatPanel.cells[k],new TilePicker.Pick(){public void pick(int sig){
                FloatPanel.selectContent(FloatPanel.CUSTOM);FloatPanel.cells[k]=sig;android.content.SharedPreferences.Editor e=ui().edit();saveFloat(e);e.apply();invalidate();
            }});
        }});
    }

    // ---- 기록: runs and peaks use the selected speed; existing mode prefers rear wheel input. ----
    private static void feedStats(long now){
        if(stats==null)return;
        float boost=trackBoost?f(DATA.sample(Telemetry.BOOST,now)):Float.NaN;
        if(!learnGears&&!stats.needsAcceleration()){
            stats.peaks(now,Float.NaN,boost);return;
        }
        Telemetry.Sample sp=DATA.travelSpeed(now);
        float speed=sp.valid&&sp.ageMs<=1000?sp.value:Float.NaN;
        long at=Float.isNaN(speed)?statsSpeedAt:now-sp.ageMs;
        if(!Float.isNaN(speed))statsSpeedAt=at;
        float rpm=learnGears||stats.needsRpm()?f(DATA.sample(0,now)):Float.NaN;
        if(stats.needsAcceleration()){
            Telemetry.Sample lat=DATA.sample(11,now),lon=DATA.sample(12,now);
            float coolant=stats.needsCooling()?f(DATA.sample(2,now)):Float.NaN;
            float pedal=stats.needsPedal()?f(DATA.sample(9,now)):Float.NaN;
            stats.update(now,speed,at,rpm,boost,f(lat),f(lon),now-lon.ageMs,coolant,pedal);
        }else stats.peaks(now,speed,boost);
        if(learnGears){Telemetry.Sample g=DATA.sample(8,now);stats.gear(now,g.valid?g.value:Float.NaN,rpm,speed);}   // learned ratios: 람다 / 타코 downshift targets
    }
    private static float f(Telemetry.Sample s){return s.valid&&s.ageMs<=1000?s.value:Float.NaN;}

    // ---- 설정 백업 (SettingsBackup, from the i30 PD build): a file on the head unit's storage, which 삭제 does not remove ----
    private static volatile String backupWritten;
    private static java.io.File backupFile(){return new java.io.File(new java.io.File(android.os.Environment.getExternalStorageDirectory(),SettingsBackup.DIR),SettingsBackup.FILE);}
    private void refreshBackupTime(){
        try{java.io.File f=backupFile();settingsState.backupTime=f.isFile()?new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",java.util.Locale.US).format(new java.util.Date(f.lastModified())):"";}
        catch(RuntimeException e){settingsState.backupTime="";}
    }
    static void backupSave(android.content.Context context){backupSave(context,null);}
    /** Writes settings when something changed, excluding the temporary taxi trip. Not before the restore question is
     *  settled (ASKED): a fresh install would overwrite the backup with its defaults. */
    static void backupSave(android.content.Context context,final Runnable done){
        final android.content.Context c=context.getApplicationContext();
        if(!c.getSharedPreferences(SettingsBackup.PREFS,0).getBoolean(SettingsBackup.ASKED,false)){if(done!=null)done.run();return;}
        java.util.Map<String,java.util.Map<String,?>> all=new java.util.TreeMap<String,java.util.Map<String,?>>();
        String[] files=new java.io.File(c.getApplicationInfo().dataDir,"shared_prefs").list();
        if(files!=null)for(String n:files)if(n.endsWith(".xml")){
            String name=n.substring(0,n.length()-4);
            if(!TaxiSession.PREFS.equals(name))all.put(name,c.getSharedPreferences(name,0).getAll());
        }
        final String text=SettingsBackup.text(all);if(text.equals(backupWritten)){if(done!=null)done.run();return;}
        new Thread(new Runnable(){public void run(){
            try{SettingsBackup.write(backupFile(),text);backupWritten=text;}
            catch(Exception e){com.veloster.diagnostics.ErrorLog.record("settings_backup",e);android.util.Log.w("VehicleDash","settings backup not written: "+e);}
            if(done!=null)done.run();
        }},"SettingsBackup").start();
    }
    private static boolean backupRestore(android.content.Context c){
        try{java.util.Map<String,java.util.Map<String,Object>> all=SettingsBackup.values(SettingsBackup.read(backupFile()));if(all.isEmpty())return false;
            for(java.util.Map.Entry<String,java.util.Map<String,Object>> f:all.entrySet()){
                if(TaxiSession.PREFS.equals(f.getKey()))continue;
                android.content.SharedPreferences.Editor ed=c.getSharedPreferences(f.getKey(),0).edit().clear();
                for(java.util.Map.Entry<String,Object> v:f.getValue().entrySet()){Object o=v.getValue();
                    if(o instanceof Integer)ed.putInt(v.getKey(),(Integer)o);else if(o instanceof Boolean)ed.putBoolean(v.getKey(),(Boolean)o);
                    else if(o instanceof Float)ed.putFloat(v.getKey(),(Float)o);else if(o instanceof Long)ed.putLong(v.getKey(),(Long)o);else ed.putString(v.getKey(),(String)o);}
                ed.commit();}
            c.getSharedPreferences(SettingsBackup.PREFS,0).edit().putBoolean(SettingsBackup.ASKED,true).commit();return true;
        }catch(Exception e){com.veloster.diagnostics.ErrorLog.record("settings_restore",e);android.util.Log.w("VehicleDash","settings backup not restored: "+e);return false;}
    }
    /** Every component read its settings at start: a new process reads the restored ones. */
    private void restoreAndRestart(){
        if(!backupRestore(activity)){Toast.makeText(activity,UiText.t("저장해 둔 설정을 읽지 못했습니다."),Toast.LENGTH_LONG).show();return;}
        restartAfterRestore();
    }
    // Keep the original key so an explicit off survives upgrades. Both entry points
    // load it before starting the shared receiver, including a floating-only boot.
    private static final String TYRE_PREF="tyre_temperature_trial";
    public static void loadTyreTemperature(android.content.SharedPreferences prefs){
        try{DATA.enableTyreTemperature(prefs.getBoolean(TYRE_PREF,true));}
        catch(ClassCastException invalid){DATA.enableTyreTemperature(false);}
    }
    public static void loadSpeedSource(android.content.SharedPreferences prefs){
        int mode;
        try{mode=prefs.getInt(SpeedSource.PREF,SpeedSource.EXISTING);}
        catch(ClassCastException invalid){mode=SpeedSource.EXISTING;}
        selectSpeedSource(mode);
    }
    private static void selectSpeedSource(int mode){
        if(DATA.speedSource(mode,SystemClock.elapsedRealtime())){
            statsSpeedAt=0;
            if(stats!=null)stats.speedSourceChanged();
        }
    }
    public static Telemetry webTelemetry(){return DATA;}
    public static Activity webOwner(){
        VehicleDash dash=current.get();
        return dash!=null&&dash.resumed&&!dash.activity.isFinishing()&&!DATA.rearCamera()?dash.activity:null;
    }
    public static void restartWeb(Activity owner){
        VehicleDash dash=current.get();
        if(dash!=null&&dash.activity==owner)dash.restartAfterRestore();
    }
    private void restartAfterRestore(){
        android.content.Intent again=activity.getPackageManager().getLaunchIntentForPackage(activity.getPackageName());
        ((android.app.AlarmManager)activity.getSystemService(android.content.Context.ALARM_SERVICE)).set(android.app.AlarmManager.ELAPSED_REALTIME,SystemClock.elapsedRealtime()+500,
            android.app.PendingIntent.getActivity(activity,0,again,android.app.PendingIntent.FLAG_CANCEL_CURRENT));
        activity.finish();System.exit(0);
    }
    /** A fresh install (ASKED not set) that finds a backup asks once whether to put it back; with none there is nothing to ask. */
    private void backupOffer(){
        final android.content.SharedPreferences p=activity.getSharedPreferences(SettingsBackup.PREFS,0);
        if(p.getBoolean(SettingsBackup.ASKED,false)){com.veloster.dashboard.SetupGuide.offer(activity);return;}
        long at=0;try{java.io.File f=backupFile();if(f.isFile()&&f.length()>0)at=f.lastModified();}catch(RuntimeException e){/* no storage */}
        if(at==0){p.edit().putBoolean(SettingsBackup.ASKED,true).apply();com.veloster.dashboard.SetupGuide.offer(activity);return;}
        String when=new java.text.SimpleDateFormat("yyyy-MM-dd HH:mm",java.util.Locale.US).format(new java.util.Date(at));
        android.app.AlertDialog offer=new android.app.AlertDialog.Builder(activity).setTitle(UiText.t("저장해 둔 설정이 있습니다"))
            .setMessage(String.format(UiText.t("전에 쓰던 화면 배치 · 테마 · 플로팅 창 설정입니다. %s 저장"),when))
            .setPositiveButton(UiText.t("설정 되돌리기"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){restoreAndRestart();}})
            .setNegativeButton(UiText.t("새로 시작"),new android.content.DialogInterface.OnClickListener(){public void onClick(android.content.DialogInterface d,int w){p.edit().putBoolean(SettingsBackup.ASKED,true).apply();}}).create();
        offer.setOnDismissListener(new android.content.DialogInterface.OnDismissListener(){public void onDismiss(android.content.DialogInterface d){com.veloster.dashboard.SetupGuide.offer(activity);}});
        offer.show();
    }

    // ---- 플로팅 창 (FloatPanel, from the i30 PD build): choices kept in pit_vehicle_ui, read by FloatService too ----------
    public static void loadFloat(android.content.SharedPreferences p){
        try{int shape=p.getInt("float_shape",FloatPanel.OFF),size=p.getInt("float_size",1);
            FloatPanel.shape=shape>=FloatPanel.OFF&&shape<=FloatPanel.LAST_SHAPE?shape:FloatPanel.OFF;FloatPanel.size=Math.max(0,Math.min(FloatPanel.SIZES.length-1,size));
            FloatPanel.hideButton=p.getBoolean("float_hide_button",false);FloatPanel.musicStrip=p.getBoolean("float_music_strip",false);
            int last=p.getInt("float_last_shape",FloatPanel.CARD);FloatPanel.lastShape=last>=FloatPanel.CARD&&last<=FloatPanel.LAST_SHAPE?last:FloatPanel.CARD;
            FloatPanel.count=FloatPanel.restoredCount(FloatPanel.shape==FloatPanel.OFF?FloatPanel.lastShape:FloatPanel.shape,p.getInt("float_count",4));
            int al=p.getInt("float_alpha",1),skn=p.getInt("float_skin",p.contains("float_shape")?FloatPanel.AUTO:FloatPanel.N_STYLE),dn=p.getInt("float_dn",DayNight.AUTO),sd=p.getInt("float_skin_day",FloatSkin.WHITE),sn=p.getInt("float_skin_night",0);
            FloatPanel.alpha=al>=0&&al<FloatPanel.ALPHA_NAMES.length?al:1;
            FloatPanel.skin=skn==FloatPanel.N_STYLE?skn:skn<0||skn>=FloatPanel.skinCount()?FloatPanel.AUTO:0;
            FloatPanel.selectContent(p.getInt("float_content",FloatPanel.CUSTOM));
            FloatPanel.dn=dn>=DayNight.AUTO&&dn<=DayNight.NIGHT?dn:DayNight.AUTO;
            FloatPanel.skinDay=sd>=0&&sd<FloatPanel.skinCount()?sd:FloatSkin.WHITE;FloatPanel.skinNight=sn>=0&&sn<FloatPanel.skinCount()?sn:0;
            FloatPanel.corner=FloatPanel.CORNER_THEME;FloatPanel.color=FloatPanel.COLOR_THEME;
            FloatPanel.screen=DashboardPage.normalize(p.getInt("dashboard_page",DashboardPage.OVERVIEW));
            FloatPanel.shiftTarget=p.getInt("shift_target",0);
            if(current.get()==null)Theme.select(p.getString("theme","n"));   // the window started at boot, before the dashboard
            for(int k=0;k<FloatPanel.MAX_CELLS;k++){int v=p.getInt("float_cell_"+k,-1);FloatPanel.cells[k]=!Telemetry.noSource(v)||FloatPanel.pseudo(v)?v:-1;int g=p.getInt("float_graph_"+k,0);FloatPanel.graphs[k]=g>=0&&g<FloatPanel.GRAPH_NAMES.length?g:0;}}
        catch(ClassCastException e){FloatPanel.shape=FloatPanel.OFF;}
    }
    /** Picking a new configuration in settings replaces the layout recalled by the overlay's “My layout”. */
    private static android.content.SharedPreferences.Editor forgetFloatOverride(android.content.SharedPreferences.Editor e){
        return e.remove("float_saved_shape").remove("float_saved_count").remove("float_saved_size");
    }
    /** The music-only player remembers its own scale across preset and overlay switches. */
    public static int playerSize(android.content.SharedPreferences p){
        int z=p.getInt("float_music_size",1);
        return z>=0&&z<FloatPanel.SIZES.length?z:1;
    }
    public static void saveFloatLayout(android.content.SharedPreferences.Editor e,int shape,int count,int size){
        e.putInt("float_shape",shape).putInt("float_count",count).putInt("float_size",size);
        if(FloatPanel.musicOnly(shape==FloatPanel.OFF?FloatPanel.lastShape:shape,count))e.putInt("float_music_size",size);
    }
    private static void saveFloat(android.content.SharedPreferences.Editor e){
        saveFloatLayout(e,FloatPanel.shape,FloatPanel.count,FloatPanel.size);
        e.putBoolean("float_hide_button",FloatPanel.hideButton).putBoolean("float_music_strip",FloatPanel.musicStrip)
         .putInt("float_content",FloatPanel.content).putInt("float_last_shape",FloatPanel.lastShape).putInt("float_alpha",FloatPanel.alpha).putInt("float_skin",FloatPanel.skin)
         .putInt("float_dn",FloatPanel.dn).putInt("float_skin_day",FloatPanel.skinDay).putInt("float_skin_night",FloatPanel.skinNight);
        for(int k=0;k<FloatPanel.MAX_CELLS;k++)e.putInt("float_cell_"+k,FloatPanel.cells[k]).putInt("float_graph_"+k,FloatPanel.graphs[k]);
    }
    private static final Telemetry.Sample[] FLOAT_Q=new Telemetry.Sample[Telemetry.LABELS.length];
    private static final Telemetry.Sample NONE_SAMPLE=new Telemetry.Sample(Float.NaN,false,false,false,false,Long.MAX_VALUE);
    /** Only the signals the floating window's n cells show, in an array indexed by signal that is reused (main thread only). */
    public static Telemetry.Sample[] floatSamples(int n){long now=SystemClock.elapsedRealtime();VehicleProfile prof=DATA.profile();
        if(FLOAT_Q[FLOAT_Q.length-1]==null)java.util.Arrays.fill(FLOAT_Q,NONE_SAMPLE);
        for(int k=0;k<n;k++){int sig=FloatPanel.signal(k,prof);
            if(FloatPanel.quad(sig)){
                for(int w=0;w<4;w++){
                    int s=FloatPanel.quadSig(sig,w);FLOAT_Q[s]=DATA.displaySample(s,now);
                    if(sig==FloatPanel.QUAD_P)FLOAT_Q[Telemetry.TIRE_TEMP_FL+w]=DATA.displaySample(Telemetry.TIRE_TEMP_FL+w,now);
                }
            }else if(sig>=0&&sig<FLOAT_Q.length){
                FLOAT_Q[sig]=DATA.displaySample(sig,now);
                if(Telemetry.tyrePressure(sig)){
                    int heat=Telemetry.TIRE_TEMP_FL+sig-Telemetry.TPMS_FL;
                    FLOAT_Q[heat]=DATA.displaySample(heat,now);
                }
            }
        }
        if(n==0)return FLOAT_Q; // the player has no vehicle fields or shift border
        FLOAT_Q[0]=DATA.displaySample(0,now);FLOAT_Q[7]=DATA.displaySample(7,now);FLOAT_Q[8]=DATA.displaySample(8,now);return FLOAT_Q;}
    public static VehicleProfile profileNow(){return DATA.profile();}
    private static ArtworkLoader floatArt;
    /** The floating window shows the track: keep the media receiver up on the application context while the dashboard is away. */
    public static void floatMusic(android.content.Context c,boolean on){
        if(on){mediaReceiver.start(c.getApplicationContext());if(floatArt==null)floatArt=new ArtworkLoader(c.getApplicationContext(),null);floatArt.open();return;}
        if(floatArt!=null){floatArt.close();floatArt=null;FloatPanel.music(null,null);}
        VehicleDash d=current.get();
        if(d!=null&&d.resumed)d.syncMedia();
        else if((DashboardPage.pinnedMask()&MEDIA_PAGES)==0)stopMedia();
        else mediaReceiver.stop();
    }
    public static MediaState.Snapshot floatTrack(){MediaState.Snapshot t=mediaState.snapshot(SystemClock.elapsedRealtime());if(floatArt!=null)floatArt.request(t);return t;}
    public static android.graphics.Bitmap floatArtwork(){return floatArt==null?null:floatArt.bitmap();}
    /** The rear camera is showing: the floating window steps aside. */
    public static boolean rearCamera(){return DATA.rearCamera();}
    public static boolean factoryCamera(){return DATA.factoryView();}
    /** Keeps feeding this drive's runs while only the floating window is up. */
    public static void floatTick(){feedStats(SystemClock.elapsedRealtime());soundTick();}
    /** The floating window went away: the engine sound stops with it unless the dashboard is back. */
    public static void floatGone(){floatUp=false;soundTick();}
}
