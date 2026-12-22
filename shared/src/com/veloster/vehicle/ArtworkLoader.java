package com.veloster.vehicle;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.media.MediaMetadataRetriever;
import android.view.View;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.InputStream;
import java.lang.ref.WeakReference;

/** One background decoder with a replaceable pending job; never fetches artwork from a network. Shared with Neon Drive. */
public final class ArtworkLoader {
    // A provider can keep a read blocked after close(). Never pin the page or its Activity in the worker.
    private final Context context;
    private final WeakReference<View> view;
    private long revision=-1,generation;
    private String trackKey="";
    private MediaState.Snapshot pending;
    private boolean running,closed,loading;
    private volatile Bitmap bitmap;
    public ArtworkLoader(Context c,View v){context=c.getApplicationContext();view=new WeakReference<View>(v);}
    synchronized boolean loading(){return loading;}
    public Bitmap bitmap(){return bitmap;}
    /** Pass null when the current screen no longer displays a cover. */
    public synchronized void request(MediaState.Snapshot track){
        if(closed)return;
        if(track==null||(track.artworkBytes==null&&track.artworkUri.isEmpty())){
            clear();
            return;
        }
        if(track.artworkRevision==revision)return;
        generation++;
        revision=track.artworkRevision;
        String nextKey=track.source+"\n"+track.title;
        if(!trackKey.equals(nextKey))bitmap=null;
        trackKey=nextKey;pending=track;loading=true;
        if(running)return;
        running=true;
        new Thread(new Runnable(){public void run(){decodePending();}},"NMode-artwork").start();
    }
    public synchronized void open(){closed=false;}
    public synchronized void close(){closed=true;clear();}
    private void clear(){
        if(revision<0)return;
        // A return to the same track can reuse its revision while the old read is still in flight.
        generation++;revision=-1;pending=null;bitmap=null;trackKey="";loading=false;
    }
    private synchronized boolean current(long job){return generation==job;}
    private void decodePending(){
        while(true){
            final MediaState.Snapshot track;
            final long job;
            synchronized(this){
                if(closed||pending==null){running=false;return;}
                track=pending;pending=null;job=generation;
            }
            Bitmap decoded=null;
            try{
                byte[] bytes=track.artworkBytes;
                if(bytes==null)bytes=read(track.artworkUri);
                if(!current(job))continue;
                decoded=decode(bytes);
                if(decoded==null && "USB".equals(track.source) && !track.artworkUri.isEmpty() && current(job))
                    decoded=decode(embedded(track.artworkUri));
            }catch(Exception e){android.util.Log.i("VehicleDash","Album artwork unavailable");}
            catch(OutOfMemoryError e){android.util.Log.i("VehicleDash","Album artwork exceeds decoder memory");}
            synchronized(this){
                if(generation!=job)continue;
                bitmap=decoded;loading=false;
            }
            postRedraw(job);
        }
    }
    private void postRedraw(final long job){
        View owner=view.get();
        if(owner==null)return;
        owner.post(new Runnable(){public void run(){
            View target=view.get();
            if(target!=null&&current(job))target.invalidate();
        }});
    }
    private Bitmap decode(byte[] bytes){
        if(bytes==null || bytes.length==0 || bytes.length>2*1024*1024)return null;
        BitmapFactory.Options options=new BitmapFactory.Options();options.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
        if(options.outWidth<=0 || options.outHeight<=0 || options.outWidth>8192 || options.outHeight>8192)return null;
        options.inSampleSize=1;
        while(Math.max(options.outWidth,options.outHeight)/options.inSampleSize>512)options.inSampleSize*=2;
        options.inJustDecodeBounds=false;
        return BitmapFactory.decodeByteArray(bytes,0,bytes.length,options);
    }
    private byte[] embedded(String value)throws Exception{
        Uri uri=Uri.parse(value);
        if(uri.getScheme()!=null && !"file".equals(uri.getScheme()) && !"content".equals(uri.getScheme()))return null;
        MediaMetadataRetriever retriever=new MediaMetadataRetriever();
        try{
            if(uri.getScheme()==null)retriever.setDataSource(value);else retriever.setDataSource(context,uri);
            byte[] bytes=retriever.getEmbeddedPicture();
            return bytes!=null && bytes.length<=2*1024*1024?bytes:null;
        }finally{retriever.release();}
    }
    private byte[] read(String value)throws Exception{
        Uri uri=Uri.parse(value);
        if(uri.getScheme()==null)uri=Uri.fromFile(new File(value));
        String scheme=uri.getScheme();
        if(!"file".equals(scheme)&&!"content".equals(scheme))return null;
        InputStream in=context.getContentResolver().openInputStream(uri);
        if(in==null)return null;
        try{
            ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] block=new byte[8192];int count;
            while((count=in.read(block))!=-1){if(out.size()+count>2*1024*1024)return null;out.write(block,0,count);}
            return out.toByteArray();
        }finally{in.close();}
    }
}
