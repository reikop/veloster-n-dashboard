package com.veloster.dashboard;

import android.os.Binder;
import android.os.RemoteException;
import android.os.SystemClock;
import android.util.Log;
import com.hkmc.hscan.IHscanMicomListener;
import com.hkmc.hscan.IHscanMicomService;
import com.veloster.vehicle.Telemetry;

/** JSN V141 only. The socket remains receive-only. Only the fixed BCM tyre read goes via the OEM service. */
final class TyreReader extends IHscanMicomListener.Stub {
    private final HscanDataClient.Gate gate;
    private final TyrePoll poll;
    private volatile boolean listening;

    TyreReader(HscanDataClient.Gate gate,Telemetry data,long session){
        this.gate=gate;
        poll=new TyrePoll(data,session,SystemClock.elapsedRealtime());
    }

    public void onMicomReadyChanged(boolean ready){poll.ready(true,ready,SystemClock.elapsedRealtime());}
    public void onSystemReadyChanged(boolean ready){poll.ready(false,ready,SystemClock.elapsedRealtime());}
    public void onEventFromMicom(byte cid,byte high,byte low,byte[] data){
        if(listening&&(cid&255)==0xc7&&(low&0x80)!=0&&gate.accepts())
            poll.receive(low&0x7f,data,SystemClock.elapsedRealtime());
    }

    void runSession() throws RemoteException,InterruptedException {
        IHscanMicomService service=IHscanMicomService.Stub.asInterface(
            android.os.ServiceManager.getService("com.hkmc.micom.hscanmicomservice"));
        if(service==null){Log.w("VehicleDash","TPMS BCM service unavailable");return;}
        Binder token=new Binder();
        listening=true;
        try{
            service.registerHscanMicomListener(this,token);
            while(gate.accepts()&&poll.active()){
                if(poll.due(SystemClock.elapsedRealtime())&&gate.accepts()&&poll.active()){
                    service.sendPacket((byte)0xc7,(byte)0x40,(byte)0x80,(byte)0x40,(byte)0xb0,
                                       new byte[]{0x22,(byte)0xc0,0x0b});
                }
                Thread.sleep(500);
            }
        }finally{
            listening=false;
            service.unregisterHscanMicomListener(this,token);
        }
    }
}
