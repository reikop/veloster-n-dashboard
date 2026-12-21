package com.hkmc.hscan;
/** Compile-only API 17 interface. The implementation is supplied by the head unit. */
public interface IHscanMicomService extends android.os.IInterface {
    void registerHscanMicomListener(IHscanMicomListener listener,android.os.IBinder token) throws android.os.RemoteException;
    void unregisterHscanMicomListener(IHscanMicomListener listener,android.os.IBinder token) throws android.os.RemoteException;
    void sendPacket(byte cid,byte source,byte type,byte high,byte low,byte[] payload) throws android.os.RemoteException;
    abstract class Stub extends android.os.Binder implements IHscanMicomService {
        public static IHscanMicomService asInterface(android.os.IBinder binder){return null;}
    }
}
