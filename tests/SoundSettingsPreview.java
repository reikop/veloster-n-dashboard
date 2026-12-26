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
                    check(SettingsPanel.hit(s,620,133)==SoundPane.DOWN_SCOPE,"downshift screens");
                    check(SettingsPanel.hit(s,393,354)==SoundPane.CHIME+1,"chime default/off");
                    check(SettingsPanel.hit(s,641,354)==SoundPane.TEST_BEEP,"preview beep");
                }else if(tab==1){
                    for(int i=0;i<12;i++)check(SettingsPanel.hit(s,270+203*(i%3),177+44*(i/3))==SoundPane.VOICE+i,"engine "+i);
                    check(SettingsPanel.hit(s,650,351)==SoundPane.EXHAUST+2,"exhaust");
                    check(SettingsPanel.hit(s,300,450)==SoundPane.REV,"preview");
                }else{
                    check(SettingsPanel.hit(s,452,312)==SoundPane.ADJUST+11,"turbo level up");
                    check(SettingsPanel.hit(s,452,403)==SoundPane.BASS+2,"bass up");
                    s.tuning.engine=SoundSettings.CALM;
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
