/*
 * LoopEngine: crank-aligned loop player for the 4기통 터보 · 물리 모델 engine sound.
 * The playback method (loops on one shared engine-cycle phase, log-rpm crossfade, smoothstep load layers, worked out
 * every SEG samples) follows de22ev-ves ves.core.PackVoice, https://github.com/jihoon-seo/de22ev-ves,
 * Copyright (c) 2026 Jihoon Seo, MIT License (the full notice is in NOTICE.md). Rewritten here for 11.025 kHz and the
 * EngineSynth sample loop.
 */
package com.veloster.vehicle;

import java.io.IOException;
import java.util.Properties;

/**
 * Plays the built-in loop pack (apps/dashboard/assets/engineloops, baked on the PC by scripts/engine_loop_pack.py from
 * de22ev-ves tools/render, the DasEtwas/enginesound model, CC0): an on-load and an off-load layer of loops at fixed rpm,
 * each loop whole engine cycles starting at crank phase 0. Every loop is read at the same engine-cycle phase, so two
 * neighbouring loops sum in phase and the rpm crossfade is linear with no comb-filter dips; its pitch follows from the
 * phase (rpm / the loop's rpm). Already 11.025 kHz: nothing is resampled at run time.
 * EngineSynth calls next() once per sample in place of its own orders (rpm already smoothed and latency-compensated,
 * load = its smoothed pedal); its pops, brap, turbo whistle, blow-off and limiter stay on top.
 * No allocation after the constructor; one thread (the audio thread).
 */
public final class LoopEngine {
    public static final String ASSETS="engineloops",ID="i4t";
    static final int SEG=16;
    /** [layer: 0 off-load, 1 on-load][loop by rpm] */
    private final short[][][] pcm;
    private final double[][] rpm,spc;
    private final int[][] cycles;
    private final int rate;
    private double cyc;   // engine cycles since the start
    private int left;
    // the up to 4 loops of this segment: layer, index, amplitude, phase within the loop's cycles
    private final int[] sl=new int[4],si=new int[4];
    private final double[] sa=new double[4],sc=new double[4];
    private int slots;

    LoopEngine(EngineSamplePack.Layer[] off,EngineSamplePack.Layer[] on,int rate){
        this.rate=rate;EngineSamplePack.Layer[][] all={off,on};
        pcm=new short[2][][];rpm=new double[2][];spc=new double[2][];cycles=new int[2][];
        for(int l=0;l<2;l++){int n=all[l].length;pcm[l]=new short[n][];rpm[l]=new double[n];spc[l]=new double[n];cycles[l]=new int[n];
            for(int i=0;i<n;i++){EngineSamplePack.Layer x=all[l][i];pcm[l][i]=x.pcm;rpm[l][i]=x.recorded;spc[l][i]=120.0*rate/x.recorded;
                cycles[l][i]=Math.max(1,(int)Math.round(x.pcm.length/spc[l][i]));}}   // the baker keeps whole cycles
    }

    /** Another player of the same loops: the PCM shared (never written), its own position. */
    LoopEngine(LoopEngine o){pcm=o.pcm;rpm=o.rpm;spc=o.spc;cycles=o.cycles;rate=o.rate;}

    /** The built-in pack (EngineSamplePack's format: every file by its SHA-256). */
    public static LoopEngine open(EngineSamplePack.Files files)throws IOException{
        return open(files,EngineSamplePack.manifest(files),ID);
    }
    static LoopEngine open(EngineSamplePack.Files files,Properties p,String id)throws IOException{
        return new LoopEngine(EngineSamplePack.layers(files,p,p.getProperty(id+".off")),EngineSamplePack.layers(files,p,p.getProperty(id+".on")),EngineSynth.RATE);
    }

    /** One sample, about RMS 0.2 per loop before the caller's level: the loops at rpm, load 0 (off) .. 1 (on). */
    public double next(double r,double load){
        if(left==0)plan(r,load);
        left--;
        double dc=r/120.0/rate,out=0;
        for(int k=0;k<slots;k++){
            short[] s=pcm[sl[k]][si[k]];double sp=spc[sl[k]][si[k]],c=sc[k];
            double pos=c*sp;int i0=(int)pos;int len=s.length;if(i0>=len)i0=len-1;
            int i1=i0+1>=len?0:i0+1;
            out+=(s[i0]+(s[i1]-s[i0])*(pos-i0))*sa[k];
            c+=dc;int n=cycles[sl[k]][si[k]];if(c>=n)c-=n;sc[k]=c;
        }
        cyc+=dc;   // ponytail: never wrapped; at 6500 rpm a 10 h drive is 2e6 cycles, still 1e-9 of a cycle in a double
        return out/32768.0;
    }

    /** Which loops this segment plays and how loud: smoothstep load between the layers, log rpm between loops. */
    private void plan(double r,double load){
        left=SEG;slots=0;
        double l=load<0?0:load>1?1:load,e=l*l*(3-2*l);
        add(0,r,1-e);add(1,r,e);
    }
    private void add(int layer,double r,double amp){
        if(amp<1e-3)return;
        double[] at=rpm[layer];int last=at.length-1,i=0;
        while(i<last-1&&r>=at[i+1])i++;
        int j=Math.min(i+1,last);double w;
        if(r<=at[0]){i=0;w=0;}
        else if(r>=at[last]){i=Math.max(0,last-1);j=last;w=1;}
        else w=(Math.log(r)-Math.log(at[i]))/(Math.log(at[j])-Math.log(at[i]));
        slot(layer,i,(1-w)*amp);if(j!=i)slot(layer,j,w*amp);
    }
    private void slot(int layer,int i,double a){
        if(a<1e-4)return;int k=slots++;sl[k]=layer;si[k]=i;sa[k]=a;sc[k]=cyc%cycles[layer][i];
    }
}
