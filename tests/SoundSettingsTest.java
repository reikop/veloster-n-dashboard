package com.veloster.vehicle;

import java.util.HashMap;
import java.util.Map;

public final class SoundSettingsTest {
    private static int checks;
    private static void check(boolean ok,String message){checks++;if(!ok)throw new AssertionError(message);}
    private static Telemetry.Sample sample(int value){return new Telemetry.Sample(value,true,false,true,false,0);}
    public static void main(String[] args){
        Map<String,Object> saved=new HashMap<String,Object>();
        saved.put("engine_sound_recorded_profile","v8");
        saved.put("engine_sound_volume",120);
        SoundSettings s=SoundSettings.read(saved);
        check(s.engine==0&&s.values[0]==120,"recordings retire without losing volume");
        saved.put("engine_sound_engine",11);
        saved.put("engine_sound_mix",1200);
        saved.put("engine_sound_hpf",90);
        s=SoundSettings.read(saved);
        check(s.engine==0&&s.values[1]==100&&s.bass==7,"unknown engine and bass migration");
        for(int tile=0;tile<SoundSettings.ENGINES.length;tile++){
            s.engine=SoundSettings.engineAt(tile);
            check(s.tile()==tile,"round trip "+tile);
            check(s.used(SoundSettings.TURBO)==(tile<11&&EngineSynth.voice(tile,0).turbo()),"turbo "+tile);
        }
        s.engine=5;
        for(int k=0;k<s.values.length;k++){
            for(int i=0;i<50;i++)s.step(k,2);
            check(s.values[k]==SoundSettings.MAX[k],"maximum "+k);
            for(int i=0;i<50;i++)s.step(k,0);
            check(s.values[k]==SoundSettings.MIN[k],"minimum "+k);
            s.step(k,1);check(s.values[k]==SoundSettings.DEFAULT[k],"default "+k);
        }
        RevMatch.Downshift cue=new RevMatch.Downshift();
        Telemetry.Sample rpm=sample(3300),speed=sample(65);
        check(cue.update(rpm,speed,sample(6),0)==0,"initial");
        check(cue.update(rpm,speed,sample(5),100)==1,"one down");
        check(cue.update(rpm,speed,sample(5),200)==0,"held");
        check(cue.update(rpm,speed,sample(3),300)==2,"two down");
        check(cue.update(rpm,speed,sample(6),400)==0&&cue.update(rpm,speed,sample(3),500)==3,"three down");
        check(cue.update(rpm,speed,sample(2),2500)==0,"stale gear");
        cue.update(rpm,sample(0),sample(2),2600);
        check(cue.update(rpm,speed,sample(1),2700)==0,"stop resets the gear");
        System.out.println("PASS "+checks+" sound settings and gear transitions");
    }
}
