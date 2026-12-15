package com.veloster.dashboard;

import android.content.Context;
import com.hkmc.bcm.BCMManager;
import com.hkmc.bcm.BCMPowerListener;

/** Listen also across sleep/resume. Polling catches a missed callback on a warm start. */
final class Ignition {
    private BCMManager manager;
    private final BCMPowerListener listener;
    private volatile int event=-1;
    private long checkAt;
    private boolean listening;
    Ignition(final Runnable changed){
        listener=new BCMPowerListener(){
            public void onIgnitionChanged(boolean on){event=on?1:0;changed.run();}
        };
    }
    int current(Context context,long now){
        if(manager==null){
            manager=(BCMManager)com.hkmc.VehicleInfoManager.getInstance(context)
                .getService(com.hkmc.VehicleInfoManager.BCM_SERVICE);
            if(manager==null)return -1;
            try{manager.addPowerListener(listener);listening=true;}
            catch(RuntimeException|LinkageError unavailable){listening=false;}
        }
        if(now>=checkAt){
            event=manager.getIGNStatus()?1:0;
            checkAt=now+5000;
        }
        return event;
    }
    void close(){
        if(manager!=null&&listening)try{manager.removePowerListener(listener);}catch(RuntimeException|LinkageError ignored){}
        manager=null;
    }
}
