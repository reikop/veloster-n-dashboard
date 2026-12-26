package com.veloster.dashboard;

import android.content.Context;
import android.os.IBinder;
import com.hkmc.micom.VehicleInfoListener;
import com.hkmc.micom.VehicleInfoManager;
import java.lang.reflect.Method;

/** Short-lived listener. Require positive car feedback for each new session, never a cached dash speed. */
final class RearPipInput extends VehicleInfoListener {
    private final VehicleInfoManager vehicle;
    private final Service system=new Service("com.hkmc.micom.system","com.hkmc.micom.ISystemService");
    private final Service pgs=new Service("com.hkmc.micom.pgs","com.hkmc.pgs.IPgsService");
    private final Method speed=system.api.getMethod("getVehicleSpeed");
    private final Method reverse=pgs.api.getMethod("isReverseStatus");
    private final Method front=pgs.api.getMethod("isFrontViewOn");
    private final Runnable stop;
    private volatile int gear=-1,brake=-1;
    private volatile boolean interrupted;

    RearPipInput(Context context,Runnable stop) throws Exception {
        this.stop=stop;
        if(!Integer.valueOf(0).equals(pgs.api.getMethod("getCameraVariantCode").invoke(pgs.proxy)))
            throw new IllegalStateException("Only a single rear camera is supported");
        vehicle=new VehicleInfoManager(context);
    }
    void listen(){vehicle.addListener(this);}
    void release(){vehicle.removeListener(this);}
    private void interrupt(){interrupted=true;stop.run();}
    public void onGearStatus(int value){gear=value;if(value!=0)interrupt();}
    public void onParkingStatus(boolean on){brake=on?1:0;if(!on)interrupt();}
    public void onVehicleSpeedChanged(int value){if(value!=0)interrupt();}
    boolean ready(){return brake>=0&&gear>=0;}
    boolean allowed(boolean otherRear) throws Exception {
        return !interrupted&&RearPipPolicy.allowed(brake==1,gear,(Integer)speed.invoke(system.proxy),
                (Boolean)reverse.invoke(pgs.proxy),(Boolean)front.invoke(pgs.proxy),otherRear);
    }

    private static final class Service {
        final Class<?> api;
        final Object proxy;
        Service(String name,String type) throws Exception {
            IBinder b=android.os.ServiceManager.getService(name);
            if(b==null||!type.equals(b.getInterfaceDescriptor()))throw new IllegalStateException(name);
            api=Class.forName(type);
            proxy=Class.forName(type+"$Stub").getMethod("asInterface",IBinder.class).invoke(null,b);
        }
    }
}
