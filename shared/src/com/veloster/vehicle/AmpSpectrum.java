package com.veloster.vehicle;

/** Only the dedicated JSN playback sessions. Never attach to the global mix or microphone. */
final class AmpSpectrum {
    static final int BANDS=32,BLUETOOTH=PlaybackSession.BLUETOOTH,SAMPLES=1024;
    static int session(String source){
        return PlaybackSession.source(source);
    }
    enum Mode { RETRO, CASSETTE, CAR_AUDIO }
    final int session;
    final Mode mode;
    private boolean framePending;
    volatile float fall=1;
    private final float[] bars=new float[BANDS],peaks=new float[BANDS];
    private final long[] hold=new long[BANDS];
    private final int[] edge=new int[BANDS+1];
    private int length,rate;
    // Publish an immutable legend when the capture format changes. The first bins can
    // be a single FFT sample wide, so nominal octave labels would be misleading.
    private String[] labels;
    private void updateLabels(){
        String[] next=new String[7];
        for(int i=0;i<next.length;i++){
            int k=i*5;
            int hz=Math.round((edge[k]+edge[k+1]-1)*.5f*rate/length);
            next[i]=hz<1000?Integer.toString(hz):hz>=10000?Math.round(hz/1000f)+"k":Math.round(hz/100f)/10f+"k";
        }
        labels=next;
    }
    private final float[] trace=new float[SAMPLES];
    private boolean hasWave;
    // The Visualizer waveform is a single unsigned 8-bit signal. Levels are relative to
    // its capture range, not calibrated SPL or separate left and right channel samples.
    private float rmsDb,peakDb,instantDb;
    private long peakUntil;
    private static float db(double amplitude){
        return amplitude>0?(float)(20*Math.log10(amplitude)):Float.NEGATIVE_INFINITY;
    }
    /** Combine adjacent FFT columns at the geometric midpoints of the dial markings.
     * Use the actual bin centres, including the single-bin columns at the bass end. */
    static final class Bank {
        final float[] levels,cuts;
        Bank(int... hz){
            levels=new float[hz.length];
            cuts=new float[hz.length-1];
            for(int i=1;i<hz.length;i++)cuts[i-1]=(float)Math.sqrt(hz[i-1]*hz[i]);
        }
    }
    String[] copyDeck(float[] levels,float[] caps,float[] db,long now){
        return copyDeck(levels,caps,db,now,null);
    }
    synchronized String[] copyDeck(float[] levels,float[] caps,float[] db,long now,Bank bank){
        framePending=false;
        if(stamp<0||now-stamp>300)return null;
        if(bank!=null){
            java.util.Arrays.fill(bank.levels,0);
            for(int i=0,j=0;i<BANDS;i++){
                float hz=(edge[i]+edge[i+1]-1)*.5f*rate/length;
                while(j<bank.cuts.length&&hz>=bank.cuts[j])j++;
                bank.levels[j]=Math.max(bank.levels[j],bars[i]);
            }
        }else{
            System.arraycopy(bars,0,levels,0,BANDS);
            System.arraycopy(peaks,0,caps,0,BANDS);
        }
        db[0]=hasWave?rmsDb:Float.NaN;
        db[1]=hasWave?(now<peakUntil?peakDb:instantDb):Float.NaN;
        return labels;
    }
    private long stamp=-1;
    AmpSpectrum(int id){this(id,Mode.RETRO);}
    AmpSpectrum(int id,Mode mode){session=id;this.mode=mode;}
    boolean isDeck(){return mode==Mode.CASSETTE||mode==Mode.CAR_AUDIO;}

    // Visualizer stores DC and Nyquist in bytes 0 and 1, then signed real/imaginary pairs.
    // Keep one outstanding redraw until copy or copyDeck consumes the latest snapshot.
    synchronized boolean accept(byte[] fft,byte[] wave,int hz,long now){
        if(hz<8000||fft==null||fft.length<128){stamp=-1;return false;}
        if(length!=fft.length||rate!=hz){
            length=fft.length;rate=hz;stamp=-1;
            int stop=Math.max(BANDS+1,Math.min(length/2,Math.round(18000f*length/hz)));
            edge[0]=1;
            for(int i=1;i<=BANDS;i++){
                int bin=(int)Math.round(Math.pow(stop,i/(double)BANDS));
                edge[i]=Math.min(stop-BANDS+i,Math.max(edge[i-1]+1,bin));
            }
            updateLabels();
        }
        boolean reset=stamp<0||now-stamp>300;
        long dt=reset?0:Math.max(0,now-stamp);
        stamp=now;
        boolean retro=mode==Mode.RETRO;
        boolean traceChanged=false;
        boolean hadWave=hasWave;
        float oldRms=rmsDb,oldPeak=peakDb;
        hasWave=wave!=null&&wave.length>=128;
        if(hasWave){
            // Preserve the full capture. A shared Visualizer may use a smaller buffer.
            int n=Math.min(wave.length,SAMPLES);
            int sum=0,peak=0;
            for(int j=0;j<SAMPLES;j++){
                int sample=(wave[j*n/SAMPLES]&255)-128;
                float value=sample/128f;
                if(retro&&trace[j]!=value)traceChanged=true;
                trace[j]=value;
                peak=Math.max(peak,Math.abs(sample));
                sum+=sample*sample;
            }
            rmsDb=db(Math.sqrt(sum/(double)SAMPLES)/128);
            instantDb=db(peak/128f);
            if(reset||now>=peakUntil||instantDb>=peakDb){
                peakDb=instantDb;peakUntil=now+100;
            }
        }else peakUntil=0;
        boolean changed=reset||hadWave!=hasWave||traceChanged||hasWave&&(rmsDb!=oldRms||peakDb!=oldPeak);
        // All three players rise immediately. Retro Audio keeps its adjustable decay.
        float speed=retro?fall:1;
        float drop=dt/96f*speed;
        for(int i=0;i<BANDS;i++){
            int power=0;
            for(int k=edge[i];k<edge[i+1];k++){
                int re=fft[2*k],im=fft[2*k+1];
                power=Math.max(power,re*re+im*im);
            }
            float level=power==0?0:Math.min(1,(float)(Math.log1p(power)/9.7));
            float bar=bars[i],peak=peaks[i];
            bars[i]=reset?level:Math.max(level,bar-drop);
            if(reset||bars[i]>=peak){peaks[i]=bars[i];hold[i]=now+100;}
            else if(now>=hold[i]){
                float step=Math.min(dt,now-hold[i])/180f*speed;
                peaks[i]=Math.max(bars[i],peak-step);
            }
            if(bars[i]!=bar||peaks[i]!=peak)changed=true;
        }
        if(!changed||framePending)return false;
        framePending=true;
        return true;
    }
    synchronized int copy(float[] levels,float[] caps,float[] samples,long now){
        framePending=false;
        if(stamp<0||now-stamp>300)return 0;
        System.arraycopy(bars,0,levels,0,BANDS);
        System.arraycopy(peaks,0,caps,0,BANDS);
        if(hasWave)System.arraycopy(trace,0,samples,0,trace.length);
        else java.util.Arrays.fill(samples,0);
        return rate;
    }
}
