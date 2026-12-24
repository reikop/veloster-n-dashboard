package com.hkmc.media;

/** Compile-only subset. Other callbacks have default implementations on the head unit. */
public abstract class MicomAudioStateChangeListener extends android.os.Binder implements IMicomAudioStateChangeListener {
    public android.os.IBinder asBinder(){return this;}
    public abstract void onStatusChanged(int status,MicomAudioStatus audio);
    public void onVolume(int type,int value){}
    public void onAudioStart(int stream){}
    public void onAudioEnd(int stream){}
    public void onMute(int mute){}
}
