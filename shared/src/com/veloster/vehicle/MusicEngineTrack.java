package com.veloster.vehicle;

import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import com.hkmc.media.MicomAudioManager;

/**
 * The direct engine follows the selected media source. The pipe uses EngineAudioRoute's rear
 * request. These are independent PCM outputs, not two requests on the single NAVI stack.
 * The AV bus follows the factory sound field, including the rear speakers.
 *
 * As on i30 PD, use a prefilled static track. A starving streaming track on the music mixer
 * can stall the other tracks. Never select a source, request focus or change a session/volume.
 */
final class MusicEngineTrack {
    private static final int SIZE=16384,MASK=SIZE-1,LEAD=1024;
    private static final int POLL_MS=250,STALL_MS=750;
    private final MicomAudioManager manager;
    private final short[] ring=new short[SIZE];
    private AudioTrack track;
    private int session,head,write;
    private long pollAt,movedAt;
    private boolean moving;
    boolean unavailable(){return track==null;}

    MusicEngineTrack(MicomAudioManager router){manager=router;}

    // MicomAudioService.setAudioSessionTrack and AudioManager.SESSION_TRACK_* on JSN.
    // Radio, CarPlay, calls, unknown modes, etc. have no matching Android music session here.
    static int sessionFor(int mode){
        switch(mode){
            case 9:return 11;  // USB
            case 25:return 12; // USB video
            case 18:return 10; // internal music
            case 10:return 22; // DMB
            case 13:return 15; // iPod
            case 23:return 21; // Android Auto
            case 14:return 13; // Bluetooth
            default:return 0;
        }
    }

    private void open(long now){
        java.util.Arrays.fill(ring,(short)0);
        track=new AudioTrack(AudioManager.STREAM_MUSIC,EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,SIZE*2,AudioTrack.MODE_STATIC,session);
        if(track.getState()!=AudioTrack.STATE_NO_STATIC_DATA||track.getAudioSessionId()!=session
                ||track.write(ring,0,SIZE)!=SIZE||track.getState()!=AudioTrack.STATE_INITIALIZED
                ||track.setLoopPoints(0,SIZE,-1)!=AudioTrack.SUCCESS)
            throw new IllegalStateException("Static music track not accepted");
        head=0;moving=false;movedAt=now;
        track.play();
    }

    /** Called by the rear track's worker, which already paces synthesis. Only split after
     *  the playback head moves. Failure stays local to this source until it changes. */
    boolean ready(long now){
        try{
            if(now>=pollAt){
                pollAt=now+POLL_MS;
                int next=sessionFor(manager.getAudioMode());
                if(next!=session){
                    release();
                    session=next;
                    if(session!=0)open(now);
                }
            }
            if(track==null)return false;
            int at=track.getPlaybackHeadPosition()&MASK;
            if(at!=head){
                int played=(at-head)&MASK;
                // Clear played samples so a late writer leaves silence in the next lap.
                if(played>SIZE/2)java.util.Arrays.fill(ring,(short)0);
                else for(int i=0;i<played;i++)ring[(head+i)&MASK]=0;
                head=at;movedAt=now;
                if(!moving){
                    write=(at+LEAD)&MASK;moving=true;
                    android.util.Log.i("VehicleDash","Engine split: playing on media session "+session);
                }
            }else if(now-movedAt>=STALL_MS)throw new IllegalStateException("Music track stalled");
            return moving;
        }catch(RuntimeException|LinkageError e){failed(e);return false;}
    }

    void put(float[] direct,double from,double to){
        try{
            int ahead=(write-head)&MASK;
            if(ahead<direct.length||ahead>2*LEAD){
                java.util.Arrays.fill(ring,(short)0);
                write=(head+LEAD)&MASK;
                from=0;
            }
            for(int i=0;i<direct.length;i++){
                double g=from+(to-from)*(i+1)/direct.length;
                ring[write]=(short)Math.round(EngineSound.PCM_SCALE*direct[i]*g);
                write=(write+1)&MASK;
            }
            // API 17 static writes replace the buffer from frame zero, including at wrap.
            if(track.write(ring,0,SIZE)!=SIZE)throw new IllegalStateException("Music track short write");
        }catch(RuntimeException|LinkageError e){failed(e);}
    }
    private void failed(Throwable e){
        android.util.Log.w("VehicleDash","Engine split unavailable on media session "+session,e);
        release();
        if(e instanceof LinkageError)pollAt=Long.MAX_VALUE;
    }
    private void release(){
        AudioTrack old=track;track=null;moving=false;
        if(old==null)return;
        try{old.stop();}catch(RuntimeException ignored){}
        try{old.release();}catch(RuntimeException ignored){}
    }
    void close(){release();session=0;pollAt=0;}
}
