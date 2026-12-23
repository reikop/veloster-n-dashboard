package com.veloster.vehicle;

import android.media.audiofx.Visualizer;
import android.os.SystemClock;

/** All audio-effect calls run off the UI thread. Switching sources detaches the old buffer immediately. */
final class AmpCapture implements Runnable {
    private volatile AmpSpectrum current;
    private Thread worker;
    // Worker-only. Retry quickly during Bluetooth handoff, then back off if it stays unavailable.
    private int retryMs;
    private static int initialRetry(AmpSpectrum target){
        return target.session==AmpSpectrum.BLUETOOTH?250:4000;
    }

    AmpSpectrum select(int session){return select(session,false);}
    synchronized AmpSpectrum select(int session,boolean cassette){
        if(current==null?session!=0:current.session!=session||current.cassette!=cassette){
            current=session==0?null:new AmpSpectrum(session,cassette);
            notifyAll();
            if(worker==null&&current!=null){
                worker=new Thread(this,"Retro Audio FFT");
                worker.start();
            }
        }
        return current;
    }
    private synchronized boolean waitFor(AmpSpectrum target,int ms){
        if(current==target)try{wait(ms);}catch(InterruptedException ignored){}
        return current==target;
    }
    public void run(){
        AmpSpectrum previous=null;
        for(;;){
            AmpSpectrum target;
            synchronized(this){
                target=current;
                if(target==null){worker=null;return;}
            }
            if(target!=previous){previous=target;retryMs=initialRetry(target);}
            try{capture(target);}
            catch(SecurityException denied){waitFor(target,30000);}
            catch(RuntimeException unavailable){
                waitFor(target,retryMs);
                retryMs=Math.min(4000,retryMs*2);
            }
            catch(LinkageError missing){waitFor(target,30000);}
        }
    }
    private void capture(AmpSpectrum target){
        Visualizer effect=new Visualizer(target.session);
        boolean enabled=false;
        try{
            int[] sizes=Visualizer.getCaptureSizeRange();
            // Reuse a running effect without calling setCaptureSize or setEnabled.
            // Android can still disable a shared effect when a handle is released.
            boolean running=effect.getEnabled();
            int n=running?effect.getCaptureSize():Math.min(1024,sizes[1]);
            if(n<128||n<sizes[0]||n>sizes[1]||(!running&&effect.setCaptureSize(n)!=Visualizer.SUCCESS))
                throw new IllegalStateException();
            byte[] fft=new byte[n],wave=new byte[n];
            if(current!=target)return;
            if(!running){
                // Normalization can lift quiet passages into the peak meter's red zone.
                // Leave running effects alone. Unsupported scaling keeps the default capture.
                if(target.cassette){
                    try{effect.setScalingMode(Visualizer.SCALING_MODE_AS_PLAYED);}
                    catch(RuntimeException unsupported){}
                    catch(LinkageError unsupported){}
                }
                if(effect.setEnabled(true)!=Visualizer.SUCCESS)throw new IllegalStateException();
                enabled=true;
            }
            int hz=effect.getSamplingRate()/1000;
            if(hz<8000)throw new IllegalStateException();
            int misses=0;
            while(current==target){
                if(effect.getFft(fft)==Visualizer.SUCCESS){
                    target.accept(fft,effect.getWaveForm(wave)==Visualizer.SUCCESS?wave:null,hz,SystemClock.elapsedRealtime());
                    misses=0;
                    retryMs=initialRetry(target);
                }else if(++misses>=3)throw new IllegalStateException();
                if(!waitFor(target,50))return;
            }
        }finally{
            try{if(enabled)effect.setEnabled(false);}finally{effect.release();}
        }
    }
}
