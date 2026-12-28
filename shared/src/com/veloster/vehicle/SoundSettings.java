package com.veloster.vehicle;

import java.util.Map;

/** The regular i30 PD sound bank and controls (SettingsLayout / SoundSettings, MIT).
 * Saved voice 19 is the built-in exhaust model. Slots 11..18 belong to trial packs. */
public final class SoundSettings {
    public static final int CALM=19;
    public static final String[] ENGINES={"1.6 터보 4기통","직렬 6기통 터보","V6 트윈터보","V8 크로스플레인","V8 플랫플레인",
        "2.0 터보 핫해치","고회전 캠 전환","수평대향 터보","랠리 안티랙","경량 자연흡기","디젤 터보","차분한 순정+"};
    public static final String[] EXHAUSTS={"순정","스포츠","중통 제거","풀 배기"};
    private static final boolean[] TURBOS={true,true,true,false,false,true,false,true,true,false,true,false};
    static final int VOLUME=0,MIX=1,POP=2,TURBO=3,BOV=4,LEAD=5,POP_LEN=6,LIMITER=7,CRACK=8,BUBBLE=9;
    static final String[] KEYS={"engine_sound_volume","engine_sound_mix","engine_sound_pop","engine_sound_turbo","engine_sound_bov",
        "engine_sound_lead_ms","engine_sound_pop_len","engine_sound_limiter","engine_sound_crack","engine_sound_bubble"};
    static final String[] NAMES={"엔진 볼륨","엔진 비중","팝 빈도","터보 휘슬","블로오프","지연 보정","팝 연발 길이","리미터","변속 크랙","다운시프트 버블"};
    static final int[] MIN={10,0,0,0,0,0,30,0,0,0},MAX={200,100,200,200,200,150,300,200,200,200};
    static final int DEFAULT_LEAD_MS=120;
    static final int[] DEFAULT={70,100,100,100,100,DEFAULT_LEAD_MS,100,0,0,0};
    static final int[] BASS_HZ={225,200,175,150,135,120,105,90,75,60,30};
    static final int BASS_DEFAULT=3;
    int engine,exhaust,bass=BASS_DEFAULT;
    static final int NORMAL=0,REAR=1,SPLIT=2;
    int speakers=NORMAL;
    boolean loud=true;
    final int[] values=DEFAULT.clone();

    static int engineAt(int tile){return tile==ENGINES.length-1?CALM:tile;}
    int tile(){return engine==CALM?ENGINES.length-1:engine;}
    static int clamp(int x,int lo,int hi){return Math.max(lo,Math.min(hi,x));}
    private static int get(Map<String,?> prefs,String key,int def){
        Object x=prefs.get(key);return x instanceof Integer?(Integer)x:def;
    }
    static SoundSettings read(Map<String,?> prefs){
        SoundSettings s=new SoundSettings();
        int saved=get(prefs,"engine_sound_engine",0);
        if(saved==CALM||saved>=0&&saved<EngineSynth.engines())s.engine=saved;
        s.exhaust=clamp(get(prefs,"engine_sound_exhaust",0),0,EXHAUSTS.length-1);
        int old=Boolean.TRUE.equals(prefs.get("engine_sound_rear_only"))?REAR:NORMAL;
        int output=get(prefs,"engine_sound_speakers",old);
        if(output>=NORMAL&&output<=SPLIT)s.speakers=output;
        s.loud=!Boolean.FALSE.equals(prefs.get("engine_sound_loud"));
        int hz=clamp(get(prefs,"engine_sound_hpf",BASS_HZ[BASS_DEFAULT]),30,225);
        for(int i=0;i<BASS_HZ.length;i++)if(Math.abs(hz-BASS_HZ[i])<Math.abs(hz-BASS_HZ[s.bass]))s.bass=i;
        for(int i=0;i<KEYS.length;i++)s.values[i]=clamp(get(prefs,KEYS[i],DEFAULT[i]),MIN[i],MAX[i]);
        return s;
    }
    boolean used(int k){
        if(engine==CALM)return k==VOLUME||k==LEAD;
        return k!=TURBO&&k!=BOV||TURBOS[tile()];
    }
    void step(int k,int zone){
        if(used(k))values[k]=zone==1?DEFAULT[k]:clamp(values[k]+(zone==0?-10:10),MIN[k],MAX[k]);
    }
    void reset(){System.arraycopy(DEFAULT,0,values,0,values.length);exhaust=0;bass=BASS_DEFAULT;loud=true;speakers=NORMAL;}
    /** Snapshot on the UI thread. The audio worker reads a complete set at a block boundary. */
    static final class Voice {
        final EngineSynth.Voice voice;
        final int engine,exhaust,cut;
        final boolean loud;
        final int[] v;
        Voice(SoundSettings s){
            engine=s.engine;exhaust=s.exhaust;voice=engine==CALM?null:EngineSynth.voice(engine,exhaust);
            cut=BASS_HZ[s.bass];loud=s.loud;v=s.values.clone();
        }
        void apply(EngineSynth synth){
            synth.engineVol=v[MIX]/100.0;synth.popRate=v[POP]/100.0;synth.turboVol=v[TURBO]/100.0;synth.bovVol=v[BOV]/100.0;
            synth.lead=v[LEAD]/1000.0;synth.popLen=v[POP_LEN]/100.0;synth.limiterVol=v[LIMITER]/100.0;
            synth.crackVol=v[CRACK]/100.0;synth.bubbleVol=v[BUBBLE]/100.0;
        }
    }
}
