package com.veloster.vehicle;

import java.io.File;

/** The two audio renderers see the same telemetry at different points in their output blocks. */
public final class RpmProjectionTest {
    private static void check(boolean ok,String message){if(!ok)throw new AssertionError(message);}
    private static void close(double value,double expected,String message){
        check(Math.abs(value-expected)<.01,message+": "+value+" vs "+expected);
    }
    private static void timing(){
        // At 1 kHz, each frame is one millisecond. Polls at 1050 and 1073 have the same receipt time.
        RpmProjection p=new RpmProjection(1000);
        p.update(2000,false,1000,5);
        p.update(2100,false,1050,5);
        close(p.target(120,0),2350,"50 ms sample spacing and 5 ms age");
        p.advance(23);
        p.update(2100,false,1073,28);
        close(p.target(120,0),2396,"same sample still rising");
        close(p.target(0,20),2100,"zero lead disables prediction");
        p.update(2100,false,1100,5);
        close(p.target(120,0),2100,"new equal sample levels off");
        p.update(2000,false,1150,5);
        close(p.target(120,0),1750,"deceleration");
        p.update(2000,true,1160,15);
        close(p.target(120,0),2000,"gear change during a held sample");
        p.update(1950,true,1200,5);
        close(p.target(120,0),1950,"gear change during a new sample");
        p.update(2150,false,1250,5);
        close(p.target(150,15),2550,"bounded to 400 rpm");
        p.update(2150,false,1450,205);
        close(p.target(120,0),2150,"delayed input stops extrapolation");
        p.update(2300,false,1500,0);
        close(p.target(120,0),2300,"no prediction across a long gap");
        p.update(4100,false,1550,0);
        close(p.target(120,0),4100,"sharp increase");
        check(p.update(3100,false,1600,0),"shift effect still sees a sharp drop");
        close(p.target(120,0),3100,"sharp decrease");
        p.update(Double.NaN,false,1610,Long.MAX_VALUE);
        p.update(3150,false,1650,0);
        close(p.target(120,0),3150,"first input after missing RPM");
        p.advance(23);
        p.update(3200,false,RpmProjection.GENERATED,0);
        close(p.target(120,0),3200,"preview has a separate time base");
        p.update(3220,false,1700,0);
        close(p.target(120,0),3220,"return to live RPM");
        p.update(600,false,1750,0);
        p.update(400,false,1800,0);
        close(p.target(120,0),300,"pitch stays positive as the engine stops");
    }

    /** Linear rise or fall for 2 seconds followed by 1 second at exactly constant RPM. */
    private static double ramp(boolean calm,int period,int change,int leadMs)throws Exception{
        EngineSynth synth=new EngineSynth();
        ExhaustEngine exhaust=calm?ExhaustEngine.open(EngineSamplePack.in(
            new File(System.getProperty("vn.root"),"apps/dashboard/assets/engineexhaust"))):null;
        synth.lead=leadMs/1000.0;
        if(calm)exhaust.lead=synth.lead;
        float[] block=new float[256];
        int start=change>0?1200:5200,count=0;
        double sum=0,pitch=0;
        for(int i=0;i<130;i++){
            long now=1000L*i*block.length/EngineSynth.RATE,age=now%period;
            double rpm=start+change*Math.min(now-age,2000)/1000.0;
            if(calm){
                exhaust.set(rpm,.6,3,now,age);
                exhaust.render(block,0,block.length);pitch=exhaust.rpmNow();
            }else{
                synth.set(rpm,.6,.4,3,true,now,age);
                synth.render(block,0,block.length,1);pitch=synth.rpmForTest();
            }
            if(now>600&&now<1850){sum+=pitch;count++;}
        }
        double error=pitch-(start+change*2);
        check(Math.abs(error)<(calm?15:.5),"residual pitch error "+error);
        return sum/count;
    }

    public static void main(String[] args)throws Exception{
        timing();
        for(boolean calm:new boolean[]{false,true})for(int period:new int[]{20,50,100}){
            for(int change:new int[]{2000,-2000}){
                double before=ramp(calm,period,change,80);
                double after=ramp(calm,period,change,SoundSettings.DEFAULT_LEAD_MS);
                double ms=(after-before)*1000/change;
                check(ms>30&&ms<42,"unexpected change in pitch timing "+ms);
                System.out.printf(java.util.Locale.ROOT,"%s %d ms %+d rpm/s, equivalent advance %.1f ms%n",
                    calm?"Calm":"Synth",period,change,ms);
            }
        }
        System.out.println("PASS RPM prediction, held samples, stale data, ramps and steady pitch");
    }
}
