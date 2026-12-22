package com.veloster.vehicle;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.os.SystemClock;
import java.util.Arrays;

/** Read only the selected source while Retro Audio is visible. Never issue TUNE or playback commands. */
final class AmpLibrary {
    private String source="",title="",artist="";
    private int revision;
    private Thread worker;
    private AmpQueue queue;
    private long retry,expires;
    private boolean changed;

    synchronized void clear(){
        if(worker!=null)worker.interrupt();
        source=title=artist="";
        revision++;
        queue=null;
        retry=expires=0;
        changed=false;
    }
    synchronized AmpQueue update(final Context app,MediaState.Snapshot song,long now){
        if(!source.equals(song.source)){clear();source=song.source;}
        final boolean usb="USB".equals(source);
        if(!usb&&!"iPod".equals(source))return null;
        if(!title.equals(song.title)||!artist.equals(song.artist)){
            title=song.title;artist=song.artist;
            revision++;changed=true;retry=0;
            if(worker!=null)worker.interrupt();
        }
        if(worker==null&&now>=retry){
            final String wanted=title;
            final int token=revision;
            final AmpQueue previous=queue;
            worker=new Thread(new Runnable(){
                public void run(){
                    AmpQueue result=null;
                    try{
                        result=usb?index(app,wanted):IpodQueueReader.read(app,wanted,previous);
                        if(previous!=null&&result!=null&&previous.current==result.current
                                &&Arrays.equals(previous.ids,result.ids)&&Arrays.equals(previous.titles,result.titles))
                            result=previous;
                    }catch(Exception unavailable){} // Optional library, binder or USB volume missing.
                    catch(LinkageError unavailable){}
                    finally{
                        synchronized(AmpLibrary.this){
                            worker=null;
                            if(token==revision){
                                changed=false;
                                queue=result;
                                long end=SystemClock.elapsedRealtime();
                                retry=end+(result==null?8000:usb?60000:20000);
                                expires=retry+5000;
                            }
                        }
                    }
                }
            },"Retro Audio library");
            worker.start();
        }
        return changed||now>=expires?null:queue;
    }
    // JSN indexes removable music separately. A folder, favourite or shuffle selection
    // lives in the stock player, so this is deliberately labelled as a title index.
    static AmpQueue index(Context context,String title){
        Cursor cursor=context.getContentResolver().query(
                Uri.parse("content://media/external_udisk/audio/media"),
                new String[]{"title"},"is_music=1",null,"title COLLATE NOCASE ASC, _id ASC");
        if(cursor==null)return null;
        try{
            int n=cursor.getCount();
            if(n==0)return null;
            String[] names=new String[n];
            for(int i=0;i<n;i++){
                if(Thread.currentThread().isInterrupted()||!cursor.moveToNext())return null;
                names[i]=AmpQueue.clean(cursor.getString(0));
            }
            return new AmpQueue(null,names,title);
        }finally{cursor.close();}
    }
}
