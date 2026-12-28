package com.veloster.vehicle;

import android.graphics.Canvas;
import static com.veloster.i18n.UiText.t;
import static com.veloster.vehicle.SettingsPanel.*;

/** Sound settings on the 800 x 480 display. Drawing and touch use the same button rectangles. */
final class SoundPane {
    static final int TAB=1100,ENGINE=1103,FLOAT_ENGINE=1105,REV=1106,RESET=1107,
        VOICE=1110,EXHAUST=1122,ADJUST=1126,BASS=1156,LOUD=1159,YIELD=1160,BOOST=1161,
        BEEP=1162,BEEP_SOUND=1164,BEEP_VOL=1165,FLOAT_BEEP=1168,DOWN_SCOPE=1169,DOWN_SOUND=1170,
        CHIME=1173,CHIME_SOUND=1176,FX_VOL=1177,TEST_BEEP=1180,TEST_CHIME=1181,
        BEEP_RPM=1182,FOLLOW=1185,MANUAL=1186,SPEAKERS=1187;
    static final int ALERTS=0,ENGINES=1,TUNING=2;
    private static final String[] TABS={"변속음·차임","엔진 사운드","소리 조절"};
    private static final String[] SPEAKER_NAMES={"기본","후방만","분리"};
    private static final int LEFT=180,RIGHT=490,W=292,H=38;
    private final SettingsPanel panel;
    private final Canvas canvas;
    private final State s;
    private final float x,y;
    private int action=NONE;
    private SoundPane(SettingsPanel panel,Canvas c,State s,float x,float y){
        this.panel=panel;canvas=c;this.s=s;this.x=x;this.y=y;
    }
    static void draw(SettingsPanel p,Canvas c,State s){new SoundPane(p,c,s,0,0).layout();}
    static int hit(State s,float x,float y){
        SoundPane view=new SoundPane(null,null,s,x,y);
        view.layout();return view.action;
    }
    private static int top(int row){return 115+row*44;}
    private void cell(int id,String name,int left,int top,int width,boolean on){
        if(canvas==null){
            if(in(x,y,left,top,left+width,top+H))action=id;
        }else panel.button(canvas,name,left,top,width,H,on,14);
    }
    private void label(int left,int row,String name){
        if(canvas!=null)panel.fitted(canvas,t(name),left+2,top(row)+24,14,88,MUTED);
    }
    private void choice(int left,int row,String name,String value,int id,boolean on){
        label(left,row,name);
        cell(id,t(value)+"  ›",left+96,top(row),W-96,on);
    }
    private void toggle(int left,int row,String name,int id,boolean on){
        label(left,row,name);
        cell(id,t("켜기"),left+96,top(row),95,on);
        cell(id+1,t("끄기"),left+197,top(row),95,!on);
    }
    private void step(int left,int row,String name,String value,int id){
        label(left,row,name);
        cell(id,"−",left+96,top(row),47,false);
        cell(id+1,value,left+149,top(row),90,false);
        cell(id+2,"+",left+245,top(row),47,false);
    }
    private void layout(){
        for(int i=0;i<TABS.length;i++)cell(TAB+i,t(TABS[i]),LEFT+203*i,62,196,s.soundTab==i);
        if(s.soundTab==ALERTS)alerts();
        else if(s.soundTab==ENGINES)engines();
        else tuning();
    }
    private void alerts(){
        toggle(LEFT,0,"변속 알림음",BEEP,s.beepOn);
        label(LEFT,1,"RPM 기준");
        cell(FOLLOW,t("F1 연동"),LEFT+96,top(1),95,s.beepRpm==ShiftGuide.Beep.FOLLOW);
        cell(MANUAL,t("직접 설정"),LEFT+197,top(1),95,s.beepRpm!=ShiftGuide.Beep.FOLLOW);
        step(LEFT,2,"변속음 RPM",ShiftGuide.Beep.target(s.beepRpm,s.shiftTarget)+"  ›",BEEP_RPM);
        choice(LEFT,3,"알림 소리",BEEP_SOUNDS[s.beep],BEEP_SOUND,false);
        step(LEFT,4,"알림 볼륨",s.beepVol+"%",BEEP_VOL);
        step(LEFT,5,"과속 차임",s.chimeKmh<=0?t("끔"):s.chimeKmh+" km/h",CHIME);
        choice(LEFT,6,"차임 소리",SpeedChime.NAMES[s.chime],CHIME_SOUND,false);
        step(LEFT,7,"효과음 볼륨",s.fxVol+"%",FX_VOL);
        choice(RIGHT,0,"다운시프트음",DOWN_SCOPES[s.downScope+1],DOWN_SCOPE,s.downScope>=0);
        for(int k=0;k<3;k++)choice(RIGHT,1+k,DOWN_NAMES[k],s.downSounds[k]<0?"끔":BEEP_SOUNDS[s.downSounds[k]],DOWN_SOUND+k,false);
        cell(FLOAT_BEEP,t("플로팅 중 변속 알림")+(s.floatBeep?"  ON":"  OFF"),RIGHT,top(4),W,s.floatBeep);
        if(canvas!=null)panel.fitted(canvas,t("차임 속도를 누르면 끔 ↔ 105 km/h"),RIGHT+2,top(7)+24,13,W-4,MUTED);
        cell(TEST_BEEP,t("변속음 미리 듣기"),RIGHT,top(5),W,false);
        cell(TEST_CHIME,t("차임 미리 듣기"),RIGHT,top(6),W,false);
    }
    private void preview(int left){
        cell(REV,t(RevPreview.held?"미리듣기 정지":"엔진음 미리듣기"),left,top(7),W,RevPreview.held);
    }
    private void engines(){
        SoundSettings a=s.tuning;
        toggle(LEFT,0,"엔진 사운드",ENGINE,s.engineOn);
        cell(FLOAT_ENGINE,t("플로팅 중 엔진음")+(s.floatEngine?"  ON":"  OFF"),RIGHT,top(0),W,s.floatEngine);
        for(int i=0;i<SoundSettings.ENGINES.length;i++)
            cell(VOICE+i,t(SoundSettings.ENGINES[i]),LEFT+203*(i%3),top(1+i/3),196,a.tile()==i);
        label(LEFT,5,"배기");
        if(a.engine!=SoundSettings.CALM){
            for(int i=0;i<4;i++)cell(EXHAUST+i,t(SoundSettings.EXHAUSTS[i]),LEFT+96+i*128,top(5),122,a.exhaust==i);
        }else if(canvas!=null)panel.fitted(canvas,t("전용 배기음"),LEFT+96,top(5)+24,14,490,MUTED);
        step(LEFT,6,"엔진 볼륨",a.values[SoundSettings.VOLUME]+"%",ADJUST);
        choice(RIGHT,6,"속도 따라 키우기",SOUND_BOOSTS[s.boost],BOOST,false);
        preview(LEFT);
        choice(RIGHT,7,"안내·통화 양보",SOUND_YIELDS[s.yield],YIELD,false);
    }
    private void tuning(){
        SoundSettings a=s.tuning;
        if(canvas!=null){
            if(a.speakers!=SoundSettings.NORMAL&&s.rearUnavailable){
                panel.fitted(canvas,t("후방 출력 불가 · 기본을 선택하세요"),LEFT+2,top(0)+24,15,W-4,0xffffbb73);
            }else if(a.speakers==SoundSettings.SPLIT){
                String status=s.splitFallback?"분리 불가 · 엔진과 배기 모두 후방":"엔진은 음악과 함께 · 배기는 후방";
                panel.fitted(canvas,t(status),LEFT+2,top(0)+24,15,W-4,s.splitFallback?0xffffbb73:BLUE);
            }else{
                panel.fitted(canvas,t(SoundSettings.ENGINES[a.tile()]),LEFT+2,top(0)+24,16,145,BLUE);
                panel.fitted(canvas,t("숫자를 누르면 초기화"),LEFT+168,top(0)+24,13,W-170,MUTED);
            }
        }
        cell(RESET,t("소리 조절 초기화"),RIGHT,top(0),W,false);
        for(int k=0;k<a.values.length;k++){
            int col=k<5?LEFT:RIGHT,row=1+k%5;
            if(a.used(k))step(col,row,SoundSettings.NAMES[k],a.values[k]+(k==SoundSettings.LEAD?" ms":"%"),ADJUST+3*k);
            else label(col,row,t(SoundSettings.NAMES[k])+"   —");
        }
        if(a.engine!=SoundSettings.CALM){
            int bass=a.bass-SoundSettings.BASS_DEFAULT;
            step(LEFT,6,"저음",(bass>0?"+":"")+bass,BASS);
        }
        cell(LOUD,t("음악 중 크게")+(a.loud?"  ON":"  OFF"),RIGHT,top(6),W,a.loud);
        preview(LEFT);
        label(RIGHT,7,"배기음 위치");
        for(int i=0;i<SPEAKER_NAMES.length;i++)
            cell(SPEAKERS+i,t(SPEAKER_NAMES[i]),RIGHT+88+70*i,top(7),64,a.speakers==i);
    }
}
