package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import java.util.Locale;

/**
 * 설정: category grid, full-width menus and grouped controls over the dashboard body. Draws and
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
        U_ON=1200,U_OFF=1201,SETUP_GUIDE=1202,OPEN_MY_APPS=1203,FONT_UP=1300,FONT_DOWN=1301,FONT_SCAN=1302,FONT_APPLY=1303,FONT_REBOOT=1304,FONT_PICK=1310,
        N_OSD_ON=1400,N_OSD_OFF=1401,N_TURN_ON=1402,N_TURN_OFF=1403,N_MINI_ON=1404,N_MINI_OFF=1405,N_SAFE_ON=1430,N_SAFE_OFF=1431,N_NEON_ON=1432,N_NEON_OFF=1433,N_ALPHA=1410,N_PATCH_INSTALL=1420,N_PATCH_REMOVE=1421,LANGUAGE_PICK=1500,SPEED_PICK=1600;
    /** 내비 → 내비 패치 states (NaviPatchStatus order): no navigation, not installed, installed, older patch (still
     *  working, update offered), another update, factory navigation changed (must patch again). */
    public static final String[] NAVI_PATCH_STATES={"순정 내비를 찾지 못했습니다","설치 안 됨","설치됨","패치됨 · 업데이트 필요","다른 업데이트가 설치되어 있습니다","순정 내비가 바뀌었습니다 · 다시 설치하세요"};
    /** The patch version this dashboard installs (NaviPatcher.VERSION, set by VehicleDash). */
    public static volatile int naviPatchLatest;
    /** 내비 → 투명도: the alerts' and the turn card's opacity (VehicleDash.naviAlpha), opaque first: they are safety notices. */
    public static final String[] NAVI_ALPHA_NAMES={"불투명","진하게","보통","연하게"};
    public static final int[] NAVI_ALPHAS={255,217,178,128};
    /** 안내·통화 양보 (SoundYield.OFF, DUCK, STOP) and 속도 따라 키우기 (SoundYield.speedBoost levels 0..3), from i30 PD v1.18.0. */
    public static final String[] SOUND_YIELDS={"끔","안내 때 줄이기","안내 때 멈추기"},SOUND_BOOSTS={"끔","약 (+3 dB)","중 (+6 dB)","강 (+9 dB)"};
    public static final String[] DOWN_SCOPES={"끔","람다 · 타코","람다 · 타코 · 레이스 · F1 · 퍼포먼스","모든 화면"};
    public static final String[] DOWN_NAMES={"1단 내림","2단 내림","3단 내림"};
    public static boolean downScreen(int scope,int page){
        return scope>=0&&(scope==2||page==DashboardPage.LAMBDA||page==DashboardPage.TACHO||
            scope==1&&(page==DashboardPage.RACE||page==DashboardPage.F1||page==DashboardPage.PERFORMANCE));
    }
    public static final String[] BEEP_SOUNDS={"삐빅","삑","상승 3음","레이스 버저","틱틱",
        "삐빅 · 3번","삐빅 · 4번 빠르게","연타 · 5번","삐빅 · 낮게","삐빅 · 높게","두 번 · 길고 짧게","상승 2음","하강 2음","하강 3음","빠른 상승 4음","5도 위로","옥타브 위로","맑은 차임","두 음 차임","낮은 차임","유리 톡","디지털 3틱","짧은 펄스 · 낮게","긴 비프","낮은 톤"};

    // ---- geometry (800 x 480) ------------------------------------------------------------------------------------
    static final float PANE_L=180,PANE_R=782,TOP=60,BOTTOM=472;
    static final int MENU=-1,BACK=1700,CLOSE=1701,SECTION=1710,COUNT=1720,PIN=1730,CLOCK=1740,
        SCREEN_PREV=1750,SCREEN_NEXT=1751,FULL=1760,FILTER=1770,STAR=1800,FONT_JUMP=1900,FONT_PAGE=1901;
    static final int SCREEN_ROWS=10,FONT_ROWS=12;
    static final float F_ROW_T=62,F_ROW_H=36,F_ROW_STEP=41,F_LABEL_W=88,F_CTRL_L=PANE_L+F_LABEL_W,F_CTRL_R=560,PREVIEW_L=572,PREVIEW_T=62,PREVIEW_B=378;
    static final float TOGGLE_T1=386,TOGGLE_T2=430,TOGGLE_H=38;
    /** 정보: app shortcut, installation guide and USB debugging controls. */
    static final float MY_APPS_W=184,MY_APPS_H=42,MY_APPS_L=PANE_R-16-MY_APPS_W,MY_APPS_T=TOP+8;
    static final float USB_T=402,USB_H=44,USB_W=170,USB_OFF_L=PANE_R-USB_W,USB_ON_L=USB_OFF_L-8-USB_W;
    static final float GUIDE_T=350,GUIDE_H=40;
    static final float FP_L=482,FP_T=111,FP_B=336,FS_T=342,FS_B=412,FA_T=420,FA_H=48,FA_SPLIT=655;
    static boolean in(float x,float y,float l,float t,float r,float b){return x>=l&&x<=r&&y>=t&&y<=b;}
    static float fRow(int i){return F_ROW_T+i*F_ROW_STEP;}
    /** n equal chips across the control column of a floating row. */
    static float chipL(int i,int n){float w=(F_CTRL_R-F_CTRL_L-(n-1)*6)/n;return F_CTRL_L+i*(w+6);}
    static float chipW(int n){return (F_CTRL_R-F_CTRL_L-(n-1)*6)/n;}

    static int hit(State s,float x,float y){
        if(!SettingsMenu.wide(s.cat)&&x>=PANE_L)return paneHit(s,x,y);
        return SettingsMenu.hit(s,x,y);
    }
    static int hit(int cat,float x,float y){State s=new State();s.cat=cat;return hit(s,x,y);}
    private static int paneHit(State s,float x,float y){
        switch(s.cat){
            case SOUND:return SoundPane.hit(s,x,y);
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
            case NAVI:{int a;
                if((a=chips(x,y,0,2,N_TURN_ON))!=NONE)return a;
                if((a=chips(x,y,1,2,N_MINI_ON))!=NONE)return a;
                if((a=chips(x,y,2,2,N_SAFE_ON))!=NONE)return a;
                if((a=chips(x,y,3,2,N_OSD_ON))!=NONE)return a;
                if((a=chips(x,y,4,NAVI_ALPHA_NAMES.length,N_ALPHA))!=NONE)return a;
                if((a=chips(x,y,7,2,N_PATCH_INSTALL))!=NONE)return a;
                return NONE;}
            case INFO:
                if(in(x,y,MY_APPS_L,MY_APPS_T,MY_APPS_L+MY_APPS_W,MY_APPS_T+MY_APPS_H))return OPEN_MY_APPS;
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
    // ---- drawing -------------------------------------------------------------------------------------------------
    static final int BG=0xff040506,PANEL=0xff101315,LINE=0xff303638,BLUE=0xffa4d9ef,WHITE=0xffe1edf2,MUTED=0xff91a5ae,DIM=0xff233b46,OFFCELL=0xff111415;
    private final ThemedPaint p=new ThemedPaint(3);
    private final MenuArt art=new MenuArt();
    /** What the panes show that the dashboard keeps: the page on screen, the backup file, the app version. */
    public static final class State{
        public int cat=MENU,page,section,pending=-1,screenTop,fontFilter;
        public boolean clock12,floatFull;
        public int floatX=40,floatY=80;
        final SettingsMenu.FontRows fontRows=new SettingsMenu.FontRows();
        public String backupPath="",backupTime="",version="",usbStatus="";
        public String language="auto";
        public int speedSource;
        /** 주행 모드: accent follows the mode, the mode opens its screen, the screen per mode (-1 원래 화면), the mode now (-1 none). */
        public boolean modeColor,modeScreen,tyreTemperature;public String tyreStatus="";
        /** 사운드: switches, voices and volumes (percent). */
        public boolean engineOn,beepOn,floatEngine,floatBeep,rearUnavailable,splitFallback;
        public int shiftTarget=ShiftGuide.DEFAULT,beepRpm=ShiftGuide.Beep.FOLLOW;
        public int soundTab,yield,boost,beep,beepVol=70,chimeKmh,chime,fxVol=70,downScope=-1;
        public int[] downSounds={0,5,6};
        public SoundSettings tuning=new SoundSettings();
        public int[] modeTargets=new int[DriveModes.NAMES.length];public int modeNow=-1;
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
        art.fill(c,0,52,800,428,MenuArt.BG);
        SettingsMenu.draw(art,c,s,now);
        switch(s.cat){
            case SPEED:speed(c,s);break;
            case DRIVE:drive(c,s);break;
            case SOUND:SoundPane.draw(this,c,s);break;
            case RECORDS:records(c);break;
            case BACKUP:backup(c,s);break;
            case FONT:fonts(c,s);break;
            case NAVI:navi(c,s);break;
            case LANGUAGE:language(c,s);break;
            case INFO:info(c,s);break;
        }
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
        fitted(c,UiText.t("공기압과 별도로 온도를 조회합니다"),PREVIEW_L+12,PREVIEW_T+253,12,PANE_R-PREVIEW_L-24,MUTED);
        fitted(c,s.tyreTemperature?s.tyreStatus:UiText.t("응답이 있을 때만 °C로 표시합니다"),PREVIEW_L+12,PREVIEW_T+277,12,PANE_R-PREVIEW_L-24,s.tyreTemperature?BLUE:MUTED);
        button(c,UiText.t("켜기"),PREVIEW_L,TOGGLE_T1,PANE_R-PREVIEW_L,TOGGLE_H,s.tyreTemperature,15);
        button(c,UiText.t("끄기"),PREVIEW_L,TOGGLE_T2,PANE_R-PREVIEW_L,TOGGLE_H,!s.tyreTemperature,15);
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
        // Bundled samples are prepared offline. Only device fonts need live text.
        panel(c,FP_L,FP_T+2,PANE_R-FP_L,FP_B-FP_T-2,0xff0b0f12,LINE);
        text(c,UiText.t("미리보기"),FP_L+10,FP_T+20,11,MUTED,true,Paint.Align.LEFT);
        FontManager.Entry pick=f!=null&&s.fontPick>=0&&s.fontPick<n?f.entries.get(s.fontPick):null;
        if(pick==null)text(c,UiText.t("왼쪽에서 글꼴을 고르세요"),FP_L+(PANE_R-FP_L)/2,FP_T+130,14,MUTED,false,Paint.Align.CENTER);
        else if(pick.needsLoad())text(c,UiText.t("불러오는 중…"),FP_L+(PANE_R-FP_L)/2,FP_T+130,14,MUTED,false,Paint.Align.CENTER);
        else if(pick.image!=null){
            p.setColor(WHITE);
            c.drawBitmap(pick.image,FP_L+6,FP_T+22,p);
            fitted(c,pick.detail,FP_L+10,FP_B-7,11,PANE_R-FP_L-20,MUTED);
        }
        else if(pick.regular==null)text(c,UiText.t("이 글꼴을 열지 못했습니다"),FP_L+(PANE_R-FP_L)/2,FP_T+130,14,MUTED,false,Paint.Align.CENTER);
        else{
            float y=FP_T+55,bw=PANE_R-FP_L-20;float[] sizes={26,21,16,16};
            for(int i=0;i<FONT_SAMPLE.length;i++){
                boolean bold=i==1;Typeface tf=bold?(pick.bold!=null?pick.bold:pick.regular):pick.regular;
                p.setStyle(Paint.Style.FILL);p.setColor(WHITE);p.setTypeface(tf);p.setFakeBoldText(bold&&pick.bold==null);p.setTextSize(sizes[i]);
                float m=p.measureText(FONT_SAMPLE[i]);if(m>bw)p.setTextSize(sizes[i]*bw/m);
                c.drawText(FONT_SAMPLE[i],FP_L+10,y,p);p.setFakeBoldText(false);y+=sizes[i]+22;
            }
            fitted(c,pick.detail,FP_L+10,FP_B-7,11,bw,MUTED);
        }
        // state: what the system XML says now, and whether a reboot is still owed
        panel(c,FP_L,FS_T,PANE_R-FP_L,FS_B-FS_T,PANEL,LINE);
        float sw=PANE_R-FP_L-20;
        if(f!=null){
            fitted(c,UiText.t("설정된 글꼴")+"  "+f.currentName,FP_L+10,FS_T+19,13,sw,WHITE);
            fitted(c,f.pending?UiText.t("재부팅하면 화면에 반영됩니다"):UiText.t("지금 화면의 글꼴과 같습니다"),FP_L+10,FS_T+40,12,sw,f.pending?0xffffc24a:MUTED);
            String space=f.free>=0?String.format(Locale.US,UiText.t("시스템 남은 공간")+" %.1f MB",f.free/1048576.0):"",tool=f.root?"":UiText.t("루트 도구 없음");
            fitted(c,space+(space.length()>0&&tool.length()>0?"  ·  ":"")+tool,FP_L+10,FS_T+60,11,sw,f.root?MUTED:0xffffc24a);
        }
        if(s.fontBusy)text(c,UiText.t("작업 중…"),PANE_R-10,FS_T+19,12,BLUE,true,Paint.Align.RIGHT);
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
        button(c,UiText.t("내 앱 열기"),MY_APPS_L,MY_APPS_T,MY_APPS_W,MY_APPS_H,false,16);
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
        int n=names.length;
        for(int i=0;i<n;i++)button(c,names[i],chipL(i,n),fRow(row),chipW(n),F_ROW_H,i==selected,13);
    }
    void button(Canvas c,String s,float x,float y,float w,float h,boolean on,float size){
        art.key(c,s,x,y,w,h,on,size);
    }
    private void panel(Canvas c,float x,float y,float w,float h,int fill,int edge){
        art.surface(c,x,y,w,h,8,fill==PANEL?MenuArt.PANEL:Theme.current().map(fill),edge==LINE?MenuArt.LINE:Theme.current().map(edge));
    }
    void fitted(Canvas c,String s,float x,float y,float size,float width,int color){
        p.setTypeface(Typeface.DEFAULT);p.setTextSize(size);float m=p.measureText(s);
        text(c,s,x,y,m>width?size*width/m:size,color,false,Paint.Align.LEFT);
    }
    private void text(Canvas c,String t,float x,float y,float size,int color,boolean bold,Paint.Align align){
        p.setStyle(Paint.Style.FILL);p.setColor(color);p.setTypeface(bold?Typeface.DEFAULT_BOLD:Typeface.DEFAULT);p.setTextSize(size);
        p.setTextAlign(align);c.drawText(t,x,y,p);p.setTextAlign(Paint.Align.LEFT);
    }
}
