package com.veloster.vehicle;

import java.io.IOException;
import java.util.Properties;

/**
 * 차분한 순정+ (SettingsLayout.SOUND_CALM, owner 12-22, picked by ear from the PC sketches and to stay exactly that sound).
 * The timbre is baked on the PC (scripts/exhaust_loop_pack.py: firing pulses through a stock pipe / muffler model, no
 * recording) as crank-aligned loops, 20 rpm x off-load / on-load; LoopEngine plays them. Only what must react lives here:
 * level by pedal, throttle tip-in, an upshift's torque cut and soft thump, a slow rpm wander so a steady rpm never freezes.
 * Its own level range (idle about 8 dB, a steady 2000 rpm about 10 dB under full throttle) is the point: nothing after it
 * may drive or limit it (EngineSound.flat). No filter and no trig per sample; one thread, no allocation while playing.
 */
public final class ExhaustEngine {
    public static final String ASSETS="engineexhaust",ID="calm";
    static final int RATE=EngineSynth.RATE;
    /** GAIN: the headroom the baker left in the loops. THUMP, TIP: the character's upshift thump and tip-in, 0..1. */
    static final double GAIN=2,THUMP=.25,TIP=.6;
    private final LoopEngine loops;private final short[][] thumps;
    private int seed=0x1234567,seedW=0x2468ace,lastGear,shot=-1,shotPos;
    private double rpm,pedal,load,target,lastRaw=Double.NaN,slope,sinceNew,interval=RATE*.05,gain,cutT,tipA,wander,wanderTo,lastPedal;
    private boolean on;
    /** Latency compensation in seconds, and the level (1 = as designed; above 1 further into the soft clip). */
    public double lead=.08,volume=1;

    ExhaustEngine(LoopEngine loops,short[][] thumps){this.loops=loops;this.thumps=thumps;}
    /** Another player of the same pack (its PCM is never written). */
    ExhaustEngine(ExhaustEngine o){this(new LoopEngine(o.loops),o.thumps);}
    /** The built-in pack (EngineSamplePack's format: every file by its SHA-256). */
    public static ExhaustEngine open(EngineSamplePack.Files files)throws IOException{
        Properties p=EngineSamplePack.manifest(files);
        EngineSamplePack.Layer[] t=EngineSamplePack.layers(files,p,p.getProperty(ID+".thump"));
        short[][] s=new short[t.length][];for(int i=0;i<s.length;i++)s[i]=t[i].pcm;
        return new ExhaustEngine(LoopEngine.open(files,p,ID),s);
    }

    private double noise(){int s=seed;s^=s<<13;s^=s>>>17;s^=s<<5;seed=s;return (s&0xffffff)/8388608.0-1;}
    private double drift(){int s=seedW;s^=s<<13;s^=s>>>17;s^=s<<5;seedW=s;return (s&0xffffff)/8388608.0-1;}   // its own numbers: a shift never moves the rpm

    /** NaN rpm (engine off, stale data, reverse): silent. pedal 0..1; gear 1..8, anything else = unknown. */
    public void set(double r,double p,int gear){
        on=!Double.isNaN(r)&&r>300;p=Double.isNaN(p)?0:p<0?0:p>1?1:p;
        if(!on){lastRaw=Double.NaN;slope=0;lastGear=0;return;}
        if(r!=lastRaw){
            if(!Double.isNaN(lastRaw)&&sinceNew>0){double s=(r-lastRaw)/sinceNew;slope=Math.abs(s)*RATE>5000?0:s;interval=sinceNew;}   // faster: a shift, not a trend
            lastRaw=r;sinceNew=0;if(rpm==0)rpm=r;}
        int g=gear>=1&&gear<=8?gear:0;
        if(g>lastGear&&lastGear>0&&lastPedal>.3){cutT=.075;shot=noise()>0?1:0;shotPos=0;}   // an upshift under load
        if(g>0)lastGear=g;
        if(p-lastPedal>.12)tipA=Math.min(1,tipA+(p-lastPedal)*1.4);
        lastPedal=p;pedal=p;
    }

    /** Fills out[off..off+n), -1..1. */
    public void render(float[] out,int off,int n){
        if(!on&&gain<1e-5&&shot<0){for(int i=0;i<n;i++)out[off+i]=0;rpm=0;gain=0;return;}
        double dt=(double)n/RATE;
        cutT=Math.max(0,cutT-dt);tipA*=Math.exp(-dt/.22);
        if(drift()>1-6*dt)wanderTo=drift();   // about 3 new targets a second
        wander+=(wanderTo-wander)*Math.min(1,dt*2);
        double ahead=Math.min(sinceNew+n+lead*RATE,lead*RATE+1.5*interval),d=slope*ahead;d=d<-400?-400:d>400?400:d;
        if(on)target=(lastRaw+d)*(1+wander*(rpm<1100?.012:.0025));
        double kr=1-Math.exp(-1/(.028*RATE)),ku=1-Math.exp(-1/(.020*RATE)),kd=1-Math.exp(-1/(.07*RATE)),kc=1-Math.exp(-1/(.007*RATE)),
            want=(on?1:0)*(cutT>0?.4:1)*(1+.32*TIP*tipA)*volume;
        for(int i=0;i<n;i++){
            sinceNew++;rpm+=(target-rpm)*kr;load+=(pedal-load)*(pedal>load?ku:kd);gain+=(want-gain)*kc;
            double s=loops.next(rpm,load)*GAIN*gain;
            if(shot>=0){short[] q=thumps[shot];s+=q[shotPos]/32768.0*THUMP*volume;if(++shotPos>=q.length)shot=-1;}
            out[off+i]=(float)EngineSynth.softclip(s);
        }
    }
    /** The rpm the sound follows right now. */
    public double rpmNow(){return rpm;}
}
