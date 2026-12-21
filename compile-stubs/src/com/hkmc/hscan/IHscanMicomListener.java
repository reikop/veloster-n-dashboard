package com.hkmc.hscan;
/** Compile-only ABI; the actual Binder implementation comes from automotive.jar. */
public interface IHscanMicomListener extends android.os.IInterface {
    void onEventFromMicom(byte cid,byte high,byte low,byte[] data) throws android.os.RemoteException;
    void onMicomReadyChanged(boolean ready) throws android.os.RemoteException;
    void onSystemReadyChanged(boolean ready) throws android.os.RemoteException;
    abstract class Stub extends android.os.Binder implements IHscanMicomListener {
        public Stub(){}
        public android.os.IBinder asBinder(){return this;}
    }
}
