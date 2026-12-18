package com.hkmc.media;
/** Head unit audio router (automotive.jar, binder "audiosetup"): opens the micom path to the amplifier per stream type. */
public class MicomAudioManager {
    public MicomAudioManager(android.content.Context c){}
    public int createStreamType(String clientId,int channel,int type){return -1;}
    public StreamTypeParameter getStreamTypeParameter(int type){return null;}
    public void setStreamTypeParameter(int type,StreamTypeParameter parameters){}
    public boolean setStreamTypeVolumeGroup(int type,int group){return false;}
    public boolean startAudio(int type){return false;}
    public boolean endAudio(int type){return false;}
}
