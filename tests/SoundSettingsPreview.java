package com.veloster.vehicle;

import android.graphics.Canvas;
import com.veloster.i18n.UiText;

public final class SoundSettingsPreview {
    private static void check(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void render(String folder)throws Exception{
        SettingsPanel.State s=new SettingsPanel.State();s.cat=SettingsPanel.SOUND;
        s.engineOn=true;s.beepOn=true;s.chimeKmh=105;s.tuning.engine=5;
        SettingsPanel panel=new SettingsPanel();
        for(String lang:new String[]{"ko","en"}){
            UiText.configure(lang,lang);
            for(int tab=0;tab<3;tab++){
                s.soundTab=tab;
                Canvas c=new Canvas(800,480);panel.draw(c,s,1000);
                if(lang.equals("en"))for(String name:c.texts)
                    check(!name.matches(".*[가-힣].*"),"untranslated sound label "+name);
                for(int i=0;i<3;i++)check(SettingsPanel.hit(s,230+203*i,79)==SoundPane.TAB+i,"sound tab "+i);
                if(tab==0){
                    check(SettingsPanel.hit(s,301,132)==SoundPane.BEEP,"upshift on");
                    check(SettingsPanel.hit(s,301,177)==SoundPane.FOLLOW,"follow F1");
                    check(SettingsPanel.hit(s,441,177)==SoundPane.MANUAL,"manual");
                    check(c.texts.contains("6000  ›"),"linked F1 RPM");
                    for(int i=0;i<3;i++)check(SettingsPanel.hit(s,299+75*i,221)==SoundPane.BEEP_RPM+i,"beep RPM action "+i);
                    check(SettingsPanel.hit(s,441,264)==SoundPane.BEEP_SOUND,"tone picker");
                    check(SettingsPanel.hit(s,441,310)==SoundPane.BEEP_VOL+2,"beep volume");
                    check(SettingsPanel.hit(s,623,310)==SoundPane.FLOAT_BEEP,"floating alerts");
                    s.beepRpm=5100;s.shiftTarget=6400;
                    Canvas manual=new Canvas(800,480);panel.draw(manual,s,1000);
                    check(manual.texts.contains("5100  ›"),"manual RPM");
                    manual.write(folder+"/sound-manual-"+lang+".png");
                    s.beepRpm=0;s.shiftTarget=ShiftGuide.DEFAULT;
                    check(SettingsPanel.hit(s,620,133)==SoundPane.DOWN_SCOPE,"downshift screens");
                    check(SettingsPanel.hit(s,393,354)==SoundPane.CHIME+1,"chime default/off");
                    check(SettingsPanel.hit(s,641,354)==SoundPane.TEST_BEEP,"preview beep");
                }else if(tab==1){
                    for(int i=0;i<12;i++)check(SettingsPanel.hit(s,270+203*(i%3),177+44*(i/3))==SoundPane.VOICE+i,"engine "+i);
                    check(SettingsPanel.hit(s,650,351)==SoundPane.EXHAUST+2,"exhaust");
                    check(SettingsPanel.hit(s,300,450)==SoundPane.REV,"preview");
                }else{
                    check(c.texts.contains("120 ms"),"default lead");
                    check(SettingsPanel.hit(s,680,178)==SoundPane.ADJUST+3*SoundSettings.LEAD+1,"reset lead");
                    check(SettingsPanel.hit(s,452,312)==SoundPane.ADJUST+11,"turbo level up");
                    check(SettingsPanel.hit(s,452,403)==SoundPane.BASS+2,"bass up");
                    check(SettingsPanel.hit(s,628,441)==SoundPane.SPEAKERS,"default speakers");
                    check(SettingsPanel.hit(s,676,441)==SoundPane.SPEAKERS+1,"rear speakers");
                    check(SettingsPanel.hit(s,300,441)==SoundPane.REV,"preview beside speakers");
                    s.tuning.speakers=SoundSettings.REAR;
                    Canvas rear=new Canvas(800,480);panel.draw(rear,s,1000);
                    check(rear.texts.contains(UiText.t("후방만")),"rear label");
                    rear.write(folder+"/sound-rear-"+lang+".png");
                    s.rearUnavailable=true;
                    Canvas failed=new Canvas(800,480);panel.draw(failed,s,1000);
                    check(failed.texts.contains(UiText.t("후방 출력 불가 · 기본을 선택하세요")),"rear refusal");
                    failed.write(folder+"/sound-unavailable-"+lang+".png");
                    s.rearUnavailable=false;s.tuning.speakers=SoundSettings.SPLIT;
                    for(int i=0;i<3;i++)check(SettingsPanel.hit(s,610+i*70,441)==SoundPane.SPEAKERS+i,"speaker choice "+i);
                    Canvas split=new Canvas(800,480);panel.draw(split,s,1000);
                    check(split.texts.contains(UiText.t("엔진은 음악과 함께 · 배기는 후방")),"split routing");
                    split.write(folder+"/sound-split-"+lang+".png");
                    s.splitFallback=true;
                    Canvas fallback=new Canvas(800,480);panel.draw(fallback,s,1000);
                    check(fallback.texts.contains(UiText.t("분리 불가 · 엔진과 배기 모두 후방")),"split fallback");
                    fallback.write(folder+"/sound-fallback-"+lang+".png");
                    s.splitFallback=false;s.tuning.speakers=SoundSettings.NORMAL;
                    s.tuning.engine=SoundSettings.CALM;
                    check(SettingsPanel.hit(s,742,441)==SoundPane.SPEAKERS+2,"split for quiet stock");
                    check(SettingsPanel.hit(s,452,312)==SettingsPanel.NONE,"no turbo control on quiet stock");
                    check(SettingsPanel.hit(s,452,403)==SettingsPanel.NONE,"no bass override");
                    s.tuning.engine=5;
                }
                c.write(folder+"/sound-"+tab+"-"+lang+".png");
            }
        }
        UiText.configure("ko","ko");
    }
}
