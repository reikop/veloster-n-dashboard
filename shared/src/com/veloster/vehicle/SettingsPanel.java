package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.Locale;

/**
 * 설정 (header gear): categories on the left, the chosen pane on the right, over the dashboard body. Draws and
 * hit-tests only; VehicleDash applies the returned action codes, saves them and opens the dialogs. Panes:
 * 화면 (show, hide and order the screens), 테마, 플로팅 (the floating window), 기록 (기록실), 백업 (settings backup), 글꼴
 * (the navigation's system font: FontManager) and 정보 (version, credits and the USB debugging switch from My Apps). The features follow the i30 PD build's settings (sung9155/i30-pd-dashboard, MIT); the layout is this build's.
 */
public final class SettingsPanel {
    public static final int SCREENS=0,LANGUAGE=1,THEME=2,FLOAT=3,DRIVE=4,SOUND=5,RECORDS=6,BACKUP=7,FONT=8,NAVI=9,INFO=10,SPEED=11,CATS=12;
    public static final String[] CAT_NAMES={"화면","Language","테마","플로팅","주행 모드","사운드","기록","백업","글꼴","내비","정보","차속"};
    public static final String[] LANGUAGE_CODES={"auto","ko","en"},LANGUAGE_NAMES={"System","한국어","English"};
    public static final String[] THEME_NAMES={"N","레드","와인","코퍼","앰버","샴페인","네이비","람보","그린","세이지","에메랄드","틸","아이스","그라파이트","BMW","나이트","퍼플","마젠타","로즈","모노"};
    public static final String[] PRESET_NAMES={"기본","가로형","소형","레이스","음악만"};
    public static final String[] DN_NAMES={"자동","낮","밤"};
    // Action codes returned by hit().
    public static final int NONE=-1,CAT=100,SCREEN_TOGGLE=200,SCREEN_UP=300,SCREEN_DOWN=400,THEME_PICK=600,
        F_ON=700,F_OFF=701,F_SHAPE=702,F_PRESET=710,F_COUNT=720,F_SIZE=730,F_ALPHA=740,F_FOLLOW=750,F_OWN=751,F_N_STYLE=752,F_CONTENT=790,F_DN=760,
        F_SKIN_DAY=770,F_SKIN_NIGHT=771,F_CELLS=772,F_MUSIC=780,F_HIDE=781,R_LIST=800,R_CLEAR=801,B_SAVE=900,B_RESTORE=901,
        D_COLOR_ON=1000,D_COLOR_OFF=1001,D_SCREEN_ON=1002,D_SCREEN_OFF=1003,D_TYRE_ON=1004,D_TYRE_OFF=1005,D_TARGET=1010,
        S_ENGINE_ON=1100,S_ENGINE_OFF=1101,S_ENGINE=1102,S_VOL=1110,S_BEEP_ON=1120,S_BEEP_OFF=1121,S_BEEP_SOUND=1122,S_BEEP_VOL=1130,
        S_CHIME_KMH=1140,S_CHIME_SOUND=1141,S_FX_VOL=1150,S_FLOAT_ENGINE=1160,S_FLOAT_BEEP=1161,S_TEST_BEEP=1170,S_TEST_CHIME=1171,S_YIELD=1172,S_BOOST=1173,S_PACK=1174,
        U_ON=1200,U_OFF=1201,SETUP_GUIDE=1202,FONT_UP=1300,FONT_DOWN=1301,FONT_SCAN=1302,FONT_APPLY=1303,FONT_REBOOT=1304,FONT_PICK=1310,
        N_OSD_ON=1400,N_OSD_OFF=1401,N_TURN_ON=1402,N_TURN_OFF=1403,N_MINI_ON=1404,N_MINI_OFF=1405,N_SAFE_ON=1430,N_SAFE_OFF=1431,N_NEON_ON=1432,N_NEON_OFF=1433,N_ALPHA=1410,N_PATCH_INSTALL=1420,N_PATCH_REMOVE=1421,LANGUAGE_PICK=1500,SPEED_PICK=1600;
    /** 내비 → 내비 패치 states (NaviPatchStatus order): no navigation, not installed, installed, older patch (still
     *  working, update offered), another update, factory navigation changed (must patch again). */
    public static final String[] NAVI_PATCH_STATES={"순정 내비를 찾지 못했습니다","설치 안 됨","설치됨","패치됨 · 업데이트 필요","다른 업데이트가 설치되어 있습니다","순정 내비가 바뀌었습니다 · 다시 설치하세요"};
    /** The patch version this dashboard installs (NaviPatcher.VERSION, set by VehicleDash). */
    public static volatile int naviPatchLatest;
    /** 내비 → 투명도: the alerts' and the turn card's opacity (VehicleDash.naviAlpha), opaque first: they are safety notices. */
    public static final String[] NAVI_ALPHA_NAMES={"불투명","진하게","보통","연하게"};
    public static final int[] NAVI_ALPHAS={255,217,178,128};
    /** Recorded profiles, in the recording pack's stable ID order. */
    public static final String[] SOUND_ENGINES=RecordedEngine.NAMES;
    /** 안내·통화 양보 (SoundYield.OFF, DUCK, STOP) and 속도 따라 키우기 (SoundYield.speedBoost levels 0..3), from i30 PD v1.18.0. */
    public static final String[] SOUND_YIELDS={"끔","안내 때 줄이기","안내 때 멈추기"},SOUND_BOOSTS={"끔","약 (+3 dB)","중 (+6 dB)","강 (+9 dB)"};
    public static final String[] BEEP_SOUNDS={"삐빅","삑","상승 3음","레이스 버저","틱틱",
        "삐빅 · 3번","삐빅 · 4번 빠르게","연타 · 5번","삐빅 · 낮게","삐빅 · 높게","두 번 · 길고 짧게","상승 2음","하강 2음","하강 3음","빠른 상승 4음","5도 위로","옥타브 위로","맑은 차임","두 음 차임","낮은 차임","유리 톡","디지털 3틱","짧은 펄스 · 낮게","긴 비프","낮은 톤"};

    // ---- geometry (800 x 480) ------------------------------------------------------------------------------------
    static final float PANE_L=180,PANE_R=782,TOP=60,BOTTOM=472;
    /** The category column: every change saves at once, so there is no 완료 (the header gear, a tab or the back key
     *  closes 설정). The buttons share the column, between 40 and 52 px each; past what fits at 40 the column scrolls. */
    static final float CAT_L=18,CAT_R=166,CAT_T=60,CAT_B=468,CAT_GAP=4,CAT_MIN_H=40,CAT_MAX_H=52;
    static final float CAT_STEP=(float)Math.floor(Math.max(CAT_MIN_H+CAT_GAP,Math.min(CAT_MAX_H+CAT_GAP,(CAT_B-CAT_T+CAT_GAP)/CATS))),CAT_H=CAT_STEP-CAT_GAP;
    /** The screen list in three columns: every screen and the favourites line. Nine rows end at 452, above the note at
     *  470. A 28th row would leave the pane: past that it needs a fourth column or scrolling. */
    static final int ROWS=(DashboardPage.COUNT+1+2)/3;
    static final float ROW_T=60,ROW_H=40,ROW_STEP=44,ARROW_W=34,COL_W=(PANE_R-PANE_L-2*10)/3;
    static float rowL(int i){return PANE_L+(i/ROWS)*(COL_W+10);}
    static float upL(int i){return rowL(i)+COL_W-2*ARROW_W-6;}
    static float downL(int i){return rowL(i)+COL_W-ARROW_W;}
    static final int THEME_COLS=5;
    static final float TILE_W=(PANE_R-PANE_L-(THEME_COLS-1)*8)/THEME_COLS,TILE_H=94;
    static final float F_ROW_T=62,F_ROW_H=36,F_ROW_STEP=41,F_LABEL_W=88,F_CTRL_L=PANE_L+F_LABEL_W,F_CTRL_R=560,PREVIEW_L=572,PREVIEW_T=62,PREVIEW_B=378;
    static final float TOGGLE_T1=386,TOGGLE_T2=430,TOGGLE_H=38;
    /** 사운드: the 양보 and 속도 buttons at the top of the right column. */
    static final float YIELD_T=PREVIEW_T,BOOST_T=PREVIEW_T+F_ROW_STEP,PACK_T=BOOST_T+F_ROW_STEP+8;
    /** 정보: the USB debugging ON / OFF buttons (the same OEM request as My Apps → USB 디버깅). */
    static final float USB_T=402,USB_H=44,USB_W=170,USB_OFF_L=PANE_R-USB_W,USB_ON_L=USB_OFF_L-8-USB_W;
    static final float GUIDE_T=350,GUIDE_H=40;
    /** 글꼴: the list (six rows a page) on the left, the preview and the state on the right, apply / reboot below. */
    public static final int FONT_ROWS=6;
    static final float FL_R=470,FL_ROW_H=46,FL_STEP=50,FB_T=366,FB_H=38,FP_L=482,FP_B=300,FS_T=308,FS_B=404,FA_T=414,FA_H=44,FA_SPLIT=640;
    static float fontRow(int i){return TOP+2+i*FL_STEP;}

    static boolean in(float x,float y,float l,float t,float r,float b){return x>=l&&x<=r&&y>=t&&y<=b;}
    static float catTop(int i){return CAT_T+i*CAT_STEP;}
    /** How far the category column scrolls (0 while every category fits). */
    public static float catMaxScroll(){return Math.max(0,CATS*CAT_STEP-CAT_GAP-(CAT_B-CAT_T));}
    public static float clampCatScroll(float v){return Math.max(0,Math.min(catMaxScroll(),v));}
    /** True on the category column (a drag there scrolls it). */
    public static boolean inCats(float x,float y){return x<PANE_L-6&&y>=CAT_T&&y<=CAT_B;}
    /** The scroll that shows category i whole, starting from scroll. */
    public static float revealCat(int i,float scroll){
        float t=catTop(i)-CAT_T,b=t+CAT_H;
        if(t<scroll)scroll=t;else if(b>scroll+CAT_B-CAT_T)scroll=b-(CAT_B-CAT_T);
        return clampCatScroll(scroll);}
    static float rowTop(int i){return ROW_T+(i%ROWS)*ROW_STEP;}
    static float tileL(int i){return PANE_L+(i%THEME_COLS)*(TILE_W+8);}
    static float tileT(int i){return TOP+2+(i/THEME_COLS)*(TILE_H+8);}
    static float fRow(int i){return F_ROW_T+i*F_ROW_STEP;}
    /** n equal chips across the control column of a floating row. */
    static float chipL(int i,int n){float w=(F_CTRL_R-F_CTRL_L-(n-1)*6)/n;return F_CTRL_L+i*(w+6);}
    static float chipW(int n){return (F_CTRL_R-F_CTRL_L-(n-1)*6)/n;}

    /** The action under (x, y) for the open category, or NONE. */
    public static int hit(int cat,float x,float y){return hit(cat,0,x,y);}
    /** The same with the category column scrolled by catScroll. */
    public static int hit(int cat,float catScroll,float x,float y){
        if(y>=CAT_T&&y<=CAT_B)for(int i=0;i<CATS;i++){float t=catTop(i)-catScroll;if(in(x,y,CAT_L,t,CAT_R,t+CAT_H))return CAT+i;}
        if(x<PANE_L)return NONE;
        switch(cat){
            case SCREENS:{
                int[] o=DashboardPage.rows();
                for(int i=0;i<o.length;i++){float t=rowTop(i),b=t+ROW_H;
                    if(in(x,y,upL(i),t,upL(i)+ARROW_W,b))return SCREEN_UP+i;
                    if(in(x,y,downL(i),t,downL(i)+ARROW_W,b))return SCREEN_DOWN+i;
                    if(in(x,y,rowL(i),t,upL(i)-6,b))return SCREEN_TOGGLE+i;}
                return NONE;}
            case THEME:
                for(int i=0;i<Theme.IDS.length;i++)if(in(x,y,tileL(i),tileT(i),tileL(i)+TILE_W,tileT(i)+TILE_H))return THEME_PICK+i;
                return NONE;
            case FLOAT:return floatHit(x,y);
            case SOUND:{int a;
                if((a=chips(x,y,0,2,S_ENGINE_ON))!=NONE)return a;
                if((a=chips(x,y,1,1,S_ENGINE))!=NONE)return a;
                if((a=chips(x,y,2,3,S_VOL))!=NONE)return a;
                if((a=chips(x,y,3,2,S_BEEP_ON))!=NONE)return a;
                if(in(x,y,F_CTRL_L,fRow(4),F_CTRL_R,fRow(4)+F_ROW_H))return S_BEEP_SOUND;
                if((a=chips(x,y,5,3,S_BEEP_VOL))!=NONE)return a;
                if((a=chips(x,y,6,2,S_CHIME_KMH))!=NONE)return a;
                if((a=chips(x,y,7,3,S_FX_VOL))!=NONE)return a;
                if((a=chips(x,y,8,2,S_FLOAT_ENGINE))!=NONE)return a;
                if(in(x,y,PREVIEW_L,YIELD_T,PANE_R,YIELD_T+F_ROW_H))return S_YIELD;
                if(in(x,y,PREVIEW_L,BOOST_T,PANE_R,BOOST_T+F_ROW_H))return S_BOOST;
                if(in(x,y,PREVIEW_L+8,PACK_T,PANE_R-8,PACK_T+F_ROW_H))return S_PACK;   // shown only while the pack is missing (VehicleDash checks)
                if(in(x,y,PREVIEW_L,TOGGLE_T1,PANE_R,TOGGLE_T1+TOGGLE_H))return S_TEST_BEEP;
                if(in(x,y,PREVIEW_L,TOGGLE_T2,PANE_R,TOGGLE_T2+TOGGLE_H))return S_TEST_CHIME;
                return NONE;}
            case DRIVE:{int a;
                if(in(x,y,PREVIEW_L,TOGGLE_T1,PANE_R,TOGGLE_T1+TOGGLE_H))return D_TYRE_ON;
                if(in(x,y,PREVIEW_L,TOGGLE_T2,PANE_R,TOGGLE_T2+TOGGLE_H))return D_TYRE_OFF;
                if((a=chips(x,y,0,2,D_COLOR_ON))!=NONE)return a;
                if((a=chips(x,y,1,2,D_SCREEN_ON))!=NONE)return a;
                for(int k=0;k<DriveModes.NAMES.length;k++)if(in(x,y,F_CTRL_L,fRow(3+k),F_CTRL_R,fRow(3+k)+F_ROW_H))return D_TARGET+k;
                return NONE;}
            case SPEED:
                for(int i=0;i<SpeedSource.NAMES.length;i++)
                    if(in(x,y,PANE_L+4,110+i*62,PANE_R,162+i*62))return SPEED_PICK+i;
                return NONE;
            case RECORDS:
                if(in(x,y,PANE_L,402,PANE_L+290,446))return R_LIST;
                if(in(x,y,PANE_R-290,402,PANE_R,446))return R_CLEAR;
                return NONE;
            case BACKUP:
                if(in(x,y,PANE_L,250,PANE_L+290,294))return B_SAVE;
                if(in(x,y,PANE_R-290,250,PANE_R,294))return B_RESTORE;
                return NONE;
            case FONT:
                for(int i=0;i<FONT_ROWS;i++)if(in(x,y,PANE_L,fontRow(i),FL_R,fontRow(i)+FL_ROW_H))return FONT_PICK+i;
                if(in(x,y,PANE_L,FB_T,PANE_L+58,FB_T+FB_H))return FONT_UP;
                if(in(x,y,PANE_L+64,FB_T,PANE_L+122,FB_T+FB_H))return FONT_DOWN;
                if(in(x,y,PANE_L+128,FB_T,FL_R,FB_T+FB_H))return FONT_SCAN;
                if(in(x,y,FP_L,FA_T,FA_SPLIT-4,FA_T+FA_H))return FONT_APPLY;
                if(in(x,y,FA_SPLIT+4,FA_T,PANE_R,FA_T+FA_H))return FONT_REBOOT;
                return NONE;
            case NAVI:{int a;
                if((a=chips(x,y,0,2,N_TURN_ON))!=NONE)return a;
                if((a=chips(x,y,1,2,N_MINI_ON))!=NONE)return a;
                if((a=chips(x,y,2,2,N_SAFE_ON))!=NONE)return a;
                if((a=chips(x,y,3,2,N_OSD_ON))!=NONE)return a;
                if((a=chips(x,y,4,NAVI_ALPHA_NAMES.length,N_ALPHA))!=NONE)return a;
                if((a=chips(x,y,7,2,N_PATCH_INSTALL))!=NONE)return a;
                return NONE;}
            case INFO:
                if(in(x,y,PANE_L+16,GUIDE_T,PANE_R-16,GUIDE_T+GUIDE_H))return SETUP_GUIDE;
                if(in(x,y,USB_ON_L,USB_T,USB_ON_L+USB_W,USB_T+USB_H))return U_ON;
                if(in(x,y,USB_OFF_L,USB_T,USB_OFF_L+USB_W,USB_T+USB_H))return U_OFF;
                return NONE;
            case LANGUAGE:
                for(int i=0;i<LANGUAGE_CODES.length;i++)if(in(x,y,PANE_L+16,TOP+64+i*76,PANE_R-16,TOP+124+i*76))return LANGUAGE_PICK+i;
                return NONE;
            default:return NONE;
        }
    }
    private static int chips(float x,float y,int row,int n,int base){
        float t=fRow(row);if(y<t||y>t+F_ROW_H)return NONE;
        for(int i=0;i<n;i++)if(x>=chipL(i,n)&&x<=chipL(i,n)+chipW(n))return base+i;
        return NONE;
    }
    private static final float RESIZE_T=198,RESIZE_H=42,RESIZE_W=54;
    private static float contentX(int i){return PREVIEW_L+10+(i%2)*98;}
    private static float contentY(int i){return 265+(i/2)*40;}
    private static int floatHit(float x,float y){
        int shape=FloatPanel.shape==FloatPanel.OFF?FloatPanel.lastShape:FloatPanel.shape;
        boolean player=FloatPanel.musicOnly(shape,FloatPanel.count);
        if(in(x,y,PREVIEW_L+10,RESIZE_T,PREVIEW_L+10+RESIZE_W,RESIZE_T+RESIZE_H)&&FloatPanel.size>0)return F_SIZE+FloatPanel.size-1;
        if(in(x,y,PANE_R-10-RESIZE_W,RESIZE_T,PANE_R-10,RESIZE_T+RESIZE_H)&&FloatPanel.size<FloatPanel.SIZES.length-1)return F_SIZE+FloatPanel.size+1;
        if(!player)for(int i=0;i<FloatPanel.CONTENT_NAMES.length;i++){
            float l=contentX(i),t=contentY(i);
            if(in(x,y,l,t,l+92,t+36))return F_CONTENT+i;
        }
        int a;
        if((a=chips(x,y,0,2,F_ON))!=NONE)return a;
        if((a=chips(x,y,1,PRESET_NAMES.length,F_PRESET))!=NONE)return a;
        if(in(x,y,F_CTRL_L,fRow(2),F_CTRL_R,fRow(2)+F_ROW_H))return F_SHAPE;
        if((a=chips(x,y,3,FloatPanel.counts(shape).length,F_COUNT))!=NONE)return a;
        if((a=chips(x,y,4,FloatPanel.SIZE_NAMES.length,F_SIZE))!=NONE)return a;
        if((a=chips(x,y,5,FloatPanel.ALPHA_NAMES.length,F_ALPHA))!=NONE)return a;
        if((a=chips(x,y,6,3,F_FOLLOW))!=NONE)return a;
        if((a=chips(x,y,7,DN_NAMES.length,F_DN))!=NONE)return a;
        if((a=chips(x,y,8,2,F_SKIN_DAY))!=NONE)return a;
        if(!player&&in(x,y,F_CTRL_L,fRow(9),F_CTRL_R,fRow(9)+F_ROW_H))return F_CELLS;
        if(shape!=FloatPanel.MUSIC&&in(x,y,PREVIEW_L,TOGGLE_T1,PANE_R,TOGGLE_T1+TOGGLE_H))return F_MUSIC;
        return NONE;
    }

    // ---- drawing -------------------------------------------------------------------------------------------------
    private static final int BG=0xff040506,PANEL=0xff101315,LINE=0xff303638,BLUE=0xffa4d9ef,WHITE=0xffe1edf2,MUTED=0xff91a5ae,DIM=0xff233b46,OFFCELL=0xff111415;
    private final ThemedPaint p=new ThemedPaint(3);
    private final Path path=new Path();
    private final RectF rect=new RectF();
    /** What the panes show that the dashboard keeps: the page on screen, the backup file, the app version. */
    public static final class State{public int cat,page;
        /** How far the category column is scrolled (px; stays 0 while every category fits). */
        public float catScroll;
        public String backupPath="",backupTime="",version="",usbStatus="";
        public String language="auto";
        public int speedSource;
        /** 주행 모드: accent follows the mode, the mode opens its screen, the screen per mode (-1 원래 화면), the mode now (-1 none). */
        public boolean modeColor,modeScreen,tyreTemperature;public String tyreStatus="";
        /** 사운드: switches, voices and volumes (percent). */
        public boolean engineOn,beepOn,floatEngine,floatBeep,enginePack;public String packState="",packSize="";public int packPercent=-1;public int engine,yield,boost,engineVol=70,beep,beepVol=70,chimeKmh,chime,fxVol=70;public int[] modeTargets=new int[DriveModes.NAMES.length];public int modeNow=-1;
        /** 글꼴: the last scan (null before the first one ends), the row picked, the first row shown, and work in progress. */
        public FontManager.Snapshot fonts;public int fontPick=-1,fontTop;public boolean fontBusy;
        /** 내비: the navigation's OSDs on the dashboard, and the turn card (both need the patched navigation). */
        public boolean naviOsd=true,naviTurn=true,naviMini=true,naviSafety=true;public int naviAlpha;public Bitmap naviSample;
        /** 내비 패치: state (NAVI_PATCH_STATES), version, the navigation's APK in use, the factory APK, and the install in
         *  progress (step: a UiText key; detail: an error) — set by VehicleDash from NaviPatchStatus / NaviPatchService. */
        public int naviPatch=1,naviPatchVersion;public String naviPatchPath="",naviFactory="",naviStep="",naviDetail="";public boolean naviBusy,naviError,naviMapPace;
        /** 0..100 of the install in progress, -1 unknown. */
        public int naviPercent=-1;}

    public void draw(Canvas c,State s,long now){
        p.setColor(BG);c.drawRect(0,53,800,480,p);
        cats(c,s);
        p.setColor(LINE);c.drawRect(PANE_L-7,TOP,PANE_L-6,BOTTOM,p);
        switch(s.cat){
            case SCREENS:screens(c,s);break;
            case SPEED:speed(c,s);break;
            case THEME:themes(c);break;
            case FLOAT:floating(c,now);break;
            case DRIVE:drive(c,s);break;
            case SOUND:sound(c,s);break;
            case RECORDS:records(c);break;
            case BACKUP:backup(c,s);break;
            case FONT:fonts(c,s);break;
            case NAVI:navi(c,s);break;
            case LANGUAGE:language(c,s);break;
            default:info(c,s);
        }
    }
    private void screens(Canvas c,State s){
        int[] o=DashboardPage.rows();
        for(int i=0;i<o.length;i++){
            int page=o[i];float t=rowTop(i),l=rowL(i),r=upL(i)-6;
            if(page==DashboardPage.LINE){favLine(c,l,t,r);button(c,"▲",upL(i),t,ARROW_W,ROW_H,false,14);button(c,"▼",downL(i),t,ARROW_W,ROW_H,false,14);continue;}
            boolean on=DashboardPage.isShown(page),fav=i<DashboardPage.fav();
            panel(c,l,t,r-l,ROW_H,on?PANEL:OFFCELL,on?LINE:0xff252a2c);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(on?BLUE:MUTED);c.drawRect(l+8,t+11,l+28,t+31,p);p.setStyle(Paint.Style.FILL);
            if(on){p.setStrokeWidth(3);c.drawLine(l+12,t+21,l+17,t+26,p);c.drawLine(l+17,t+26,l+25,t+15,p);}
            if(fav)star(c,r-10,t+10,5.5f,on?STAR:0xff5a5330);   // above the line: on the header strip (dim when hidden)
            fitted(c,UiText.t(DashboardPage.NAMES[page]),l+36,t+19,14,r-l-42-(fav?12:0),on?WHITE:MUTED);
            fitted(c,(page==s.page?UiText.t("지금 화면")+" · ":"")+UiText.t(DashboardPage.DESC[page]),l+36,t+35,10,r-l-42,page==s.page?BLUE:MUTED);
            button(c,"▲",upL(i),t,ARROW_W,ROW_H,false,14);button(c,"▼",downL(i),t,ARROW_W,ROW_H,false,14);
        }
        text(c,UiText.t("줄을 눌러 표시·숨김, ▲▼로 이동 · 즐겨찾기 줄 아래는 열 때만 실행"),PANE_R,470,12,MUTED,false,Paint.Align.RIGHT);
    }
    private static final int STAR=0xffffc83d;
    /** The favourites line (i30 PD build v1.22): above it the header strip's screens, below it the ones only the list
     *  shows. Moved with ▲▼ like a screen. */
    private void favLine(Canvas c,float l,float t,float r){
        float m=t+ROW_H/2;
        p.setColor(STAR);c.drawRect(l,m-1,r,m+1,p);
        star(c,l+10,t+8,5.5f,STAR);fitted(c,UiText.t("▲ 즐겨찾기 · 상단 바"),l+20,t+13,11,r-l-24,STAR);
        fitted(c,UiText.t("▼ 전체 목록에만"),l+6,t+37,11,r-l-10,MUTED);
    }
    /** Drawn, not the ★ glyph: the head unit's fonts may lack it. */
    private final android.graphics.Path starPath=new android.graphics.Path();
    private void star(Canvas c,float cx,float cy,float rad,int color){
        p.setStyle(Paint.Style.FILL);p.setColor(color);starPath.reset();
        for(int i=0;i<10;i++){double a=-Math.PI/2+i*Math.PI/5;float q=i%2==0?rad:rad*0.42f,x=cx+(float)Math.cos(a)*q,y=cy+(float)Math.sin(a)*q;if(i==0)starPath.moveTo(x,y);else starPath.lineTo(x,y);}
        starPath.close();c.drawPath(starPath,p);
    }
    private void volRow(Canvas c,int row,String name,int v){label(c,row,name);chipRow(c,row,new String[]{"−",v+"%","+"},-1);}
    private void sound(Canvas c,State s){
        String[] onOff={UiText.t("켜기"),UiText.t("끄기")};
        label(c,0,UiText.t("엔진 사운드"));chipRow(c,0,onOff,s.engineOn?0:1);
        label(c,1,UiText.t("엔진"));chipRow(c,1,new String[]{SOUND_ENGINES[s.engine]+" ›"},-1);
        volRow(c,2,UiText.t("엔진 볼륨"),s.engineVol);
        label(c,3,UiText.t("변속 알림음"));chipRow(c,3,onOff,s.beepOn?0:1);
        label(c,4,UiText.t("알림 소리"));button(c,UiText.t(BEEP_SOUNDS[s.beep])+"  ›",F_CTRL_L,fRow(4),F_CTRL_R-F_CTRL_L,F_ROW_H,false,14);
        volRow(c,5,UiText.t("알림 볼륨"),s.beepVol);
        label(c,6,UiText.t("과속 차임"));chipRow(c,6,new String[]{(s.chimeKmh<=0?UiText.t("끔"):s.chimeKmh+" km/h")+" ›",UiText.t(SpeedChime.NAMES[s.chime])+" ›"},-1);
        volRow(c,7,UiText.t("효과음 볼륨"),s.fxVol);
        label(c,8,UiText.t("플로팅 중"));chipRow(c,8,new String[]{UiText.t("엔진 사운드")+(s.floatEngine?" ON":" OFF"),UiText.t("변속 알림")+(s.floatBeep?" ON":" OFF")},-1);
        button(c,UiText.t("양보")+" · "+UiText.t(SOUND_YIELDS[s.yield])+"  ›",PREVIEW_L,YIELD_T,PANE_R-PREVIEW_L,F_ROW_H,false,13);
        button(c,UiText.t("속도")+" · "+UiText.t(SOUND_BOOSTS[s.boost])+"  ›",PREVIEW_L,BOOST_T,PANE_R-PREVIEW_L,F_ROW_H,false,13);
        float pt=BOOST_T+F_ROW_STEP;
        panel(c,PREVIEW_L,pt,PANE_R-PREVIEW_L,PREVIEW_B-pt-8,0xff0b0f12,LINE);
        if(!s.enginePack){
            boolean busy="BUSY".equals(s.packState);
            String label=busy?UiText.t("음원팩 받는 중")+(s.packPercent>=0?"  "+s.packPercent+"%":""):
                s.packState.isEmpty()||"DONE".equals(s.packState)?UiText.t("음원팩 받기")+" · "+s.packSize:
                ("OFFLINE".equals(s.packState)?UiText.t("휴대폰 인터넷 연결 후 다시 받기"):UiText.t("받지 못했습니다 · 다시 받기"));
            button(c,label,PREVIEW_L+8,PACK_T,PANE_R-PREVIEW_L-16,F_ROW_H,!busy,13);
            pt+=F_ROW_H+6;
        }
        String[] notes={UiText.t("NEMESIS 녹음 음원 6종"),
            s.enginePack?UiText.t("실제 RPM에 맞춰 녹음 음원을 재생합니다"):UiText.t("휴대폰 인터넷으로 음원팩(AGPL-3.0)을 받습니다"),
            UiText.t("가속·감속 녹음은 페달에 맞춰 전환합니다"),UiText.t("음악과 엔진음이 함께 재생됩니다"),
            UiText.t("후진 중이거나 RPM이 없으면 조용합니다"),
            UiText.t("양보: 내비 안내 때 줄이거나 멈춤, 통화 때 멈춤"),UiText.t("속도: 40~110 km/h에서 바람 소리만큼 키움")};
        float y=pt+22;for(String n:notes){fitted(c,n,PREVIEW_L+10,y,12,PANE_R-PREVIEW_L-20,MUTED);y+=24;}
        button(c,UiText.t("변속음 미리 듣기"),PREVIEW_L,TOGGLE_T1,PANE_R-PREVIEW_L,TOGGLE_H,false,14);
        button(c,UiText.t("차임 미리 듣기"),PREVIEW_L,TOGGLE_T2,PANE_R-PREVIEW_L,TOGGLE_H,false,14);
    }
    private void navi(Canvas c,State s){
        String[] onOff={UiText.t("켜기"),UiText.t("끄기")};
        float w=F_CTRL_R-PANE_L-8;
        // One set of navigation data, shown where chosen: the guidance card (turn + lanes), the limit / camera badge,
        // and the factory OSD banners. All need the navigation patch below.
        label(c,0,UiText.t("안내 카드"));chipRow(c,0,onOff,s.naviTurn?0:1);
        label(c,1,UiText.t("앞길 지도"));chipRow(c,1,onOff,s.naviMini?0:1);
        label(c,2,UiText.t("제한속도·카메라"));chipRow(c,2,onOff,s.naviSafety?0:1);
        label(c,3,UiText.t("순정 알림"));chipRow(c,3,new String[]{UiText.t("계기판에 표시"),UiText.t("내비에 맡기기")},s.naviOsd?0:1);
        label(c,4,UiText.t("투명도"));
        String[] alphas=new String[NAVI_ALPHA_NAMES.length];for(int i=0;i<alphas.length;i++)alphas[i]=UiText.t(NAVI_ALPHA_NAMES[i]);
        chipRow(c,4,alphas,Math.max(0,Math.min(alphas.length-1,s.naviAlpha)));
        fitted(c,UiText.t("안내 카드: 다음 회전·차선 · 앞길 지도: 카드 왼쪽의 앞쪽 길 모양(패치 v2) · 제한속도·카메라: 표지·거리·커브·합류"),PANE_L+4,fRow(5)+F_ROW_H/2-2,12,w,MUTED);
        fitted(c,UiText.t("순정 알림: 카메라는 계기판이 다시 그림 · 그 밖의 알림은 순정 그림"),PANE_L+4,fRow(5)+F_ROW_H/2+14,12,w,MUTED);
        // 내비 패치: needed for all of the above; made and installed on the car from its own factory navigation
        label(c,6,UiText.t("내비 패치"));
        int st=Math.max(0,Math.min(NAVI_PATCH_STATES.length-1,s.naviPatch));
        String state=UiText.t(NAVI_PATCH_STATES[st])+((st==2||st==3)&&s.naviPatchVersion>0?" · v"+s.naviPatchVersion:"")
                +(st==3&&naviPatchLatest>0?" → v"+naviPatchLatest:"");
        fitted(c,state,F_CTRL_L,fRow(6)+F_ROW_H/2+5,15,PANE_R-F_CTRL_L,st==2?BLUE:st==1||st==3||st==5?0xffffc21a:MUTED);
        chipRow(c,7,new String[]{UiText.t(st==3?"패치 업데이트":st==2||st==5?"다시 설치":"내비 패치 설치"),UiText.t("원래대로")},-1);
        float y8=fRow(8)+F_ROW_H/2-8,full=PANE_R-PANE_L-8;
        if(s.naviBusy||s.naviError||s.naviStep.length()>0&&!s.naviBusy&&s.naviDetail.length()>0){
            int pc=s.naviBusy?Math.max(0,Math.min(100,s.naviPercent)):-1;
            fitted(c,UiText.t(s.naviStep)+(s.naviBusy?(s.naviPercent>=0?"  "+pc+"%":" …"):""),PANE_L+4,y8,13,full,s.naviError?0xffff6a5a:BLUE);
            if(s.naviBusy&&s.naviPercent>=0){   // the whole install as a bar under the step
                float bl=PANE_L+4,bt=y8+8,bw=full,bh=7;
                p.setStyle(Paint.Style.FILL);p.setColor(OFFCELL);c.drawRect(bl,bt,bl+bw,bt+bh,p);
                p.setColor(BLUE);c.drawRect(bl,bt,bl+bw*pc/100f,bt+bh,p);
            }
            if(s.naviDetail.length()>0)fitted(c,s.naviDetail,PANE_L+4,y8+(s.naviBusy?28:16),11,full,MUTED);
        }else if(st==3){   // still patched and working: the update only adds the newer patch's parts
            fitted(c,UiText.t("패치 업데이트 시 지원 내비의 전체 지도 갱신 간격을 줄입니다 · 3D 화질 유지"),PANE_L+4,y8,12,full,MUTED);
            fitted(c,UiText.t("설치 위치")+": "+s.naviPatchPath,PANE_L+4,y8+16,12,full,MUTED);
        }else if(st==5){
            fitted(c,UiText.t("순정 내비가 업데이트되어 패치가 맞지 않습니다 · 다시 설치하면 새 순정 내비로 패치합니다"),PANE_L+4,y8,12,full,MUTED);
            fitted(c,UiText.t("설치 위치")+": "+s.naviPatchPath,PANE_L+4,y8+16,12,full,MUTED);
        }else if(st==2 && s.naviPatchVersion>=4){
            fitted(c,UiText.t(s.naviMapPace?"전체 지도 갱신 간격 자동 조절 · 3D 화질 유지":"이 내비에서는 순정 지도 갱신 간격을 유지합니다"),PANE_L+4,y8,12,full,MUTED);
            fitted(c,UiText.t("설치 위치")+": "+s.naviPatchPath,PANE_L+4,y8+16,12,full,MUTED);
        }else if(st==2||st==4){
            fitted(c,UiText.t("설치 위치")+": "+s.naviPatchPath,PANE_L+4,y8,12,full,MUTED);
            fitted(c,UiText.t("순정")+" "+s.naviFactory+" "+UiText.t("은 그대로 · 원래대로로 되돌릴 수 있습니다"),PANE_L+4,y8+16,12,full,MUTED);
        }else{
            fitted(c,UiText.t("설치: 위 단추를 누르면 차 안에서 순정 내비를 고쳐 설치합니다 (PC 불필요, 1~2분)"),PANE_L+4,y8,12,full,MUTED);
            fitted(c,UiText.t("순정 내비 데이터는 먼저 저장소의 vndashboard 폴더에 백업합니다"),PANE_L+4,y8+16,12,full,MUTED);
        }
        naviPreview(c,s);
    }
    /** The turn card over a gauge value at the chosen opacity (State.naviSample, drawn by VehicleDash with OsdArt). */
    private void naviPreview(Canvas c,State s){
        float l=PREVIEW_L,t=PREVIEW_T,r=PANE_R,b=PREVIEW_T+170;
        panel(c,l,t,r-l,b-t,0xff0b0f12,LINE);
        text(c,UiText.t("미리보기"),l+12,t+22,12,MUTED,true,Paint.Align.LEFT);
        fitted(c,UiText.t("카드를 끌어 위치 변경"),l+12,t+40,13,r-l-24,MUTED);
        text(c,"103",l+(r-l)/2,t+103,64,WHITE,true,Paint.Align.CENTER);
        text(c,"km/h",l+(r-l)/2,t+127,13,MUTED,false,Paint.Align.CENTER);
        Bitmap sample=s.naviSample;
        if(sample!=null){
            Paint q=new Paint();q.setAlpha(NAVI_ALPHAS[Math.max(0,Math.min(NAVI_ALPHAS.length-1,s.naviAlpha))]);
            c.drawBitmap(sample,r-8-sample.getWidth(),b-8-sample.getHeight(),q);
        }
    }
    private void speed(Canvas c,State s){
        text(c,UiText.t("차속 기준"),PANE_L+6,TOP+22,21,WHITE,true,Paint.Align.LEFT);
        fitted(c,UiText.t("속도 표시·거리·연비·기록의 기준을 선택합니다"),PANE_L+6,TOP+42,14,PANE_R-PANE_L-12,MUTED);
        String[] detail={UiText.t("기존 화면별 기준을 유지합니다"),UiText.t("차량이 제공하는 순정 차속을 사용합니다"),UiText.t("뒤 왼쪽·오른쪽 바퀴 속도의 평균을 사용합니다")};
        for(int i=0;i<SpeedSource.NAMES.length;i++){
            float y=110+i*62;boolean selected=s.speedSource==i;
            panel(c,PANE_L+4,y,PANE_R-PANE_L-4,52,selected?DIM:OFFCELL,selected?BLUE:LINE);
            text(c,UiText.t(SpeedSource.NAMES[i]),PANE_L+20,y+22,17,selected?BLUE:WHITE,true,Paint.Align.LEFT);
            fitted(c,detail[i],PANE_L+20,y+42,13,PANE_R-PANE_L-60,MUTED);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(selected?BLUE:MUTED);
            c.drawCircle(PANE_R-24,y+26,8,p);p.setStyle(Paint.Style.FILL);
            if(selected)c.drawCircle(PANE_R-24,y+26,4,p);
        }
        fitted(c,UiText.t("뒷바퀴 신호가 없으면 순정 차속으로 전환합니다"),PANE_L+6,330,14,PANE_R-PANE_L-12,MUTED);
        fitted(c,UiText.t("새로 집계하는 데이터에 적용됩니다"),PANE_L+6,362,13,PANE_R-PANE_L-12,MUTED);
    }
    private void drive(Canvas c,State s){
        label(c,0,UiText.t("모드 색"));chipRow(c,0,new String[]{UiText.t("켜기"),UiText.t("끄기")},s.modeColor?0:1);
        label(c,1,UiText.t("모드별 화면"));chipRow(c,1,new String[]{UiText.t("켜기"),UiText.t("끄기")},s.modeScreen?0:1);
        fitted(c,UiText.t("모드를 바꾸면 그 모드에 정한 화면이 열립니다"),PANE_L+4,fRow(2)+F_ROW_H/2-2,12,F_CTRL_R-PANE_L-8,MUTED);
        fitted(c,UiText.t("‘원래 화면’이면 처음 보던 화면으로 돌아갑니다"),PANE_L+4,fRow(2)+F_ROW_H/2+14,12,F_CTRL_R-PANE_L-8,MUTED);
        for(int k=0;k<DriveModes.NAMES.length;k++){
            label(c,3+k,DriveModes.NAMES[k]);int t=s.modeTargets[k];
            button(c,(!DashboardPage.pinned(t)?UiText.t("원래 화면"):UiText.t(DashboardPage.NAMES[DashboardPage.normalize(t)]))+"  ›",F_CTRL_L,fRow(3+k),F_CTRL_R-F_CTRL_L,F_ROW_H,false,14);
        }
        String now=s.modeNow<0?UiText.t("받지 못함"):DriveModes.label(s.modeNow);
        panel(c,PREVIEW_L,PREVIEW_T,PANE_R-PREVIEW_L,120,0xff0b0f12,LINE);
        text(c,UiText.t("지금 모드"),PREVIEW_L+12,PREVIEW_T+22,12,MUTED,true,Paint.Align.LEFT);
        text(c,now,PREVIEW_L+(PANE_R-PREVIEW_L)/2,PREVIEW_T+86,s.modeNow<0?18:38,s.modeNow<0?MUTED:WHITE,true,Paint.Align.CENTER);
        fitted(c,UiText.t("순정 N 모드 서비스의 주행 모드 알림을 읽기만 합니다"),PREVIEW_L+4,PREVIEW_T+150,11,PANE_R-PREVIEW_L-8,MUTED);
        fitted(c,UiText.t("모드 색: SPORT·N 빨강, N CUSTOM 보라, ECO 초록"),PREVIEW_L+4,PREVIEW_T+172,11,PANE_R-PREVIEW_L-8,MUTED);
        panel(c,PREVIEW_L,PREVIEW_T+198,PANE_R-PREVIEW_L,110,0xff0b0f12,LINE);
        fitted(c,UiText.t("타이어 온도"),PREVIEW_L+12,PREVIEW_T+225,16,PANE_R-PREVIEW_L-24,WHITE);
        fitted(c,UiText.t("공기압 수신 후 BCM에 조회합니다"),PREVIEW_L+12,PREVIEW_T+253,12,PANE_R-PREVIEW_L-24,MUTED);
        fitted(c,s.tyreTemperature?s.tyreStatus:UiText.t("응답이 있을 때만 °C로 표시합니다"),PREVIEW_L+12,PREVIEW_T+277,12,PANE_R-PREVIEW_L-24,s.tyreTemperature?BLUE:MUTED);
        button(c,UiText.t("켜기"),PREVIEW_L,TOGGLE_T1,PANE_R-PREVIEW_L,TOGGLE_H,s.tyreTemperature,15);
        button(c,UiText.t("끄기"),PREVIEW_L,TOGGLE_T2,PANE_R-PREVIEW_L,TOGGLE_H,!s.tyreTemperature,15);
    }
    private void themes(Canvas c){
        for(int i=0;i<Theme.IDS.length;i++){
            Theme th=Theme.of(Theme.IDS[i]);boolean sel=th==Theme.current();
            float l=tileL(i),t=tileT(i);
            // swatch drawn in that theme's own colours (raw: ThemedPaint would map them again)
            p.setRawColor(th.map(0xff101315));c.drawRect(l,t,l+TILE_W,t+TILE_H,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(sel?3:1);p.setRawColor(sel?th.accent:th.map(0xff303638));c.drawRect(l+1,t+1,l+TILE_W-1,t+TILE_H-1,p);p.setStyle(Paint.Style.FILL);
            p.setRawColor(th.accent);c.drawRect(l+12,t+14,l+44,t+30,p);
            p.setRawColor(th.danger);c.drawRect(l+50,t+14,l+60,t+30,p);
            p.setRawColor(th.map(0xffe1edf2));p.setTextSize(16);p.setTypeface(Typeface.DEFAULT_BOLD);c.drawText(UiText.t(THEME_NAMES[i]),l+12,t+58,p);
            p.setRawColor(th.map(0xff91a5ae));p.setTextSize(12);p.setTypeface(Typeface.DEFAULT);c.drawText(th.label+(sel?"  ●":""),l+12,t+80,p);
        }
    }
    private static String shapeName(int s){return UiText.t(s>=0&&s<FloatPanel.SHAPE_NAMES.length?FloatPanel.SHAPE_NAMES[s]:"—");}
    private void floating(Canvas c,long now){
        boolean off=FloatPanel.shape==FloatPanel.OFF;int shape=off?FloatPanel.lastShape:FloatPanel.shape;
        boolean pick=FloatPanel.skin>=0,round=FloatPanel.round(shape);
        label(c,0,UiText.t("플로팅 창"));chipRow(c,0,new String[]{UiText.t("켜기"),UiText.t("끄기")},off?1:0);
        label(c,1,UiText.t("추천"));int pre=-1;for(int i=0;i<PRESET_NAMES.length;i++)if(FloatPanel.presetMatch(i))pre=i;chipRow(c,1,UiText.list(PRESET_NAMES),pre);
        label(c,2,UiText.t("모양"));button(c,shapeName(shape)+"  ›",F_CTRL_L,fRow(2),F_CTRL_R-F_CTRL_L,F_ROW_H,false,14);
        int[] counts=FloatPanel.counts(shape);String[] cn=new String[counts.length];int ci=-1;
        for(int i=0;i<counts.length;i++){cn[i]=counts[i]==0?UiText.t("음악만"):counts[i]==1&&"en".equals(UiText.language())?"1 cell":counts[i]+UiText.t("칸");if(counts[i]==FloatPanel.count)ci=i;}
        label(c,3,UiText.t("칸 수"));chipRow(c,3,cn,ci);
        label(c,4,UiText.t("크기"));chipRow(c,4,UiText.list(FloatPanel.SIZE_NAMES),FloatPanel.size);
        label(c,5,UiText.t("투명도"));chipRow(c,5,UiText.list(FloatPanel.ALPHA_NAMES),FloatPanel.alpha);
        label(c,6,UiText.t("색감"));chipRow(c,6,new String[]{UiText.t("계기판 따라"),UiText.t("직접 고르기"),UiText.t("N 스타일")},round?-1:FloatPanel.skin==FloatPanel.N_STYLE?2:pick?1:0);
        label(c,7,UiText.t("낮/밤"));chipRow(c,7,UiText.list(DN_NAMES),pick&&!round?FloatPanel.dn:-1);
        label(c,8,UiText.t("낮·밤 색감"));
        chipRow(c,8,new String[]{UiText.t("낮")+" · "+UiText.t(FloatPanel.SKIN_NAMES[FloatPanel.skinDay])+" ›",UiText.t("밤")+" · "+UiText.t(FloatPanel.SKIN_NAMES[FloatPanel.skinNight])+" ›"},-1);
        boolean player=FloatPanel.musicOnly(shape,FloatPanel.count);
        if(player)fitted(c,UiText.t("차량 정보를 함께 보려면 1칸 또는 2칸을 고르세요"),PANE_L+4,fRow(9)+22,13,F_CTRL_R-PANE_L-8,MUTED);
        else{label(c,9,UiText.t("칸 내용"));button(c,UiText.t("내 구성 편집")+"  ›",F_CTRL_L,fRow(9),F_CTRL_R-F_CTRL_L,F_ROW_H,false,14);}
        // The grid remains visible through translucent cards, showing the actual opacity.
        panel(c,PREVIEW_L,PREVIEW_T,PANE_R-PREVIEW_L,PREVIEW_B-PREVIEW_T,0xff0b1520,LINE);
        text(c,UiText.t("미리보기"),PREVIEW_L+10,PREVIEW_T+20,12,MUTED,true,Paint.Align.LEFT);
        int n=FloatPanel.count,size=FloatPanel.size;
        int w=FloatPanel.width(shape,n,size),h=FloatPanel.height(shape,n,size);
        if(w>0&&h>0){
            FloatBounds bounds=new FloatBounds(w,h);
            text(c,bounds.w+" × "+bounds.h,PANE_R-10,PREVIEW_T+20,13,BLUE,true,Paint.Align.RIGHT);
            float bw=PANE_R-PREVIEW_L-20,bh=98,k=Math.min(1,Math.min(bw/w,bh/h));
            p.setColor(0xff1c3040);
            for(int j=0;j<12;j++)c.drawRect(PREVIEW_L+16+j*16,93,PREVIEW_L+17+j*16,190,p);
            for(int j=0;j<7;j++)c.drawRect(PREVIEW_L+10,93+j*16,PANE_R-10,94+j*16,p);
            int saved=c.save();
            c.translate(PREVIEW_L+10+(bw-w*k)/2,93+(bh-h*k)/2);c.scale(k,k);
            try{FloatPanel.drawStill(c,shape,n,size,FloatPanel.example(),VehicleProfile.VELOSTER_N,now);}
            catch(RuntimeException e){android.util.Log.w("VehicleDash","floating preview",e);}
            c.restoreToCount(saved);
        }
        button(c,"−",PREVIEW_L+10,RESIZE_T,RESIZE_W,RESIZE_H,size>0,23);
        button(c,"+",PANE_R-10-RESIZE_W,RESIZE_T,RESIZE_W,RESIZE_H,size<FloatPanel.SIZES.length-1,23);
        text(c,Math.round(FloatPanel.SIZES[size]*100)+"%",(PREVIEW_L+PANE_R)/2,RESIZE_T+27,18,WHITE,true,Paint.Align.CENTER);
        text(c,UiText.t(player?"음악만":"표시 항목"),PREVIEW_L+10,259,12,player?BLUE:MUTED,true,Paint.Align.LEFT);
        if(off)text(c,UiText.t("꺼짐"),PANE_R-12,259,12,MUTED,true,Paint.Align.RIGHT);
        if(player){
            fitted(c,UiText.t("곡명 · 가수 · 앨범 표지"),PREVIEW_L+10,289,14,190,WHITE);
            fitted(c,UiText.t("재생 상태 · 시간 · 진행률"),PREVIEW_L+10,312,14,190,MUTED);
            p.setColor(LINE);c.drawRect(PREVIEW_L+10,327,PANE_R-10,328,p);
        }else for(int i=0;i<FloatPanel.CONTENT_NAMES.length;i++)
            button(c,UiText.t(FloatPanel.CONTENT_NAMES[i]),contentX(i),contentY(i),92,36,i==FloatPanel.content,14);
        fitted(c,UiText.t("한 번 누르면 계기판"),PREVIEW_L+10,PREVIEW_B-21,12,PANE_R-PREVIEW_L-20,WHITE);
        fitted(c,UiText.t("길게 누르면 내 앱"),PREVIEW_L+10,PREVIEW_B-6,12,PANE_R-PREVIEW_L-20,MUTED);
        if(shape!=FloatPanel.MUSIC)toggle(c,UiText.t("음악 띠"),PREVIEW_L,TOGGLE_T1,FloatPanel.musicStrip);
        fitted(c,UiText.t(player?"창을 끌어 놓으면 크기 조절":"창을 끌어 크기·항목 조절"),PREVIEW_L+4,(shape==FloatPanel.MUSIC?TOGGLE_T1:TOGGLE_T2)+24,14,PANE_R-PREVIEW_L-8,BLUE);
    }
    private void records(Canvas c){
        float w=(PANE_R-PANE_L-16)/3;
        for(int i=0;i<DriveStats.RUNS.length;i++){
            float l=PANE_L+i*(w+8);
            panel(c,l,TOP+2,w,330,PANEL,LINE);
            text(c,String.format(Locale.US,"%.0f→%.0f km/h",DriveStats.RUNS[i][0],DriveStats.RUNS[i][1]),l+12,TOP+28,16,BLUE,true,Paint.Align.LEFT);
            String[] e=Records.entries(Records.runKey(i));
            if(e.length==0)text(c,"—",l+12,TOP+64,18,MUTED,false,Paint.Align.LEFT);
            for(int k=0;k<e.length;k++){float y=TOP+66+k*54;
                text(c,(k+1)+".",l+12,y,15,MUTED,false,Paint.Align.LEFT);
                text(c,String.format(Locale.US,"%.2f s",Records.value(e[k])),l+w-12,y,24,k==0?0xff3ddc84:WHITE,true,Paint.Align.RIGHT);
                text(c,Records.date(e[k]),l+w-12,y+20,12,MUTED,false,Paint.Align.RIGHT);}
        }
        button(c,UiText.t("기록실 크게 보기"),PANE_L,402,290,44,false,15);
        button(c,UiText.t("기록 지우기"),PANE_R-290,402,290,44,false,15);
        text(c,UiText.t("가속 측정마다 상위 5개를 날짜와 함께 보관합니다 (앱을 지워도 백업 파일에 남음)"),PANE_R,470,12,MUTED,false,Paint.Align.RIGHT);
    }
    private void backup(Canvas c,State s){
        panel(c,PANE_L,TOP+2,PANE_R-PANE_L,176,PANEL,LINE);
        text(c,UiText.t("설정 백업"),PANE_L+16,TOP+32,18,WHITE,true,Paint.Align.LEFT);
        fitted(c,UiText.t("화면 배치 · 테마 · 플로팅 창 · 게이지 · 기록을 내비 저장소의 파일 하나로 보관합니다."),PANE_L+16,TOP+60,13,PANE_R-PANE_L-32,MUTED);
        fitted(c,UiText.t("계기판이 화면에서 사라질 때 자동 저장되고, 새로 설치하면 되돌릴지 한 번 묻습니다."),PANE_L+16,TOP+80,13,PANE_R-PANE_L-32,MUTED);
        text(c,UiText.t("파일")+"  "+s.backupPath,PANE_L+16,TOP+118,13,BLUE,false,Paint.Align.LEFT);
        text(c,UiText.t("마지막 저장")+"  "+(s.backupTime.length()==0?UiText.t("없음"):s.backupTime),PANE_L+16,TOP+144,13,BLUE,false,Paint.Align.LEFT);
        button(c,UiText.t("지금 저장"),PANE_L,250,290,44,false,15);
        button(c,UiText.t("백업에서 되돌리기"),PANE_R-290,250,290,44,false,15);
    }
    private static final String[] FONT_SAMPLE={"가나다라 벨로스터 N","목적지까지 12.4 km","서울특별시 강남구 테헤란로 152","ABCDEFG abcdefg 0123456789"};
    private void fonts(Canvas c,State s){
        FontManager.Snapshot f=s.fonts;
        int n=f==null?0:f.entries.size();
        for(int i=0;i<FONT_ROWS;i++){
            int k=s.fontTop+i;if(k>=n)break;
            FontManager.Entry e=f.entries.get(k);boolean sel=k==s.fontPick,cur=k==f.current;float t=fontRow(i);
            panel(c,PANE_L,t,FL_R-PANE_L,FL_ROW_H,sel?DIM:e.usable?PANEL:OFFCELL,sel?BLUE:LINE);
            String name=(cur?"● ":"")+e.name;
            p.setStyle(Paint.Style.FILL);p.setColor(e.usable?(sel?WHITE:0xffc9d6dc):MUTED);p.setTypeface(e.regular!=null?e.regular:Typeface.DEFAULT);p.setTextSize(17);
            float m=p.measureText(name),w=FL_R-PANE_L-24;if(m>w)p.setTextSize(17*w/m);
            c.drawText(name,PANE_L+12,t+22,p);
            fitted(c,e.detail,PANE_L+12,t+39,11,w,cur?BLUE:MUTED);
        }
        if(f==null)text(c,UiText.t(s.fontBusy?"글꼴을 찾는 중…":"새로고침을 누르면 글꼴을 찾습니다"),PANE_L+12,TOP+30,14,MUTED,false,Paint.Align.LEFT);
        boolean up=s.fontTop>0,down=s.fontTop+FONT_ROWS<n;
        button(c,"▲",PANE_L,FB_T,58,FB_H,false,15);button(c,"▼",PANE_L+64,FB_T,58,FB_H,false,15);
        if(!up||!down){p.setColor(0x99040506);if(!up)c.drawRect(PANE_L,FB_T,PANE_L+58,FB_T+FB_H,p);if(!down)c.drawRect(PANE_L+64,FB_T,PANE_L+122,FB_T+FB_H,p);}
        button(c,UiText.t("새로고침"),PANE_L+128,FB_T,FL_R-PANE_L-128,FB_H,false,14);
        fitted(c,UiText.t("순정 · 앱에 포함된 글꼴 · 내비에 설치된 글꼴"),PANE_L+2,FA_T+18,11,FL_R-PANE_L-4,MUTED);
        fitted(c,UiText.t("적용하면 재부팅 뒤에 화면에 반영됩니다"),PANE_L+2,FA_T+36,11,FL_R-PANE_L-4,MUTED);
        // Bundled samples are prepared offline. Only device fonts need live text.
        panel(c,FP_L,TOP+2,PANE_R-FP_L,FP_B-TOP-2,0xff0b0f12,LINE);
        text(c,UiText.t("미리보기"),FP_L+10,TOP+20,11,MUTED,true,Paint.Align.LEFT);
        FontManager.Entry pick=f!=null&&s.fontPick>=0&&s.fontPick<n?f.entries.get(s.fontPick):null;
        if(pick==null)text(c,UiText.t("왼쪽에서 글꼴을 고르세요"),FP_L+(PANE_R-FP_L)/2,TOP+130,14,MUTED,false,Paint.Align.CENTER);
        else if(pick.needsLoad())text(c,UiText.t("불러오는 중…"),FP_L+(PANE_R-FP_L)/2,TOP+130,14,MUTED,false,Paint.Align.CENTER);
        else if(pick.image!=null){
            p.setColor(WHITE);
            c.drawBitmap(pick.image,FP_L+6,TOP+28,p);
            fitted(c,pick.detail,FP_L+10,FP_B-12,11,PANE_R-FP_L-20,MUTED);
        }
        else if(pick.regular==null)text(c,UiText.t("이 글꼴을 열지 못했습니다"),FP_L+(PANE_R-FP_L)/2,TOP+130,14,MUTED,false,Paint.Align.CENTER);
        else{
            float y=TOP+60,bw=PANE_R-FP_L-20;float[] sizes={26,21,16,16};
            for(int i=0;i<FONT_SAMPLE.length;i++){
                boolean bold=i==1;Typeface tf=bold?(pick.bold!=null?pick.bold:pick.regular):pick.regular;
                p.setStyle(Paint.Style.FILL);p.setColor(WHITE);p.setTypeface(tf);p.setFakeBoldText(bold&&pick.bold==null);p.setTextSize(sizes[i]);
                float m=p.measureText(FONT_SAMPLE[i]);if(m>bw)p.setTextSize(sizes[i]*bw/m);
                c.drawText(FONT_SAMPLE[i],FP_L+10,y,p);p.setFakeBoldText(false);y+=sizes[i]+22;
            }
            fitted(c,pick.detail,FP_L+10,FP_B-12,11,bw,MUTED);
        }
        // state: what the system XML says now, and whether a reboot is still owed
        panel(c,FP_L,FS_T,PANE_R-FP_L,FS_B-FS_T,PANEL,LINE);
        float sw=PANE_R-FP_L-20;
        if(f!=null){
            fitted(c,UiText.t("설정된 글꼴")+"  "+f.currentName,FP_L+10,FS_T+24,13,sw,WHITE);
            fitted(c,f.pending?UiText.t("재부팅하면 화면에 반영됩니다"):UiText.t("지금 화면의 글꼴과 같습니다"),FP_L+10,FS_T+48,12,sw,f.pending?0xffffc24a:MUTED);
            String space=f.free>=0?String.format(Locale.US,UiText.t("시스템 남은 공간")+" %.1f MB",f.free/1048576.0):"",tool=f.root?"":UiText.t("루트 도구 없음");
            fitted(c,space+(space.length()>0&&tool.length()>0?"  ·  ":"")+tool,FP_L+10,FS_T+72,11,sw,f.root?MUTED:0xffffc24a);
        }
        if(s.fontBusy)text(c,UiText.t("작업 중…"),PANE_R-10,FS_T+24,12,BLUE,true,Paint.Align.RIGHT);
        button(c,UiText.t("선택한 글꼴 적용"),FP_L,FA_T,FA_SPLIT-4-FP_L,FA_H,false,14);
        button(c,UiText.t("재부팅"),FA_SPLIT+4,FA_T,PANE_R-FA_SPLIT-4,FA_H,f!=null&&f.pending,14);
    }
    private void language(Canvas c,State s){
        text(c,"Language",PANE_L+16,TOP+34,24,WHITE,true,Paint.Align.LEFT);
        for(int i=0;i<LANGUAGE_CODES.length;i++)button(c,LANGUAGE_NAMES[i],PANE_L+16,TOP+64+i*76,PANE_R-PANE_L-32,60,LANGUAGE_CODES[i].equals(UiText.selection(s.language)),20);
    }

    private void info(Canvas c,State s){
        panel(c,PANE_L,TOP+2,PANE_R-PANE_L,328,PANEL,LINE);
        float y=TOP+34;
        text(c,UiText.t("N 계기판")+"  "+s.version,PANE_L+16,y,18,WHITE,true,Paint.Align.LEFT);y+=34;
        String[] lines={
            UiText.t("차량이 이미 받는 데이터를 읽기만 합니다. 차량에 아무것도 보내지 않습니다."),
            "",
            UiText.t("원작: reikop/veloster-n-dashboard (MIT)"),
            UiText.t("플로팅 창 · 설정 백업 · 기록실 · 테마 · 화면 목록:"),
            "   "+UiText.t("sung9155/i30-pd-dashboard (i30 PD 포팅, MIT)에서 가져와 벨로스터 N에 맞춤"),
            "   "+UiText.t("고맙습니다: sung9155 · Eddie Hyun (i30 PD 포팅 — 내 차 3D 속도·상단 바 시계 등)"),
            UiText.t("플로팅 창 글꼴: Chakra Petch, SIL Open Font License 1.1"),
            "",
            UiText.t("오류가 나면 앱 내부 진단 기록에 남습니다 (차량 값·음원 정보 제외)."),
        };
        for(String l:lines){if(l.length()>0)fitted(c,l,PANE_L+16,y,13,PANE_R-PANE_L-32,MUTED);y+=24;}
        button(c,UiText.t("첫 설치 후 안내"),PANE_L+16,GUIDE_T,PANE_R-PANE_L-32,GUIDE_H,false,16);
        // USB 디버깅 (from My Apps): the requested OEM USB mode, and ON / OFF
        text(c,UiText.t("USB 디버깅"),PANE_L+4,USB_T+19,15,WHITE,true,Paint.Align.LEFT);
        fitted(c,s.usbStatus,PANE_L+4,USB_T+39,12,USB_ON_L-PANE_L-12,BLUE);
        button(c,"ON",USB_ON_L,USB_T,USB_W,USB_H,false,15);
        button(c,"OFF",USB_OFF_L,USB_T,USB_W,USB_H,false,15);
        text(c,UiText.t("OFF는 PC 연결을 끊을 수 있습니다 · 시동을 껐다 켜면 저절로 꺼집니다"),PANE_R,470,12,MUTED,false,Paint.Align.RIGHT);
    }

    // ---- primitives ----------------------------------------------------------------------------------------------
    private void label(Canvas c,int row,String s){fitted(c,s,PANE_L+4,fRow(row)+F_ROW_H/2+5,13,F_LABEL_W-10,MUTED);}
    private void chipRow(Canvas c,int row,String[] names,int selected){
        int n=names.length;float w=chipW(n);
        for(int i=0;i<n;i++){
            float l=chipL(i,n),t=fRow(row);
            int space=names[i].indexOf(' ');
            if(row==1&&w<60&&space>0){ // keep “Music only” legible in a five-button row
                boolean on=i==selected;
                panel(c,l,t,w,F_ROW_H,on?DIM:OFFCELL,on?BLUE:LINE);
                text(c,names[i].substring(0,space),l+w/2,t+15,12,on?BLUE:MUTED,true,Paint.Align.CENTER);
                text(c,names[i].substring(space+1),l+w/2,t+28,12,on?BLUE:MUTED,true,Paint.Align.CENTER);
            }else button(c,names[i],l,t,w,F_ROW_H,i==selected,13);
        }
    }
    private void toggle(Canvas c,String s,float l,float t,boolean on){
        panel(c,l,t,PANE_R-l,TOGGLE_H,on?DIM:OFFCELL,on?BLUE:LINE);
        fitted(c,s,l+12,t+TOGGLE_H/2+5,13,PANE_R-l-80,on?WHITE:MUTED);
        text(c,on?"ON":"OFF",PANE_R-12,t+TOGGLE_H/2+5,13,on?BLUE:MUTED,true,Paint.Align.RIGHT);
    }
    /** The category column; when it scrolls, clipped to its band with a small arrow where more is hidden. */
    private void cats(Canvas c,State s){
        float max=catMaxScroll(),sc=max>0?clampCatScroll(s.catScroll):0;
        if(max>0){c.save();c.clipRect(0,CAT_T,PANE_L-7,CAT_B);}
        for(int i=0;i<CATS;i++){float t=catTop(i)-sc;if(t+CAT_H<CAT_T||t>CAT_B)continue;
            boolean selected=i==s.cat;
            if(selected){
                panel(c,CAT_L,t,CAT_R-CAT_L,CAT_H,DIM,DIM);
                p.setColor(BLUE);c.drawRect(CAT_L+2,t+7,CAT_L+5,t+CAT_H-7,p);
            }
            text(c,UiText.t(CAT_NAMES[i]),CAT_L+17,t+CAT_H/2+6,16,selected?BLUE:MUTED,true,Paint.Align.LEFT);}
        if(max>0){c.restore();
            if(sc>0.5f)catArrow(c,CAT_T+2,true);
            if(sc<max-0.5f)catArrow(c,CAT_B-2,false);}
    }
    private void catArrow(Canvas c,float y,boolean up){
        float cx=(CAT_L+CAT_R)/2,d=up?7:-7;
        p.setColor(BG);c.drawRect(CAT_L,up?y-2:y-12,CAT_R,up?y+12:y+2,p);
        path.reset();path.moveTo(cx-10,y+d+(up?3:-3));path.lineTo(cx,y+(up?3:-3));path.lineTo(cx+10,y+d+(up?3:-3));
        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(BLUE);c.drawPath(path,p);p.setStyle(Paint.Style.FILL);
    }
    private void button(Canvas c,String s,float x,float y,float w,float h,boolean on,float size){
        panel(c,x,y,w,h,on?DIM:OFFCELL,on?BLUE:LINE);

        p.setTypeface(Typeface.DEFAULT_BOLD);p.setTextSize(size);float m=p.measureText(s);float k=m>w-16?(w-16)/m:1;
        text(c,s,x+w/2,y+h/2+size*k*0.36f,size*k,on?BLUE:MUTED,true,Paint.Align.CENTER);
    }
    private void panel(Canvas c,float x,float y,float w,float h,int fill,int edge){
        if(ThemeShapes.cell(c,p,path,rect,x,y,x+w,y+h,fill,edge))return;
        rect.set(x,y,x+w,y+h);p.setStyle(Paint.Style.FILL);p.setColor(fill);c.drawRoundRect(rect,8,8,p);
        if(edge!=LINE&&edge!=fill){
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1);p.setColor(edge);c.drawRoundRect(rect,8,8,p);
            p.setStyle(Paint.Style.FILL);
        }
    }
    private void fitted(Canvas c,String s,float x,float y,float size,float width,int color){
        p.setTypeface(Typeface.DEFAULT);p.setTextSize(size);float m=p.measureText(s);
        text(c,s,x,y,m>width?size*width/m:size,color,false,Paint.Align.LEFT);
    }
    private void text(Canvas c,String t,float x,float y,float size,int color,boolean bold,Paint.Align align){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);p.setTextSize(size);
        p.setTextAlign(align);c.drawText(t,x,y,p);p.setTextAlign(Paint.Align.LEFT);
    }
}
