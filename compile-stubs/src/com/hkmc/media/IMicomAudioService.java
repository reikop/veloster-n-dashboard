package com.hkmc.media;

import android.os.RemoteException;

/** Compile-only subset of the audio setup service. Use the head unit's own AIDL proxy. */
public interface IMicomAudioService extends android.os.IInterface {
    int getCurStreamType() throws RemoteException;
    StreamTypeParameter getStreamTypeParameter(int stream) throws RemoteException;
    int getVolume(int stream,int flags) throws RemoteException;
    boolean getUserMuteState() throws RemoteException;
    void adjustsuggestedStreamVolume(int suggested,int direction,int repeat,int flags) throws RemoteException;
    void registerListener(IMicomAudioStateChangeListener listener) throws RemoteException;
    void unregisterListener(IMicomAudioStateChangeListener listener) throws RemoteException;
    abstract class Stub extends android.os.Binder implements IMicomAudioService {
        public static IMicomAudioService asInterface(android.os.IBinder binder){return null;}
    }
}
