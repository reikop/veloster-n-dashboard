package com.hkmc.setup;
public class VideoSetupManager {
    public VideoSetupManager(android.content.Context c){}
    public void addListener(VideoSetupListener l){}
    public void removeListener(VideoSetupListener l){}
    public boolean getIlluminateStatus(){return false;}
    public int getMinManualBrightLevel(){return -1;}
    public int getLastManualBrightLevel(){return -1;}
    public void setManualBrightness(int level){}
    public void setDim(int mode){}
    public int getDim(){return 0;}
}
