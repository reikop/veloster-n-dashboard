package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.app.Activity;
import android.content.SharedPreferences;

/** Local display customization only. Uses the same card geometry as GaugeRenderer. */
public final class GaugeEditor {
    private final Activity activity;
    private final GaugeLayout layout;
    private final Runnable invalidate;
    private final SharedPreferences prefs;
    private final TilePicker picker;
    GaugeEditor(Activity a,GaugeLayout l,Runnable changed,TilePicker picker){
        this.picker=picker;
        activity=a;layout=l;invalidate=changed;prefs=a.getSharedPreferences("nmode_vehicle_gauges",0);
        try{layout.dense(prefs.getInt("dense",0)==1);}catch(ClassCastException e){/* Keep default grid. */}
        for(int i=0;i<GaugeLayout.SLOTS;i++){
            try{layout.set(i,prefs.getInt("signal_"+i,l.signal(i)),prefs.getInt("style_"+i,l.style(i)));}
            catch(IllegalArgumentException e){/* Corrupt selection: retain this slot's default. */}
            catch(ClassCastException e){/* Preferences from an incompatible version. */}
        }
    }
    public int hit(float x,float y){return layout.hit(x,y);}
    public void toggleGrid(){picker.dismiss();layout.dense(!layout.dense());save();}
    private void save(){SharedPreferences.Editor e=prefs.edit();e.putInt("dense",layout.dense()?1:0);for(int i=0;i<GaugeLayout.SLOTS;i++){e.putInt("signal_"+i,layout.signal(i));e.putInt("style_"+i,layout.style(i));}e.apply();invalidate.run();}
    void edit(final int slot,final VehicleProfile profile){
        if(slot<0||slot>=layout.count()||activity.isFinishing())return;
        final int signal=layout.signal(slot);
        final String title=UiText.t("게이지 ")+(slot+1)+" · "+UiText.t(Telemetry.LABELS[signal]);
        picker.menu(title,new TilePicker.Pick(){public void pick(int which){
            switch(which){
                case 0:
                    picker.open(title,profile,false,false,signal,new TilePicker.Pick(){public void pick(int id){
                        layout.set(slot,id,layout.style(slot));save();
                    }});
                    break;
                case 1:
                    picker.styles(signal,layout.style(slot),new TilePicker.Pick(){public void pick(int style){
                        layout.set(slot,signal,style);save();
                    }});
                    break;
                case 2:
                    String[] names=new String[layout.count()];
                    for(int i=0;i<names.length;i++)names[i]=UiText.t(Telemetry.LABELS[layout.signal(i)]);
                    picker.slots(UiText.t("위치를 바꿀 칸"),names,slot,new TilePicker.Pick(){public void pick(int to){
                        layout.swap(slot,to);save();
                    }});
                    break;
                case 3:
                    picker.confirm(new TilePicker.Pick(){public void pick(int ignored){layout.reset();save();}});
                    break;
            }
        }});
    }
}
