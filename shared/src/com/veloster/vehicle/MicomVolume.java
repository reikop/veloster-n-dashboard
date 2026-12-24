package com.veloster.vehicle;

import com.hkmc.media.IMicomAudioService;
import com.hkmc.media.MicomAudioStateChangeListener;
import com.hkmc.media.MicomAudioStatus;
import com.hkmc.media.StreamTypeParameter;

/** Vehicle AV volume. Never change Android STREAM_MUSIC or the phone's absolute volume. */
final class MicomVolume implements VehicleVolume.Port {
    private static final String SERVICE="com.hkmc.micom.audiosetup";
    private IMicomAudioService service;
    private Watch watch;

    // Events may describe other audio paths. They only wake the reader.
    private static final class Watch extends MicomAudioStateChangeListener {
        private final Runnable changed;
        Watch(Runnable changed){this.changed=changed;}
        public void onVolume(int stream,int value){changed.run();}
        public void onAudioStart(int stream){changed.run();}
        public void onAudioEnd(int stream){changed.run();}
        public void onMute(int mute){changed.run();}
        public void onStatusChanged(int status,MicomAudioStatus audio){}
    }
    public boolean open(Runnable changed)throws Exception{
        service=IMicomAudioService.Stub.asInterface(android.os.ServiceManager.getService(SERVICE));
        if(service==null)throw new IllegalStateException("No AV volume service");
        try{
            watch=new Watch(changed);
            service.registerListener(watch);
            return true;
        }catch(Exception|LinkageError unavailable){
            watch=null;
            return false; // Older service without events: keep polling while visible.
        }
    }
    public VehicleVolume.Reading read()throws Exception{
        int stream=service.getCurStreamType();
        // Stream zero can be the generic AUDIO source. The typed proxy throws on failure.
        if(stream<0)return null;
        StreamTypeParameter p=service.getStreamTypeParameter(stream);
        if(p==null||p.getChannel()!=1||p.getTypeGroup()!=20||(p.getType()!=21&&p.getType()!=22)
                ||p.isHasNoVolume()||p.isNotShowVolume()||p.isNotAdjustVolumeByKnob()
                ||p.getVolumeGroup()<0||"ANNOUNCE".equals(p.getName()))return null;
        int level=service.getVolume(stream,0);
        boolean muted=service.getUserMuteState();
        if(stream!=service.getCurStreamType()||level<0||level>VehicleVolume.MAX)return null;
        return new VehicleVolume.Reading(stream,p.getVolumeGroup(),level,muted);
    }
    public void step(int direction)throws Exception{
        // The factory VOL_UP/DOWN_PRESS uses suggested stream 3, one detent,
        // FLAG_VOLUME_REPEAT_DIRECT | FLAG_VOLUME_SHOW_UI. The service owns routing.
        service.adjustsuggestedStreamVolume(3,direction,1,0x08|0x01);
    }
    public void close()throws Exception{
        try{if(watch!=null)service.unregisterListener(watch);}
        finally{watch=null;service=null;}
    }
}
