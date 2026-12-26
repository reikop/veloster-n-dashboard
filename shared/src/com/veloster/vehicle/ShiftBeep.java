package com.veloster.vehicle;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.SystemClock;

/**
 * Shift and speed alerts retain the car's alarm path. Cassette keys and transport sounds use a
 * separate, equal-priority mix so they do not mute music. When engine sound is running, both
 * types of sound ride on its existing PCM stream.
 */
final class ShiftBeep implements Runnable {
    static final int RATE=22050;
    private static final int STREAM_NAVI=12,MICOM_ALARM=0x41;
    /** Notes per sound, in SettingsLayout.BEEP_SOUNDS order: Hz, ms, gap after (ms), square (1) or sine (0), decay ms
     *  (0 = flat), amplitude. The same tables and math as the sound page's beepPcm(). */
    static final double[][][] SOUNDS={
        {{1760,70,50,0,0,.6},{1760,70,0,0,0,.6}},                           // 삐빅
        {{2093,110,0,0,0,.6}},                                               // 삑
        {{1319,55,30,0,0,.55},{1760,55,30,0,0,.55},{2349,70,0,0,0,.55}},     // 상승 3음
        {{880,160,0,1,0,.35}},                                               // 레이스 버저
        {{3000,25,45,0,10,.6},{3000,25,0,0,10,.6}},                          // 틱틱
        // 2026-11-05, auditioned on a sample page first (the same synthesis): repeats, pitch steps, chimes, digital
        {{1760,45,35,0,0,.6},{1760,45,35,0,0,.6},{1760,45,0,0,0,.6}},   // 삐빅 · 3번
        {{2093,30,25,0,0,.55},{2093,30,25,0,0,.55},{2093,30,25,0,0,.55},{2093,30,0,0,0,.55}},   // 삐빅 · 4번 빠르게
        {{1568,22,22,0,15,.6},{1568,22,22,0,15,.6},{1568,22,22,0,15,.6},{1568,22,22,0,15,.6},{1568,22,0,0,15,.6}},   // 연타 · 5번
        {{1047,70,50,0,0,.65},{1047,70,0,0,0,.65}},   // 삐빅 · 낮게
        {{2637,60,45,0,0,.5},{2637,60,0,0,0,.5}},   // 삐빅 · 높게
        {{1760,110,45,0,0,.55},{1760,40,0,0,0,.55}},   // 두 번 · 길고 짧게
        {{1319,60,30,0,0,.55},{1760,80,0,0,0,.55}},   // 상승 2음
        {{1760,60,30,0,0,.55},{1319,80,0,0,0,.55}},   // 하강 2음
        {{2349,55,30,0,0,.5},{1760,55,30,0,0,.55},{1319,70,0,0,0,.55}},   // 하강 3음
        {{988,35,18,0,0,.55},{1319,35,18,0,0,.55},{1760,35,18,0,0,.55},{2349,50,0,0,0,.5}},   // 빠른 상승 4음
        {{1175,70,25,0,0,.55},{1760,90,0,0,0,.55}},   // 5도 위로
        {{1047,50,20,0,0,.6},{2093,80,0,0,0,.5}},   // 옥타브 위로
        {{1568,300,0,0,90,.6}},   // 맑은 차임
        {{1319,160,0,0,70,.55},{1976,300,0,0,90,.5}},   // 두 음 차임
        {{880,350,0,0,110,.65}},   // 낮은 차임
        {{2637,160,0,0,35,.55}},   // 유리 톡
        {{4000,15,35,0,6,.6},{4000,15,35,0,6,.6},{4000,15,0,0,6,.6}},   // 디지털 3틱
        {{1175,40,40,1,0,.3},{1175,40,0,1,0,.3}},   // 짧은 펄스 · 낮게
        {{1760,250,0,0,0,.5}},   // 긴 비프
        {{740,140,0,0,0,.6}}};   // 낮은 톤
    private static final short[][] PCM=new short[SOUNDS.length][];
    private static final short[][] PCM_MIX=new short[SOUNDS.length][];
    private final Context context;
    private volatile boolean busy;private volatile int sound;private volatile float vol=1;private volatile short[] own;
    ShiftBeep(Context context){this.context=context.getApplicationContext();}

    /** Plays a beep at volume vol (0..1). onPath = the engine sound that holds the alarm path: the beep is then mixed
     *  into its stream, the one way it is heard over the engine sound (the single alarm path carries only one track).
     *  Otherwise the beep opens the alarm path itself on its own track. Does nothing if its own-track beep is still playing. */
    void play(EngineSound onPath,int sound,float vol){
        int s=Math.max(0,Math.min(SOUNDS.length-1,sound));
        if(onPath!=null){onPath.mixBeep(pcmMix(s),vol);return;}
        if(busy){interruptCassette(pcm(s),vol);return;}
        busy=true;this.sound=s;this.own=pcm(s);this.vol=Math.max(0,Math.min(2,vol));new Thread(this,"shift-beep").start();
    }
    /** A coin hitting the road on the 에코 screen: 10, 100 or 500 won, light to heavy. Same paths as play(); a clink
     *  while the last own-track one still sounds is dropped (at most about three a second). */
    void playCoin(EngineSound onPath,int den,float vol){
        int k=den>=500?2:den>=100?1:0;
        if(onPath!=null){onPath.mixBeep(coinPcm(k,true),vol);return;}
        if(busy)return;
        busy=true;this.own=coinPcm(k,false);this.vol=Math.max(0,Math.min(2,vol));new Thread(this,"coin-clink").start();
    }
    /** The 카세트 screen's key sounds (res/raw, 16-bit mono 22.05 kHz little-endian): LATCH a key that stays down (PLAY, PAUSE),
     *  UP a held key popping back up (stop), TAP a key that springs straight back (track skip). Resynthesised from the band
     *  loudness of a Walkman key recording ("Sony Walkman - Sound Effect-", The Computer Corner, YouTube; no licence stated):
     *  the timing and colour follow it, the waveform is new noise. The owner chose them (2026-11-10). */
    static final int LATCH=1,UP=2,TAP=3;
    // Sound foley for the four exchange events and the auto-reverse solenoid.
    static final int EJECT=4,WITHDRAW=5,INSERT=6,SHUT=7,REVERSE=8;
    private static final String[] CASSETTE_RAW={null,"cassette_latch","cassette_up","cassette_tap",
        "cassette_eject","cassette_withdraw","cassette_insert","cassette_shut","cassette_reverse"};
    private static final short[][] CASSETTE=new short[CASSETTE_RAW.length][],CASSETTE_MIX=new short[CASSETTE_RAW.length][];
    /** Loads the samples once (the own-track copy with the 60 ms lead for the amplifier, and an 11.025 kHz copy for the mix). */
    static void loadCassette(Context c){loadSamples(c,LATCH,TAP);}
    static void loadTransport(Context c){loadSamples(c,EJECT,REVERSE);}
    private static synchronized void loadSamples(Context c,int first,int last){
        for(int k=first;k<=last;k++){if(CASSETTE[k]!=null)continue;
            try{int id=c.getResources().getIdentifier(CASSETTE_RAW[k],"raw",c.getPackageName());if(id==0)continue;
                java.io.InputStream in=c.getResources().openRawResource(id);java.io.ByteArrayOutputStream b=new java.io.ByteArrayOutputStream();
                try{byte[] buf=new byte[4096];int r;while((r=in.read(buf))>0)b.write(buf,0,r);}finally{in.close();}
                byte[] d=b.toByteArray();int n=d.length/2,lead=Math.round(RATE*0.06f);short[] own=new short[lead+n];
                // Transport peaks are aligned to the visual frames including the 60 ms lead on both paths.
                int start=k>=EJECT?0:lead;
                short[] mix=new short[(own.length-start)/2];
                for(int q=0;q<n;q++)own[lead+q]=(short)((d[2*q]&255)|(d[2*q+1]<<8));
                for(int q=0;q<mix.length;q++)mix[q]=(short)((own[start+2*q]+own[start+2*q+1])/2);   // 22.05 -> 11.025 kHz, pair average
                CASSETTE[k]=own;CASSETTE_MIX[k]=mix;
            }catch(Exception e){android.util.Log.w("VehicleDash","Cassette sound "+CASSETTE_RAW[k]+" not loaded",e);}}
    }
    private Thread cassetteWorker;
    private short[] alert;
    private float alertGain;
    // Release the cassette track and its private mix before starting a priority alert.
    private synchronized boolean interruptCassette(short[] pcm,float gain){
        if(cassetteWorker==null||alert!=null)return false;
        alert=pcm;alertGain=Math.max(0,Math.min(2,gain));
        cassetteWorker.interrupt();
        return true;
    }
    synchronized void playCassette(EngineSound onPath,int kind,float vol){
        if(kind<1||kind>=CASSETTE.length||CASSETTE[kind]==null||vol<=0)return;
        if(onPath!=null){onPath.mixTransport(CASSETTE_MIX[kind],vol);return;}
        if(busy)return;
        busy=true;own=CASSETTE[kind];this.vol=Math.min(2,vol);
        cassetteWorker=new Thread(this,kind>=EJECT?"cassette-transport":"cassette-key");
        cassetteWorker.start();
    }
    // Separate from the configurable shift alert list. Amber, green, then the two-note red light.
    private static final double[][][] DRAG_NOTES={
        {{880,95,0,0,0,.40}},
        {{1320,260,0,0,0,.43}},
        {{440,103,54,1,0,.29},{330,140,0,1,0,.29}}
    };
    private static final short[][] DRAG_PCM=new short[6][];
    static synchronized short[] dragPcm(int cue,boolean mix){
        int slot=(cue-1)*2+(mix?1:0);
        if(DRAG_PCM[slot]==null)
            DRAG_PCM[slot]=build(DRAG_NOTES[cue-1],mix?RecordedEngine.RATE:RATE,mix?0:60);
        return DRAG_PCM[slot];
    }
    boolean playDrag(EngineSound onPath,int cue,float volume){
        if(cue<1||cue>DRAG_NOTES.length||volume<=0)return true;
        if(onPath!=null){onPath.mixBeep(dragPcm(cue,true),volume);return true;}
        if(busy)return false;
        own=dragPcm(cue,false);vol=Math.min(2,volume);busy=true;
        new Thread(this,"drag-light").start();
        return true;
    }

    /** 과속 차임 sounds, in SpeedChime.NAMES order: per sound its length (ms) and hits. A hit is {at ms, kind, noise, ...}:
     *  kind 0 a struck bell, then partials Hz, amplitude, decay ms; kind 1 a square beep, then Hz, ms. AE86 and GR86 were
     *  measured from a comparison video (AE86: 킨 2,560 Hz, 콘 2,233 Hz 0.37 s later, a 6,050 Hz plate ring and a short
     *  7,590 / 6,960 Hz click; GR86: three 2,221 Hz beeps 0.12 s apart); the rest the owner picked from a sample page. */
    static final int[] CHIME_MS={1000,340,1600,1800,700,300};
    static final double[][][] CHIMES={
        {{0,0,.15, 2560,1,110, 6051,.9,260, 7588,.5,18, 6963,.35,25},{370,0,.12, 2233,1,100, 6051,.3,260, 7588,.35,18}},   // AE86 킨콘
        {{0,1,0,2221,80},{120,1,0,2221,80},{240,1,0,2221,80}},                                                          // GR86 삐삐삐
        {{0,0,.25, 2093,.5,700, 4186,.18,350, 6279,.12,180, 8791,.1,90}},                                                // 기계식 종
        {{0,0,0, 1319,.55,900, 3640,.22,300, 7123,.10,120}},                                                            // 딩
        {{0,0,0, 2637,.55,260, 6118,.2,120},{180,0,0, 2637,.55,260, 6118,.2,120}},                                      // 유리 톡톡
        {{0,1,0,2000,90},{160,1,0,2000,90}}};                                                                           // 전자 부저
    private static final short[][] CHIME_PCM=new short[CHIMES.length*2][];
    static synchronized short[] chimePcm(int sound,boolean mix){
        int slot=sound*2+(mix?1:0);if(CHIME_PCM[slot]!=null)return CHIME_PCM[slot];
        int rate=mix?RecordedEngine.RATE:RATE,lead=mix?0:Math.round(rate*0.06f),n=lead+rate*CHIME_MS[sound]/1000;double[] w=new double[n];
        java.util.Random r=new java.util.Random(7);
        for(double[] h:CHIMES[sound]){int start=lead+(int)Math.round(rate*h[0]/1000);
            for(int i=start;i<n;i++){double tm=(i-start)/(double)rate,ms=tm*1000,v=0;
                if(h[1]==1){double dur=h[4];if(ms<dur){double q=0;for(int k=1;k<=7;k+=2)q+=Math.sin(2*Math.PI*h[3]*k*tm)/k;v=.4*q*Math.min(1,Math.min(ms/4,(dur-ms)/4));}}
                else{for(int p=3;p+2<h.length;p+=3)if(h[p]<rate*.45)v+=h[p+1]*Math.exp(-ms/h[p+2])*Math.sin(2*Math.PI*h[p]*tm);
                    v*=Math.min(1,ms);if(h[2]>0&&ms<2)v+=h[2]*(r.nextDouble()*2-1)*(1-ms/2);}   // struck: a 1 ms attack and a click
                w[i]+=v;}}
        double peak=1e-9;for(double x:w)peak=Math.max(peak,Math.abs(x));
        int fade=Math.round(rate*0.03f);short[] out=new short[n];
        for(int i=0;i<n;i++){double g=Math.min(1,(n-1-i)/(double)fade);out[i]=(short)Math.round(w[i]/peak*.8*g*32767);}
        return CHIME_PCM[slot]=out;
    }
    /** One ring of 과속 차임 sound `sound` on the same paths as playCoin(); false (not played) while the last own-track
     *  sound still plays, so the caller can try again on the next frame. */
    boolean playChime(EngineSound onPath,int sound,float vol){
        int s=Math.max(0,Math.min(CHIMES.length-1,sound));
        if(onPath!=null){onPath.mixBeep(chimePcm(s,true),vol);return true;}
        if(busy)return interruptCassette(chimePcm(s,false),vol);
        busy=true;this.own=chimePcm(s,false);this.vol=Math.max(0,Math.min(2,vol));new Thread(this,"speed-chime").start();return true;
    }
    /** Inharmonic partials (Hz, amplitude, decay ms) per coin, one strike per contact: the small
     *  10 won rings high and short, the 500 won lower, longer and with a thud. */
    private static final double[][][] COIN={
        {{5200,.35,28},{7400,.25,18},{3600,.22,40}},
        {{3900,.38,45},{6100,.25,30},{2700,.27,60}},
        {{2600,.4,70},{4300,.3,50},{1500,.3,90},{6800,.15,30},{180,.3,25}}};
    private static final int[] COIN_MS={130,200,280};
    private static final short[][] COIN_PCM=new short[6][];
    static synchronized short[] coinPcm(int k,boolean mix){
        int slot=k*2+(mix?1:0);if(COIN_PCM[slot]!=null)return COIN_PCM[slot];
        int rate=mix?RecordedEngine.RATE:RATE,lead=mix?0:Math.round(rate*0.06f),n=lead+rate*COIN_MS[k]/1000;double[] w=new double[n];
        double[][] parts=COIN[k];java.util.Random r=new java.util.Random(k);
        for(int hit=0;hit<1;hit++){int start=lead;double g=1;   // one strike; the screen's bounce asks for a second, softer one
            for(int i=start;i<n;i++){double tm=(i-start)/(double)rate,ms=tm*1000,v=0;
                for(double[] p:parts)if(p[0]<rate*.45)v+=p[1]*Math.exp(-ms/p[2])*Math.sin(2*Math.PI*p[0]*tm);
                if(ms<2)v+=(r.nextDouble()*2-1)*.3*(1-ms/2);   // the strike
                w[i]+=g*v;}}
        double peak=1e-9;for(double x:w)peak=Math.max(peak,Math.abs(x));
        short[] out=new short[n];for(int i=0;i<n;i++)out[i]=(short)Math.round(w[i]/peak*.8*32767);
        return COIN_PCM[slot]=out;
    }
    /** 60 ms of silence (the amplifier path opens), then the sound's notes, each with 5 ms fades; built once per sound. */
    static synchronized short[] pcm(int sound){return PCM[sound]!=null?PCM[sound]:(PCM[sound]=build(sound,RATE,60));}
    /** The same notes at the engine stream's rate with no lead, for mixing into an already-open EngineSound stream. */
    static synchronized short[] pcmMix(int sound){return PCM_MIX[sound]!=null?PCM_MIX[sound]:(PCM_MIX[sound]=build(sound,RecordedEngine.RATE,0));}
    private static short[] build(int sound,int rate,int leadMs){
        return build(SOUNDS[sound],rate,leadMs);
    }
    private static int samples(int rate,double ms){
        long count=Math.round(rate*ms/1000.0);
        if(count<0||count>Integer.MAX_VALUE)throw new IllegalArgumentException("Invalid note length");
        return (int)count;
    }
    private static short[] build(double[][] notes,int rate,int leadMs){
        int lead=samples(rate,leadMs);
        long total=lead;
        for(double[] t:notes){
            total+=samples(rate,t[1]);
            total+=samples(rate,t[2]);
            if(total>Integer.MAX_VALUE)throw new IllegalArgumentException("Sound too long");
        }
        double fade=rate*5/1000.0;
        short[] s=new short[(int)total];int o=lead;
        for(double[] t:notes){int len=samples(rate,t[1]);double ph=0;
            for(int i=0;i<len;i++){ph+=2*Math.PI*t[0]/rate;
                double env=Math.min(1,Math.min(i,len-1-i)/fade);if(t[4]>0)env*=Math.exp(-(i*1000.0/rate)/t[4]);
                double w=t[3]>0?square(ph):Math.sin(ph);
                s[o+i]=(short)Math.round(Math.max(-1,Math.min(1,w*env*t[5]))*32767);}
            o+=len+samples(rate,t[2]);}
        return s;
    }
    /** Band-limited square: odd harmonics up to the 9th. */
    private static double square(double ph){double s=0;for(int k=1;k<=9;k+=2)s+=Math.sin(k*ph)/k;return s*4/Math.PI*.9;}
    /** A queued alert starts on a new worker after the cassette worker releases its route. */
    public void run(){
        short[] clip=own;float gain=vol;
        try{
            if(!Thread.interrupted())playTrack(clip,gain,Thread.currentThread()==cassetteWorker);
        }finally{
            synchronized(this){
                cassetteWorker=null;
                if(alert!=null){
                    own=alert;vol=alertGain;alert=null;
                    new Thread(this,"cassette-alert").start();
                }else busy=false;
            }
        }
    }
    private void playTrack(short[] pcm,float v,boolean cassette){
        AudioTrack track=null;Object router=null;
        EngineAudioRoute mix=null;EngineSound.MicomListener listener=null;
        SoundYield ownership=null;boolean started=false;
        if(v>1){short[] c=new short[pcm.length];   // AudioTrack gain stops at 1: scale a copy (the PCM is shared) and clip, like the engine stream
            for(int i=0;i<c.length;i++)c[i]=(short)Math.max(-32768,Math.min(32767,Math.round(pcm[i]*v)));pcm=c;v=1;}
        try{
            int stream=cassette?EngineAudioRoute.PCM_STREAM:STREAM_NAVI;
            track=new AudioTrack(stream,RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,pcm.length*2,AudioTrack.MODE_STATIC);
            if(track.write(pcm,0,pcm.length)!=pcm.length||track.getState()!=AudioTrack.STATE_INITIALIZED){
                android.util.Log.w("VehicleDash","Shift beep: AudioTrack not ready");return;}
            track.setStereoVolume(v,v);
            if(cassette){
                // SYSTEM_ALARM can silence the selected source. If mixing fails, drop just this cue.
                mix=EngineAudioRoute.prepareCassette(context);
                if(mix==null)return;
                ownership=SoundYield.oneShot();
                listener=EngineSound.MicomListener.register(ownership,mix.type());
                if(listener==null||Thread.currentThread().isInterrupted())return;
                ownership.ownStartCalled(SystemClock.uptimeMillis());
                started=mix.start();
                if(!started||Thread.currentThread().isInterrupted()||ownership.skipEnd(SystemClock.uptimeMillis()))return;
            }else router=EngineSound.startMicom(context,MICOM_ALARM);
            track.play();
            if(cassette)android.util.Log.i("VehicleDash","Cassette sound: playing on private mix "+mix.type());
            Thread.sleep(pcm.length*1000L/RATE+80);
        }catch(InterruptedException e){Thread.currentThread().interrupt();}
        catch(RuntimeException e){android.util.Log.w("VehicleDash","Shift beep failed",e);}
        finally{
            if(track!=null){try{track.stop();}catch(IllegalStateException ignored){/* never started */}track.release();}
            if(listener!=null)listener.unregister();
            if(started&&!ownership.skipEnd(SystemClock.uptimeMillis()))mix.close();
            if(router!=null)EngineSound.endMicom(router,MICOM_ALARM);
        }
    }
}
