package com.veloster.vehicle;

/** Only the dedicated JSN playback sessions. Never attach to the global mix or microphone. */
final class AmpSpectrum {
    static final int BANDS=32,BLUETOOTH=13,SAMPLES=1024;
    static int session(String source){
        return "USB".equals(source)?11:"Bluetooth".equals(source)?BLUETOOTH:"iPod".equals(source)?15:0;
    }
    final int session;
    volatile float fall=1;
    private final float[] bars=new float[BANDS],peaks=new float[BANDS];
    private final long[] hold=new long[BANDS];
    private final int[] edge=new int[BANDS+1];
    private int length,rate;
    private final float[] trace=new float[SAMPLES];
    private boolean hasWave;
    private long stamp=-1;
    AmpSpectrum(int id){session=id;}

    // Visualizer stores DC and Nyquist in bytes 0 and 1, then signed real/imaginary pairs.
    synchronized void accept(byte[] fft,byte[] wave,int hz,long now){
        if(hz<8000||fft==null||fft.length<128){stamp=-1;return;}
        if(length!=fft.length||rate!=hz){
            length=fft.length;rate=hz;stamp=-1;
            int stop=Math.max(BANDS+1,Math.min(length/2,Math.round(18000f*length/hz)));
            edge[0]=1;
            for(int i=1;i<=BANDS;i++){
                int bin=(int)Math.round(Math.pow(stop,i/(double)BANDS));
                edge[i]=Math.min(stop-BANDS+i,Math.max(edge[i-1]+1,bin));
            }
        }
        boolean reset=stamp<0||now-stamp>300;
        long dt=reset?0:Math.max(0,now-stamp);
        stamp=now;
        hasWave=wave!=null&&wave.length>=128;
        if(hasWave){
            // Preserve the full capture. A shared Visualizer may use a smaller buffer.
            int n=Math.min(wave.length,SAMPLES);
            for(int j=0;j<SAMPLES;j++)trace[j]=((wave[j*n/SAMPLES]&255)-128)/128f;
        }
        for(int i=0;i<BANDS;i++){
            int power=0;
            for(int k=edge[i];k<edge[i+1];k++){
                int re=fft[2*k],im=fft[2*k+1];
                power=Math.max(power,re*re+im*im);
            }
            float level=power==0?0:Math.min(1,(float)(Math.log1p(power)/9.7));
            bars[i]=reset?level:Math.max(level,bars[i]-dt*.0028f*fall);
            if(reset||bars[i]>=peaks[i]){peaks[i]=bars[i];hold[i]=now+230;}
            else if(now>=hold[i])peaks[i]=Math.max(bars[i],peaks[i]-dt*.0018f*fall);
        }
    }
    synchronized int copy(float[] levels,float[] caps,float[] samples,long now){
        if(stamp<0||now-stamp>300)return 0;
        System.arraycopy(bars,0,levels,0,BANDS);
        System.arraycopy(peaks,0,caps,0,BANDS);
        if(hasWave)System.arraycopy(trace,0,samples,0,trace.length);
        else java.util.Arrays.fill(samples,0);
        return rate;
    }
}
