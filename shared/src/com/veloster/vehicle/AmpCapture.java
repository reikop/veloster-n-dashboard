package com.veloster.vehicle;

import android.media.audiofx.Visualizer;
import android.os.SystemClock;

/** All audio-effect calls run off the UI thread. Switching sources detaches the old buffer immediately. */
final class AmpCapture implements Runnable {
    private volatile AmpSpectrum current;
    private Thread worker;

    synchronized AmpSpectrum select(int session){
        if((current==null?0:current.session)!=session){
            current=session==0?null:new AmpSpectrum(session);
            notifyAll();
            if(worker==null&&current!=null){
                worker=new Thread(this,"N-Amp FFT");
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
        for(;;){
            AmpSpectrum target;
            synchronized(this){
                target=current;
                if(target==null){worker=null;return;}
            }
            try{capture(target);}
            catch(SecurityException denied){waitFor(target,30000);}
            catch(RuntimeException unavailable){waitFor(target,4000);}
            catch(LinkageError missing){waitFor(target,30000);}
        }
    }
    private void capture(AmpSpectrum target){
        Visualizer effect=new Visualizer(target.session);
        boolean enabled=false;
        try{
            int[] sizes=Visualizer.getCaptureSizeRange();
            int n=Math.min(1024,sizes[1]);
            if(effect.getEnabled()||n<128||n<sizes[0]||effect.setCaptureSize(n)!=Visualizer.SUCCESS)
                throw new IllegalStateException();
            byte[] fft=new byte[n],wave=new byte[n];
            if(current!=target)return;
            if(effect.setEnabled(true)!=Visualizer.SUCCESS)throw new IllegalStateException();
            enabled=true;
            int hz=effect.getSamplingRate()/1000;
            if(hz<8000)throw new IllegalStateException();
            while(current==target){
                if(effect.getFft(fft)!=Visualizer.SUCCESS)throw new IllegalStateException();
                target.accept(fft,effect.getWaveForm(wave)==Visualizer.SUCCESS?wave:null,hz,SystemClock.elapsedRealtime());
                if(!waitFor(target,50))return;
            }
        }finally{
            try{if(enabled)effect.setEnabled(false);}finally{effect.release();}
        }
    }
}
