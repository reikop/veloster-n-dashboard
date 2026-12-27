package com.veloster.vehicle;

import android.content.Context;
import com.hkmc.media.MicomAudioManager;
import com.hkmc.media.StreamTypeParameter;

/** App-owned alert mixer on JSN V141. Constants and API signatures checked against the captured automotive ODEX. */
final class EngineAudioRoute {
    static final int PCM_STREAM=5; // STREAM_NOTIFICATION, independent of the selected music source
    private static final int CHANNEL=4,REQUEST_TYPE=1000,TYPE=0x3c,GROUP=0x32;
    private static final int VOICE_VOLUME=0x26,PRIORITY_SAME=3; // V141; Gen5W's voice volume group differs
    // V141 startAudioImplTTS maps POSITION_REAR to mode 4 on the allocated TTS channel.
    private static final int POSITION_REAR=4;
    private final boolean rearOnly;
    private final MicomAudioManager manager;
    private final String owner;
    private final int type;
    private boolean refused;

    private EngineAudioRoute(Context context,String client,boolean rearOnly){
        this.rearOnly=rearOnly;
        manager=new MicomAudioManager(context);
        owner=context.getPackageName()+"."+client;
        type=manager.createStreamType(owner,CHANNEL,REQUEST_TYPE);
        // Allocated IDs start at 0x44. Never configure or close a built-in music/navigation source.
        if(type<0x44||type>0x43+1000)throw new IllegalStateException("No private audio channel");
        StreamTypeParameter p=parameters();
        p.setSoundPriority(PRIORITY_SAME);
        p.setMuteMain(false);
        if(rearOnly)p.setSoundPosition(POSITION_REAR);
        manager.setStreamTypeParameter(type,p);
        if(!manager.setStreamTypeVolumeGroup(type,VOICE_VOLUME)||!configured(parameters()))
            throw new IllegalStateException("Audio mix settings were not accepted");
    }

    static EngineAudioRoute prepare(Context context,boolean rearOnly){
        // MICOM can reuse parameters by client ID. Leave the normal engine and cassette clients untouched.
        return prepare(context,rearOnly?"engineRear":"engine",rearOnly);
    }
    // A short effect can finish after the user enables engine sound. It must only close its own route.
    static EngineAudioRoute prepareCassette(Context context){
        return prepare(context,"cassette",false);
    }
    private static EngineAudioRoute prepare(Context context,String client,boolean rearOnly){
        try{return new EngineAudioRoute(context,client,rearOnly);}
        catch(RuntimeException|LinkageError e){
            android.util.Log.w("VehicleDash",client+": private mix unavailable",e);return null;
        }
    }
    boolean refused(){return refused;}
    int type(){return type;}
    MicomAudioManager router(){return manager;}

    private StreamTypeParameter parameters(){
        StreamTypeParameter p=manager.getStreamTypeParameter(type);
        if(p==null||!owner.equals(p.getName())||p.getChannel()!=CHANNEL||p.getType()!=TYPE||p.getTypeGroup()!=GROUP)
            throw new IllegalStateException(owner+": channel identity changed");
        return p;
    }
    private boolean configured(StreamTypeParameter p){
        return p.getSoundPriority()==PRIORITY_SAME&&!p.isMuteMain()&&p.getVolumeGroup()==VOICE_VOLUME
            &&(!rearOnly||p.getSoundPosition()==POSITION_REAR);
    }
    boolean start(){
        if(refused)return false;
        boolean started=false;
        try{
            if(!configured(parameters()))throw new IllegalStateException(owner+": mix changed");
            started=manager.startAudio(type);
            if(!started){refused=true;return false;}
            if(!configured(parameters()))throw new IllegalStateException(owner+": mix changed during start");
            return true;
        }catch(RuntimeException|LinkageError e){
            // A confirmed start belongs to us; a false/ambiguous start must never end another route.
            if(started)close();
            refused=true;android.util.Log.w("VehicleDash",owner+": mix start refused",e);return false;
        }
    }
    void close(){
        if(refused)return;
        try{parameters();manager.endAudio(type);}
        catch(RuntimeException|LinkageError e){
            refused=true;android.util.Log.w("VehicleDash",owner+": mix close refused",e);
        }
    }
}
