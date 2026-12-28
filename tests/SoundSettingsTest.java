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
        check(s.speakers==SoundSettings.NORMAL,"existing users keep the original mix");
        saved.put("engine_sound_rear_only","true");
        check(SoundSettings.read(saved).speakers==SoundSettings.NORMAL,"invalid speaker preference");
        saved.put("engine_sound_rear_only",true);
        s=SoundSettings.read(saved);
        check(s.speakers==SoundSettings.REAR,"migrate rear speakers");
        saved.put("engine_sound_speakers",99);
        check(SoundSettings.read(saved).speakers==SoundSettings.NORMAL,"bad choice restores normal");
        saved.put("engine_sound_speakers",SoundSettings.SPLIT);
        s=SoundSettings.read(saved);
        check(s.speakers==SoundSettings.SPLIT,"remember split speakers");
        s.reset();
        check(s.speakers==SoundSettings.NORMAL,"reset restores default speakers");
        check(s.values[SoundSettings.LEAD]==120,"120 ms default lead");
        for(int ms:new int[]{0,80,100,150}){
            saved.put("engine_sound_lead_ms",ms);
            s=SoundSettings.read(saved);
            check(s.values[SoundSettings.LEAD]==ms,"preserve saved lead "+ms);
        }
        s.step(SoundSettings.LEAD,1);
        check(s.values[SoundSettings.LEAD]==120,"tap to restore 120 ms");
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
        check(cue.update(sample(6),0)==0,"initial");
        check(cue.update(sample(5),100)==1,"one down");
        check(cue.update(sample(5),200)==0,"held");
        check(cue.update(sample(3),300)==2,"two down");
        check(cue.update(sample(6),400)==0&&cue.update(sample(3),500)==3,"three down");
        check(cue.update(sample(2),2500)==0,"stale gear");
        cue.reset();
        check(cue.update(sample(1),2700)==0,"fresh baseline after switching screens");
        System.out.println("PASS "+checks+" sound settings and gear transitions");
    }
}
