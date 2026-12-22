package com.veloster.vehicle;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

/** Shared OEM widget subscription. Cassette can request a fresh snapshot without a playback command. */
public final class MediaReceiver extends BroadcastReceiver {
    private static final String MODE_CHANGED="com.hkmc.intent.action.MODE_CHANGED";
    private static final String REFRESH="com.hkmc.request.widgetupdate";
    // MediaState.ACTIONS order. Target only the active, already listening OEM player.
    private static final String[] PLAYERS={"com.daudio.av.app.usbmusic","com.daudio.av.app.btaudio.ui",
        "com.daudio.av.app.ipodmusic","com.daudio.app.dipo","com.google.android.projection.sink"};
    private final Handler handler=new Handler(Looper.getMainLooper());
    private boolean cassette,amp;
    private int previewSource=-1;
    private String preview="";
    private long previewUntil;
    void ampVisible(boolean on){
        amp=on;
        if(!on){previewSource=-1;preview="";previewUntil=0;}
    }
    String preview(String source,long now){
        return previewSource>=0&&now<previewUntil&&MediaState.modeForSource(source)==(previewSource==0?0x31:0x34)?preview:"";
    }
    private final Runnable retry=new Runnable(){public void run(){requestTrack(false);}};
    private final MediaState state;
    private Context registered;
    public MediaReceiver(MediaState state){this.state=state;}
    public void start(Context context){
        if(registered!=null)return;
        IntentFilter filter=new IntentFilter();for(String action:MediaState.ACTIONS)filter.addAction(action);
        filter.addAction(MODE_CHANGED);
        try{
            Intent sticky=context.registerReceiver(this,filter);registered=context;
            // Resolve the source before merging any sticky metadata. The filter also delivers
            // matching sticky broadcasts asynchronously, so no per-player queries are needed.
            try{
                Class<?> type=Class.forName("com.hkmc.mode.ModeManager");
                Object manager=type.getConstructor(Context.class).newInstance(context);
                state.mode(((Integer)type.getMethod("getCurrentMode").invoke(manager)).intValue());
            }catch(Exception e){
                state.mode(-1); // A mode from before suspension may no longer be current.
                android.util.Log.i("VehicleDash","Initial media mode unavailable; waiting for mode broadcast");
            }
            if(sticky!=null&&!MODE_CHANGED.equals(sticky.getAction()))onReceive(context,sticky);
            if(cassette)requestTrack(true);
            else if(state.selectedSource()>=0&&state.snapshot(SystemClock.elapsedRealtime()).title.isEmpty())
                requestTrack(false);
        }catch(RuntimeException e){android.util.Log.e("VehicleDash","Media receiver unavailable",e);}
    }
    void cassetteVisible(boolean visible){
        if(cassette==visible)return;
        cassette=visible;
        handler.removeCallbacks(retry);
        if(visible)requestTrack(true);
    }
    private void requestTrack(boolean allowRetry){
        if(registered==null)return;
        int source=state.selectedSource();
        if(source==MediaState.NO_MEDIA)return;
        Intent request=new Intent(REFRESH).addFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY);
        // If the mode API isn't available, use the launcher's unscoped widget request.
        if(source>=0)request.setPackage(PLAYERS[source]);
        try{
            registered.sendBroadcast(request);
            // The player may still be connecting at startup. Never poll during playback.
            if(allowRetry)handler.postDelayed(retry,1500);
        }catch(RuntimeException e){android.util.Log.i("VehicleDash","Media refresh unavailable; listening for updates");}
    }
    public void stop(){
        cassetteVisible(false);
        if(registered==null)return;
        try{registered.unregisterReceiver(this);}
        catch(RuntimeException e){android.util.Log.e("VehicleDash","Media receiver detach failed",e);}
        finally{registered=null;}
    }
    public void onReceive(Context context,Intent intent){
        if(intent==null)return;
        if(MODE_CHANGED.equals(intent.getAction())){
            int before=state.selectedSource();
            if(isInitialStickyBroadcast()&&before!=MediaState.UNKNOWN_SOURCE)return;
            int mode=intent.getIntExtra("com.hkmc.mode.EXTRA_MODE_TYPE",-1);
            if(mode<0)return;
            state.mode(mode);
            if(before!=state.selectedSource())previewSource=-1;
            if(before!=state.selectedSource()){
                handler.removeCallbacks(retry);
                requestTrack(cassette);
            }
            return;
        }
        int source=MediaState.source(intent.getAction());if(source<0)return;
        try{
            // Android Auto uses start_time/end_time; the other widget producers use audio_*.
            String position=source==4?"start_time":"audio_current_time";
            String duration=source==4?"end_time":"audio_total_time";
            String title=intent.getStringExtra("filename");
            boolean hidden=intent.getBooleanExtra("invisible",false);
            // While browsing with TUNE the OEM sends a temporary candidate on the track action.
            if(source==2||source==0){
                if(!hidden&&intent.getBooleanExtra("color",false)&&title!=null){
                    if(!amp)return; // Never add wheel candidates to the app-wide history.
                    preview=title.length()>256?title.substring(0,256):title;
                    previewUntil=SystemClock.elapsedRealtime()+5000;
                    previewSource=source;
                    return;
                }
                if(source==previewSource&&(hidden||title!=null||intent.hasExtra("color")))previewSource=-1;
            }
            state.update(source,intent.hasExtra("filename"),title,
                intent.hasExtra("artist"),intent.getStringExtra("artist"),
                intent.hasExtra(position),intent.getLongExtra(position,-1),
                intent.hasExtra(duration),intent.getLongExtra(duration,-1),
                hidden,SystemClock.elapsedRealtime());
            if(cassette&&!isInitialStickyBroadcast()&&!hidden&&title!=null&&title.trim().length()>0){
                int selected=state.selectedSource();
                if(selected==source||selected==MediaState.UNKNOWN_SOURCE)handler.removeCallbacks(retry);
            }
            if(!hidden){
                String album=intent.getStringExtra("album");
                if(album==null)album=intent.getStringExtra("album_name");
                if(album!=null)state.album(source,album);
            }
            state.artwork(source,intent.hasExtra("artwork_uri"),intent.getStringExtra("artwork_uri"),
                intent.getByteArrayExtra("artwork_raw_image"),intent.getBooleanExtra("default",false));
            if(source==1&&intent.hasExtra("playing_state"))state.playback(source,intent.getBooleanExtra("playing_state",false)?1:0);
            else if(source==4&&intent.hasExtra("state")){
                int status=intent.getIntExtra("state",0);state.playback(source,status==2?1:status==1?0:-1);
            }else if(source!=1&&source!=4&&intent.hasExtra("playstate")){
                // OEM partial widget broadcasts use -1 for an omitted field.
                int status=intent.getIntExtra("playstate",-1);if(status==0||status==1)state.playback(source,status);
            }
        }catch(RuntimeException e){android.util.Log.e("VehicleDash","Malformed media update",e);}
    }
}
