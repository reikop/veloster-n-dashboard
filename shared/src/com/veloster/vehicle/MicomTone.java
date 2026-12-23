package com.veloster.vehicle;

import android.content.Context;
import com.hkmc.media.MicomAudioManager;

/** OEM SoundRange order and scale. Keep the optional automotive API off the UI thread. */
public final class MicomTone implements VehicleEq.Port {
    private final Context context;
    private MicomAudioManager manager;
    public MicomTone(Context context){this.context=context.getApplicationContext();}

    private boolean av(){
        int mode=manager.getAudioMode();
        // AUX has its own bank. Voice and phone paths temporarily substitute their own settings.
        return mode>0&&mode!=0x0c&&manager.isAvStream(manager.getCurrentStreamType());
    }
    public int[] read(){
        if(manager==null)manager=new MicomAudioManager(context);
        try{
            if(!av())return null;
            int[] result=new int[3];
            for(int i=0;i<3;i++){
                int live=manager.getSoundSetting(8+i);
                if(live<0||live>20||live!=manager.getSoundSetting(0x15+i))return null;
                result[i]=live-10;
            }
            return result;
        }catch(RuntimeException|LinkageError e){manager=null;throw e;}
    }
    public boolean write(int[] values){
        if(manager==null||values==null||values.length!=3)return false;
        for(int v:values)if(v< -10||v>10)return false;
        return av()&&manager.setBassMidTreb(values[0]+10,values[1]+10,values[2]+10);
    }
}
