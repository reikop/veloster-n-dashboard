package com.veloster.carplayhub;

import android.content.Context;
import com.hkmc.setup.VideoSetupListener;
import com.hkmc.setup.VideoSetupManager;

/** Keep optional automotive classes out of the activity and service signatures. */
final class OemDisplay implements BrightnessProfiles.Display {
    private final VideoSetupManager manager;
    private final VideoSetupListener listener;

    OemDisplay(Context context,final Runnable changed){
        manager=new VideoSetupManager(context);
        listener=new VideoSetupListener(){
            public void onDimChanged(int mode){changed.run();}
            public void onIlluminateStatusChanged(boolean day){changed.run();}
        };
        manager.addListener(listener);
    }

    public int mode(){return manager.getDim();}
    public int minimum(){return BrightnessProfiles.minimumFromOem(manager.getMinManualBrightLevel());}
    public int level(){return BrightnessProfiles.fromOem(manager.getLastManualBrightLevel());}
    public boolean daylight(){return manager.getIlluminateStatus();}
    public void setMode(int mode){manager.setDim(mode);}
    public void setLevel(int level){manager.setManualBrightness(BrightnessProfiles.toOem(level));}
    public void close(){manager.removeListener(listener);}
}
