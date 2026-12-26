package com.veloster.vehicle;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.ServiceConnection;
import android.os.IBinder;
import java.lang.reflect.Method;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

/** BTAudio's widget can omit the album. Read the current AVRCP metadata once per song. */
final class BluetoothAlbum {
    private static final String API="com.broadcom.bt.avrcp.IBluetoothAvrcpController";
    private String title="",artist="";
    private Thread worker;

    synchronized void clear(){
        if(worker!=null)worker.interrupt();
        worker=null;title=artist="";
    }

    synchronized void update(final Context app,final MediaState state,MediaState.Snapshot song){
        if(!"Bluetooth".equals(song.source)||song.title.isEmpty()||!song.album.isEmpty()){clear();return;}
        if(title.equals(song.title)&&artist.equals(song.artist))return;
        clear();
        final String wanted=title=song.title,by=artist=song.artist;
        worker=new Thread(new Runnable(){
            public void run(){
                try{
                    String album=read(app,wanted,by);
                    if(album==null||album.isEmpty())return;
                    synchronized(BluetoothAlbum.this){
                        if(worker!=Thread.currentThread())return;
                        state.bluetoothAlbum(wanted,by,album);
                    }
                }catch(InterruptedException stopped){Thread.currentThread().interrupt();}
                catch(Exception|LinkageError unavailable){/* The deck can still compare pictures. */}
                finally{synchronized(BluetoothAlbum.this){if(worker==Thread.currentThread())worker=null;}}
            }
        },"cassette-album");
        worker.start();
    }

    static String read(Context app,String title,String artist)throws Exception{
        final CountDownLatch ready=new CountDownLatch(1);
        final IBinder[] service=new IBinder[1];
        ServiceConnection connection=new ServiceConnection(){
            public void onServiceConnected(ComponentName name,IBinder binder){service[0]=binder;ready.countDown();}
            public void onServiceDisconnected(ComponentName name){ready.countDown();}
        };
        Intent request=new Intent(API).setClassName("com.android.bluetooth","com.broadcom.bt.service.avrcp.AvrcpControllerService");
        try{
            // Only the running player. Use its typed getter, never send AVRCP controls.
            if(!app.bindService(request,connection,0)||!ready.await(450,TimeUnit.MILLISECONDS))return null;
            IBinder binder=service[0];
            if(binder==null||!API.equals(binder.getInterfaceDescriptor()))return null;
            Object player=Class.forName(API+"$Stub").getMethod("asInterface",IBinder.class).invoke(null,binder);
            Method get=Class.forName(API).getMethod("getBTAudioMetaData",Integer.TYPE);
            // The phone can skip again between two reads. Check the title on both sides.
            if(!title.equals(get.invoke(player,2)))return null;
            if(!artist.isEmpty()&&!artist.equals(get.invoke(player,1)))return null;
            String album=(String)get.invoke(player,3);
            return title.equals(get.invoke(player,2))?album:null;
        }finally{
            try{app.unbindService(connection);}catch(IllegalArgumentException notBound){}
        }
    }
}
