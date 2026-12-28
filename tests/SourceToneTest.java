package com.veloster.vehicle;

/** 자동 (소스 세션) 소리 다듬기: never past CEIL, more of the 300 Hz..3 kHz band the ear hears in the car and less total
 *  energy (the bass that overflows the mixer's sum with the music) than the x2 soft clip it replaced. Numbers only, no sound. */
public final class SourceToneTest {
    private static int checks;
    private static void check(boolean b,String s){checks++;if(!b)throw new AssertionError(s);}
    /** 12-21's SRC chain: Beep.soft(x*2), knee .6 */
    private static float old(float x){x*=2;float a=Math.abs(x);if(a<=.6f)return x;float y=.6f+.4f*(float)Math.tanh((a-.6f)/.4f);return x<0?-y:y;}
    private static final class Bq{double b0,b1,b2,a1,a2,z1,z2;
        Bq(boolean high,double f0){double w=2*Math.PI*f0/EngineSynth.RATE,c=Math.cos(w),al=Math.sin(w)/Math.sqrt(2),a0=1+al;
            b0=(high?1+c:1-c)/2/a0;b1=(high?-(1+c):1-c)/a0;b2=b0;a1=-2*c/a0;a2=(1-al)/a0;}
        double f(double x){double y=b0*x+z1;z1=b1*x-a1*y+z2;z2=b2*x-a2*y;return y;}}
    private static double db(double ms){return 10*Math.log10(ms+1e-12);}

    public static void main(String[] args){
        double[][] cases={{800,0,-.6},{2000,.2,-.3},{3500,.8,1.0},{5500,1,1.2}};
        StringBuilder log=new StringBuilder();
        for(double[] c:cases){
            int R=EngineSynth.RATE,n=3*R;float[] a=new float[n],b=new float[n];
            EngineSynth s=new EngineSynth(R,EngineSynth.voice(5,0));
            for(int i=0;i<n;i+=256){s.set(c[0],c[1],c[2],3,true);s.render(a,i,Math.min(256,n-i),2.0);}   // engine 5 at 200 %, the car's
            for(int i=0;i<n;i++)b[i]=old(a[i]);
            SourceTone t=new SourceTone(R);for(int i=0;i<n;i+=256)t.process(a,i,Math.min(256,n-i));   // in blocks like the audio thread
            double[] ms=new double[2],mid=new double[2],peak=new double[2];
            for(int k=0;k<2;k++){float[] x=k==0?b:a;Bq h1=new Bq(true,300),h2=new Bq(true,300),l1=new Bq(false,3000),l2=new Bq(false,3000);
                for(int i=0;i<n;i++){double m=l2.f(l1.f(h2.f(h1.f(x[i]))));if(i>=2*R){ms[k]+=x[i]*x[i];mid[k]+=m*m;peak[k]=Math.max(peak[k],Math.abs(x[i]));}}
                ms[k]/=R;mid[k]/=R;}
            check(peak[1]<=SourceTone.CEIL+1e-6,(int)c[0]+" rpm: never past the ceiling "+peak[1]);
            check(db(ms[1])<db(ms[0])-(c[0]<1000?1:3),(int)c[0]+" rpm: less total energy than before (less to overflow the sum with the music)");
            double want=c[0]<=2000?8:c[0]<=3500?-2:-7;   // low and mid rpm louder where it was buried; 5500 was a full-scale square
            check(db(mid[1])>db(mid[0])+want,(int)c[0]+" rpm: the heard band "+db(mid[0])+" -> "+db(mid[1]));
            log.append(String.format(" %d rpm 300-3k %.1f->%.1f rms %.1f->%.1f;",(int)c[0],db(mid[0]),db(mid[1]),db(ms[0]),db(ms[1])));
        }
        // 저음 더 (owner 12-22): engine 0 at the car's 100 %, bass 1 against 0 through each one's SourceTone: more 50..150 Hz
        // (the door speakers' low end), the ceiling kept, and bass 0 exactly the sound it was
        for(double rpm:new double[]{800,2000,3500}){
            int R=EngineSynth.RATE,n=3*R;double[] lo=new double[2];
            for(int k=0;k<2;k++){float[] a=new float[n];EngineSynth s=new EngineSynth(R,EngineSynth.voice(0,0));s.bass=k;
                for(int i=0;i<n;i+=256){s.set(rpm,.3,0,3,true);s.render(a,i,Math.min(256,n-i),1.0);}
                SourceTone t=new SourceTone(R,k>0?SourceTone.BASS_CUT_HZ:SourceTone.CUT_HZ,k>0);for(int i=0;i<n;i+=256)t.process(a,i,Math.min(256,n-i));
                Bq h1=new Bq(true,50),h2=new Bq(true,50),l1=new Bq(false,150),l2=new Bq(false,150);
                for(int i=0;i<n;i++){double m=l2.f(l1.f(h2.f(h1.f(a[i]))));if(i>=2*R){lo[k]+=m*m;check(Math.abs(a[i])<=SourceTone.CEIL+1e-6,"bass: never past the ceiling");}}}
            check(db(lo[1])>db(lo[0])+(rpm<3000?6:3),(int)rpm+" rpm: 저음 더 adds 50..150 Hz "+db(lo[0])+" -> "+db(lo[1]));
            log.append(String.format(" bass %d rpm 50-150 %.1f->%.1f;",(int)rpm,db(lo[0]/R),db(lo[1]/R)));
        }
        {float[] a=new float[EngineSynth.RATE];EngineSynth s=new EngineSynth(EngineSynth.RATE,EngineSynth.voice(0,0));
            for(int i=0;i<a.length;i+=256){s.set(800,.3,0,3,true);s.render(a,i,Math.min(256,a.length-i),1.0);}
            new SourceTone(EngineSynth.RATE,0,false).process(a,0,a.length);for(float v:a)check(Math.abs(v)<=SourceTone.CEIL+1e-6,"no cut (engine_sound_hpf 0): the ceiling kept");}
        float[] z=new float[512];new SourceTone(EngineSynth.RATE).process(z,0,512);
        for(float v:z)check(v==0,"silence stays silence");
        // de22ev-ves's stage (hidden engine_sound_stage 1, owner 12-22): the ceiling kept at every rpm, with the 저음 더 shelf and
        // without a cut, silence stays silence, and the heard band within reach of SourceTone's own (PC 12-22: -7.5..+5.3 dB, numbers in the PASS line)
        for(double[] c:cases)for(double cut:new double[]{120,0}){
            int R=EngineSynth.RATE,n=3*R;float[] a=new float[n],b=new float[n];
            EngineSynth s=new EngineSynth(R,EngineSynth.voice(5,0));
            for(int i=0;i<n;i+=256){s.set(c[0],c[1],c[2],3,true);s.render(a,i,Math.min(256,n-i),2.0);}
            System.arraycopy(a,0,b,0,n);
            SourceTone v=new SourceTone(R,cut,false,SourceTone.VES),o=new SourceTone(R,cut>0?SourceTone.CUT_HZ:0,false);   // against the same choice: 150 Hz cut, or none
            for(int i=0;i<n;i+=256){v.process(a,i,Math.min(256,n-i));o.process(b,i,Math.min(256,n-i));}
            double[] mid=new double[2];
            for(int k=0;k<2;k++){float[] x=k==0?b:a;Bq h1=new Bq(true,300),h2=new Bq(true,300),l1=new Bq(false,3000),l2=new Bq(false,3000);
                for(int i=0;i<n;i++){double m=l2.f(l1.f(h2.f(h1.f(x[i]))));if(i>=2*R)mid[k]+=m*m;if(k==1)check(Math.abs(x[i])<=SourceTone.CEIL+1e-6,"ves: never past the ceiling");}}
            check(db(mid[1])>db(mid[0])-10,(int)c[0]+" rpm ves cut "+cut+": the heard band "+db(mid[0])+" -> "+db(mid[1]));
            log.append(String.format(" ves %s %d rpm 300-3k %.1f vs %.1f;",cut>0?"120":"0",(int)c[0],db(mid[1]/R),db(mid[0]/R)));}
        {float[] a=new float[EngineSynth.RATE];EngineSynth s=new EngineSynth(EngineSynth.RATE,EngineSynth.voice(0,0));s.bass=1;   // ves with 저음 더's shelf
            for(int i=0;i<a.length;i+=256){s.set(800,.3,0,3,true);s.render(a,i,Math.min(256,a.length-i),2.0);}
            new SourceTone(EngineSynth.RATE,SourceTone.BASS_CUT_HZ,true,SourceTone.VES).process(a,0,a.length);for(float v:a)check(Math.abs(v)<=SourceTone.CEIL+1e-6,"ves + bass: the ceiling kept");}
        z=new float[512];new SourceTone(EngineSynth.RATE,120,false,SourceTone.VES).process(z,0,512);
        for(float v:z)check(v==0,"ves: silence stays silence");
        // 저음 (SoundSettings.BASS_HZ, owner 12-22 "너무 붕붕거려"): engine 6 exhaust 1 at 15 %, the car's: each step down takes 2..6 dB
        // off what is under 150 Hz at idle and some at 2000 rpm, never makes the whole louder, never holds it more in the limiter; both with 음악 중 크게 on and off
        for(boolean loud:new boolean[]{true,false})for(int rpm:new int[]{650,800,1000,2000}){double pl=0,pa=0;long pn=0;int[] hz=SoundSettings.BASS_HZ;
            log.append(" bass ").append(loud?"loud ":"plain ").append(rpm).append(" rpm");
            for(int k=hz.length-1;k>=0;k--){int R=EngineSynth.RATE,n=3*R;float[] a=new float[n];EngineSynth s=new EngineSynth(R,EngineSynth.voice(6,1));SourceTone t=new SourceTone(R,hz[k],false,0,loud);
                Bq l1=new Bq(false,150),l2=new Bq(false,150);double lo=0,al=0;
                for(int i=0;i<n;i+=256){s.set(rpm,rpm>1000?.25:0,rpm>1000?0:-.6,3,true);int m=Math.min(256,n-i);s.render(a,i,m,.15);t.process(a,i,m);}
                for(int i=0;i<n;i++){double m=l2.f(l1.f(a[i]));if(i>=2*R){lo+=m*m;al+=a[i]*a[i];}}
                lo=db(lo/R);al=db(al/R);log.append(String.format(" %d:%.1f/%.1f",hz[k],lo,al));
                if(k<hz.length-1){check(lo<pl-(rpm<=1000?2:-.6)&&lo>pl-6.5,rpm+" rpm "+hz[k]+" Hz: an even step down "+pl+" -> "+lo);check(al<pa+.6&&t.limited<=pn*1.02,rpm+" rpm "+hz[k]+" Hz: not louder, not more in the limiter "+pa+" -> "+al+", "+pn+" -> "+t.limited);}
                pl=lo;pa=al;pn=t.limited;}}
        // 음악 중 크게 off: from 300 Hz up as the other routes play it (the synth untouched but for the cut), under the ceiling
        for(double[] c:cases){int R=EngineSynth.RATE,n=3*R;float[] a=new float[n],b;EngineSynth s=new EngineSynth(R,EngineSynth.voice(6,1));
            for(int i=0;i<n;i+=256){s.set(c[0],c[1],c[2],3,true);s.render(a,i,Math.min(256,n-i),.7);}
            b=a.clone();float[] l=a.clone();SourceTone t=new SourceTone(R,150,false,0,false),u=new SourceTone(R);for(int i=0;i<n;i+=256){t.process(b,i,Math.min(256,n-i));u.process(l,i,Math.min(256,n-i));}
            double[] mid=new double[3],all=new double[3];float[][] x={a,b,l};for(int k=0;k<3;k++){Bq h1=new Bq(true,300),h2=new Bq(true,300);for(int i=0;i<n;i++){double m=h2.f(h1.f(x[k][i]));if(i>=2*R){mid[k]+=m*m/R;all[k]+=x[k][i]*x[k][i]/R;if(k==1)check(Math.abs(x[k][i])<=SourceTone.CEIL+1e-6,"plain: the ceiling kept");}}}
            check(Math.abs(db(mid[1])-db(mid[0]))<1.5,(int)c[0]+" rpm plain: as the synth from 300 Hz up "+db(mid[0])+" -> "+db(mid[1]));
            log.append(String.format(" %d rpm 300+ other route %.1f plain %.1f loud %.1f, all %.1f %.1f %.1f;",(int)c[0],db(mid[0]),db(mid[1]),db(mid[2]),db(all[0]),db(all[1]),db(all[2])));}
        // changed while it plays: no step beyond the sound's own, and once the fade is over exactly the new tone's sound
        {int R=EngineSynth.RATE,n=4*R;float[] src=new float[n];EngineSynth s=new EngineSynth(R,EngineSynth.voice(6,1));for(int i=0;i<n;i+=512){s.set(900,0,-.6,3,true);s.render(src,i,Math.min(512,n-i),.7);}
            SourceTone[][] pair={{new SourceTone(R,150,false),new SourceTone(R,30,false)},{new SourceTone(R,30,false),new SourceTone(R,150,false)},{new SourceTone(R,90,false),new SourceTone(R,90,false,0,false)},{new SourceTone(R,90,false,0,false),new SourceTone(R,90,false)}};
            for(SourceTone[] p:pair){float[] a=src.clone();SourceTone t=p[0];double own=0,at=0;int sw=2*R/512*512;
                for(int i=0;i<n;i+=512){if(i==sw){t=p[1];t.from=p[0];}t.process(a,i,Math.min(512,n-i));}
                for(int i=R;i<n;i++){double d=Math.abs(a[i]-a[i-1]);if(i<sw-2||i>=sw+SourceTone.WARM+SourceTone.FADE)own=Math.max(own,d);else at=Math.max(at,d);}
                check(t.from==null&&at<=own*1.05,"저음 · 음악 중 크게 changed: no click "+at+" against "+own);}}
        System.out.println("PASS "+checks+" source tone checks;"+log);
    }
}
