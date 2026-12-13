package com.veloster.vehicle;

import com.veloster.i18n.UiText;
import android.app.Activity;
import android.content.SharedPreferences;

/** Local graph selection and time window only; no vehicle setting commands. */
public final class GraphEditor {
    private final Activity activity;
    private final GraphLayout layout;
    private final SharedPreferences prefs;
    private final Runnable changed;
    private final TilePicker picker;
    GraphEditor(Activity a,GraphLayout l,Runnable invalidate,TilePicker picker){
        this.picker=picker;
        activity=a;layout=l;changed=invalidate;prefs=a.getSharedPreferences("nmode_vehicle_graphs",0);
        try{layout.window(prefs.getInt("window",60000));}catch(IllegalArgumentException e){}catch(ClassCastException e){}
        for(int i=0;i<GraphLayout.SLOTS;i++)try{layout.signal(i,prefs.getInt("signal_"+i,layout.signal(i)));}catch(IllegalArgumentException e){}catch(ClassCastException e){}
    }
    private void save(){SharedPreferences.Editor e=prefs.edit().putInt("window",(int)layout.window());for(int i=0;i<GraphLayout.SLOTS;i++)e.putInt("signal_"+i,layout.signal(i));e.apply();changed.run();}
    public void window(long value){picker.dismiss();layout.window(value);save();}
    void edit(final int slot,VehicleProfile profile){
        if(slot<0||slot>=GraphLayout.SLOTS||activity.isFinishing())return;
        String title=UiText.t("그래프 ")+(slot+1)+" · "+UiText.t(Telemetry.LABELS[layout.signal(slot)]);
        picker.open(title,profile,false,false,layout.signal(slot),new TilePicker.Pick(){public void pick(int signal){
            layout.signal(slot,signal);save();
        }});
    }
}
