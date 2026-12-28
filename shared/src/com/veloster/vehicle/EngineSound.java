package com.veloster.vehicle;

import android.content.Context;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioTrack;
import android.os.SystemClock;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Renders the i30 PD engine bank from the shared JSN telemetry. On this head unit an app's PCM reaches the amplifier only after the
 * micom opens a path for it (MicomAudioService.startAudio; AudioService never asks), which is why the first version,
 * a plain media-stream AudioTrack, was silent in the car. The default uses an app-owned alert channel with equal
 * mixing priority so continuous engine audio does not request navigation/alarm priority over the music source.
 * Silent in reverse and without fresh rpm. Music mixing verified on JSN V141.
 */
final class EngineSound implements Runnable {
    /** Android stream and micom stream type per route. JSN uses route zero. */
    private static final int STREAM_NAVI=12;   // android.media.AudioSystem.STREAM_NAVI on this firmware
    private static final int[] ROUTE_STREAM={EngineAudioRoute.PCM_STREAM,STREAM_NAVI,AudioManager.STREAM_MUSIC,AudioManager.STREAM_MUSIC};
    private static final int[] ROUTE_MICOM={-1,SoundYield.NAVI_SOUNDEFFECT,0x31,-1};
    private static final int BLOCK=512;
    // Both paths use the same PCM scale after the user's engine volume and tone processing.
    static final float PCM_SCALE=32000f;
    /** Retained for the legacy routes. The verified private mix always uses 256-sample blocks and asks for four
     *  blocks of PCM. V141 accepts 1024 B but repeatedly starves at that size; four short blocks (2048 B)
     *  retain more scheduling margin. getMinBufferSize advertises the music output's 4096 B instead. AudioTrack
     *  raises the request to its own output's floor when necessary. */
    static volatile boolean fast;
    /** 안내·통화 양보 (SoundYield.OFF / DUCK / STOP) and 속도 따라 키우기 level (0..3). The mode is read when the thread
     *  starts, so changing it restarts the thread. Channel ownership is monitored even with yielding off. */
    static volatile int yieldMode,boostLevel;
    private final Context context;
    private final Telemetry data;
    private volatile Thread thread;
    private volatile SoundSettings.Voice voice=new SoundSettings.Voice(new SoundSettings());
    private volatile int route=-1;
    // i30 PD: the worker owns the cursor of a single clip. Completing an old clip
    // must never advance or clear a newer alert queued on the main thread.
    private static final class Beep {
        final short[] pcm;final float gain;final boolean shift;int pos;
        Beep(short[] pcm,float gain,boolean shift){
            this.pcm=pcm;this.gain=Math.max(0,Math.min(ShiftGuide.Beep.MAX_VOL/100f,gain));this.shift=shift;
        }
    }
    private final AtomicReference<Beep> beep=new AtomicReference<Beep>();
    private volatile Thread playing;
    private volatile int speakers;
    volatile boolean splitFallback;
    // Alerts and cassette effects have their own playback paths. Never fold them into rear-only PCM.
    boolean canMix(){Thread t=playing;return speakers==SoundSettings.NORMAL&&t!=null&&t==thread;}
    boolean rearUnavailable(){
        Thread t=thread;
        return speakers!=SoundSettings.NORMAL&&route==0&&t!=null&&t.getState()==Thread.State.TERMINATED;
    }
    EngineSound(Context context,Telemetry data){this.context=context;this.data=data;}
    synchronized void configure(SoundSettings settings){
        voice=new SoundSettings.Voice(settings);
        if(speakers==settings.speakers)return;
        // Speaker position takes effect at startAudio, including during a live preview.
        boolean restart=route==0;
        if(restart)play(-1);
        speakers=settings.speakers;
        if(restart)play(0);
    }
    void mixBeep(short[] pcm,float gain){beep.set(new Beep(pcm,gain,true));}
    boolean mixChime(short[] pcm,float gain){
        Beep old=beep.get();
        return (old==null||!old.shift)&&beep.compareAndSet(old,new Beep(pcm,gain,false));
    }
    void mixTransport(short[] pcm,float gain){beep.compareAndSet(null,new Beep(pcm,gain,false));}
    private static volatile ExhaustEngine calmPack;
    private ExhaustEngine calm()throws java.io.IOException{
        if(calmPack==null)calmPack=ExhaustEngine.open(new EngineSamplePack.Files(){
            public java.io.InputStream open(String name)throws java.io.IOException{
                return context.getAssets().open(ExhaustEngine.ASSETS+"/"+name);
            }
        });
        return new ExhaustEngine(calmPack);
    }

    /** Idempotent. route -1 stops. A new route stops the old thread first, so its endAudio never closes the new path. */
    synchronized void play(int r){
        if(r==route)return;
        Thread old=thread;thread=null;
        if(old!=null){old.interrupt();try{old.join(500);}catch(InterruptedException e){Thread.currentThread().interrupt();}}
        beep.set(null);route=r;splitFallback=false;
        if(r>=0&&r<ROUTE_STREAM.length){thread=new Thread(this,"engine-sound");thread.start();}
    }

    public void run(){
        // Keep the drawing responsive; the private mix's smaller buffer is checked on the real head unit.
        android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_DEFAULT);
        int r=route,output=speakers;
        if(r<0||thread!=Thread.currentThread())return; // playback cancelled before the worker started
        int micom=ROUTE_MICOM[r],mode=yieldMode;
        Object router=null;AudioTrack track=null;EngineAudioRoute mix=null;
        MusicEngineTrack music=null;
        SoundYield yield=new SoundYield(mode);MicomListener ears=null;boolean open=false;double lastGain=0;
        try{
            EngineSynth synth=new EngineSynth();
            synth.redline=VehicleProfile.VELOSTER_N.redline;
            ExhaustEngine calm=null;
            RevPreview rev=new RevPreview();
            boolean preview=false;
            SoundSettings.Voice applied=null;
            SourceTone tone=null,directTone=null;
            if(r==0){
                mix=EngineAudioRoute.prepare(context,output!=SoundSettings.NORMAL);if(mix==null)return;
                router=mix.router();micom=mix.type();
                if(output==SoundSettings.SPLIT)music=new MusicEngineTrack(mix.router());
            }
            int min=AudioTrack.getMinBufferSize(EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT);
            final int blk=r==0||fast?BLOCK/2:BLOCK;
            int bytes=r==0?blk*2*4:Math.max(min,blk*2*(fast?2:4));
            track=new AudioTrack(ROUTE_STREAM[r],EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,
                bytes,AudioTrack.MODE_STREAM);
            if(track.getState()!=AudioTrack.STATE_INITIALIZED&&bytes<min){
                track.release();bytes=min; // retain playback on firmware that refuses the smaller request
                track=new AudioTrack(ROUTE_STREAM[r],EngineSynth.RATE,AudioFormat.CHANNEL_OUT_MONO,AudioFormat.ENCODING_PCM_16BIT,
                    bytes,AudioTrack.MODE_STREAM);
            }
            if(track.getState()!=AudioTrack.STATE_INITIALIZED){android.util.Log.w("VehicleDash","Engine sound: AudioTrack not initialised, stream "+ROUTE_STREAM[r]);return;}
            int frames=bufferFrames(track,bytes/2);
            long aheadMs=(frames+blk)*1000L/EngineSynth.RATE; // queue estimate; CAN, smoothing and HAL add latency
            ears=MicomListener.register(yield,micom);if(ears==null)yield=null;
            if(mix!=null&&yield==null)return; // do not open the private route without ownership events
            if(mix==null){
                if(yield==null){if(micom>=0)router=startMicom(context,micom);}
                else{router=micom>=0?newRouter(context):null;if(router==null)open=true;}
            }
            track.play();playing=Thread.currentThread();
            android.util.Log.i("VehicleDash","Engine sound on: route "+r+" speakers "+output+" stream "+ROUTE_STREAM[r]+" micom 0x"+Integer.toHexString(micom)+" min buffer "+min+" block "+blk+" buffer "+bytes+" B frames "+frames+" ahead "+aheadMs+" ms");
            float[] f=new float[blk],direct=music==null?null:new float[blk];
            short[] pcm=new short[blk];
            long cost=0;int made=0;   // the player's own CPU time (this thread's, not the wait behind the drawing), logged every 30 s of sound: the head unit's figure, which a PC cannot give
            while(thread==Thread.currentThread()){
                long now=SystemClock.elapsedRealtime();
                SoundSettings.Voice cfg=voice;
                if(applied!=cfg){
                    if(cfg.engine==SoundSettings.CALM){
                        if(calm==null)calm=calm();
                    }else{
                        if(applied==null||cfg.engine!=applied.engine||cfg.exhaust!=applied.exhaust)synth.use(cfg.voice);
                        cfg.apply(synth);
                        if(tone==null||cfg.cut!=tone.cut||cfg.loud!=tone.loud){
                            SourceTone next=new SourceTone(EngineSynth.RATE,cfg.cut,false,0,cfg.loud);
                            if(tone!=null)tone.from=null;
                            next.from=tone;tone=next;
                            if(music!=null)directTone=new SourceTone(EngineSynth.RATE,cfg.cut,false,0,cfg.loud);
                        }
                        calm=null;
                    }
                    applied=cfg;
                }
                Telemetry.Sample rpm=data.sample(0,now),pedal=data.sample(9,now),speed=data.sample(7,now),
                    gear=data.sample(8,now),boost=data.sample(Telemetry.BOOST,now);
                boolean reverse=data.factoryView();
                boolean demo=RevPreview.held;
                if(demo){
                    if(!preview)rev.reset();
                    double dt=blk/(double)EngineSynth.RATE;
                    rev.step(dt,rev.foot(dt),synth.redline);
                }
                preview=demo;
                long sampleClock=demo?RpmProjection.GENERATED:now,age=demo?0:rpm.ageMs;
                boolean live=demo||rpm.valid&&rpm.ageMs<=1000&&!reverse;
                double rNow=demo?rev.rpm:live?rpm.value:Double.NaN;
                double load=demo?rev.pedal:pedal.valid&&pedal.ageMs<=1000?pedal.value/100.0:0;
                int gearNow=demo?rev.gear:gear.valid&&gear.ageMs<=1000?(int)gear.value:-1;
                double volume=cfg.v[SoundSettings.VOLUME]/100.0;
                double vol=volume*SoundYield.speedBoost(boostLevel,speed.valid?speed.value:Double.NaN);
                // No source selection and no silent media track held when the exhaust is closed.
                boolean separate=music!=null&&open&&live&&volume>0&&lastGain>0&&music.ready(SystemClock.uptimeMillis());
                float[] engine=separate?direct:null;
                long t0=android.os.Debug.threadCpuTimeNanos();
                if(calm!=null){
                    calm.lead=cfg.v[SoundSettings.LEAD]/1000.0;calm.volume=vol*(cfg.loud?1:.5);
                    calm.set(rNow,load,gearNow,sampleClock,age);calm.render(f,0,blk,engine);
                }else{
                    // JSN reports the actual gear via EMS, like the upstream direct gear input.
                    synth.set(rNow,load,demo?rev.boost:boost.valid&&boost.ageMs<=1000?boost.value:0,gearNow,true,sampleClock,age);
                    synth.render(f,0,blk,vol,engine);
                    // The engine tone controls must not recolour the shift and speed alerts.
                    tone.process(f,0,blk);
                    if(separate)directTone.process(engine,0,blk);
                }
                cost+=android.os.Debug.threadCpuTimeNanos()-t0;
                if(yield!=null){   // the path follows the head unit's voices (SoundYield): open, closed, taken back
                    long up=SystemClock.uptimeMillis();
                    if(router!=null){int act=yield.tick(up,live&&volume>0||beep.get()!=null,lastGain);
                        if(act==SoundYield.ACT_OPEN||act==SoundYield.ACT_REGRAB){yield.ownStartCalled(up);boolean ok=mix!=null?mix.start():micomStart(router,micom);
                            if(act==SoundYield.ACT_OPEN)yield.openResult(ok,up);else yield.regrabResult(ok,up);open=ok;
                            android.util.Log.i("VehicleDash","Engine sound: "+(act==SoundYield.ACT_OPEN?"open":"regrab")+" "+ok);}
                        else if(act==SoundYield.ACT_CLOSE){
                            if(open&&!yield.skipEnd(up)){yield.ownEndCalled(up);if(mix!=null)mix.close();else endMicom(router,micom);}
                            if(open)android.util.Log.i("VehicleDash","Engine sound: closed, voices "+yield.activeSources(up));
                            open=false;}}
                    if(!open&&mix!=null&&mix.refused())break;
                    double g=open?yield.gain(up):0,g0=lastGain;lastGain=g;   // closed: silent, so nothing leaks into a voice's channel
                    if(music!=null){
                        if(!open||!live||volume<=0||g<=0)music.close();
                        else if(separate)music.put(engine,g0,g);
                        splitFallback=open&&live&&g>0&&g0>0&&music.unavailable();
                    }
                    if(g<1||g0<1)for(int i=0;i<blk;i++)f[i]*=(float)(g0+(g-g0)*(i+1)/blk);   // ramp across the block: no zipper
                }
                if((made+=blk)>=30*EngineSynth.RATE){android.util.Log.i("VehicleDash","Engine sound: "+cost/1000000*EngineSynth.RATE/made+" ms of CPU per s of sound, rpm "+(rpm.valid?(int)rpm.value:-1));cost=0;made=0;}
                Beep bm=beep.get();
                if(bm!=null&&yield!=null&&!open){
                    if(yield.yielding(SystemClock.uptimeMillis()))beep.compareAndSet(bm,null);
                    bm=null;
                }
                if(bm!=null){
                    for(int i=0;i<blk&&bm.pos<bm.pcm.length;i++)
                        f[i]=ShiftGuide.Beep.soft(f[i]+(bm.pcm[bm.pos++]/PCM_SCALE)*bm.gain);
                    if(bm.pos>=bm.pcm.length)beep.compareAndSet(bm,null);
                }
                for(int i=0;i<blk;i++)pcm[i]=(short)Math.round(f[i]*PCM_SCALE);
                // MODE_STREAM write blocks on a full buffer and paces the loop; a negative return is an error, not
                // back-pressure, so stop rather than spin the CPU rewriting a dead track.
                int w=track.write(pcm,0,blk);
                if(w<0){android.util.Log.w("VehicleDash","Engine sound: AudioTrack.write "+w+", stopping");break;}
            }
        }catch(RuntimeException|java.io.IOException e){android.util.Log.e("VehicleDash","Engine sound unavailable or stopped",e);}
        finally{
            if(playing==Thread.currentThread())playing=null;
            if(music!=null)music.close();
            if(track!=null){try{track.stop();}catch(IllegalStateException ignored){/* never started */}track.release();}
            if(ears!=null)ears.unregister();
            if(router!=null&&(yield==null||open&&!yield.skipEnd(SystemClock.uptimeMillis()))){
                if(mix!=null){if(open)mix.close();}else endMicom(router,micom);
            }
        }
    }

    /** API17's protected query includes any native buffer enlargement; only used for logging and flame timing. */
    private static int bufferFrames(AudioTrack track,int requested){
        try{
            java.lang.reflect.Method m=AudioTrack.class.getDeclaredMethod("getNativeFrameCount");m.setAccessible(true);
            int n=((Integer)m.invoke(track)).intValue();if(n>0)return n;
        }catch(Exception|LinkageError ignored){/* estimate on other firmware */}
        return requested;
    }

    /** MicomAudioManager lives in the head unit's automotive library; anywhere else this logs and plays unrouted. */
    static Object startMicom(Context context,int type){
        Object m=newRouter(context);
        return m!=null&&micomStart(m,type)?m:null;
    }
    static Object newRouter(Context context){
        try{return new com.hkmc.media.MicomAudioManager(context);}
        catch(LinkageError|RuntimeException e){android.util.Log.w("VehicleDash","Engine sound: no micom audio router",e);return null;}
    }
    static boolean micomStart(Object router,int type){
        try{boolean ok=((com.hkmc.media.MicomAudioManager)router).startAudio(type);
            android.util.Log.i("VehicleDash","Engine sound: micom startAudio(0x"+Integer.toHexString(type)+") = "+ok);return ok;}
        catch(LinkageError|RuntimeException e){android.util.Log.w("VehicleDash","Engine sound: startAudio failed",e);return false;}
    }

    /**
     * IMicomAudioStateChangeListener by hand (raw binder to com.hkmc.micom.audiosetup, registerListener 3 /
     * unregisterListener 4, V141): the head unit's voices start and end, and AudioStart / AudioEnd per stream type,
     * fed to SoundYield. Every event is logged ("Engine sound: micom ...") so a drive shows what this firmware
     * really sends. Calls arrive oneway on binder threads.
     */
    static final class MicomListener extends android.os.Binder {
        private static final String SVC="com.hkmc.micom.audiosetup",DESC="com.hkmc.media.IMicomAudioService",LDESC="com.hkmc.media.IMicomAudioStateChangeListener";
        private final SoundYield yield;private final int ownType;private android.os.IBinder svc;
        private MicomListener(SoundYield y,int own){yield=y;ownType=own;attachInterface(null,LDESC);}
        /** null when the service is missing (not this head unit) or refuses: the sound then plays as with 양보 off */
        static MicomListener register(SoundYield y,int ownType){
            MicomListener l=new MicomListener(y,ownType);
            try{l.svc=(android.os.IBinder)Class.forName("android.os.ServiceManager").getMethod("getService",String.class).invoke(null,SVC);
                if(l.svc==null||!l.call(3))return null;
                android.util.Log.i("VehicleDash","Engine sound: micom listener registered, own type 0x"+Integer.toHexString(ownType));return l;}
            catch(Exception|LinkageError e){android.util.Log.w("VehicleDash","Engine sound: no micom listener",e);return null;}
        }
        void unregister(){call(4);}
        private boolean call(int code){
            android.os.Parcel d=android.os.Parcel.obtain(),r=android.os.Parcel.obtain();
            try{d.writeInterfaceToken(DESC);d.writeStrongBinder(this);svc.transact(code,d,r,0);r.readException();return true;}
            catch(Exception e){android.util.Log.w("VehicleDash","Engine sound: micom listener call "+code,e);return false;}
            finally{d.recycle();r.recycle();}
        }
        @Override protected boolean onTransact(int code,android.os.Parcel data,android.os.Parcel reply,int flags){
            if(code==INTERFACE_TRANSACTION){if(reply!=null)reply.writeString(LDESC);return true;}
            try{data.enforceInterface(LDESC);}catch(RuntimeException e){return false;}
            long now=SystemClock.uptimeMillis();String what;
            try{
                String src=SoundYield.source(code);
                // NAVI also emits an untyped prompt callback for our own start/end. Typed callbacks below
                // distinguish our request from another navigation prompt on this same channel.
                if(src!=null&&ownType==SoundYield.NAVI&&"navi".equals(src))what="navi (tracked by typed callback)";
                else if(src!=null){boolean start=SoundYield.isStart(code);yield.source(src,start,now);what=(start?"start ":"end ")+src;}
                else if(code==SoundYield.CB_AUDIO_START||code==SoundYield.CB_AUDIO_END){
                    int t=data.readInt();boolean start=code==SoundYield.CB_AUDIO_START;String ev=(start?"AudioStart 0x":"AudioEnd 0x")+Integer.toHexString(t);
                    if(t==ownType){int who=yield.ownType(start,now);what=ev+" own "+(who==SoundYield.OURS?"ours":who==SoundYield.RESTORE?"restore":"foreign");}
                    else if(SoundYield.yieldsFor(t)){yield.source("a"+t,start,now);what=ev;}
                    else what=ev+" ignored";}
                else what="cb 0x"+Integer.toHexString(code);
            }catch(RuntimeException e){what="cb 0x"+Integer.toHexString(code)+" "+e;}
            android.util.Log.i("VehicleDash","Engine sound: micom "+what+" gain "+Math.round(yield.gain(now)*100)+"%");
            return true;
        }
    }
    static void endMicom(Object router,int type){
        try{boolean ok=((com.hkmc.media.MicomAudioManager)router).endAudio(type);android.util.Log.i("VehicleDash","Engine sound: micom endAudio(0x"+Integer.toHexString(type)+") = "+ok);}
        catch(LinkageError|RuntimeException e){android.util.Log.w("VehicleDash","Engine sound: endAudio failed",e);}
    }
}
