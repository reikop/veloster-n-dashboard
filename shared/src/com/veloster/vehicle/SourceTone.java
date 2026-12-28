package com.veloster.vehicle;

/**
 * 자동 (소스 세션, EngineSound.SRC): the engine on the music's own output, mixed at unity with music that already fills the
 * scale. Measured on the PC (owner 12-21 "소리가 작아", engine 5 at 200 %): the synth was already at full scale
 * (2000 rpm: rms -3.4 dBFS, peak 0), but 99 % of it below 300 Hz, where road noise and the ear hide it, and that bass is what
 * overflows the mixer's 16-bit sum with the music. So more gain cannot help; instead: drive into the soft clip (harmonics in
 * the 300 Hz..3 kHz band the ear hears), cut below CUT_HZ (4th-order Butterworth), make up, and hold the peak under CEIL with
 * a peak limiter (instant attack, RELEASE_S release) instead of clipping. 300 Hz..3 kHz against the x2 clip: 800 rpm +13 dB,
 * 2000 +10, 3500 +0.5, 5500 -5.5 (that one was a full-scale square); total rms 4..9 dB lower (SourceToneTest). Only this route: 앞 (route 0) and the rest stay as they were. One per output, the
 * audio thread's alone.
 */
final class SourceTone {
    static final double DRIVE=6,CUT_HZ=150,MAKEUP=4,CEIL=.9,RELEASE_S=.05;
    /** 저음 더 (EngineSound.bass > 0, owner 12-22): the cut moved down so the boosted 2nd..6th orders (idle 27..80 Hz, 3000 rpm
     *  100..300 Hz) reach the door speakers, which still play about 60 Hz; below that the clip's harmonics carry it. */
    static final double BASS_CUT_HZ=60,SHELF_HZ=160,SHELF_DB=10;   // after the clip, which would squash a bass raised before it
    /** stage VES (hidden engine_sound_stage 1, owner 12-22): de22ev-ves's speaker stage (core/src/ves/core/OutputStage.java:11-89)
     *  in place of DRIVE..CEIL: a 2nd-order high-pass at cut (its 120 Hz, ours engine_sound_hpf), +11 dB on 400..2500 Hz, x1.6 into
     *  the soft clip x(27+x^2)/(27+9x^2), and between them a makeup up to MAKEUP toward a peak of TPK that rises over 100 ms and
     *  falls at once (its 0.2.7 note: a 1 ms rise lifted pop onsets into the hard limit). Gentler than DRIVE 6 + instant limiter,
     *  which may turn a pop into a '탁'. Scaled to CEIL so the headroom against the music stays. */
    static final int VES=1;
    static final double VES_DRIVE=1.6,PRES_LO_HZ=400,PRES_HI_HZ=2500,PRES_K=2.5,TPK=2,PEAK_REL_S=.2,MG_UP_S=.1,CREST_REF=2.82,CREST_LO=.8,CREST_HI=1.15;
    /** loud (음악 중 크게, engine_sound_loud, default on: the chain above). Off (a user's ask, 12-22): the synth as the other routes
     *  play it, not driven or made up, so 음량 means what it says; the cut (저음) and the ceiling against the music stay. */
    final double cut;final boolean shelf,loud;final int stage;
    /** The tone this one takes over from (저음 or 음악 중 크게 changed while it plays): both run for WARM + FADE frames, first the
     *  old one alone (this one's filters start cold: a step), then a crossfade. null: only this one, the same bytes as ever. */
    SourceTone from;private int at;private float[] old;
    static final int WARM=1024,FADE=1024;
    private double presLoC,presHiC,presLo,presHi,peakRel,mgUp,peak,ms,mg=1;
    private double s0,s1,s2,sa1,sa2,sz1,sz2;   // the low shelf (RBJ), 저음 더 only
    private final double[] b0=new double[2],b1=new double[2],b2=new double[2],a1=new double[2],a2=new double[2],z1=new double[2],z2=new double[2];
    private final double release,rate;
    private double env;
    /** EngineSound.Smooth below 1000 rpm (engine_sound_smooth): the limiter's release x this (1 = as designed, the same bytes). */
    double releaseMul=1;
    /** The limiter's gain on each sample of the last block (1 = untouched; VES: its makeup over MAKEUP), for the click record. */
    final float[] gain=new float[512];
    SourceTone(double rate){this(rate,CUT_HZ,false,0);}
    SourceTone(double rate,double cutHz,boolean shelf){this(rate,cutHz,shelf,0);}
    /** cutHz 0 = no cut (owner 12-22 "그 필터를 없애 볼 수 있어", engine_sound_hpf 0); shelf = 저음 더's low shelf. */
    SourceTone(double rate,double cutHz,boolean shelf,int stage){this(rate,cutHz,shelf,stage,true);}
    SourceTone(double rate,double cutHz,boolean shelf,int stage,boolean loud){
        this.loud=loud;cut=cutHz;this.shelf=shelf;this.stage=stage;
        double[] q=stage==VES?new double[]{.70710678}:new double[]{.5412,1.3066};   // VES: one stage (12 dB/oct); else two Butterworth stages
        if(stage==VES){presLoC=1-Math.exp(-2*Math.PI*PRES_LO_HZ/rate);presHiC=1-Math.exp(-2*Math.PI*Math.min(PRES_HI_HZ,.4*rate)/rate);
            peakRel=Math.exp(-1/(PEAK_REL_S*rate));mgUp=1-Math.exp(-1/(MG_UP_S*rate));}
        for(int k=0;k<q.length;k++){
            double w=2*Math.PI*cutHz/rate,c=Math.cos(w),al=Math.sin(w)/(2*q[k]),a0=1+al;
            b0[k]=(1+c)/2/a0;b1[k]=-(1+c)/a0;b2[k]=b0[k];a1[k]=-2*c/a0;a2[k]=(1-al)/a0;
        }
        release=Math.exp(-1/(rate*RELEASE_S));this.rate=rate;
        if(shelf){double A=Math.pow(10,SHELF_DB/40),w=2*Math.PI*SHELF_HZ/rate,c=Math.cos(w),al=Math.sin(w)/2*Math.sqrt(2),r=2*Math.sqrt(A)*al,
            a0=(A+1)+(A-1)*c+r;s0=A*((A+1)-(A-1)*c+r)/a0;s1=2*A*((A-1)-(A+1)*c)/a0;s2=A*((A+1)-(A-1)*c-r)/a0;sa1=-2*((A-1)+(A+1)*c)/a0;sa2=((A+1)+(A-1)*c-r)/a0;}
    }
    /** In place, n samples from off: -1..1 in, -CEIL..CEIL out. */
    void process(float[] f,int off,int n){
        if(from==null){one(f,off,n);return;}
        if(old==null||old.length<n)old=new float[Math.max(n,gain.length)];
        System.arraycopy(f,off,old,0,n);from.releaseMul=releaseMul;from.one(old,0,n);one(f,off,n);
        for(int i=0;i<n;i++){float g=Math.max(0,Math.min(1,(at+i-WARM)/(float)FADE));f[off+i]=old[i]+(f[off+i]-old[i])*g;}
        if((at+=n)>=WARM+FADE){from=null;old=null;}
    }
    private void one(float[] f,int off,int n){
        if(stage==VES){ves(f,off,n);return;}
        double rel=releaseMul==1?release:Math.exp(-1/(rate*RELEASE_S*releaseMul));
        for(int i=off;i<off+n;i++){
            double x=loud?EngineSynth.softclip(f[i]*DRIVE):f[i];
            if(cut>0)for(int k=0;k<2;k++){double y=b0[k]*x+z1[k];z1[k]=b1[k]*x-a1[k]*y+z2[k];z2[k]=b2[k]*x-a2[k]*y;x=y;}
            if(s0!=0){double y=s0*x+sz1;sz1=s1*x-sa1*y+sz2;sz2=s2*x-sa2*y;x=y;}
            if(loud)x*=MAKEUP;
            env=Math.max(Math.abs(x),env*rel);
            double g=1;if(env>CEIL){g=CEIL/env;x*=g;limited++;}
            if(i-off<gain.length)gain[i-off]=(float)g;
            f[i]=(float)x;sum+=x;seen++;
        }
    }
    private void ves(float[] f,int off,int n){
        for(int i=off;i<off+n;i++){
            double x=f[i];
            if(cut>0){double y=b0[0]*x+z1[0];z1[0]=b1[0]*x-a1[0]*y+z2[0];z2[0]=b2[0]*x-a2[0]*y;x=y;}
            if(s0!=0){double y=s0*x+sz1;sz1=s1*x-sa1*y+sz2;sz2=s2*x-sa2*y;x=y;}
            presLo+=(x-presLo)*presLoC;presHi+=(x-presHi)*presHiC;
            double y=(x+PRES_K*(presHi-presLo))*VES_DRIVE,ay=Math.abs(y);
            peak=ay>peak?ay:peak*peakRel;ms+=(y*y-ms)*(1-peakRel);
            double tg=MAKEUP;
            if(peak>0){double rms=Math.sqrt(ms),cf=rms>0?peak/rms/CREST_REF:1;cf=cf<CREST_LO?CREST_LO:cf>CREST_HI?CREST_HI:cf;tg=Math.min(tg,TPK/peak*cf);}
            if(tg<1)tg=1;
            mg=tg<mg?tg:mg+(tg-mg)*mgUp;   // down at once, up over MG_UP_S
            y*=mg;if(y>3){y=3;limited++;}else if(y<-3){y=-3;limited++;}
            double y2=y*y;x=CEIL*y*(27+y2)/(27+9*y2);if(i-off<gain.length)gain[i-off]=(float)(mg/MAKEUP);
            f[i]=(float)x;sum+=x;seen++;
        }
        if(Math.abs(presLo)<1e-20)presLo=0;if(Math.abs(presHi)<1e-20)presHi=0;if(peak<1e-20)peak=0;if(ms<1e-30)ms=0;   // denormals, once per block
    }
    long limited,seen;double sum;
    /** The share of samples the limiter turned down and the mean (DC) since the last call, for the 30 s log. */
    String stats(){String r=(stage==VES?"ves clamp ":"limiter ")+(seen>0?100*limited/seen:0)+" % dc "+(seen>0?Math.round(sum/seen*1000):0)+"/1000";limited=0;seen=0;sum=0;return r;}
}
