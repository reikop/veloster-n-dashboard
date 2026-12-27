package com.veloster.dashboard;

import android.os.IBinder;
import java.lang.reflect.Method;

/** Read the factory camera state directly, before opening and throughout the preview. */
final class RearPipInput {
    private static final String API="com.hkmc.pgs.IPgsService";
    private final Object pgs;
    private final Method reverse,front;

    RearPipInput() throws Exception {
        IBinder binder=android.os.ServiceManager.getService("com.hkmc.micom.pgs");
        if(binder==null||!API.equals(binder.getInterfaceDescriptor()))
            throw new IllegalStateException("Camera service unavailable");
        Class<?> api=Class.forName(API);
        pgs=Class.forName(API+"$Stub").getMethod("asInterface",IBinder.class).invoke(null,binder);
        if(!Integer.valueOf(0).equals(api.getMethod("getCameraVariantCode").invoke(pgs)))
            throw new IllegalStateException("Only a single rear camera is supported");
        reverse=api.getMethod("isReverseStatus");
        front=api.getMethod("isFrontViewOn");
    }

    boolean allowed(boolean yieldCamera) throws Exception {
        return RearPipPolicy.allowed((Boolean)reverse.invoke(pgs),(Boolean)front.invoke(pgs),yieldCamera);
    }
}
