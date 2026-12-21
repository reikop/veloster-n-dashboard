package com.veloster.vehicle;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.SystemClock;
import java.util.Arrays;
import java.util.HashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** A short read-only connection to the existing iAP2 player. Never drive the tune wheel or change its listener. */
final class IpodQueueReader {
    private String title="",artist="";
    private int revision;
    private boolean busy;
    private String[] next;
    private long retry,expires;

    synchronized void clear(){
        title=artist="";revision++;next=null;retry=expires=0;
    }
    synchronized String[] update(final Context app,MediaState.Snapshot song,long now){
        String key="iPod".equals(song.source)?song.title:"";
        if(!key.equals(title)||!key.isEmpty()&&!artist.equals(song.artist)){clear();title=key;artist=song.artist;}
        if(title.isEmpty())return null;
        if(!busy&&now>=retry){
            final String wanted=title;
            final int token=revision;
            busy=true;
            new Thread(new Runnable(){
                public void run(){
                    String[] result=null;
                    try{result=read(app,wanted);}
                    catch(Exception ignored){} // Optional OEM classes, permissions or library missing.
                    catch(LinkageError ignored){}
                    finally{
                        synchronized(IpodQueueReader.this){
                            busy=false;
                            if(token==revision){
                                next=result;
                                expires=SystemClock.elapsedRealtime()+25000;
                                retry=SystemClock.elapsedRealtime()+(result==null?30000:20000);
                            }
                        }
                    }
                }
            },"N-Amp iPod").start();
        }
        return now<expires?next:null;
    }
    private static String[] read(Context context,String title)throws Exception{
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
            if(order==null||order.length<1||order.length>AmpQueue.LIMIT)return null;
            Object handler=db.getConstructor(Integer.TYPE).newInstance(0);
            if(!Boolean.TRUE.equals(api.getMethod("Iap2SvcDbInitHandler",db,Integer.TYPE).invoke(player,handler,0)))return null;
            java.lang.reflect.Method fetch=api.getMethod("Iap2SvcPlayBackListGetName",db,Integer.TYPE,Integer.TYPE);
            HashMap<Long,String> names=new HashMap<Long,String>();
            for(int start=0;start<order.length;start+=64){
                Object message=fetch.invoke(player,handler,start,Math.min(64,order.length-start));
                if(message==null)return null;
                AmpQueue.collect(message,names);
            }
            if(!Arrays.equals(order,(long[])ids.invoke(player)))return null;
            return AmpQueue.following(title,order,names);
        }finally{
            try{context.unbindService(connection);}
            catch(IllegalArgumentException notRegistered){} // rejected before registration
        }
    }
}
