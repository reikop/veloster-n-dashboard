"""Exercise the shared audio worker, Bluetooth recovery and deck redraws."""
from pathlib import Path
import subprocess
import tempfile
import unittest

from test_quick_entry_runtime import java_tools

VEHICLE = Path(__file__).resolve().parents[1] / 'shared/src/com/veloster/vehicle'

EFFECT = """package android.media.audiofx;
import java.util.concurrent.CountDownLatch;
public class Visualizer {
    public static final int SUCCESS=0,SCALING_MODE_AS_PLAYED=1;
    public static volatile int scalingCalls;
    public static final CountDownLatch opened=new CountDownLatch(1),closed=new CountDownLatch(1);
    public static volatile int attempts,releaseCount,disableCount;
    public static volatile boolean loseSession;
    private final boolean shared;
    private int reads;
    public Visualizer(int session){
        assert session==13;
        if(++attempts==1)throw new IllegalStateException("not connected yet");
        shared=attempts==2;
    }
    public boolean getEnabled(){return shared;}
    public int getCaptureSize(){return 512;}
    public static int[] getCaptureSizeRange(){return new int[]{128,1024};}
    public int setCaptureSize(int size){assert !shared&&size==1024;return SUCCESS;}
    public int setScalingMode(int mode){
        assert !shared&&mode==SCALING_MODE_AS_PLAYED;
        if(++scalingCalls==2)throw new IllegalStateException("unsupported");
        return SUCCESS;
    }
    public int setEnabled(boolean on){
        assert !shared;
        if(!on)disableCount++;
        return SUCCESS;
    }
    public int getSamplingRate(){return shared?44100000:48000000;}
    public int getFft(byte[] data){
        assert data.length==(shared?512:1024);
        if(shared&&(++reads==1||loseSession))return -1;
        data[2]=96;
        opened.countDown();
        return SUCCESS;
    }
    public int getWaveForm(byte[] data){data[0]=(byte)255;return SUCCESS;}
    public void release(){releaseCount++;if(releaseCount==5)closed.countDown();}
}
"""

HARNESS = """package com.veloster.vehicle;
import android.media.audiofx.Visualizer;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
public class AmpCaptureHarness {
    static void awaitRate(AmpSpectrum s,int expected)throws Exception{
        float[] bars=new float[32],caps=new float[32],wave=new float[AmpSpectrum.SAMPLES];
        long deadline=System.nanoTime()+TimeUnit.SECONDS.toNanos(2);
        while(s.copy(bars,caps,wave,100)!=expected){
            assert System.nanoTime()<deadline:"did not recover "+expected;
            Thread.sleep(5);
        }
        assert bars[0]>0&&wave[0]>.99f;
    }
    public static void main(String[] args)throws Exception{
        assert AmpCapture.captureWaitMs(0)==12&&AmpCapture.captureWaitMs(5)==7;
        assert AmpCapture.captureWaitMs(12)==2&&AmpCapture.captureWaitMs(35)==2;
        final Semaphore redraw=new Semaphore(0);
        AmpCapture worker=new AmpCapture(new Runnable(){
            public void run(){redraw.release();}
        });
        try{
            AmpSpectrum s=worker.select(AmpSpectrum.BLUETOOTH,AmpSpectrum.Mode.CASSETTE);
            assert Visualizer.opened.await(2,TimeUnit.SECONDS);
            awaitRate(s,44100);
            assert redraw.tryAcquire(2,TimeUnit.SECONDS);
            assert Visualizer.attempts==2&&worker.select(13,AmpSpectrum.Mode.CASSETTE)==s&&Visualizer.scalingCalls==0;
            Visualizer.loseSession=true;
            awaitRate(s,48000);
            assert redraw.tryAcquire(2,TimeUnit.SECONDS);
            assert Visualizer.attempts==3&&Visualizer.releaseCount==1&&Visualizer.disableCount==0;
            assert Visualizer.scalingCalls==1;
            AmpSpectrum retro=worker.select(13);
            assert retro!=s;
            awaitRate(retro,48000);
            assert Visualizer.scalingCalls==1&&redraw.tryAcquire(2,TimeUnit.SECONDS);
            assert !redraw.tryAcquire();
            AmpSpectrum tape=worker.select(13,AmpSpectrum.Mode.CASSETTE);
            awaitRate(tape,48000);
            assert Visualizer.scalingCalls==2;
            assert redraw.tryAcquire(2,TimeUnit.SECONDS);
            AmpSpectrum car=worker.select(13,AmpSpectrum.Mode.CAR_AUDIO);
            assert car!=tape&&redraw.tryAcquire(2,TimeUnit.SECONDS);
            assert worker.select(13,AmpSpectrum.Mode.CAR_AUDIO)==car&&Visualizer.scalingCalls==3;
            awaitRate(car,48000);
        }finally{worker.select(0);}
        assert Visualizer.closed.await(2,TimeUnit.SECONDS);
        assert Visualizer.releaseCount==5&&Visualizer.disableCount==4;
    }
}
"""


class AmpCaptureTests(unittest.TestCase):
    def test_bluetooth_reconnect_and_shared_effect(self):
        java, javac = java_tools()
        with tempfile.TemporaryDirectory() as tmp:
            files = [VEHICLE / 'AmpCapture.java', VEHICLE / 'AmpSpectrum.java', VEHICLE / 'PlaybackSession.java']
            for name, code in {
                'android/media/audiofx/Visualizer.java': EFFECT,
                'android/os/SystemClock.java': 'package android.os; public class SystemClock {public static long elapsedRealtime(){return 100;}}',
                'AmpCaptureHarness.java': HARNESS,
            }.items():
                path = Path(tmp) / name
                path.parent.mkdir(parents=True, exist_ok=True)
                path.write_text(code, encoding='utf-8')
                files.append(path)
            subprocess.run([javac, '-encoding', 'UTF-8', '-source', '7', '-target', '7', '-nowarn',
                            '-d', tmp, *map(str, files)], check=True)
            subprocess.run([java, '-ea', '-cp', tmp, 'com.veloster.vehicle.AmpCaptureHarness'],
                           check=True, timeout=10)
