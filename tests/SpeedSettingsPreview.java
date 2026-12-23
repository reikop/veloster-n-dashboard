package com.veloster.vehicle;
import android.graphics.Canvas;
import com.veloster.i18n.UiText;
public final class SpeedSettingsPreview {
    public static void render(String folder)throws Exception{
        
        SettingsPanel.State state=new SettingsPanel.State();
        state.cat=SettingsPanel.SPEED;state.speedSource=SpeedSource.REAR;
        state.catScroll=SettingsPanel.revealCat(state.cat,0);
        for(String lang:new String[]{"ko","en"}){
            UiText.configure(lang,lang);
            SettingsPanel panel=new SettingsPanel();
            Canvas c=new Canvas(800,480);panel.draw(c,state,1000);
            if(!c.texts.contains(UiText.t("뒷바퀴 평균")))throw new AssertionError("Speed source is visible");
            for(int i=0;i<3;i++)
                if(SettingsPanel.hit(SettingsPanel.SPEED,state.catScroll,500,136+i*62)!=SettingsPanel.SPEED_PICK+i)throw new AssertionError("Speed source touch");
            c.write(folder+"/speed-source-"+lang+".png");
        }
        UiText.configure("ko","ko");
    }
}
