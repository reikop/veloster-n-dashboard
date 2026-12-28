package com.hkmc.media;
/** Compile-only V141 automotive API. The head unit supplies the implementation. */
public class StreamTypeParameter {
    public String getName(){return null;}
    public int getChannel(){return -1;}
    public int getType(){return -1;}
    public int getTypeGroup(){return -1;}
    public int getVolumeGroup(){return -1;}
    public boolean isHasNoVolume(){return true;}
    public boolean isNotAdjustVolumeByKnob(){return true;}
    public boolean isNotShowVolume(){return true;}
    public int getSoundPosition(){return -1;}
    public void setSoundPosition(int position){}
    public int getSoundPriority(){return -1;}
    public boolean isMuteMain(){return false;}
    public void setSoundPriority(int priority){}
    public void setMuteMain(boolean mute){}
}
