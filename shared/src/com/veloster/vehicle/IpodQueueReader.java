package com.veloster.vehicle;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** A short read-only connection to the existing iAP2 player. Never drive the tune wheel or change its listener. */
final class IpodQueueReader {
    static AmpQueue read(Context context,String title,AmpQueue cached)throws Exception{
        Class<?> api=Class.forName("com.tcc.iap2.IIap2Service");
        Class<?> db=Class.forName("com.tcc.iap2.Iap2DbHandler");
        final CountDownLatch ready=new CountDownLatch(1);
        final IBinder[] service=new IBinder[1];
        ServiceConnection connection=new ServiceConnection(){
            public void onServiceConnected(ComponentName name,IBinder binder){service[0]=binder;ready.countDown();}
            public void onServiceDisconnected(ComponentName name){ready.countDown();}
        };
        Intent intent=new Intent("com.remote.service.IAP2SERVICE")
                .setClassName("com.tcc.iap2server","com.tcc.iap2server.Iap2Service");
        try{
            if(!context.bindService(intent,connection,0))return null;
            if(!ready.await(1200,TimeUnit.MILLISECONDS)||service[0]==null)return null;
            Object player=Class.forName(api.getName()+"$Stub").getMethod("asInterface",IBinder.class).invoke(null,service[0]);
            java.lang.reflect.Method ids=api.getMethod("Iap2SvcGetIdListPlayBack");
            long[] order=(long[])ids.invoke(player);
            if(order==null||order.length==0)return null;
            if(cached!=null&&cached.complete&&Arrays.equals(order,cached.ids))
                return new AmpQueue(order,cached.titles,title);
            Object handler=db.getConstructor(Integer.TYPE).newInstance(0);
            if(!Boolean.TRUE.equals(api.getMethod("Iap2SvcDbInitHandler",db,Integer.TYPE).invoke(player,handler,0)))return null;
            java.lang.reflect.Method fetch=api.getMethod("Iap2SvcPlayBackListGetName",db,Integer.TYPE,Integer.TYPE);
            HashMap<Long,String> names=new HashMap<Long,String>();
            String[] titles=new String[order.length];
            int matches=0;
            for(int start=0;start<order.length;start+=AmpQueue.BATCH){
                if(Thread.currentThread().isInterrupted())return null;
                int size=Math.min(AmpQueue.BATCH,order.length-start);
                Object message=fetch.invoke(player,handler,start,size);
                if(message==null)continue;
                names.clear();
                AmpQueue.collect(message,names);
                matches+=AmpQueue.append(order,titles,start,size,names);
            }
            if(matches==0||!Arrays.equals(order,(long[])ids.invoke(player)))return null;
            return new AmpQueue(order,titles,title);
        }finally{
            try{context.unbindService(connection);}
            catch(IllegalArgumentException notRegistered){} // rejected before registration
        }
    }
}
