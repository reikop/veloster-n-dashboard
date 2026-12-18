package com.veloster.vehicle;

import java.io.*;
import java.security.MessageDigest;
import java.util.Properties;

/** Exercises PCM pitch, throttle layers, silence and external-pack integrity. */
public final class RecordedEngineTest {
    static void check(boolean b,String message){if(!b)throw new AssertionError(message);}
    static short[] tone(int hz){short[] p=new short[RecordedEngine.RATE];for(int i=0;i<p.length;i++)p[i]=(short)(15000*Math.sin(2*Math.PI*hz*i/p.length));return p;}
    static RecordedEngine player(){return new RecordedEngine(new RecordedEngine.Layer[]{new RecordedEngine.Layer(tone(200),1000,1000)},
        new RecordedEngine.Layer[]{new RecordedEngine.Layer(tone(100),1000,1000)},null);}
    static double energy(float[] p){double e=0;for(int i=p.length/2;i<p.length;i++)e+=p[i]*p[i];return e/(p.length-p.length/2);}
    static double frequency(float[] p){int crossings=0;for(int i=p.length/2+1;i<p.length;i++)if(p[i-1]<0&&p[i]>=0)crossings++;return crossings*2.0*RecordedEngine.RATE/p.length;}
    static void bad(File dir)throws Exception{try{EngineSamplePack.open(dir,0);throw new AssertionError("corrupt pack accepted");}catch(IOException expected){}}
    public static void main(String[] args)throws Exception{
        float[] a=new float[RecordedEngine.RATE],b=new float[a.length];
        player().render(a,0,a.length,1000,0,1);player().render(b,0,b.length,2000,0,1);
        check(Math.abs(frequency(a)-100)<4&&Math.abs(frequency(b)-200)<4,"measured RPM controls the recording pitch");
        player().render(b,0,b.length,1000,1,1);check(Math.abs(frequency(b)-200)<4,"throttle selects acceleration recording");
        RecordedEngine p=player();p.render(a,0,a.length,3000,1,2);for(float v:a)check(!Float.isNaN(v)&&Math.abs(v)<=1,"bounded PCM at 200 percent");
        p.render(a,0,a.length,Double.NaN,0,1);check(energy(a)<1e-10,"invalid RPM fades out");
        p.render(a,0,a.length,3000,1,0);check(energy(a)<1e-10,"zero volume stays silent");
        File dir=new File(System.getProperty("java.io.tmpdir"),"vn-recordings-"+System.nanoTime());check(dir.mkdir(),"fixture folder");
        try{
            File pcm=new File(dir,"fixture.pcm");short[] raw=tone(100);byte[] bytes=new byte[raw.length*2];for(int i=0;i<raw.length;i++){bytes[2*i]=(byte)raw[i];bytes[2*i+1]=(byte)(raw[i]>>8);}
            FileOutputStream out=new FileOutputStream(pcm);out.write(bytes);out.close();StringBuilder hash=new StringBuilder();for(byte h:MessageDigest.getInstance("SHA-256").digest(bytes))hash.append(String.format("%02x",h&255));
            Properties meta=new Properties();meta.setProperty("version","1");meta.setProperty("rate","11025");meta.setProperty("gt.on","fixture.pcm:1000:1000");meta.setProperty("gt.off","fixture.pcm:1000:1000");meta.setProperty("fixture.pcm.sha256",hash.toString());
            File manifest=new File(dir,"bank.properties");out=new FileOutputStream(manifest);meta.store(out,null);out.close();
            EngineSamplePack.open(dir,0).render(a,0,a.length,1000,1,1);check(energy(a)>.01,"verified external recording plays");
            out=new FileOutputStream(pcm);out.write(new byte[bytes.length]);out.close();bad(dir);
            meta.setProperty("gt.on","../fixture.pcm:1000:1000");out=new FileOutputStream(manifest);meta.store(out,null);out.close();bad(dir);
            check(RecordedEngine.IDS.length==6&&RecordedEngine.NAMES.length==6,"six recording profiles, no old synthesized presets");
            check(RecordedEngine.index("old-v8")==0,"old selections migrate to the GT recording");
        }finally{for(File f:dir.listFiles())check(f.delete(),"remove fixture");check(dir.delete(),"remove fixture folder");}
        System.out.println("PASS recorded PCM pitch, throttle, silence, integrity and migration");
    }
}
